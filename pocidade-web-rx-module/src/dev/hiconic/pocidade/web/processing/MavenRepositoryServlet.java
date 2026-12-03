// SPDX-License-Identifier: Apache-2.0
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//     https://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.
package dev.hiconic.pocidade.web.processing;
import java.io.*;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Supplier;
import com.braintribe.codec.marshaller.api.*;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.*;
import com.braintribe.gm.model.reason.essential.InternalError;
import com.braintribe.gm.model.security.reason.*;
import com.braintribe.model.generic.eval.Evaluator;
import com.braintribe.model.processing.service.api.aspect.DomainIdAspect;
import com.braintribe.model.service.api.ServiceRequest;
import com.braintribe.model.resource.Resource;
import dev.hiconic.pocidade.model.api.*;
import jakarta.servlet.http.*;

/** Thin Maven GET/HEAD transport. Resolution, inventory and access checks live exclusively in the modeled API. */
public class MavenRepositoryServlet extends HttpServlet {
    public static final String PATH="/maven";
    private final Supplier<Evaluator<ServiceRequest>> evaluators;
    private final MarshallerRegistry marshallers;
    public MavenRepositoryServlet(Supplier<Evaluator<ServiceRequest>> evaluators,MarshallerRegistry marshallers){this.evaluators=evaluators;this.marshallers=marshallers;}
    @Override protected void service(HttpServletRequest request,HttpServletResponse response)throws jakarta.servlet.ServletException,IOException {
        if(Set.of("GET","HEAD","PUT","OPTIONS").contains(request.getMethod())){super.service(request,response);return;}
        response.setHeader("Allow","GET, HEAD, PUT, OPTIONS");response.setHeader("Cache-Control","private, no-store");
        var reason=UnsupportedOperation.T.create();reason.setText("Unsupported Maven method; use GET, HEAD or PUT");failure(response,reason,choose(request),false);
    }
    @Override protected void doOptions(HttpServletRequest request,HttpServletResponse response){response.setHeader("Allow","GET, HEAD, PUT, OPTIONS");response.setHeader("Cache-Control","private, no-store");response.setStatus(204);}
    @Override protected void doGet(HttpServletRequest request,HttpServletResponse response)throws IOException{serve(request,response,false);}
    @Override protected void doHead(HttpServletRequest request,HttpServletResponse response)throws IOException{serve(request,response,true);}
    @Override protected void doPut(HttpServletRequest request,HttpServletResponse response)throws IOException {
        response.setHeader("Cache-Control","private, no-store");response.setHeader("X-Content-Type-Options","nosniff");
        try {
            String remainder=Objects.toString(request.getPathInfo(),"");if(remainder.startsWith("/"))remainder=remainder.substring(1);
            int slash=remainder.indexOf('/');if(slash<1 || slash==remainder.length()-1)throw new IllegalArgumentException("Repository and Maven file path required");
            String repo=remainder.substring(0,slash);if(repo.equals(".") || repo.equals("..") || repo.indexOf('\\')>=0 || repo.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Invalid repository name");
            if(request.getRequestURI().toLowerCase(Locale.ROOT).matches(".*%(2f|5c).*"))throw new IllegalArgumentException("Encoded path separators are not accepted");
            var publication=PublishRepositoryPart.T.create();publication.setRepositoryName(repo);publication.setPath(remainder.substring(slash+1));
            var data=Resource.createTransient(request::getInputStream);if(request.getContentLengthLong()>=0)data.setFileSize(request.getContentLengthLong());publication.setData(data);
            for(String algorithm:List.of("md5","sha1","sha256","sha512")){String value=request.getHeader("X-Checksum-"+algorithm);if(value!=null)publication.getExpectedChecksums().put(algorithm,value.trim());}
            var result=evaluate(publication);if(result.isUnsatisfied()){failure(response,result.whyUnsatisfied(),choose(request),false);return;}
            var published=(PublicationResult)result.get();response.setStatus(published.getCreated()?201:200);response.setHeader("Location",request.getRequestURI());
            for(var entry:published.getChecksums().entrySet())response.setHeader("X-Checksum-"+entry.getKey(),entry.getValue());response.setContentLengthLong(0);
        }catch(IllegalArgumentException e){var reason=InvalidArgument.T.create();reason.setText(e.getMessage());failure(response,reason,choose(request),false);}
        catch(Exception e){var reason=InternalError.T.create();reason.setText("Repository publication failed");failure(response,reason,choose(request),false);log("Repository publication failed",e);}
    }
    private void serve(HttpServletRequest request,HttpServletResponse response,boolean head)throws IOException {
        response.setHeader("Vary","Accept, Authorization, Cookie");response.setHeader("Cache-Control","private, no-store");response.setHeader("X-Content-Type-Options","nosniff");
        String format=null;
        MavenEndpoint endpoint=null;
        try {
            endpoint=decode(request);request.setAttribute(MavenEndpoint.class.getName(),endpoint);
            if(endpoint.getAction()==MavenEndpointAction.help){help(request,response,endpoint,head);return;}
            String remainder=Objects.toString(request.getPathInfo(),"");
            if(remainder.startsWith("/"))remainder=remainder.substring(1);
            int slash=remainder.indexOf('/');String repo=slash<0?remainder:remainder.substring(0,slash),path=slash<0?"":remainder.substring(slash+1);
            if(repo.isBlank() || repo.equals(".") || repo.equals("..") || repo.indexOf('\\')>=0 || repo.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Repository name required");
            if(request.getRequestURI().toLowerCase(Locale.ROOT).matches(".*%(2f|5c).*"))throw new IllegalArgumentException("Encoded path separators are not accepted");
            int offset=endpoint.getPageOffset()==null?0:endpoint.getPageOffset(),limit=endpoint.getPageLimit()==null?200:endpoint.getPageLimit();
            if(offset<0 || limit<1 || limit>1000)throw new IllegalArgumentException("pageOffset must be nonnegative; pageLimit must be 1..1000");
            // The repository root is structurally a directory. Canonicalize it without enumerating the inventory twice.
            if(path.isEmpty()&&!request.getRequestURI().endsWith("/")&&endpoint.getAction()==null&&!Boolean.TRUE.equals(endpoint.getFile())){
                response.setStatus(308);response.setHeader("Location",base(request,repo)+query(offset,limit,endpoint));return;
            }
            var query=ListRepositoryPath.T.create();query.setRepositoryName(repo);query.setResolutionScope(endpoint.getResolutionScope());query.setPath(path);query.setPageOffset(offset);query.setPageLimit(limit);query.setFetch(endpoint.getFetch());query.setFile(endpoint.getFile());query.setIncludeChecksums(endpoint.getIncludeChecksums());
            var resolved=evaluate(query);
            if(resolved.isUnsatisfied()){failure(response,resolved.whyUnsatisfied(),choose(request),head);return;}
            var inventory=(RepositoryInventory)resolved.get();
            if(!inventory.getDirectory()) {
                InventoryPart file=inventory.getFile();
                if(!file.getCanDownload()){failure(response,Forbidden.T.create(),choose(request),head);return;}
                if(endpoint.getAction()==MavenEndpointAction.archive || endpoint.getAction()==MavenEndpointAction.archiveDownload){archive(request,response,endpoint,repo,path,file,offset,limit,head);return;}
                boolean preview=endpoint.getAction()==MavenEndpointAction.preview;
                if(preview&&!textFile(file.getType()))throw new IllegalArgumentException("Text preview is not supported for this file type");
                String mime=preview?"text/plain;charset=UTF-8":contentType(file.getType());
                if(preview)response.setHeader("Content-Disposition","inline");
                response.setHeader("Accept-Ranges","bytes");
                boolean notModified=FileResponseHeaders.apply(request,response,file);
                if(notModified){response.setStatus(304);return;}
                if(head) {response.setContentType(mime);response.setContentLengthLong(file.getSize());return;}
                var range=FileByteRanges.select(request,response,file);if(range!=null&&range.unsatisfied()){response.setHeader("Content-Range","bytes */"+file.getSize());var reason=InvalidArgument.T.create();reason.setText("Requested byte range is not satisfiable for this file");failure(response,reason,choose(request),false,416);return;}
                var download=DownloadRepositoryFile.T.create();download.setRepositoryName(repo);download.setResolutionScope(endpoint.getResolutionScope());download.setPath(path);download.setFetch(endpoint.getFetch());download.setFile(endpoint.getFile());download.setExpectedRevision(file.getRevision());if(range!=null){download.setRangeStart(range.start());download.setRangeEnd(range.end());}
                var payload=evaluate(download);if(payload.isUnsatisfied()){failure(response,payload.whyUnsatisfied(),choose(request),false);return;}
                Resource resource=(Resource)payload.get();
                if(range!=null){response.setStatus(206);response.setHeader("Content-Range","bytes "+range.start()+"-"+range.end()+"/"+file.getSize());}
                response.setContentType(mime);response.setContentLengthLong(resource.getFileSize());
                try(var input=resource.openStream()){stream(input,response.getOutputStream());}return;
            }
            if(endpoint.getAction()==MavenEndpointAction.preview)throw new IllegalArgumentException("Text preview requires a file path");
            if(endpoint.getAction()==MavenEndpointAction.archive || endpoint.getAction()==MavenEndpointAction.archiveDownload)throw new IllegalArgumentException("An archive action requires an archive file path");
            format=choose(request);
            if(format==null){var reason=InvalidArgument.T.create();reason.setText("Unsupported Accept header: "+Objects.toString(request.getHeader("Accept"),"")+". Supported inventory formats: "+String.join(", ",formats()));failure(response,reason,"application/json",head,406);return;}
            if(!request.getRequestURI().endsWith("/")) {
                response.setStatus(308);response.setHeader("Location",base(request,repo)+encode(inventory.getPath())+query(offset,limit,endpoint));return;
            }
            response.setContentType(format.equals("text/html")?"text/html;charset=UTF-8":format);
            if(format.equals("text/html")) {
                byte[] html=html(inventory,base(request,repo),offset,limit,endpoint).getBytes(StandardCharsets.UTF_8);response.setContentLengthLong(html.length);if(!head)response.getOutputStream().write(html);
            } else if(!head)marshallers.getMarshaller(format).marshall(response.getOutputStream(),inventory,GmSerializationOptions.deriveDefaults().outputPrettiness(OutputPrettiness.high).build());
        }catch(IllegalArgumentException e){var reason=InvalidArgument.T.create();reason.setText(e.getMessage());failure(response,reason,format==null?choose(request):format,head);}
        catch(Exception e){if(response.isCommitted())throw new IOException(e);var reason=InternalError.T.create();reason.setText("Repository request failed");failure(response,reason,format==null?choose(request):format,head);log("Repository HTTP request failed",e);}
    }
    private void archive(HttpServletRequest request,HttpServletResponse response,MavenEndpoint endpoint,String repository,String path,InventoryPart file,int offset,int limit,boolean head)throws IOException {
        if(!Set.of("jar","zip","war","ear").contains(file.getType()))throw new IllegalArgumentException("Archive browsing supports JAR, ZIP, WAR and EAR files");
        response.setHeader("Cache-Control","private, no-store");
        if(endpoint.getAction()==MavenEndpointAction.archiveDownload) {
            var download=DownloadArchiveEntry.T.create();download.setRepositoryName(repository);download.setPart(file.getPart());download.setExpectedRevision(file.getRevision());download.setEntryName(endpoint.getArchivePath());
            var result=evaluate(download);if(result.isUnsatisfied()){failure(response,result.whyUnsatisfied(),choose(request),head);return;}
            var resource=(Resource)result.get();response.setContentType("application/octet-stream");response.setContentLengthLong(resource.getFileSize());response.setHeader("Content-Disposition","attachment; filename*=UTF-8''"+URLEncoder.encode(resource.getName(),StandardCharsets.UTF_8).replace("+","%20"));if(!head)try(var input=resource.openStream()){stream(input,response.getOutputStream());}return;
        }
        String format=choose(request);if(format==null){var reason=InvalidArgument.T.create();reason.setText("Unsupported archive representation");failure(response,reason,"application/json",head,406);return;}
        var browse=BrowseArtifactArchive.T.create();browse.setRepositoryName(repository);browse.setPart(file.getPart());browse.setExpectedRevision(file.getRevision());browse.setArchivePath(endpoint.getArchivePath());browse.setPageOffset(offset);browse.setPageLimit(limit);
        var result=evaluate(browse);if(result.isUnsatisfied()){failure(response,result.whyUnsatisfied(),format,head);return;}
        var inventory=(ArchivePathInventory)result.get();response.setContentType(format.equals("text/html")?"text/html;charset=UTF-8":format);
        if(format.equals("text/html")){byte[] bytes=ArchiveHtml.render(repository,path,inventory,offset,limit).getBytes(StandardCharsets.UTF_8);response.setContentLengthLong(bytes.length);if(!head)response.getOutputStream().write(bytes);}else if(!head)marshallers.getMarshaller(format).marshall(response.getOutputStream(),inventory,GmSerializationOptions.deriveDefaults().outputPrettiness(OutputPrettiness.high).build());
    }
    private Maybe<?> evaluate(ServiceRequest request){var evaluation=request.eval(evaluators.get());evaluation.setAttribute(DomainIdAspect.class,"pocidade");return evaluation.getReasoned();}
    private String choose(HttpServletRequest request) {
        MavenEndpoint endpoint=(MavenEndpoint)request.getAttribute(MavenEndpoint.class.getName());
        String accept=endpoint==null?Objects.toString(request.getParameter("accept"),Objects.toString(request.getParameter("endpoint.accept"),String.join(",",Collections.list(request.getHeaders("Accept"))))):String.join(",",endpoint.getAccept());
        return InventoryNegotiation.select(accept,formats());
    }
    private List<String> formats() {
        var formats=new LinkedHashSet<String>();formats.add("text/html");
        if(marshallers.getMarshaller("application/json")!=null)formats.add("application/json");
        for(var entry:marshallers.getMarshallerRegistryEntries("*/*"))formats.add(entry.getMimeType());
        return new ArrayList<>(formats);
    }
    private void failure(HttpServletResponse response,Reason reason,String format,boolean head)throws IOException {
        failure(response,reason,format,head,0);
    }
    private void failure(HttpServletResponse response,Reason reason,String format,boolean head,int statusOverride)throws IOException {
        response.setHeader("Content-Length",null);
        if(statusOverride!=416)response.setHeader("Content-Range",null);
        response.setHeader("Cache-Control","private, no-store");
        for(String header:List.of("ETag","Last-Modified","X-Checksum-Md5","X-Checksum-Sha1","X-Checksum-Sha256","X-Checksum-Sha512"))response.setHeader(header,null);
        int status=statusOverride>0?statusOverride:reason instanceof AuthenticationFailure?401:reason instanceof Forbidden?403:reason instanceof dev.hiconic.pocidade.model.reason.FreshnessScopeExpired?409:reason instanceof dev.hiconic.pocidade.model.reason.RepositoryCursorInvalid?400:reason instanceof dev.hiconic.pocidade.model.reason.PartRevisionConflict?409:reason instanceof dev.hiconic.pocidade.model.reason.PublicationConflict?409:reason instanceof dev.hiconic.pocidade.model.reason.PublicationTooLarge?413:reason instanceof dev.hiconic.pocidade.model.reason.UpstreamChecksumFailure?502:reason instanceof dev.hiconic.pocidade.model.reason.ProxyFetchFailed?502:reason instanceof NotFound?404:reason instanceof InvalidArgument?400:reason instanceof UnsupportedOperation?405:500;
        response.setStatus(status);if(status==401)response.setHeader("WWW-Authenticate","Basic realm=\"Pocidade\", charset=\"UTF-8\"");
        if(format==null || format.equals("text/html")) {response.setContentType("text/html;charset=UTF-8");if(!head)response.getWriter().write("<!doctype html><meta charset=\"utf-8\"><title>Repository request</title><h1>"+status+"</h1><p>"+escape(reason.entityType().getShortName())+"</p><p>"+escape(Objects.toString(reason.getText(),""))+"</p>");}
        else {response.setContentType(format);if(!head)marshallers.getMarshaller(format).marshall(response.getOutputStream(),reason);}
    }
    private static MavenEndpoint decode(HttpServletRequest request) {
        var endpoint=MavenEndpoint.T.create();
        try {
            var options=dev.hiconic.servlet.decoder.api.HttpRequestEntityDecoderOptions.defaults().setIgnoringUnmappedHeaders(true);
            dev.hiconic.servlet.decoder.api.HttpRequestEntityDecoder.createFor(request,options).target("endpoint",endpoint,dev.hiconic.servlet.decoder.api.StandardHeadersMapper.<MavenEndpoint>mapToProperties(java.util.List.of(MavenEndpoint.T.getProperty("accept")))).decode();
            if(request.getParameter("accept")!=null || request.getParameter("endpoint.accept")!=null)endpoint.setAccept(new java.util.ArrayList<>());
            endpoint.setResolutionScope(request.getHeader("X-Pocidade-Resolution-Scope"));
            var queryOnly=dev.hiconic.servlet.decoder.api.HttpRequestEntityDecoderOptions.defaults().setIgnoringHeaders(true);
            dev.hiconic.servlet.decoder.api.HttpRequestEntityDecoder.createFor(request,queryOnly).target("endpoint",endpoint).decode();
            if(endpoint.getTimeZone()!=null){
                if(endpoint.getTimeZone().isBlank())endpoint.setTimeZone(null);
                else java.time.ZoneId.of(endpoint.getTimeZone());
            }
            return endpoint;
        }catch(UnsatisfiedMaybeTunneling e){throw new IllegalArgumentException("Invalid endpoint parameter: "+e.getMaybe().whyUnsatisfied().getText());}
        catch(com.braintribe.exception.HttpException | java.time.DateTimeException e){throw new IllegalArgumentException("Invalid endpoint parameter: "+e.getMessage());}
    }
    private static String endpointQuery(MavenEndpoint endpoint) {
        var values=new java.util.ArrayList<String>();
        if(endpoint.getAccept()!=null && !endpoint.getAccept().isEmpty())values.add("accept="+URLEncoder.encode(String.join(",",endpoint.getAccept()),StandardCharsets.UTF_8));
        if(endpoint.getTimeZone()!=null)values.add("timeZone="+URLEncoder.encode(endpoint.getTimeZone(),StandardCharsets.UTF_8));
        if(Boolean.FALSE.equals(endpoint.getFetch()))values.add("fetch=false");
        if(Boolean.TRUE.equals(endpoint.getFile()))values.add("file=true");
        if(endpoint.getIncludeChecksums())values.add("includeChecksums=true");
        return values.isEmpty()?"":"?"+String.join("&amp;",values);
    }
    private void help(HttpServletRequest request,HttpServletResponse response,MavenEndpoint endpoint,boolean head)throws IOException {
        var help=MavenEndpointHelp.T.create();help.setDescription("Pocidade Maven endpoint. Query parameters override headers; endpoint.name and name are accepted. Repository policy applies before file data and conditional 304 responses.");
        var descriptions=java.util.Map.of("includeChecksums","true additionally lists virtual checksum files; normally hashes remain on their base parts and HTML groups checksum links separately", "action","browse (default file download/directory listing), help, preview (known text files inline as text/plain), archive (inspect) or archiveDownload (download an entry)","archivePath","Archive-relative directory or entry; used only with archive actions. Normal filename clicks still download the archive.", "accept","HTML or a registered representation, e.g. application/json or application/yaml; supports HTTP q weights", "pageOffset","Zero-based directory offset (default 0)","pageLimit","Directory page size, 1..1000 (default 200)","timeZone","IANA time zone for HTML timestamps (default UTC), e.g. Europe/Berlin", "fetch","false inspects local cache only; otherwise proxy files are fetched on demand. Unscoped metadata uses a fixed freshness window (proxyMutableTtlSeconds, default 60); reads never extend it. New scopes bypass this window; unchanged change feeds can still reuse validated metadata", "file","true explicitly treats an unknown extensionless proxy path as a file", "resolutionScope","Opaque token from OpenResolutionScope, also accepted as X-Pocidade-Resolution-Scope; shares metadata freshness across calls without changing authorization");
        var parameters=new java.util.LinkedHashMap<String,String>();for(var property:MavenEndpoint.T.getDeclaredProperties())parameters.put(property.getName(),descriptions.getOrDefault(property.getName(),property.getType().getTypeSignature()));help.setParameters(parameters);
        help.setHeaders(java.util.Map.of("Range","GET file downloads accept one bytes range: bytes=0-1023, bytes=1024- or bytes=-1024. Success returns 206 with Content-Range and the selected Content-Length. Unsatisfiable single ranges return 416, Content-Range: bytes */size and an InvalidArgument Reason. Unsupported units and multiple ranges are ignored (full 200 response). HEAD ignores Range.","If-Range","A matching strong ETag enables the range; mismatch, weak ETag or invalid validator returns the complete 200 representation. Matching Last-Modified dates are supported only for immutable files; use ETag for mutable files.","Accept-Ranges","File responses advertise bytes. Directory listings and archive actions do not support ranges. A proxy miss fetches and verifies the complete file before serving a range from cache.","X-Checksum-*","Checksums and ETag describe the COMPLETE file, including on 206 responses. Verify a resumed download after assembling all bytes; these are not checksums of a fragment.","If-None-Match / If-Modified-Since","Conditional 304 takes precedence over Range; no response bytes are sent."));
        help.setMethods(java.util.Map.of("GET","Browse an immediate directory or download a file; action=archive inspects ZIP/JAR contents and action=archiveDownload downloads an entry; proxy misses may fetch and cache one file. ETag/Last-Modified support conditional 304; Range and If-Range support single-range 206/416 file downloads.","HEAD","Same file headers and authorization as GET, without response bytes. A proxy miss may need to fetch once to learn the content.","OPTIONS","Return the supported methods in Allow.","PUT","Publish a file to a native or proxy repository using publish permission. Identical immutable bytes are idempotent; different bytes return 409. Metadata is merged with local and upstream contributions. Optional X-Checksum-Md5/Sha1/Sha256/Sha512 headers validate the upload.","POST / DELETE / PATCH / TRACE","Unsupported, HTTP 405 with an UnsupportedOperation Reason."));
        help.setExamples(java.util.List.of("/maven/demo-open/dev/hiconic/public/public-library/1.0.0/public-library-1.0.0.jar?action=archive","/maven/?action=help","/maven/?action=help&accept=application/yaml","/maven/demo-open/dev/?accept=application/json","/maven/demo-open/dev/?endpoint.accept=text/html&timeZone=Europe%2FBerlin","/maven/demo-central/org/example/library/1.0/library-1.0.pom?fetch=false"));help.setRepresentations(formats());
        String format=choose(request);if(format==null){var reason=InvalidArgument.T.create();reason.setText("Unsupported help representation");failure(response,reason,"application/json",head,406);return;}
        response.setContentType(format.equals("text/html")?"text/html;charset=UTF-8":format);if(head)return;
        if(!format.equals("text/html")){marshallers.getMarshaller(format).marshall(response.getOutputStream(),help,GmSerializationOptions.deriveDefaults().outputPrettiness(OutputPrettiness.high).build());return;}
        var out=response.getWriter();out.write("<!doctype html><meta charset=\"utf-8\"><title>Pocidade Maven endpoint help</title><style>body{font:15px system-ui;max-width:1000px;margin:40px auto;padding:0 24px;color:#263c33}td,th{text-align:left;vertical-align:top;padding:9px;border-bottom:1px solid #ddd}a{color:#246748}code{white-space:nowrap}</style><h1>Maven endpoint</h1><p>"+escape(help.getDescription())+"</p><h2>Parameters</h2><table>");
        for(var entry:help.getParameters().entrySet())out.write("<tr><th><code>"+escape(entry.getKey())+"</code></th><td>"+escape(entry.getValue())+"</td></tr>");out.write("</table><h2>HTTP methods</h2><table>");for(var entry:help.getMethods().entrySet())out.write("<tr><th>"+escape(entry.getKey())+"</th><td>"+escape(entry.getValue())+"</td></tr>");out.write("</table><h2>HTTP headers and byte ranges</h2><table>");for(var entry:help.getHeaders().entrySet())out.write("<tr><th><code>"+escape(entry.getKey())+"</code></th><td>"+escape(entry.getValue())+"</td></tr>");out.write("</table><h3>Download examples</h3><pre>curl -H 'Range: bytes=0-1023' https://HOST/maven/REPOSITORY/PATH\ncurl -H 'Range: bytes=1024-' -H 'If-Range: &quot;ETAG&quot;' https://HOST/maven/REPOSITORY/PATH</pre><h2>Examples</h2><ul>");for(String example:help.getExamples())out.write("<li><a href=\""+escape(example)+"\">"+escape(example)+"</a></li>");out.write("</ul><h2>Representations</h2><p>"+escape(String.join(", ",formats()))+"</p><p>Unsupported Accept returns HTTP 406 with an InvalidArgument Reason in JSON. Shared caching is enabled only for anonymously downloadable files; published releases are immutable, snapshots and metadata revalidate.</p>");
    }
    private static void stream(InputStream input,OutputStream output)throws IOException{byte[] buffer=new byte[65536];int read;while((read=input.read(buffer))!=-1)output.write(buffer,0,read);}
    private static int integer(HttpServletRequest request,String name,int fallback){String value=request.getParameter(name);return value==null?fallback:Integer.parseInt(value);}
    private static boolean textFile(String type){String extension=type.substring(type.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);return Set.of("pom","xml","yaml","yml","json","txt","md","properties","mf","asc","sha1","sha256","sha512","md5").contains(extension);}
    private static String contentType(String type){return switch(type){case "pom","xml"->"application/xml";case "jar"->"application/java-archive";case "json"->"application/json";case "yaml","yml"->"application/yaml";case "txt","md","sha1","sha256","sha512","md5"->"text/plain;charset=UTF-8";default->"application/octet-stream";};}
    private static String base(HttpServletRequest request,String repo){return request.getContextPath()+request.getServletPath()+"/"+encode(repo)+"/";}
    static String encode(String path){return Arrays.stream(path.split("/",-1)).map(segment->URLEncoder.encode(segment,StandardCharsets.UTF_8).replace("+","%20")).collect(java.util.stream.Collectors.joining("/"));}
    static String escape(String value){return value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
    private static String query(int offset,int limit,MavenEndpoint endpoint){String extra=endpointQuery(endpoint).replace("&amp;","&");return "?pageOffset="+offset+"&pageLimit="+limit+(extra.isEmpty()?"":"&"+extra.substring(1));}
    private static void directoryButton(StringBuilder html,String url,String label) {
        html.append("<button type=\"button\" data-directory-url=\"").append(escape(url)).append("\">").append(escape(label)).append("</button>");
    }
    private static String sha256(InventoryPart part) {
        return part.getChecksums().entrySet().stream().filter(entry->entry.getKey()!=null && entry.getValue()!=null
            && entry.getKey().toLowerCase(Locale.ROOT).replace("-", "").replace("_", "").equals("sha256")
            && entry.getValue().matches("[a-fA-F0-9]{64}"))
            .map(entry->entry.getValue().toLowerCase(Locale.ROOT)).findFirst().orElse(null);
    }
    private static void actionLink(StringBuilder html,String path,String action,String label,MavenEndpoint endpoint){
        String url=path+"?action="+action;
        if(Boolean.FALSE.equals(endpoint.getFetch()))url+="&fetch=false";
        if(endpoint.getResolutionScope()!=null)url+="&resolutionScope="+URLEncoder.encode(endpoint.getResolutionScope(),StandardCharsets.UTF_8);
        // Native links preserve browser tab/context-menu semantics. Single-quoted action hrefs also stay
        // out of the legacy mc HTML scanner, which enumerates only double-quoted canonical file hrefs.
        html.append("<a class=\"inventory-action\" href='").append(escape(url)).append("' target=\"_blank\" rel=\"noopener noreferrer\" aria-label=\"").append(escape(label)).append("\" title=\"").append(escape(label)).append("\"><svg aria-hidden=\"true\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.7\" stroke-linecap=\"round\" stroke-linejoin=\"round\">");
        if(action.equals("preview"))html.append("<path d=\"M2 12s3-7 10-7 10 7 10 7-3 7-10 7S2 12 2 12Z\"/><circle cx=\"12\" cy=\"12\" r=\"3\"/>");
        else html.append("<path d=\"M20 20H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2Z\"/><circle cx=\"11\" cy=\"12\" r=\"3\"/><path d=\"m13.5 14.5 3 3\"/>");
        html.append("</svg></a>");
    }
    private static void inventoryTable(StringBuilder html,List<InventoryEntry> entries,String base,MavenEndpoint endpoint,boolean showChecksums,boolean showActions){
        html.append("<table").append(showChecksums?" class=\"with-checksums\"":"").append("><thead><tr><th>Name</th><th>Kind</th><th>Size</th><th>Uploaded</th>");
        if(showActions)html.append("<th class=\"inventory-actions\">Actions</th>");
        if(showChecksums)html.append("<th>SHA-256</th>");
        html.append("</tr></thead><tbody>");
        for(InventoryEntry entry:entries) {
            boolean folder=entry instanceof InventoryFolder;
            // Keep hrefs canonical: mc-core scans every href and recognizes directories by their trailing slash.
            html.append("<tr><td class=\"name\"><a href=\"").append(base).append(encode(entry.getPath())).append("\"");
            if(folder)html.append(" data-directory");
            if(entry instanceof InventoryPart part && part.getLiteral())html.append(" class=\"literal\"");
            html.append(">").append(InventoryIcons.icon(entry)).append(escape(entry.getName())).append(folder?"/":"")
                    .append("</a>");
            html.append("</td><td class=\"kind\">");
            if(folder)html.append("Folder</td><td>—</td><td>—");
            else {
                var part=(InventoryPart)entry;
                html.append(part instanceof InventoryChecksum?"Checksum":part.getPotential()?"Generated on request":part.getGenerated()?part.getMetadata()?"Generated metadata":"Generated part":part.getMetadata()?"Metadata":part.getLiteral()?"Named part":"Maven part").append("</td><td>");
                if(part.getSize()==null)html.append("—");
                else html.append("<span data-bytes=\"").append(part.getSize()).append("\">").append(part.getSize()).append(" B</span>");
                html.append("</td><td>");
                if(part.getCreatedAt()==null)html.append("—");
                else html.append("<time data-instant=\"").append(part.getCreatedAt().toInstant()).append("\">")
                        .append(escape(java.time.format.DateTimeFormatter
                                .ofPattern("dd.MM.yyyy HH:mm:ss z",java.util.Locale.GERMAN)
                                .withZone(java.time.ZoneId.of(Objects.toString(endpoint.getTimeZone(),"UTC")))
                                .format(part.getCreatedAt().toInstant())))
                        .append("</time>");
            }
            if(showActions){html.append("</td><td class=\"inventory-actions\">");
            if(entry instanceof InventoryPart part&&part.getCanDownload()){
                if(textFile(part.getType()))actionLink(html,base+encode(entry.getPath()),"preview","Preview "+entry.getName(),endpoint);
                if(Set.of("jar","zip","war","ear").contains(part.getType()))actionLink(html,base+encode(entry.getPath()),"archive","Browse archive "+entry.getName(),endpoint);
            }
            }
            if(showChecksums) {
                html.append("</td><td>");
                String checksum=entry instanceof InventoryPart part?sha256(part):null;
                if(checksum==null)html.append("—");
                else html.append("<button type=\"button\" class=\"checksum\" data-checksum=\"").append(checksum)
                    .append("\" title=\"SHA-256: ").append(checksum).append(" — click to copy\" aria-label=\"Copy SHA-256 for ")
                    .append(escape(entry.getName())).append("\">").append(checksum).append("</button>");
            }
            html.append("</td></tr>");
        }
        html.append("</tbody></table>");
    }
    static String html(RepositoryInventory inventory,String base,int offset,int limit,MavenEndpoint endpoint) {
        var html=new StringBuilder("<!doctype html><html lang=\"en\"><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\"><title>")
                .append(escape(inventory.getRepositoryName()+" / "+inventory.getPath()))
                .append("</title><style>body{font:15px system-ui,sans-serif;color:#263c33;background:white;max-width:1440px;margin:24px auto;padding:0 24px}")
                .append(".topbar{display:flex;align-items:center;justify-content:space-between;gap:12px 24px;flex-wrap:wrap;padding-bottom:12px;border-bottom:1px solid #e2e9e4}")
                .append("h1{font-size:22px;line-height:1.2;margin:0}a{color:#246748;text-decoration:none}nav{margin:12px 0 18px}nav button{display:inline}nav .delimiter{color:#77847b}nav .path-separator{margin:0 8px;color:#b8beba}nav .coordinate-separator{margin:0 .18em;font-weight:400;color:#b8beba}")
                .append("table{width:max-content;max-width:100%;border-collapse:collapse;table-layout:auto}table.with-checksums{width:100%}th,td{vertical-align:baseline}table.with-checksums th:not(:last-child),table.with-checksums td:not(:last-child){width:1%;white-space:nowrap}table.with-checksums td:last-child{max-width:0}th:last-child,td:last-child{padding-right:0}th,td{text-align:left;padding:7px 18px 7px 0;border-bottom:1px solid #e2e9e4}")
                .append(".inventory-scroll{overflow-x:auto}.inventory-tables{display:grid}.inventory-tables table,.inventory-tables section,.inventory-tables tr{display:grid;grid-template-columns:subgrid;grid-column:1/-1}.inventory-tables table{width:100%;max-width:none}.inventory-tables thead,.inventory-tables tbody{display:contents}.inventory-tables h2{grid-column:1/-1}.inventory-tables th,.inventory-tables td{min-width:0;width:auto!important;max-width:none!important;white-space:nowrap}.inventory-tables tr{align-items:baseline}td{line-height:22px}th{font-size:12px;color:#6b7c70}small,.kind{color:#6b7c70}.literal{font-style:italic}")
                .append(".checksum{font-family:ui-monospace,monospace;font-size:13px;white-space:nowrap;user-select:text;line-height:inherit;display:block;max-width:100%;overflow:hidden;text-overflow:ellipsis;text-align:left}.name{font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,'Liberation Mono',monospace;white-space:nowrap}")
                .append(".archive-open{margin-left:8px;font:12px system-ui,sans-serif;color:#64786c}.inventory-action{display:inline-flex;align-items:center;justify-content:center;padding:2px;border-radius:4px}.inventory-action:hover{background:#edf4ef}.inventory-action svg{margin:0;width:17px;height:17px}.inventory-actions{white-space:nowrap}.controls{display:flex;align-items:center;gap:14px;flex-wrap:wrap;margin:0}")
                .append("button{font:inherit;color:#246748;background:none;border:0;padding:0;cursor:pointer;text-decoration:none}")
                .append("a:hover,button:hover,a:focus-visible,button:focus-visible{text-decoration:underline;text-underline-offset:3px}footer{margin-top:24px}")
                .append("svg{width:17px;height:17px;vertical-align:middle;margin-right:8px;color:#397354}</style><header class=\"topbar\"><h1>")
                .append(escape(inventory.getRepositoryName())).append("</h1><div class=\"controls\" data-time-zone=\"")
                .append(escape(Objects.toString(endpoint.getTimeZone(),"UTC")))
                .append("\"><small>Times: ").append(escape(Objects.toString(endpoint.getTimeZone(),"UTC"))).append("</small>")
                .append("<button type=\"button\" data-action=\"browser-zone\">Use browser zone</button>")
                .append("<button type=\"button\" data-action=\"help\">Help</button></div></header><nav aria-label=\"Repository path\">");
        directoryButton(html,base,"root");
        var location=inventory.getLocation();
        if(location!=null) {
            String groupPath=location.getGroupId().replace('.','/')+"/";
            html.append("<span class=\"path-separator\">/</span>");
            String groupPrefix="";
            for(String segment:location.getGroupId().split("\\.")) {
                if(!groupPrefix.isEmpty())html.append("<span class=\"delimiter\">.</span>");
                groupPrefix+=segment+"/";directoryButton(html,base+encode(groupPrefix),segment);
            }
            if(location.getArtifactId()!=null) {
                String artifactPath=groupPath+location.getArtifactId()+"/";
                html.append("<span class=\"delimiter coordinate-separator artifact-separator\">:</span>");directoryButton(html,base+encode(artifactPath),location.getArtifactId());
                if(location.getVersion()!=null){html.append("<span class=\"delimiter coordinate-separator version-separator\">#</span>");directoryButton(html,base+encode(artifactPath+location.getVersion()+"/"),location.getVersion());}
            }
        } else {
            String accumulated="";
            for(String segment:inventory.getPath().split("/")){
                if(segment.isEmpty())continue;accumulated+=segment+"/";
                html.append("<span class=\"path-separator\">/</span>");directoryButton(html,base+encode(accumulated),segment);
            }
        }
        html.append("</nav>");
        var checksums=new ArrayList<InventoryEntry>();
        if(!endpoint.getIncludeChecksums())for(var entry:inventory.getEntries())if(entry instanceof InventoryPart part&&!(part instanceof InventoryChecksum))for(var algorithm:dev.hiconic.pocidade.processing.ChecksumParts.algorithms(part))checksums.add(dev.hiconic.pocidade.processing.ChecksumParts.potential(part,algorithm));
        var allEntries=new ArrayList<InventoryEntry>(inventory.getEntries());allEntries.addAll(checksums);
        boolean showChecksums=allEntries.stream().anyMatch(entry->entry instanceof InventoryPart);
        boolean showActions=allEntries.stream().anyMatch(entry->entry instanceof InventoryPart part&&part.getCanDownload()&&(textFile(part.getType())||Set.of("jar","zip","war","ear").contains(part.getType())));
        // Both semantic tables share intrinsic column tracks, including localized dates/sizes.
        html.append("<div class=\"inventory-scroll\"><div class=\"inventory-tables\" style=\"grid-template-columns:max-content max-content max-content max-content")
                .append(showActions?" max-content":"").append(showChecksums?" minmax(4em,1fr)":"").append("\">");
        inventoryTable(html,inventory.getEntries(),base,endpoint,showChecksums,showActions);
        if(!checksums.isEmpty()){
            html.append("<section class=\"checksum-files\" style=\"margin-top:36px\"><h2 style=\"font-size:17px;font-weight:600;margin:0 0 12px\">Checksum files <small>(").append(checksums.size()).append(")</small></h2>");
            inventoryTable(html,checksums,base,endpoint,showChecksums,showActions);html.append("</section>");
        }
        html.append("</div></div>");
        html.append("<footer>");
        if(offset>0)html.append("<button type=\"button\" data-page-offset=\"").append(Math.max(0,offset-limit)).append("\">Previous</button> · ");
        if(inventory.getHasMore())html.append("<button type=\"button\" data-page-offset=\"").append(offset+inventory.getEntries().size()).append("\">Next</button> · ");
        html.append("<small>Pocidade · HTML browsing or a modeled inventory via the Accept header</small><small id=\"copy-status\" role=\"status\" style=\"display:block;margin-top:8px\"></small></footer>")
                .append("<script>document.addEventListener('click',function(event){")
                .append("const button=event.target.closest('button');")
                .append("if(button?.dataset.checksum){const value=button.dataset.checksum,status=document.getElementById('copy-status');")
                .append("if(navigator.clipboard){navigator.clipboard.writeText(value).then(()=>{status.textContent='SHA-256 copied.';}).catch(()=>{button.textContent=value;status.textContent='Copy unavailable; select the full checksum to copy it.';});}")
                .append("else{button.textContent=value;status.textContent='Select the full checksum to copy it.';}return;}")
                .append("if(button){const url=new URL(button.dataset.directoryUrl || location.href,location.href);if(button.dataset.directoryUrl){const current=new URL(location.href);for(const key of ['timeZone','fetch','pageLimit']){if(current.searchParams.has(key))url.searchParams.set(key,current.searchParams.get(key));}}else if(button.dataset.action==='help')url.searchParams.set('action','help');")
                .append("else if(button.dataset.action==='browser-zone'){url.searchParams.set('timeZone',Intl.DateTimeFormat().resolvedOptions().timeZone);}")
                .append("else if(button.dataset.pageOffset!==undefined){url.searchParams.set('pageOffset',button.dataset.pageOffset);url.searchParams.set('pageLimit','")
                .append(limit).append("');}else return;location.assign(url);return;}")
                .append("const link=event.target.closest('a[data-directory]');if(!link)return;")
                .append("const current=new URL(location.href);const url=new URL(link.href);")
                .append("for(const key of ['timeZone','fetch','pageLimit']){if(current.searchParams.has(key))url.searchParams.set(key,current.searchParams.get(key));}")
                .append("if(url.search){event.preventDefault();location.assign(url);}")
                .append("});")
                .append("const zone=document.querySelector('[data-time-zone]').dataset.timeZone;")
                .append("const browserZone=Intl.DateTimeFormat().resolvedOptions().timeZone;")
                .append("const currentUrl=new URL(location.href);")
                .append("if(!currentUrl.searchParams.get('timeZone')&&browserZone){currentUrl.searchParams.set('timeZone',browserZone);location.replace(currentUrl);}")
                .append("const zoneButton=document.querySelector('[data-action=browser-zone]');")
                .append("if(browserZone===zone)zoneButton.hidden=true;else{zoneButton.textContent='Use '+browserZone;zoneButton.title='Display dates in '+browserZone;}")
                .append("const dates=new Intl.DateTimeFormat(navigator.language,{dateStyle:'medium',timeStyle:'medium',timeZone:zone});")
                .append("for(const cell of document.querySelectorAll('time[data-instant]'))cell.textContent=dates.format(new Date(cell.dataset.instant));")
                .append("for(const cell of document.querySelectorAll('[data-bytes]')){")
                .append("const bytes=BigInt(cell.dataset.bytes);const exact=new Intl.NumberFormat(navigator.language).format(bytes)+' B';")
                .append("const units=['B','KiB','MiB','GiB','TiB','PiB','EiB'];let value=Number(bytes),unit=0;")
                .append("while(value>=1024&&unit<units.length-1){value/=1024;unit++;}")
                .append("cell.textContent=unit===0?exact:new Intl.NumberFormat(navigator.language,{maximumFractionDigits:2}).format(value)+' '+units[unit];")
                .append("cell.title=exact;cell.setAttribute('aria-label',exact);")
                .append("}</script></html>");
        return html.toString();
    }
}

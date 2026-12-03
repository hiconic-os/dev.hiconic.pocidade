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
package dev.hiconic.pocidade.processing;

import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.zip.*;
import com.braintribe.devrock.mc.core.repository.index.*;
import com.braintribe.gm.model.reason.*;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.reason.UpstreamCleanupFailed;

/** Strict-origin transports. Generic Maven uses conditional metadata writes; GitHub owns Maven metadata. */
final class HttpUpstreamCleanup implements UpstreamCleanupBackend {
    record Response(int status,byte[] bytes,String etag) {}
    @FunctionalInterface interface Transport { Response send(URI uri,String method,Map<String,String> headers,byte[] body) throws Exception; }
    private final Repository repository;
    private final ProxyNature proxy;
    private final GitHubUpstreamAccess github;
    private final UpstreamSyncReflection reflection;
    private final URI root,githubRoot;
    private final HttpClient client;
    private final Transport transport;
    private final Map<String,List<Map<String,Object>>> packageVersions=new HashMap<>();

    HttpUpstreamCleanup(Repository repository,String authorization,UpstreamSyncReflection reflection) {
        this(repository,reflection,URI.create("https://api.github.com/"),null,authorization);
    }
    /** Transport injection for deterministic provider tests; not exposed as repository configuration. */
    HttpUpstreamCleanup(Repository repository,UpstreamSyncReflection reflection,URI githubRoot,Transport transport,String authorization) {
        this.repository=repository;this.proxy=RepositoryNatures.proxy(repository);this.reflection=reflection;
        this.github=RepositoryUpstreams.access(proxy) instanceof GitHubUpstreamAccess value?value:null;
        root=URI.create(proxy.getUpstreamUrl().replaceAll("/+$","")+"/");this.githubRoot=githubRoot;
        client=transport==null?HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NEVER).build():null;
        this.transport=transport!=null?transport:(uri,method,headers,body)->{
            if(!sameOrigin(root,uri)&&!(github!=null&&sameOrigin(githubRoot,uri)))throw new IllegalArgumentException("Unexpected upstream administration origin");
            var builder=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(60)).header("User-Agent","Pocidade-Cleanup/1");
            if(authorization!=null)builder.header("Authorization",authorization);
            headers.forEach(builder::header);
            var request=builder.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofByteArray(body)).build();
            var response=client.send(request,HttpResponse.BodyHandlers.ofInputStream());byte[] bytes;
            try(var input=response.body()){bytes=input.readNBytes(16*1024*1024+1);}if(bytes.length>16*1024*1024)throw new IOException("Upstream administration response exceeds 16 MiB");
            return new Response(response.statusCode(),bytes,response.headers().firstValue("ETag").orElse(null));
        };
    }
    private static boolean sameOrigin(URI a,URI b){return Objects.equals(a.getScheme(),b.getScheme())&&Objects.equals(a.getHost(),b.getHost())&&port(a)==port(b);}
    private static int port(URI u){return u.getPort()<0?("https".equals(u.getScheme())?443:80):u.getPort();}
    private static String segment(String value){return URLEncoder.encode(value,StandardCharsets.UTF_8).replace("+","%20");}
    private URI maven(String path){return root.resolve(Arrays.stream(path.split("/",-1)).map(HttpUpstreamCleanup::segment).collect(java.util.stream.Collectors.joining("/")));}
    private URI api(String path){return githubRoot.resolve(path);}
    private Response call(URI uri,String method,Map<String,String> headers,byte[] body) throws Exception {if(Thread.currentThread().isInterrupted())throw new InterruptedException();return transport.send(uri,method,headers,body);}
    private Response get(URI uri) throws Exception {return call(uri,"GET",Map.of(),null);}
    private UnsatisfiedMaybeTunneling failure(String text,Integer status){var reason=UpstreamCleanupFailed.T.create();reason.setRepositoryName(repository.getName());reason.setText(text);reason.setStatusCode(status);return new UnsatisfiedMaybeTunneling(reason.asMaybe());}
    private Response ok(Response response,int...allowed){for(int status:allowed)if(response.status()==status)return response;throw failure("Upstream administration request failed with HTTP "+response.status(),response.status());}
    private static String directory(String coordinate){var id=com.braintribe.model.artifact.essential.VersionedArtifactIdentification.parse(coordinate);return id.getGroupId().replace('.','/')+"/"+id.getArtifactId()+"/"+id.getVersion()+"/";}
    private static String ga(String coordinate){return coordinate.substring(0,coordinate.lastIndexOf('#'));}
    private static String version(String coordinate){return coordinate.substring(coordinate.lastIndexOf('#')+1);}
    @Override public List<Version> inventory(Control control) throws Exception {
        if(github!=null){
            var operation=reflection.open(repository,control.pages(),progress->{try{control.progress(progress.phase(),progress.completed(),progress.total(),null);}catch(InterruptedException e){Thread.currentThread().interrupt();throw new java.util.concurrent.CancellationException("Inventory interrupted");}});
            var inventory=operation.artifacts();if(!inventory.complete())throw failure("GitHub inventory is incomplete",null);
            var result=new ArrayList<Version>();for(String coordinate:inventory.coordinates()){control.check();var files=operation.inventoryFiles(coordinate);result.add(new Version(coordinate,null,SelectionRuleService.digest(files.paths()+"|"+new TreeMap<>(files.checksums())),files.paths().size(),0));}return result;
        }
        var index=readIndex();var result=new ArrayList<Version>();for(String coordinate:index.value.getArtifacts()){var entry=index.value.get(coordinate);if(entry.getLastOperation()!=ArtifactIndexOperation.DELETED)result.add(new Version(coordinate,coordinate,Integer.toString(entry.getSequenceNumber()),0,0));}control.progress(RepositorySyncPhase.readingInventory,result.size(),result.size(),null);return result;
    }
    @SuppressWarnings("unchecked") private static Map<String,Object> object(Object value){if(!(value instanceof Map<?,?>))throw new IllegalArgumentException("Expected GitHub object");return (Map<String,Object>)value;}
    private List<Map<String,Object>> versions(String name) throws Exception {
        var cached=packageVersions.get(name);if(cached!=null)return cached;var result=new ArrayList<Map<String,Object>>();var ids=new HashSet<String>();
        for(int page=1;page<=10000;page++){var response=get(api("orgs/"+segment(github.getOwner())+"/packages/maven/"+segment(name)+"/versions?per_page=100&page="+page));if(response.status()==404){verifyPackageReadable(name);packageVersions.put(name,List.of());return List.of();}ok(response,200);Object decoded=GitHubInventoryJson.read(new String(response.bytes(),StandardCharsets.UTF_8));if(!(decoded instanceof List<?> rows))throw failure("GitHub version inventory is not a list",null);for(Object raw:rows){var row=object(raw);String id=Objects.toString(row.get("id"),"");if(!id.matches("[1-9][0-9]*")||!ids.add(id))throw failure("GitHub returned duplicate or invalid version identifiers",null);result.add(row);}if(result.size()>100000)throw failure("GitHub version inventory exceeds bound",null);if(rows.size()<100){packageVersions.put(name,List.copyOf(result));return result;}}
        throw failure("GitHub version pagination did not finish",null);
    }
    @Override public Version prepare(Version value) throws Exception {
        if(github==null){String[] a=ga(value.coordinate()).split(":",2);var metadata=get(maven(a[0].replace('.','/')+"/"+a[1]+"/maven-metadata.xml"));if(metadata.status()!=404){ok(metadata,200);if(metadata.etag()==null||metadata.etag().startsWith("W/"))throw failure("Conditional metadata repair requires a strong upstream ETag",null);}if(proxy.getChangeSource() instanceof ArtifactIndexChangeSource index&&index.getIndexPath()!=null){var snapshot=readIndex();if(snapshot.etag==null||snapshot.etag.startsWith("W/"))throw failure("Conditional artifact-index repair requires a strong ETag",null);}return value;}
        String name=ga(value.coordinate()).replace(':','.');var matches=versions(name).stream().filter(row->version(value.coordinate()).equals(row.get("name"))).toList();
        if(matches.size()!=1)throw failure("Selected GitHub version changed or is ambiguous; create a new preview",null);
        var row=matches.get(0);return new Version(value.coordinate(),name+"|"+row.get("id"),Objects.toString(row.get("updated_at"),"")+"|"+Objects.toString(row.get("created_at"),""),value.parts(),value.bytes());
    }
    @Override public boolean protectedVersion(String coordinate){var source=proxy.getChangeSource();return source instanceof ArtifactIndexChangeSource index&&ga(coordinate).equals(index.getGroupId()+":"+index.getArtifactId());}
    @Override public Set<String> delete(List<Version> versions,String idempotencyKey,String remoteKey,java.util.function.Consumer<String> checkpoint,Control control) throws Exception {
        var value=versions.get(0);control.check();
        if(github!=null){
            String[] identity=value.identity().split("\\|",-1);if(identity.length!=2||!identity[0].equals(ga(value.coordinate()).replace(':','.'))||!identity[1].matches("[1-9][0-9]*"))throw failure("Invalid saved GitHub version identity",null);
            URI endpoint=api("orgs/"+segment(github.getOwner())+"/packages/maven/"+segment(identity[0])+"/versions/"+identity[1]);
            var before=get(endpoint);if(before.status()==404){verifyPackageReadable(identity[0]);return Set.of(value.coordinate());}
            ok(before,200);var row=object(GitHubInventoryJson.read(new String(before.bytes(),StandardCharsets.UTF_8)));
            if(!identity[1].equals(Objects.toString(row.get("id")))||!version(value.coordinate()).equals(row.get("name"))||!value.revision().equals(Objects.toString(row.get("updated_at"),"")+"|"+Objects.toString(row.get("created_at"),"")))throw failure("GitHub version changed since preview",null);
            ok(call(endpoint,"DELETE",Map.of("Accept","application/vnd.github+json"),null),204);
        }else{
            var index=readIndex();var entry=index.value.get(value.coordinate());
            if(entry==null)throw failure("Selected version disappeared from the artifact-index; create a new preview",null);
            if(entry.getLastOperation()==ArtifactIndexOperation.DELETED)return Set.of(value.coordinate());
            if(!value.revision().equals(Integer.toString(entry.getSequenceNumber())))throw failure("Upstream artifact changed since preview",null);
            // A fresh preview stamp guards retries. No destructive fallback to file-by-file guessing.
            var response=call(maven(directory(value.coordinate())),"DELETE",Map.of(),null);ok(response,200,204,404);
            if(response.status()==404)ok(get(maven(index.path)),200); // do not treat lost authentication as successful absence
        }
        return Set.of(value.coordinate());
    }
    @Override public Set<String> reconcile(List<Version> versions,String remoteKey,Control control) throws Exception {
        var value=versions.get(0);control.check();Response response;
        if(github!=null){String[] identity=value.identity().split("\\|",-1);if(identity.length!=2||!identity[1].matches("[1-9][0-9]*"))throw failure("Invalid saved GitHub version identity",null);response=get(api("orgs/"+segment(github.getOwner())+"/packages/maven/"+segment(identity[0])+"/versions/"+identity[1]));if(response.status()==404)verifyPackageReadable(identity[0]);}
        else {response=get(maven(directory(value.coordinate())));if(response.status()==404)readIndex();}
        ok(response,200,404);return response.status()==404?Set.of(value.coordinate()):Set.of();
    }
    private void verifyPackageReadable(String name) throws Exception {var response=get(api("orgs/"+segment(github.getOwner())+"/packages/maven/"+segment(name)));if(response.status()==404)ok(get(api("repos/"+segment(github.getOwner())+"/"+segment(github.getRepository()))),200);else ok(response,200);}
    private record Index(ArtifactIndex value,String path,String version,String etag) {}
    private Index readIndex() throws Exception {
        if(!(proxy.getChangeSource() instanceof ArtifactIndexChangeSource source))throw failure("Maven cleanup needs a configured complete artifact-index inventory",null);
        if(github==null&&!source.getCompleteInventory())throw failure("Upstream cleanup requires a complete artifact inventory",null);
        String selected=null,path=source.getIndexPath();
        if(path==null){String base=source.getGroupId().replace('.','/')+"/"+source.getArtifactId()+"/";selected=RepositoryChangeSources.highest(ok(get(maven(base+"maven-metadata.xml")),200).bytes(),source);if(selected==null)throw failure("No artifact-index version found",null);path=base+selected+"/"+source.getArtifactId()+"-"+selected+".gz";}
        var response=ok(get(maven(path)),200);byte[] bytes;try(var gzip=new GZIPInputStream(new ByteArrayInputStream(response.bytes()))){bytes=gzip.readNBytes(128*1024*1024+1);}if(bytes.length>128*1024*1024)throw failure("Expanded artifact-index exceeds limit",null);
        return new Index(ArtifactIndex.read(new ByteArrayInputStream(bytes),true),path,selected,response.etag());
    }
    @Override public void repair(List<Version> deleted,Control control) throws Exception {
        if(deleted.isEmpty())return;
        // Retain a new publication of the same GAV. The deletion was of the frozen identity only.
        packageVersions.clear();var absent=new ArrayList<Version>();var republished=new HashSet<String>();
        Index currentIndex=github==null?readIndex():null;
        for(var v:deleted){boolean present=false;if(github!=null){String[] id=v.identity().split("\\|",-1);present=versions(id[0]).stream().anyMatch(row->version(v.coordinate()).equals(row.get("name")));}else{var entry=currentIndex.value.get(v.coordinate());present=entry!=null&&entry.getLastOperation()!=ArtifactIndexOperation.DELETED&&!v.revision().equals(Integer.toString(entry.getSequenceNumber()));}if(present)republished.add(v.coordinate());else absent.add(v);}deleted=List.copyOf(absent);
        if(github==null){var groups=new TreeMap<String,Set<String>>();for(var v:deleted)groups.computeIfAbsent(ga(v.coordinate()),x->new HashSet<>()).add(version(v.coordinate()));int done=0;for(var entry:groups.entrySet()){control.check();String[] ga=entry.getKey().split(":",2);String path=ga[0].replace('.','/')+"/"+ga[1]+"/maven-metadata.xml";String repairKey="metadata:"+entry.getKey(),stamp=SelectionRuleService.digest(new TreeSet<>(entry.getValue()).toString());if(!stamp.equals(control.pages().load(repairKey))){editMetadata(path,bytes->UpstreamMetadata.remove(bytes,entry.getValue()));control.pages().save(repairKey,stamp);}control.progress(RepositorySyncPhase.repairingUpstreamMetadata,++done,groups.size(),entry.getKey());}}
        if(proxy.getChangeSource() instanceof ArtifactIndexChangeSource)repairIndex(deleted,republished,control);
        // GitHub and Pocidade generate first/second-level Maven metadata themselves.
    }
    @FunctionalInterface private interface Edit {byte[] apply(byte[] bytes) throws Exception;}
    private void editMetadata(String path,Edit edit) throws Exception {
        for(int attempt=0;attempt<5;attempt++){var old=get(maven(path));if(old.status()==404)return;ok(old,200);if(old.etag()==null||old.etag().startsWith("W/"))throw failure("Conditional metadata repair requires a strong upstream ETag",null);byte[] bytes=edit.apply(old.bytes());var write=call(maven(path),"PUT",Map.of("If-Match",old.etag(),"Content-Type","application/xml"),bytes);if(write.status()==412)continue;ok(write,200,201,204);checksums(path,bytes);return;}throw failure("Maven metadata changed repeatedly during cleanup; resume repair",412);
    }
    private void checksums(String path,byte[] bytes) throws Exception {for(String algorithm:List.of("md5","sha1","sha256","sha512")){String javaName=switch(algorithm){case "md5"->"MD5";case "sha1"->"SHA-1";case "sha256"->"SHA-256";default->"SHA-512";};byte[] digest=HexFormat.of().formatHex(MessageDigest.getInstance(javaName).digest(bytes)).getBytes(StandardCharsets.US_ASCII);ok(call(maven(path+"."+algorithm),"PUT",Map.of("Content-Type","text/plain"),digest),200,201,204);}}
    private void repairIndex(List<Version> deleted,Set<String> republished,Control control) throws Exception {
        var source=(ArtifactIndexChangeSource)proxy.getChangeSource();
        for(int attempt=0;attempt<5;attempt++){
            control.check();String pending=control.pages().load("index-publication");
            if(pending!=null&&!pending.equals("done")){
                var state=object(GitHubInventoryJson.read(pending));String target=(String)state.get("path");byte[] bytes=Base64.getDecoder().decode((String)state.get("bytes"));
                String oldEtag=(String)state.get("etag");var condition=oldEtag==null?Map.of("If-None-Match","*"):Map.of("If-Match",oldEtag);
                var current=get(maven(target));
                if(current.status()!=200||!Arrays.equals(current.bytes(),bytes)){
                    var write=call(maven(target),"PUT",condition,bytes);
                    if(write.status()==409||write.status()==412||github!=null&&write.status()==400){control.pages().save("index-publication","done");continue;}
                    ok(write,200,201,204);
                }
                checksums(target,bytes);
                if(github==null&&source.getIndexPath()==null){String base=source.getGroupId().replace('.','/')+"/"+source.getArtifactId()+"/";String next=(String)state.get("version");editMetadata(base+"maven-metadata.xml",previous->UpstreamMetadata.add(previous,source.getGroupId(),source.getArtifactId(),next));}
                control.pages().save("index-publication","done");
            }
            var latest=readIndex();boolean changed=false;
            for(var version:deleted){var entry=latest.value.get(version.coordinate());if(entry!=null&&entry.getLastOperation()!=ArtifactIndexOperation.DELETED){latest.value.delete(version.coordinate());changed=true;}}
            for(String coordinate:republished){var entry=latest.value.get(coordinate);if(entry==null||entry.getLastOperation()==ArtifactIndexOperation.DELETED){latest.value.update(coordinate);changed=true;}}
            if(!changed)return;
            var raw=new ByteArrayOutputStream();try(var gzip=new GZIPOutputStream(raw)){latest.value.write(gzip);}String target=latest.path,next=null;
            var state=new LinkedHashMap<String,Object>();
            if(source.getIndexPath()!=null){if(latest.etag==null||latest.etag.startsWith("W/"))throw failure("Conditional artifact-index repair requires a strong ETag",null);state.put("etag",latest.etag);}
            else {if(!latest.version.matches("[0-9]+"))throw failure("Versioned artifact-index requires an integer version",null);next=new java.math.BigInteger(latest.version).add(java.math.BigInteger.ONE).toString();target=source.getGroupId().replace('.','/')+"/"+source.getArtifactId()+"/"+next+"/"+source.getArtifactId()+"-"+next+".gz";}
            state.put("path",target);state.put("version",next);state.put("bytes",Base64.getEncoder().encodeToString(raw.toByteArray()));control.pages().save("index-publication",GitHubInventoryJson.write(state));
        }
        throw failure("Artifact-index changed repeatedly during cleanup; resume repair",412);
    }
    @Override public void close(){if(client!=null)client.close();}
}

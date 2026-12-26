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
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.locks.*;
import java.util.function.*;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.NotFound;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.generic.eval.Evaluator;
import com.braintribe.model.service.api.ServiceRequest;
import com.braintribe.model.resource.Resource;
import com.braintribe.model.resource.source.ResourceSource;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.configuration.*;
import dev.hiconic.pocidade.model.reason.ProxyFetchFailed;

/** Demand-driven, bounded upstream fetches; the search and folder inventory remain local-only. */
final class ProxyCache {
 private ResourceSourceAccess resources;
 private Runnable readInvalidation=()->{};
 ProxyCache withReadInvalidation(Runnable callback){readInvalidation=callback;return this;}
 ProxyCache withResourceSources(ResourceSourceAccess value){resources=value;return this;}
    private final Supplier<PersistenceGmSession> sessions;private final Supplier<Evaluator<ServiceRequest>> storage;private final Lock mutation;
    private final RepositoryFreshness freshness;
    private final PocidadeConfiguration config;private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NEVER).build();
    private record Absence(long expires,long sequence){}
    private final Map<String,Absence> absent=Collections.synchronizedMap(new LinkedHashMap<>(16,.75f,true){@Override protected boolean removeEldestEntry(Map.Entry<String,Absence> entry){return size()>4096;}});
    private String absenceKey(Repository repo,String path,String scope){return Objects.toString((Object)repo.getId())+"/"+repo.getName()+"/"+repo.getRevision()+"/"+RepositoryNatures.proxy(repo).getUpstreamUrl()+"/"+path+"/scope="+Objects.toString(scope,"");}
    private boolean knownAbsent(Repository repo,String path,MavenPath parsed,String scope){
        var known=absent.get(absenceKey(repo,path,scope));
        if(known==null||known.expires()<=System.currentTimeMillis())return false;
        return !parsed.metadata()||RepositoryNatures.proxy(repo).getChangeSource()==null
            ||freshness.externalSequence(repo.getName(),parsed.group(),parsed.artifact(),parsed.version())<=known.sequence();
    }
    private void rememberAbsence(Repository repo,String path,boolean metadata,long sequence,String scope){
        long configured=Math.max(0,Objects.requireNonNullElse(config.getProxyMutableTtlSeconds(),60L));
        long seconds=metadata?configured:Math.min(30,configured);
        if(seconds<=0)return;
        long ttl=java.util.concurrent.TimeUnit.SECONDS.toMillis(seconds),now=System.currentTimeMillis();
        absent.put(absenceKey(repo,path,scope),new Absence(ttl>Long.MAX_VALUE-now?Long.MAX_VALUE:now+ttl,sequence));
    }
    private boolean reuseAbsence(ListRepositoryPath request,MavenPath path,boolean definition){
        return !definition&&!request.getRefreshMetadata();
    }
    void clearAbsences(){absent.clear();}
    private final ReentrantLock[] flights=new ReentrantLock[64];
    ProxyCache(Supplier<PersistenceGmSession> sessions,Supplier<Evaluator<ServiceRequest>> storage,Lock mutation,PocidadeConfiguration config,RepositoryFreshness freshness){this(sessions,storage,mutation,config,freshness,new MetadataProjectionCache());}
    ProxyCache(Supplier<PersistenceGmSession> sessions,Supplier<Evaluator<ServiceRequest>> storage,Lock mutation,PocidadeConfiguration config,RepositoryFreshness freshness,MetadataProjectionCache materializations){this.dominanceMaterializations=materializations;this.freshness=freshness;this.sessions=sessions;this.storage=storage;this.mutation=mutation;this.config=config;this.resources=new ResourceSourceAccess(config,storage);Arrays.setAll(flights,i->new ReentrantLock());}
    boolean ensure(ArtifactBrowser.Scope scope,ListRepositoryPath request) {
        try(var resolutionTrace=ResolutionTrace.phase("proxy.ensure",request.getRepositoryName(),request.getPath())){
        if(scope.owners.values().stream().noneMatch(owner->RepositoryNatures.proxy(owner)!=null))return false;
        if(request.getVerifyChecksum()&&Boolean.FALSE.equals(request.getFetch()))throw new IllegalArgumentException("Checksum verification requires fetch=true; fetch=false only inspects cached data");
        String raw=Objects.toString(request.getPath(),"");if(Boolean.FALSE.equals(request.getFetch()) || raw.isEmpty() || raw.endsWith("/"))return false;
        String path=MavenInventory.normalize(raw);MavenPath guess;
        try{guess=MavenPath.parse(path);}catch(IllegalArgumentException e){return false;}
        if(guess.classifier()==null && !guess.metadata() && !guess.file().matches(".*\\.[A-Za-z][A-Za-z0-9.-]*") && !Boolean.TRUE.equals(request.getFile()))return false;
        // Cached directory URLs without trailing slash must never be fetched as files.
        if(guess.classifier()==null && !guess.metadata())try{if(new MavenInventory(scope).inspect(request).getDirectory())return false;}catch(UnsatisfiedMaybeTunneling ignored){}
        freshness.checkReadLease(scope,request.getResolutionScope(),request.getRepositoryName());
        freshness.ensureJournal();
        boolean changed=false,denied=false;boolean aggregate=guess.metadata() && scope.projectsMetadata();
        var ordered=new ArrayList<>(scope.owners.values());
        ordered.sort(Comparator.comparingInt(owner->scope.rank(guess.candidate(owner),RepositoryAction.download)));
        // An immutable local hit is authoritative, just like mc's local repository cache.
        // Check every permitted delegate before probing an earlier remote candidate again.
        // Metadata deliberately cannot use this shortcut: all eligible contributions must merge.
        if(!guess.metadata())for(Repository owner:ordered){
            Part cached=scope.find(owner,path,guess);
            if(cached==null||!scope.eligible(cached)||!scope.allowed(cached,RepositoryAction.download))continue;
            if(!ContentOrigins.local(cached,owner))UpstreamChecksums.assertions(owner,path,cached.getChecksums(),scope.upstreamAssertions);
            if(!request.getVerifyChecksum()||trusted(cached,owner,path))return false;
        }
        for(Repository owner:ordered) {
            Part existing=scope.find(owner,path,guess);
            if(existing!=null && !scope.allowed(existing,RepositoryAction.download) && !scope.allowed(existing,RepositoryAction.browse))continue;
            if(RepositoryNatures.proxy(owner)==null){if(existing!=null && !aggregate)return changed;continue;}
            Repository proxy=owner;Part candidate=existing==null?guess.candidate(proxy):existing;
            if(!scope.eligible(candidate) && !(guess.metadata() && existing==null))continue;
            if(!permitted(scope,candidate,guess,path,existing==null)){denied=true;continue;}
            if(existing==null && reuseAbsence(request,guess,scope.definition) && knownAbsent(proxy,path,guess,request.getResolutionScope()))continue;

            if(existing!=null&&!guess.metadata()&&!ContentOrigins.local(existing,owner))UpstreamChecksums.assertions(owner,path,existing.getChecksums(),scope.upstreamAssertions);
            if(existing!=null&&!guess.metadata()&&(!request.getVerifyChecksum()||trusted(existing,owner,path)))return changed;
            // Hot-path freshness check before acquiring a flight and rebuilding the policy graph.
            // Metadata still aggregates every eligible delegate; an explicit refresh or missing
            // verification proof must take the locked path below and recheck current state there.
            if(existing!=null&&guess.metadata()&&!request.getRefreshMetadata()
                    &&(!request.getVerifyChecksum()||trusted(existing,owner,path))
                    &&freshness.fresh(existing,scope,request.getRepositoryName(),request.getResolutionScope())){
                if(aggregate)continue;
                return changed;
            }
            String scopeToken=request.getVerifyChecksum()&&existing!=null&&!trusted(existing,owner,path)?null:guess.metadata()?request.getResolutionScope():null;
            boolean updated=freshness.once(scopeToken,scope,request.getRepositoryName(),owner.getName(),path,()->{
                ReentrantLock flight=flights[Math.floorMod((owner.getName()+"/"+path).hashCode(),flights.length)];try{flight.lockInterruptibly();}catch(InterruptedException interrupted){Thread.currentThread().interrupt();throw failure(owner,path,null,"Upstream request interrupted while waiting for a transfer slot");}
                try {
                    var currentScope=new ArtifactBrowser.Scope(sessions.get(),request.getRepositoryName(),scope.roles,scope.unrestricted,scope.definition,scope.viewResults,scope.graphs);
                    freshness.inheritProof(scope,currentScope,request.getResolutionScope(),request.getRepositoryName());
                    currentScope.memory=scope.memory;currentScope.upstreamAssertions=scope.upstreamAssertions;
                    var currentOwner=currentScope.owners.get(owner.getName());if(currentOwner==null || RepositoryNatures.proxy(currentOwner)==null)return false;Repository current=currentOwner;
                    Part found=currentScope.find(current,path,guess);if(found!=null&&!guess.metadata()&&!ContentOrigins.local(found,current))UpstreamChecksums.assertions(current,path,found.getChecksums(),currentScope.upstreamAssertions);Part relevant=found==null?guess.candidate(current):found;
                    if(!permitted(currentScope,relevant,guess,path,found==null))return false;
                    if(found==null&&reuseAbsence(request,guess,currentScope.definition)&&knownAbsent(current,path,guess,request.getResolutionScope()))return false;
                    if(!(guess.metadata()&&request.getRefreshMetadata())&&found!=null&&(!request.getVerifyChecksum()||trusted(found,current,path))&&freshness.fresh(found,currentScope,request.getRepositoryName(),request.getResolutionScope()))return false;
                    boolean fetched=fetch(currentScope,current,guess,path,found,request.getRepositoryName(),request.getResolutionScope());
                    if(fetched)readInvalidation.run();
                    return fetched;
                }finally{flight.unlock();}
            });
            if(updated)changed=true;

            if(!aggregate&&(updated||existing!=null))return changed;
        }
        if(denied && !aggregate)throw new UnsatisfiedMaybeTunneling(Reasons.build(com.braintribe.gm.model.security.reason.Forbidden.T).text("Proxy download is not permitted").toMaybe());
        return changed;

        }
}
    private final MetadataProjectionCache dominanceMaterializations;
    private static boolean permitted(ArtifactBrowser.Scope scope,Part candidate,MavenPath path,String requested,boolean unknown) {
        if(scope.allowed(candidate,RepositoryAction.download))return true;
        if(!unknown || !path.metadata())return false;
        Repository owner=candidate instanceof NamedPart named?named.getRepository():candidate.getArtifact().getRepository();
        String parent=requested.substring(0,requested.lastIndexOf('/'));String[] segments=parent.split("/");
        // Metadata can live at G, GA or GAV scope. The XML establishes the exact scope after fetching,
        // and that scope is authorized again before storage. Directory paths alone are ambiguous.
        if(scope.allowed(new MavenPath(parent.replace('/','.'),null,null,path.file(),null,null,null,true).candidate(owner),RepositoryAction.download))return true;
        return segments.length>=3 && scope.allowed(new MavenPath(String.join(".",Arrays.copyOf(segments,segments.length-2)),segments[segments.length-2],segments[segments.length-1],path.file(),null,null,null,true).candidate(owner),RepositoryAction.download);
    }
    private boolean fetch(ArtifactBrowser.Scope scope,Repository proxy,MavenPath guess,String path,Part existing,String filter,String resolutionScope) {
        try(var resolutionTrace=ResolutionTrace.phase("proxy.fetch",proxy.getName(),path)){
        Path temp=null;String phase="preparing upstream request";long observedSequence=freshness.watermark();
        try {
            URI base=URI.create(RepositoryNatures.proxy(proxy).getUpstreamUrl());
            if(!Set.of("http","https").contains(base.getScheme()) || base.getHost()==null || base.getUserInfo()!=null || base.getRawQuery()!=null || base.getFragment()!=null)throw new IllegalArgumentException("Invalid upstream base URL");
            if(!base.getPath().endsWith("/"))base=URI.create(base.toString()+"/");
            phase="loading proxy authentication";URI uri=base.resolve(encode(path));String authorization=authorization(proxy);final String checksumAuthorization=authorization;
            HttpResponse<InputStream> response=null;var advertised=new LinkedHashMap<String,String>();
            for(int redirects=0;redirects<=5;redirects++) {
                var builder=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(120)).header("User-Agent","Pocidade/1").GET();
                if(authorization!=null)builder.header("Authorization",authorization);
                if(existing!=null && !ContentOrigins.local(existing,proxy) && UpstreamChecksums.verified(existing)){if(existing.getUpstreamEtag()!=null)builder.header("If-None-Match",existing.getUpstreamEtag());if(existing.getUpstreamLastModified()!=null)builder.header("If-Modified-Since",java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME.format(existing.getUpstreamLastModified().toInstant().atZone(java.time.ZoneOffset.UTC)));}
                phase="requesting upstream content";response=ResolutionTrace.send(client,builder.build(),HttpResponse.BodyHandlers.ofInputStream(),"upstream.part.headers",proxy.getName(),path);collectChecksums(response,advertised);
                if(!Set.of(301,302,303,307,308).contains(response.statusCode()))break;
                phase="following upstream redirect";try(var body=response.body()){}String location=response.headers().firstValue("Location").orElseThrow();URI next=uri.resolve(location);
                if(next.getUserInfo()!=null || !Set.of("http","https").contains(next.getScheme()) || uri.getScheme().equals("https") && !next.getScheme().equals("https"))throw new IllegalArgumentException("Unsafe upstream redirect");
                if(!origin(uri).equals(origin(next)))authorization=null;uri=next;
                if(redirects==5)throw new IllegalArgumentException("Too many upstream redirects");
            }
            int status=response.statusCode();
            if(status==404){response.body().close();if(existing instanceof RepositoryMetadata && retainLocalAfterMissingUpstream(proxy,path,guess,observedSequence)){rememberAbsence(proxy,path,true,observedSequence,resolutionScope);return true;}if(existing!=null)throw new UnsatisfiedMaybeTunneling(Reasons.build(NotFound.T).text("Upstream file no longer exists; cached bytes remain inspectable with fetch=false").toMaybe());rememberAbsence(proxy,path,guess.metadata(),observedSequence,resolutionScope);return false;}
            if(status==304 && existing!=null){phase="revalidating stored metadata";response.body().close();if(!trusted(existing,proxy,path)){var reason=dev.hiconic.pocidade.model.reason.UpstreamChecksumUnavailable.T.create();reason.setRepositoryName(proxy.getName());reason.setPath(path);reason.setText("Upstream returned 304 without an independently verified cached payload");throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}mutation.lock();try{var s=sessions.get();var checked=currentProxy(s,proxy,path);var current=StoredParts.find(s,checked,path,guess);if(current!=null){current.setLastValidatedAt(new Date());if(current instanceof RepositoryMetadata metadata)metadata.setValidatedThroughSequence(observedSequence);s.commit();}}finally{mutation.unlock();}return true;}
            if(status==200)absent.remove(absenceKey(proxy,path,resolutionScope));
            if(uri.getPath().endsWith("/")){response.body().close();return false;}
            if(status!=200){response.body().close();throw failure(proxy,path,status,"Upstream returned HTTP "+status);}
            phase="validating upstream response";long limit=config.getMaxProxyPartBytes()==null?268435456L:config.getMaxProxyPartBytes();if(limit<1)throw new IllegalArgumentException("Invalid proxy size limit");
            if(response.headers().firstValueAsLong("Content-Length").orElse(0)>limit){response.body().close();throw new IllegalArgumentException("Upstream part exceeds the configured size limit");}
            phase="creating temporary payload file";temp=Files.createTempFile("pocidade-proxy-",".part");var digests=new LinkedHashMap<String,MessageDigest>();for(String alg:List.of("MD5","SHA-1","SHA-256","SHA-512"))digests.put(alg,MessageDigest.getInstance(alg));long size=0;
            phase="downloading upstream payload";try(var timing=ResolutionTrace.phase("upstream.payload.body",proxy.getName(),path);var input=response.body();var output=new java.io.BufferedOutputStream(Files.newOutputStream(temp),65536)){byte[] bytes=new byte[65536];int read;while((read=input.read(bytes))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedException("Upstream payload transfer interrupted");size+=read;if(size>limit)throw new IllegalArgumentException("Upstream part exceeds the configured size limit");for(var digest:digests.values())digest.update(bytes,0,read);output.write(bytes,0,read);}}
            OperationMetrics.count("upstream.payload.bytes",size);
            Map<String,String> checksums=new HashMap<>();for(var entry:digests.entrySet()){String key=entry.getKey().toLowerCase(Locale.ROOT).replace("-","");String hash=HexFormat.of().formatHex(entry.getValue().digest());checksums.put(key,hash);}
            if(Thread.currentThread().isInterrupted())throw new InterruptedException("Upstream payload transfer interrupted");
            phase="verifying upstream checksum";UpstreamChecksums.Verification verification;try(var timing=ResolutionTrace.phase("upstream.checksum.verify",proxy.getName(),path)){verification=UpstreamChecksums.verify(proxy,path,checksums,advertised,scope.upstreamAssertions,p->checksumPart(proxy,p,checksumAuthorization));}
            phase="validating Maven metadata";MavenPath parsed=guess.metadata(temp,path,UpstreamSyncReflection.github(proxy));
            if(!scope.allowed(parsed.candidate(proxy),RepositoryAction.download))throw new UnsatisfiedMaybeTunneling(com.braintribe.gm.model.reason.Reasons.build(com.braintribe.gm.model.security.reason.Forbidden.T).text("Metadata scope is not accessible").toMaybe());
            long lockStarted=System.nanoTime();mutation.lock();OperationMetrics.count("storage.lock.wait.nanos",System.nanoTime()-lockStarted);
            try(var transaction=ResolutionTrace.phase("storage.transaction",proxy.getName(),path)) {
                if(Thread.currentThread().isInterrupted())throw new InterruptedException("Upstream payload transfer interrupted");
                phase="opening repository transaction";var s=sessions.get();currentProxy(s,proxy,path);var currentScope=new ArtifactBrowser.Scope(s,filter,scope.roles,scope.unrestricted,scope.definition,scope.viewResults,scope.graphs);var repository=currentScope.owners.get(proxy.getName());if(repository==null || !currentScope.allowed(parsed.candidate(repository),RepositoryAction.download))throw new UnsatisfiedMaybeTunneling(com.braintribe.gm.model.reason.Reasons.build(com.braintribe.gm.model.security.reason.Forbidden.T).text("Repository policy changed during fetch").toMaybe());
                phase="locating stored part";Part target=StoredParts.find(s,repository,path,parsed);
                if(target!=null && !parsed.metadata()){
                    if(trusted(target,repository,path)){if(!ContentOrigins.local(target,repository))UpstreamChecksums.assertions(repository,path,target.getChecksums(),scope.upstreamAssertions);return true;} // Concurrent verified/local writers own the immutable address.
                    String cached=target.getChecksums().get("sha256");if(cached!=null&&!cached.equals(checksums.get("sha256")))throw failure(proxy,path,null,"Previously cached immutable content differs from verified upstream; inspect the cache");
                }
                if(target instanceof RepositoryMetadata metadata)ContentOrigins.preserveLocal(s,metadata);
                if(target==null || !checksums.get("sha256").equals(target.getChecksums().get("sha256")) || !UpstreamChecksums.verified(target)) {
                    phase="storing payload";Path data=temp;var storedSource=resources.storePart(Resource.createTransient(()->Files.newInputStream(data)),config.getStorageId(),repository.getName(),path);
                    phase="attaching resource source";ResourceSource source=(ResourceSource)s.create(storedSource.entityType());storedSource.entityType().getProperties().stream().filter(p->!Set.of("id","globalId","partition").contains(p.getName())).forEach(p->p.set(source,p.get(storedSource)));
                    phase="updating part structure";if(target==null)target=StoredParts.create(s,repository,parsed);
                    PayloadReferences.attach(s,target,source);target.setSize(size);target.setChecksums(checksums);target.setCreatedAt(new Date());
                    phase="recording repository change";if(freshness.externalSequence(repository.getName(),parsed.group(),parsed.artifact(),parsed.version())==0)RepositoryJournal.changed(s,target,false);
                }
                phase="updating part metadata";if(verification!=null)verification.apply(target);
                target.setOrigin(ContentOrigin.upstream);if(target.getArtifact()!=null)target.getArtifact().setState(PublicationState.published);
                if(target instanceof RepositoryMetadata metadata)metadata.setValidatedThroughSequence(observedSequence);
                target.setOriginUrl(base.resolve(encode(path)).toString());target.setLastValidatedAt(new Date());target.setUpstreamEtag(response.headers().firstValue("ETag").orElse(null));
                try{target.setUpstreamLastModified(response.headers().firstValue("Last-Modified").map(value->Date.from(java.time.ZonedDateTime.parse(value,java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant())).orElse(null));}catch(Exception ignored){target.setUpstreamLastModified(null);}
                phase="committing repository transaction";try(var timing=ResolutionTrace.phase("storage.commit",proxy.getName(),path)){s.commit();}return true;
            }finally{mutation.unlock();}
        }catch(UnsatisfiedMaybeTunneling e){throw e;}
        catch(InterruptedException e){Thread.currentThread().interrupt();throw failure(proxy,path,null,"Upstream request interrupted");}
        catch(Exception e){throw ProxyFetchDiagnostics.failure(proxy,path,phase,e);}
        finally{if(temp!=null)try{Files.deleteIfExists(temp);}catch(IOException ignored){}}

        }
}
    private boolean retainLocalAfterMissingUpstream(Repository proxy,String path,MavenPath guess,long observedSequence){
        mutation.lock();
        try{
            var session=sessions.get();var current=currentProxy(session,proxy,path);var found=StoredParts.find(session,current,path,guess);if(!(found instanceof RepositoryMetadata metadata))return false;
            ContentOrigins.preserveLocal(session,metadata);
            if(metadata.getLocalContribution()!=null){
                boolean changed=!ContentOrigins.local(metadata,current);ContentOrigins.copy(metadata.getLocalContribution(),metadata);metadata.setUpstreamEtag(null);metadata.setUpstreamLastModified(null);metadata.setOriginUrl(null);metadata.setLastValidatedAt(new Date());metadata.setValidatedThroughSequence(observedSequence);
                if(changed)RepositoryJournal.changed(session,metadata,false);session.commit();return true;
            }
            // Locally published POMs may exist even without a manually uploaded metadata file.
            if(metadata.getArtifactId()!=null && metadata.getVersion()==null){
                var local=session.query().entities(EntityQueryBuilder.from(Artifact.T).where().conjunction().property("repository.id").eq(current.getId()).property("groupId").eq(metadata.getGroupId()).property("artifactId").eq(metadata.getArtifactId()).property("locallyPublished").eq(true).property("state").eq(PublicationState.published).close().done()).first();
                if(local!=null){RepositoryJournal.changed(session,metadata,false);session.deleteEntity(metadata,com.braintribe.model.generic.manipulation.DeleteMode.ignoreReferences);session.commit();return true;}
            }
            return false;
        }finally{mutation.unlock();}
    }
    private Repository currentProxy(PersistenceGmSession session,Repository expected,String path){
        Repository current=session.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(expected.getName()).done()).first();
        if(current==null || RepositoryNatures.proxy(current)==null || current.getRevision()!=expected.getRevision()
            || !Objects.equals(RepositoryNatures.proxy(current).getUpstreamUrl(),RepositoryNatures.proxy(expected).getUpstreamUrl()))
            throw failure(expected,path,null,"Repository nature or configuration changed during fetch; retry");
        return current;
    }
    String authorization(Repository proxy) {
        ProxyAuthentication owned=sessions.get().query().entities(EntityQueryBuilder.from(ProxyAuthentication.T).where().property(ProxyAuthentication.repositoryName).eq(proxy.getName()).done()).first();
        if(owned!=null)return "Basic "+Base64.getEncoder().encodeToString((owned.getUsername()+":"+Objects.toString(owned.getPassword(),"")).getBytes(StandardCharsets.UTF_8));
        if(RepositoryNatures.upstream(proxy).getCredentialReference()==null || RepositoryNatures.upstream(proxy).getCredentialReference().isBlank())return null;
        ProxyCredentials credentials=config.getProxyCredentials().get(RepositoryNatures.upstream(proxy).getCredentialReference());if(credentials==null)throw new IllegalArgumentException("Proxy credential profile is not configured");
        if(credentials.getBearerToken()!=null && !credentials.getBearerToken().isBlank())return "Bearer "+credentials.getBearerToken();
        if(credentials.getUsername()==null)throw new IllegalArgumentException("Proxy credential profile requires a username or bearer token");
        return "Basic "+Base64.getEncoder().encodeToString((credentials.getUsername()+":"+Objects.toString(credentials.getPassword(),"")).getBytes(StandardCharsets.UTF_8));
    }

    /** Streaming access used by stateless Remote sources. No ResourceSource is created here. */
    RemoteDownload openRemote(Repository repository,String path,Map<String,String> assertions)throws Exception {
        URI uri=URI.create(RepositoryNatures.upstream(repository).getUpstreamUrl().replaceAll("/+$","")+"/").resolve(encode(path));
        String auth=authorization(repository);final String checksumAuth=auth;var advertised=new LinkedHashMap<String,String>();
        for(int redirects=0;redirects<=5;redirects++){
            var builder=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(120)).header("User-Agent","Pocidade/1").GET();if(auth!=null)builder.header("Authorization",auth);
            var response=ResolutionTrace.send(client,builder.build(),HttpResponse.BodyHandlers.ofInputStream(),"upstream.remote.headers",repository.getName(),path);
            if(Set.of(301,302,303,307,308).contains(response.statusCode())){try(var ignored=response.body()){URI next=uri.resolve(response.headers().firstValue("Location").orElseThrow());if(next.getRawUserInfo()!=null||!Set.of("http","https").contains(next.getScheme())||uri.getScheme().equals("https")&&!next.getScheme().equals("https"))throw new IOException("Unsafe upstream redirect");if(!origin(uri).equals(origin(next)))auth=null;uri=next;continue;}}
            if(response.statusCode()!=200){response.body().close();if(response.statusCode()==404)throw new UnsatisfiedMaybeTunneling(Reasons.build(NotFound.T).text("Remote part not found").toMaybe());throw failure(repository,path,response.statusCode(),"Cannot read remote part");}
            collectChecksums(response,advertised);for(var algorithm:UpstreamChecksums.ALGORITHMS){String value=assertions.get(path+"."+algorithm);if(value!=null)advertised.putIfAbsent(algorithm,value);}
            var digests=new LinkedHashMap<String,MessageDigest>();for(String algorithm:List.of("MD5","SHA-1","SHA-256","SHA-512"))digests.put(algorithm.toLowerCase(Locale.ROOT).replace("-",""),MessageDigest.getInstance(algorithm));
            var checked=new FilterInputStream(response.body()){
                boolean verified;
                private void ended()throws IOException{if(verified)return;verified=true;var actual=new LinkedHashMap<String,String>();digests.forEach((a,d)->actual.put(a,HexFormat.of().formatHex(d.digest())));try{UpstreamChecksums.verify(repository,path,actual,advertised,assertions,p->checksumPart(repository,p,checksumAuth));}catch(UnsatisfiedMaybeTunneling e){throw e;}catch(Exception e){throw new IOException("Cannot verify remote part",e);}}
                @Override public int read()throws IOException{int value=in.read();if(value<0)ended();else digests.values().forEach(d->d.update((byte)value));return value;}
                @Override public int read(byte[] bytes,int offset,int length)throws IOException{int count=in.read(bytes,offset,length);if(count<0)ended();else if(count>0)digests.values().forEach(d->d.update(bytes,offset,count));return count;}
            };
            var taken=new java.util.concurrent.atomic.AtomicBoolean();var resource=Resource.createTransient(()->{if(!taken.compareAndSet(false,true))throw new IOException("Remote stream has already been consumed");return checked;});resource.setName(path.substring(path.lastIndexOf('/')+1));response.headers().firstValueAsLong("Content-Length").ifPresent(resource::setFileSize);
            return new RemoteDownload(resource,checked);
        }
        throw new IOException("Too many upstream redirects");
    }
    record RemoteDownload(Resource resource,InputStream input) implements AutoCloseable {public void close()throws IOException{input.close();}}
    ResourceSource storeIndex(byte[] bytes)throws IOException{return resources.store(Resource.createTransient(()->new ByteArrayInputStream(bytes)),config.getStorageId());}
    byte[] readIndex(ResourceSource source)throws IOException{try(var in=resources.open(source)){byte[] bytes=in.readNBytes(67108865);if(bytes.length>67108864)throw new IOException("Saved index exceeds limit");return bytes;}}
    void deleteIndex(ResourceSource source)throws IOException{resources.delete(source);}
    record Feed(int status,byte[] bytes,String etag) {}
    Feed readFeed(Repository proxy,String relative,String etag) {
        try(var resolutionTrace=ResolutionTrace.phase("source.read",proxy.getName(),relative)){
        try {
            URI base=URI.create(RepositoryNatures.upstream(proxy).getUpstreamUrl().endsWith("/")?RepositoryNatures.upstream(proxy).getUpstreamUrl():RepositoryNatures.upstream(proxy).getUpstreamUrl()+"/");URI uri=base.resolve(encode(relative));String authorization=authorization(proxy);final String checksumAuthorization=authorization;var advertised=new LinkedHashMap<String,String>();
            for(int i=0;i<=5;i++){
                var request=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(60)).GET();if(authorization!=null)request.header("Authorization",authorization);if(etag!=null)request.header("If-None-Match",etag);
                var response=ResolutionTrace.send(client,request.build(),HttpResponse.BodyHandlers.ofInputStream(),"upstream.feed.headers",proxy.getName(),relative);collectChecksums(response,advertised);
                try(var input=response.body()){
                    if(Set.of(301,302,303,307,308).contains(response.statusCode())){URI next=uri.resolve(response.headers().firstValue("Location").orElseThrow());if(next.getUserInfo()!=null||!Set.of("http","https").contains(next.getScheme())||uri.getScheme().equals("https")&&!next.getScheme().equals("https"))throw new IOException("Unsafe change-feed redirect");if(!origin(uri).equals(origin(next)))authorization=null;uri=next;continue;}
                    if(response.statusCode()==304)return new Feed(304,new byte[0],response.headers().firstValue("ETag").orElse(etag));
                    if(response.statusCode()==404&&RepositoryNatures.get(proxy) instanceof RemoteNature)throw new UnsatisfiedMaybeTunneling(Reasons.build(NotFound.T).text("Remote file not found").toMaybe());if(response.statusCode()!=200)throw failure(proxy,relative,response.statusCode(),"Cannot read upstream change feed");byte[] bytes=input.readNBytes(67108865);if(bytes.length>67108864)throw new IOException("Upstream change feed exceeds limit");if(!relative.endsWith("/")&&!UpstreamChecksums.sidecar(relative))UpstreamChecksums.verify(proxy,relative,hashes(bytes),advertised,p->checksumPart(proxy,p,checksumAuthorization));return new Feed(200,bytes,response.headers().firstValue("ETag").orElse(null));
                }
            }
            throw new IOException("Too many change-feed redirects");
        }catch(UnsatisfiedMaybeTunneling e){throw e;}catch(InterruptedException e){Thread.currentThread().interrupt();throw failure(proxy,relative,null,"Upstream change read interrupted");}catch(Exception e){throw failure(proxy,relative,null,"Cannot read upstream change feed");}

        }
}
    private static boolean trusted(Part part,Repository repository,String path){return ContentOrigins.local(part,repository)||UpstreamChecksums.sidecar(path)||UpstreamChecksums.verified(part);}
    private static void collectChecksums(HttpResponse<?> response,Map<String,String> values){for(String algorithm:UpstreamChecksums.ALGORITHMS)response.headers().firstValue("X-Checksum-"+algorithm).ifPresent(value->values.putIfAbsent(algorithm,value));}
    private static Map<String,String> hashes(byte[] bytes)throws Exception{var result=new LinkedHashMap<String,String>();for(String algorithm:List.of("MD5","SHA-1","SHA-256","SHA-512"))result.put(algorithm.toLowerCase(Locale.ROOT).replace("-",""),HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(bytes)));return result;}
    byte[] checksumPart(Repository repository,String path)throws Exception{return checksumPart(repository,path,authorization(repository));}
    private byte[] checksumPart(Repository repository,String path,String authorization)throws Exception{
        URI uri=URI.create(RepositoryNatures.upstream(repository).getUpstreamUrl().replaceAll("/+$","")+"/").resolve(encode(path));
        for(int redirects=0;redirects<=5;redirects++){
            var request=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(60)).header("User-Agent","Pocidade/1").GET();if(authorization!=null)request.header("Authorization",authorization);
            var response=ResolutionTrace.send(client,request.build(),HttpResponse.BodyHandlers.ofInputStream(),"upstream.checksum.headers",repository.getName(),path);try(var input=response.body()){
                if(Set.of(301,302,303,307,308).contains(response.statusCode())){URI next=uri.resolve(response.headers().firstValue("Location").orElseThrow());if(next.getUserInfo()!=null||!Set.of("http","https").contains(next.getScheme())||uri.getScheme().equals("https")&&!next.getScheme().equals("https"))throw new IOException("Unsafe checksum redirect");if(!origin(uri).equals(origin(next)))authorization=null;uri=next;continue;}
                if(response.statusCode()==404)return null;
                if(response.statusCode()!=200)throw failure(repository,path,response.statusCode(),"Cannot read upstream checksum part");
                return input.readNBytes(4097); // The verifier rejects oversized/malformed assertions, without buffering arbitrary bodies.
            }
        }
        throw failure(repository,path,null,"Too many checksum redirects");
    }
    private static String origin(URI uri){return uri.getScheme()+"://"+uri.getHost()+":"+(uri.getPort()<0?(uri.getScheme().equals("https")?443:80):uri.getPort());}
    private static String encode(String path){return Arrays.stream(path.split("/",-1)).map(s->URLEncoder.encode(s,StandardCharsets.UTF_8).replace("+","%20")).collect(java.util.stream.Collectors.joining("/"));}
    private static UnsatisfiedMaybeTunneling failure(Repository proxy,String path,Integer status,String message){var reason=ProxyFetchFailed.T.create();reason.setRepositoryName(proxy.getName());reason.setPath(path);reason.setUpstreamStatus(status);reason.setText(message);return new UnsatisfiedMaybeTunneling(reason.asMaybe());}
}

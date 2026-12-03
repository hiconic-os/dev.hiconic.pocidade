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

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import com.braintribe.devrock.mc.api.commons.VersionInfo;
import com.braintribe.devrock.mc.api.resolver.*;
import com.braintribe.devrock.mc.core.resolver.BasicArtifactDataResolution;
import com.braintribe.devrock.mc.core.resolver.BasicVersionInfo;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.*;
import com.braintribe.model.artifact.compiled.CompiledArtifactIdentification;
import com.braintribe.model.artifact.essential.*;
import com.braintribe.model.artifact.consumable.PartReflection;
import com.braintribe.model.resource.Resource;
import com.braintribe.model.version.Version;
import dev.hiconic.pocidade.model.api.DownloadRepositoryFile;

/** Per-resolution, caller-authorized backend. Delegation and proxy/storage access stay in Pocidade. */
public final class PocidadeArtifactDataResolver implements ArtifactDataResolver {
    private RepositoryImportSource importSource;
    void importSource(RepositoryImportSource value){if(value.hasRemote())importSource=value;}
    boolean statelessSource(){return importSource!=null;}
    private final ArtifactBrowser browser;
    private final boolean definition;
    private final String repository;
    private final Set<String> roles;private final String resolutionScope;
    // A backend belongs to one resolution. Each worker owns its own read/session context;
    // no ThreadLocal values or sessions escape into long-lived content/model caches.
    private final Map<Thread,java.util.function.Function<dev.hiconic.pocidade.model.api.ArtifactBrowseRequest,Object>> reads=new ConcurrentHashMap<>();
    private Object read(dev.hiconic.pocidade.model.api.ArtifactBrowseRequest request){
        if(definition)return browser.browseDefinition(request,roles);
        if(resolutionScope==null)return browser.browse(request,roles);
        return reads.computeIfAbsent(Thread.currentThread(),thread->browser.scopedReader(repository,resolutionScope,roles)).apply(request);
    }
    private final Map<String,dev.hiconic.pocidade.model.api.InventoryPart> stamps=new ConcurrentHashMap<>();
    Map<String,dev.hiconic.pocidade.model.api.InventoryPart> descriptorStamps(){return new TreeMap<>(stamps);}
    private final Map<String,Maybe<ArtifactDataResolution>> files=new ConcurrentHashMap<>();
    // Preparation must still report failures even though retryable failures are not cached.
    private final Map<String,Maybe<ArtifactDataResolution>> observations=new ConcurrentHashMap<>();
    private String selectionBinding;private long selectionGeneration;
    void reuseSelections(String binding,long generation){selectionBinding=binding;selectionGeneration=generation;}
    public PocidadeArtifactDataResolver(ArtifactBrowser browser,String repository,Set<String> roles) {this(browser,repository,roles,null);}
    public PocidadeArtifactDataResolver(ArtifactBrowser browser,String repository,Set<String> roles,String resolutionScope) {
        this(browser,repository,roles,resolutionScope,false);
    }
    PocidadeArtifactDataResolver(ArtifactBrowser browser,String repository,Set<String> roles,String resolutionScope,boolean definition){
        this.definition=definition;this.resolutionScope=resolutionScope;
        this.browser=browser;this.repository=repository;this.roles=Set.copyOf(roles);
    }
    private final Map<String,Map<String,dev.hiconic.pocidade.model.api.InventoryPart>> compilationInputs=new ConcurrentHashMap<>(),dependencyInputs=new ConcurrentHashMap<>();
    // Walk candidates are distinct from parent/BOM-only compilation inputs and final solutions.
    private final Map<String,Maybe<com.braintribe.model.artifact.compiled.CompiledArtifact>> walkCompilations=new ConcurrentHashMap<>();
    void recordWalkCompilation(CompiledArtifactIdentification id,Maybe<com.braintribe.model.artifact.compiled.CompiledArtifact> result,com.braintribe.devrock.mc.api.context.OperationContext operation){
        if(!com.braintribe.devrock.mc.api.context.OriginalDescriptorAttribute.required(operation))walkCompilations.put(id.asString(),result);
    }
    Map<String,Maybe<com.braintribe.model.artifact.compiled.CompiledArtifact>> walkCompilations(){return new TreeMap<>(walkCompilations);}
    void rememberCompilation(String id,Map<String,dev.hiconic.pocidade.model.api.InventoryPart> inputs){compilationInputs.put(id,inputs);}
    Map<String,dev.hiconic.pocidade.model.api.InventoryPart> recordedCompilation(String id){return compilationInputs.getOrDefault(id,Map.of());}
    void rememberDependency(String id,Map<String,dev.hiconic.pocidade.model.api.InventoryPart> inputs){dependencyInputs.put(id,inputs);}
    Map<String,dev.hiconic.pocidade.model.api.InventoryPart> compilationInputs(com.braintribe.model.artifact.compiled.CompiledArtifact model,Map<String,dev.hiconic.pocidade.model.api.InventoryPart> direct){
        var result=new TreeMap<>(direct);
        if(model.getParent()!=null)result.putAll(dependencyInputs.getOrDefault(model.getParent().asString(),Map.of()));
        if(model.getParentSolution()!=null&&model.getParentSolution().getSolution()!=null)result.putAll(compilationInputs.getOrDefault(model.getParentSolution().getSolution().asString(),Map.of()));
        for(var imported:model.getImportSolutions()){
            if(imported.getDependency()!=null)result.putAll(dependencyInputs.getOrDefault(imported.getDependency().asString(),Map.of()));
            if(imported.getSolution()!=null)result.putAll(compilationInputs.getOrDefault(imported.getSolution().asString(),Map.of()));
        }
        return Collections.unmodifiableMap(result);
    }
    private final ThreadLocal<Deque<Set<String>>> inputCollectors=ThreadLocal.withInitial(ArrayDeque::new);
    void beginInputs(){inputCollectors.get().push(new LinkedHashSet<>());}
    Map<String,dev.hiconic.pocidade.model.api.InventoryPart> endInputs(){
        var stack=inputCollectors.get();var paths=stack.pop();if(stack.isEmpty())inputCollectors.remove();
        var result=new TreeMap<String,dev.hiconic.pocidade.model.api.InventoryPart>();
        for(String path:paths){var stamp=stamps.get(path);if(stamp!=null)result.put(path,stamp.clone(com.braintribe.model.generic.reflection.ConfigurableCloningContext.build().done()));}return Collections.unmodifiableMap(result);
    }
    private void trackInput(String path){for(var collector:inputCollectors.get())collector.add(path);}
    void rememberInputs(Map<String,dev.hiconic.pocidade.model.api.InventoryPart> inputs){
        inputs.forEach((path,original)->{
            trackInput(path);if(stamps.containsKey(path)&&files.containsKey(path))return;
            dev.hiconic.pocidade.model.api.InventoryPart stamp=original.clone(com.braintribe.model.generic.reflection.ConfigurableCloningContext.build().done());stamps.putIfAbsent(path,stamp);
            var data=lazyData(path,stamp);
            var value=Maybe.<ArtifactDataResolution>complete(data);files.putIfAbsent(path,value);observations.putIfAbsent(path,value);
        });
    }
    Maybe<com.braintribe.model.artifact.declared.DeclaredArtifact> declared(CompiledArtifactIdentification id,ResolutionModelCaches cache){
        var data=resolvePart(id,com.braintribe.devrock.mc.api.commons.PartIdentifications.pom,null);
        if(data.isUnsatisfied())return data.emptyCast();
        var stamp=stamps.get(base(id)+id.getVersion().asString()+"/"+id.getArtifactId()+"-"+id.getVersion().asString()+".pom");
        return cache.declared(data.get(),stamp);
    }
    String selectedPomHash(CompiledArtifactIdentification id){
        var stamp=stamps.get(base(id)+id.getVersion().asString()+"/"+id.getArtifactId()+"-"+id.getVersion().asString()+".pom");
        return stamp==null?null:stamp.getChecksums().get("sha256");
    }
    private ArtifactDataResolution lazyData(String path,dev.hiconic.pocidade.model.api.InventoryPart stamp){
        // Every stream open checks the selected revision and caller within the admitted scope.
        // Worker-local read contexts remain confined to this resolution, never to a shared model cache.
        var resource=Resource.createTransient(()->{
            var request=DownloadRepositoryFile.T.create();request.setRepositoryName(repository);request.setResolutionScope(resolutionScope);request.setPath(path);request.setFile(true);request.setFetch(false);request.setExpectedRevision(stamp.getRevision());
            return ((Resource)read(request)).openStream();
        });resource.setFileSize(stamp.getSize());
        var data=new BasicArtifactDataResolution(resource){
            @Override public Maybe<java.io.InputStream> openStream(){
                try{return Maybe.complete(resource.openStream());}
                catch(UnsatisfiedMaybeTunneling failure){return failure.getMaybe();}
                catch(Exception failure){return com.braintribe.gm.model.reason.essential.InternalError.from(failure,"Cannot open selected descriptor "+path).asMaybe();}
            }
        };data.setRepositoryId(repository);return data;
    }
    private volatile java.util.function.BiConsumer<String,Integer> progress=(path,count)->{};
    private final java.util.concurrent.atomic.AtomicInteger completedFiles=new java.util.concurrent.atomic.AtomicInteger();
    void observeFiles(java.util.function.BiConsumer<String,Integer> observer){progress=observer;}
    private Maybe<ArtifactDataResolution> file(String path) {
        try(var resolutionTrace=ResolutionTrace.phase("file.resolve",repository,path)){
        trackInput(path);
        if(importSource!=null)return files.computeIfAbsent(path,key->{try{progress.accept(key,completedFiles.get());byte[] bytes=importSource.descriptor(key);var resource=Resource.createTransient(()->new java.io.ByteArrayInputStream(bytes));resource.setFileSize((long)bytes.length);var data=new BasicArtifactDataResolution(resource);data.setRepositoryId(repository);return Maybe.complete(data);}catch(UnsatisfiedMaybeTunneling e){return e.getMaybe();}catch(Exception e){return com.braintribe.gm.model.reason.essential.InternalError.from(e,"Cannot read import descriptor "+key).asMaybe();}finally{progress.accept(key,completedFiles.incrementAndGet());}});
        var result=files.computeIfAbsent(path,key->{
            var absent=browser.resolutionModels().missing(resolutionScope,selectionBinding,selectionGeneration,key);
            if(absent!=null)return absent;
            progress.accept(key,completedFiles.get());
            try {
                var cached=browser.resolutionModels().selection(selectionBinding,selectionGeneration,key);
                if(cached!=null){stamps.put(key,cached);return Maybe.complete(lazyData(key,cached));}
                var inspect=dev.hiconic.pocidade.model.api.ListRepositoryPath.T.create();inspect.setRepositoryName(repository);inspect.setResolutionScope(resolutionScope);inspect.setPath(key);inspect.setFetch(true);inspect.setFile(true);inspect.setVerifyChecksum(definition&&key.endsWith(".pom"));
                var inventory=(dev.hiconic.pocidade.model.api.RepositoryInventory)read(inspect);
                var stamp=inventory.getFile();
                if(!stamp.getCanDownload())return Reasons.build(com.braintribe.gm.model.security.reason.Forbidden.T).text("Descriptor download is not permitted").toMaybe();
                browser.resolutionModels().rememberSelection(selectionBinding,selectionGeneration,stamp);
                stamps.put(key,stamp);return Maybe.complete(lazyData(key,stamp));
            }catch(UnsatisfiedMaybeTunneling e){return e.getMaybe();}
            catch(IllegalArgumentException e){return Reasons.build(InvalidArgument.T).text(e.getMessage()).toMaybe();}
            finally{progress.accept(key,completedFiles.incrementAndGet());}
        });
        observations.put(path,result);
        if(result.isUnsatisfied()){
            if(ResolutionModelCaches.definitiveAbsence(result))browser.resolutionModels().rememberMissing(resolutionScope,selectionBinding,selectionGeneration,path,result);
            else files.remove(path,result);
            // Do not expose cache-owned mutable Reasons to callers.
            return result.whyUnsatisfied().<com.braintribe.gm.model.reason.Reason>clone(com.braintribe.model.generic.reflection.ConfigurableCloningContext.build().done()).asMaybe();
        }
        return result;
        }
}
    Map<String,Maybe<ArtifactDataResolution>> accessedFiles(){var result=new TreeMap<>(observations);result.putAll(files);return result;}
    private String base(ArtifactIdentification id){return id.getGroupId().replace('.','/')+"/"+id.getArtifactId()+"/";}
    @Override public Maybe<ArtifactDataResolution> resolvePart(CompiledArtifactIdentification id,PartIdentification part,Version override) {
        if(!"pom".equals(part.getType()) || (part.getClassifier()!=null && !part.getClassifier().isEmpty()))
            return Reasons.build(UnsupportedOperation.T).text("Graph resolution reads POMs only").toMaybe();
        String version=id.getVersion().asString();String resolved=override==null?version:override.asString();
        return file(base(id)+version+"/"+id.getArtifactId()+"-"+resolved+".pom");
    }
    @Override public Maybe<ArtifactDataResolution> resolveMetadata(ArtifactIdentification id){return file(base(id)+"maven-metadata.xml");}
    @Override public Maybe<ArtifactDataResolution> resolveMetadata(CompiledArtifactIdentification id){return file(base(id)+id.getVersion().asString()+"/maven-metadata.xml");}
    @Override public List<VersionInfo> getVersions(ArtifactIdentification id){return getVersionsReasoned(id).get();}
    @Override public Maybe<List<VersionInfo>> getVersionsReasoned(ArtifactIdentification id) {
        var data=resolveMetadata(id);if(data.isUnsatisfied())return data.whyUnsatisfied().asMaybe();
        var stamp=stamps.get(base(id)+"maven-metadata.xml");
        var parsed=browser.resolutionModels().metadata(data.get(),stamp==null?null:stamp.getChecksums().get("sha256"));
        if(parsed.isUnsatisfied())return parsed.emptyCast();
        List<VersionInfo> versions=new ArrayList<>();var metadata=parsed.get();
        if(metadata.getVersioning()!=null)for(var version:metadata.getVersioning().getVersions())versions.add(new BasicVersionInfo(version,List.of(repository)));
        return Maybe.complete(versions);
    }

    @Override public Maybe<List<PartReflection>> getPartsOfReasoned(CompiledArtifactIdentification id){return Reasons.build(UnsupportedOperation.T).text("Part discovery is outside graph resolution").toMaybe();}
    @Override public Maybe<ArtifactDataResolution> getPartOverview(CompiledArtifactIdentification id){return Reasons.build(UnsupportedOperation.T).text("Part discovery is outside graph resolution").toMaybe();}
}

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
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.function.Supplier;
import java.util.concurrent.atomic.AtomicLong;
import com.github.benmanes.caffeine.cache.*;
import com.braintribe.artifact.declared.marshaller.DeclaredArtifactMarshaller;
import com.braintribe.devrock.mc.api.resolver.ArtifactDataResolution;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.ParseError;
import com.braintribe.model.artifact.compiled.*;
import com.braintribe.model.artifact.declared.DeclaredArtifact;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.ConfigurableCloningContext;
import com.braintribe.model.resource.Resource;
import dev.hiconic.pocidade.model.api.InventoryPart;
import dev.hiconic.pocidade.model.api.RepositoryInventory;
import com.braintribe.model.artifact.maven.meta.MavenMetaData;
import com.braintribe.marshaller.artifact.maven.metadata.DeclaredMavenMetaDataMarshaller;

/** Browser-lifetime parent cache for content; scope/generation-owned caches for interpretations.
 * Document/model entries contain only successful values, never sessions or stream providers.
 * Confirmed absence is retained separately with explicit scope, policy and generation binding.
 */
final class ResolutionModelCaches {
    private final Cache<String,DeclaredArtifact> declared=Caffeine.newBuilder().maximumSize(10000).build();
    // Physical ownership is separate from content: composites/views never own another POM copy.
    private record PhysicalPart(String repository,String path) {}
    private record ContentReference(String revision,String hash,InventoryPart stamp) {}
    private record SelectionKey(String policyBinding,String path) {}
    private record Selection(PhysicalPart part,String revision,long generation) {}
    private final Cache<SelectionKey,Selection> selections=Caffeine.newBuilder().maximumSize(20000).build();
    private final Cache<PhysicalPart,ContentReference> declaredAddresses=Caffeine.newBuilder().maximumSize(20000).build();
    private final Cache<String,MavenMetaData> metadata=Caffeine.newBuilder().maximumWeight(100000)
        .weigher((String hash,MavenMetaData value)->1+(value.getVersioning()==null?0:value.getVersioning().getVersions().size())).build();
    private record MissingKey(String scope,String policyBinding,long generation,String path) {}
    // Absence is an interpretation, never a content-addressed document. Only exact, cause-free
    // NotFound results are admitted; repository/security/transport errors are not absence.
    private final Cache<MissingKey,com.braintribe.gm.model.reason.Reason> missing=Caffeine.newBuilder().maximumSize(20000).expireAfterWrite(Duration.ofMinutes(5)).build();
    static boolean definitiveAbsence(Maybe<?> result){
        return result.isUnsatisfied()&&result.whyUnsatisfied().entityType().equals(com.braintribe.gm.model.reason.essential.NotFound.T)&&result.whyUnsatisfied().getReasons().isEmpty();
    }
    Maybe<ArtifactDataResolution> missing(String scope,String binding,long generation,String path){
        if(scope==null||binding==null)return null;
        var reason=missing.getIfPresent(new MissingKey(scope,binding,generation,path));
        return reason==null?null:reason.<com.braintribe.gm.model.reason.Reason>clone(ConfigurableCloningContext.build().done()).asMaybe();
    }
    void rememberMissing(String scope,String binding,long generation,String path,Maybe<?> result){
        if(scope!=null&&binding!=null&&definitiveAbsence(result))missing.put(new MissingKey(scope,binding,generation,path),result.whyUnsatisfied().clone(ConfigurableCloningContext.build().done()));
    }
    private record Key(String scope,long generation,String identification) {}
    private final AtomicLong inventoryEpoch=new AtomicLong();
    private final Cache<Key,RepositoryInventory> inventories=Caffeine.newBuilder().maximumWeight(100000)
        .weigher((Key key,RepositoryInventory inventory)->1+inventory.getEntries().size()).expireAfterAccess(Duration.ofMinutes(5)).build();
    final AtomicLong inventoryHits=new AtomicLong();
    RepositoryInventory inventory(String scope,long generation,String identification,Supplier<RepositoryInventory> work){
        var key=new Key(scope,generation,identification);var hit=inventories.getIfPresent(key);
        if(hit!=null){inventoryHits.incrementAndGet();return detached(hit);}
        long before=inventoryEpoch.get();var result=work.get();
        // Only completed, successful coordinate inventories. Exceptions/Reasons are not inventory entries.
        if(result.getDirectory()&&!result.getHasMore()){
            var snapshot=detached(result);inventories.put(key,snapshot);
            if(inventoryEpoch.get()!=before)inventories.asMap().remove(key,snapshot);
        }
        return result;
    }
    private record Entry<T>(T model,Map<String,InventoryPart> inputs) {}
    private final Cache<Key,Entry<CompiledArtifact>> compiled=Caffeine.newBuilder().maximumWeight(100000).weigher((Key key,Entry<CompiledArtifact> entry)->1+entry.inputs().size()).expireAfterAccess(Duration.ofMinutes(5)).build();
    private final Cache<Key,Entry<CompiledArtifactIdentification>> dependencies=Caffeine.newBuilder().maximumSize(20000).expireAfterAccess(Duration.ofMinutes(5)).build();
    final AtomicLong parses=new AtomicLong(),metadataParses=new AtomicLong(),selectionHits=new AtomicLong(),compiledHits=new AtomicLong(),dependencyHits=new AtomicLong();

    long declaredAddressCount(){declaredAddresses.cleanUp();return declaredAddresses.estimatedSize();}
    private PhysicalPart physicalPart(InventoryPart stamp){
        if(stamp==null||stamp.getMetadata()||stamp.getPart()==null||stamp.getPart().getArtifact()==null)return null;
        String owner=stamp.getPart().getArtifact().getRepositoryName();return owner==null?null:new PhysicalPart(owner,stamp.getPath());
    }
    private ContentReference rememberPhysical(InventoryPart stamp){
        var part=physicalPart(stamp);String hash=stamp==null?null:strongHash(stamp.getChecksums().get("sha256"));
        if(part==null||hash==null)return null;
        var known=declaredAddresses.getIfPresent(part);
        if(known!=null&&Objects.equals(known.revision(),stamp.getRevision())&&known.hash().equals(hash))return known;
        InventoryPart copy=stamp.clone(ConfigurableCloningContext.build().done());
        // These flags belong to the entry-point policy, not physical content. The selection
        // reference below is proof of download permission for its validated policy binding.
        copy.setPubliclyDownloadable(false);copy.setCanDownload(true);
        var selected=new ContentReference(stamp.getRevision(),hash,copy);declaredAddresses.put(part,selected);return selected;
    }
    void rememberSelection(String binding,long generation,InventoryPart stamp){
        if(binding==null||!stamp.getImmutable()||!stamp.getCanDownload()||stamp.getMetadata()||!stamp.getPath().endsWith(".pom"))return;
        var content=rememberPhysical(stamp);if(content!=null)selections.put(new SelectionKey(binding,stamp.getPath()),new Selection(physicalPart(stamp),content.revision(),generation));
    }
    InventoryPart selection(String binding,long generation,String path){
        if(binding==null||!path.endsWith(".pom"))return null;
        var hit=selections.getIfPresent(new SelectionKey(binding,path));if(hit==null||hit.generation()!=generation)return null;
        var content=declaredAddresses.getIfPresent(hit.part());if(content==null||!Objects.equals(content.revision(),hit.revision()))return null;
        selectionHits.incrementAndGet();return content.stamp().clone(ConfigurableCloningContext.build().done());
    }
    Maybe<DeclaredArtifact> declared(ArtifactDataResolution data,InventoryPart stamp){
        // Either current inventory or a validated policy+generation selection precedes lookup.
        var selected=rememberPhysical(stamp);
        return declared(data,selected==null?stamp==null?null:stamp.getChecksums().get("sha256"):selected.hash());
    }
    Maybe<DeclaredArtifact> declared(ArtifactDataResolution data,String sha256) {
        var result=document(declared,data,sha256,stream->new DeclaredArtifactMarshaller().unmarshallReasoned(stream),parses,"POM");
        if(result.isUnsatisfied())return result;
        result.get().setResource(data.getResource());return result;
    }
    Maybe<MavenMetaData> metadata(ArtifactDataResolution data,String sha256){
        return document(metadata,data,sha256,stream->Maybe.complete((MavenMetaData)new DeclaredMavenMetaDataMarshaller().unmarshall(stream)),metadataParses,"Maven metadata");
    }
    private interface Parser<T>{Maybe<?> parse(InputStream input)throws Exception;}
    private static String strongHash(String hash){return hash!=null&&hash.matches("[a-fA-F0-9]{64}")?hash.toLowerCase(Locale.ROOT):null;}
    private <T extends GenericEntity>Maybe<T> document(Cache<String,T> cache,ArtifactDataResolution data,String sha256,Parser<T> parser,AtomicLong parses,String kind){
        String hash=strongHash(sha256);T model=hash==null?null:cache.getIfPresent(hash);
        if(model==null){
            var opened=data.openStream();if(opened.isUnsatisfied())return opened.emptyCast();
            try(var stream=new DigestInputStream(new BufferedInputStream(opened.get(),65536),MessageDigest.getInstance("SHA-256"))){
                parses.incrementAndGet();
                var parsed=parser.parse(new FilterInputStream(stream){@Override public void close(){/* Outer owner drains, hashes and closes. */}});
                if(parsed.isUnsatisfied())return parsed.emptyCast();
                byte[] buffer=new byte[65536];while(stream.read(buffer)!=-1){}
                String actual=HexFormat.of().formatHex(stream.getMessageDigest().digest());
                if(hash!=null&&!hash.equals(actual))return Reasons.build(ParseError.T).text(kind+" content differs from its selected SHA-256").toMaybe();
                @SuppressWarnings("unchecked") T decoded=(T)parsed.get();
                model=detached(decoded);
                hash=actual;
            }catch(Exception e){return Reasons.build(ParseError.T).text("Cannot parse selected "+kind).cause(com.braintribe.gm.model.reason.essential.InternalError.from(e)).toMaybe();}
            // Publish only after parsing, full-stream hashing AND successful stream closure.
            var previous=cache.asMap().putIfAbsent(hash,model);if(previous!=null)model=previous;
        }
        return Maybe.complete(model.clone(ConfigurableCloningContext.build().done()));
    }
    Maybe<CompiledArtifact> compiled(String scope,long generation,CompiledArtifactIdentification id,PocidadeArtifactDataResolver backend,Supplier<Maybe<CompiledArtifact>> work){
        var key=new Key(scope,generation,id.asString());var hit=compiled.getIfPresent(key);
        if(hit!=null){compiledHits.incrementAndGet();backend.rememberInputs(hit.inputs());backend.rememberCompilation(id.asString(),hit.inputs());return Maybe.complete(hit.model().clone(ConfigurableCloningContext.build().done()));}
        backend.beginInputs();Maybe<CompiledArtifact> result;Map<String,InventoryPart> inputs;
        try{result=work.get();}finally{inputs=backend.endInputs();}
        if(result.isSatisfied()&&!result.get().getInvalid()&&result.get().getDependencyManagementFailure()==null){
            // Recover provenance when mc reuses a parent/BOM or its range selection from its
            // operation cache. Do not retain unrelated reads from other branches/terminals.
            inputs=backend.compilationInputs(result.get(),inputs);
            backend.rememberCompilation(id.asString(),inputs);
            compiled.put(key,new Entry<>(compiledSnapshot(result.get(),backend),inputs));
        }
        return result;
    }
    Maybe<CompiledArtifactIdentification> dependency(String scope,long generation,CompiledDependencyIdentification id,PocidadeArtifactDataResolver backend,Supplier<Maybe<CompiledArtifactIdentification>> work){
        var key=new Key(scope,generation,id.asString());var hit=dependencies.getIfPresent(key);
        if(hit!=null){dependencyHits.incrementAndGet();backend.rememberInputs(hit.inputs());backend.rememberDependency(id.asString(),hit.inputs());return Maybe.complete(hit.model().clone(ConfigurableCloningContext.build().done()));}
        backend.beginInputs();Maybe<CompiledArtifactIdentification> result;Map<String,InventoryPart> inputs;
        try{result=work.get();}finally{inputs=backend.endInputs();}
        if(result.isSatisfied()){backend.rememberDependency(id.asString(),inputs);dependencies.put(key,new Entry<>(detached(result.get()),inputs));}
        return result;
    }
    private CompiledArtifact compiledSnapshot(CompiledArtifact model,PocidadeArtifactDataResolver backend){
        CompiledArtifact snapshot=detached(model);
        var pending=new ArrayDeque<CompiledArtifact>();pending.add(snapshot);
        var seen=Collections.newSetFromMap(new IdentityHashMap<CompiledArtifact,Boolean>());
        while(!pending.isEmpty()){
            var artifact=pending.removeFirst();if(!seen.add(artifact))continue;
            String hash=strongHash(backend.selectedPomHash(artifact));
            var original=hash==null?null:declared.getIfPresent(hash);
            // Internal snapshots are immutable. Share the original POM instead of retaining
            // a deep copy per compiled scope. Callers still receive independent deep clones.
            if(original!=null)artifact.setOrigin(original);
            if(artifact.getParentSolution()!=null&&artifact.getParentSolution().getSolution()!=null)pending.add(artifact.getParentSolution().getSolution());
            for(var imported:artifact.getImportSolutions())if(imported.getSolution()!=null)pending.add(imported.getSolution());
        }
        return snapshot;
    }
    void invalidate(boolean documents){inventoryEpoch.incrementAndGet();inventories.invalidateAll();missing.invalidateAll();selections.invalidateAll();declaredAddresses.invalidateAll();compiled.invalidateAll();dependencies.invalidateAll();if(documents){declared.invalidateAll();metadata.invalidateAll();}}
    private static <T extends GenericEntity>T detached(T model){
        return model.clone(ConfigurableCloningContext.build().withCanTransferPropertyTest((type,property,origin,clone,ai)->!(property.get(origin) instanceof Resource)).done());
    }
}

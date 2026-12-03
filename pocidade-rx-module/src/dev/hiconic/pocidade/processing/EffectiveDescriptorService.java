// Licensed under the Apache License, Version 2.0.
package dev.hiconic.pocidade.processing;

import java.io.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import com.braintribe.devrock.effective.*;
import com.braintribe.devrock.model.artifact.effective.EffectiveArtifact;
import com.braintribe.model.artifact.compiled.CompiledArtifact;
import dev.hiconic.pocidade.model.api.*;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.ParseError;
import com.braintribe.model.generic.reflection.ConfigurableCloningContext;
import com.braintribe.model.resource.Resource;
import com.github.benmanes.caffeine.cache.*;

/** Model content is shared; address bindings are policy/generation/scope owned. Rendered bytes are expendable. */
final class EffectiveDescriptorService {
    static final String CLASSIFIER="artifact", TYPE="yaml";
    static String file(String artifact,String version){return artifact+"-"+version+"-artifact.yaml";}
    static boolean matches(MavenPath path){return path.artifact()!=null && path.version()!=null && file(path.artifact(),path.version()).equals(path.file());}
    static boolean descriptor(InventoryPart part){return CLASSIFIER.equals(part.getClassifier())&&TYPE.equals(part.getType())&&part.getGenerated();}
    private record Descriptor(EffectiveArtifact model,String fingerprint) {}
    private record Content(byte[] bytes,String sha256) {}
    private record Key(String binding,long generation,long epoch,String scope,String identification) {}
    private record Binding(String fingerprint,boolean immutable,Map<String,InventoryPart> inputs) {}
    private record Input(String path,String owner,String revision,String sha256) {}
    private record Inputs(String identification,List<Input> values) {}
    final AtomicLong projections=new AtomicLong(),modelHits=new AtomicLong(),serializations=new AtomicLong();
    private final ArtifactBrowser browser;
    private final Cache<String,Descriptor> models=Caffeine.newBuilder().maximumWeight(100000)
        .weigher((String key,Descriptor value)->1+value.model().getDependencies().size()+value.model().getManagedDependencies().size()).build();
    // A fresh compilation still selects ranges and checks permissions. Identical, verified
    // input documents may then reuse a projection across scopes, even for ranged parents.
    private final Cache<Inputs,String> byInputs=Caffeine.newBuilder().maximumWeight(200000)
        .weigher((Inputs key,String value)->1+key.values().size()).build();
    private final AtomicLong epoch=new AtomicLong();
    private final Cache<Key,Binding> addresses=Caffeine.newBuilder().maximumWeight(200000)
        .weigher((Key key,Binding value)->1+value.inputs().size()).build();
    private final Cache<String,Content> content=Caffeine.newBuilder().maximumWeight(32*1024*1024)
        .weigher((String key,Content value)->value.bytes().length+256).build();
    private final Object[] locks=java.util.stream.IntStream.range(0,64).mapToObj(i->new Object()).toArray();

    final class Projection {
        private final Descriptor descriptor;
        private final boolean immutable;
        Projection(Descriptor descriptor,boolean immutable){this.descriptor=descriptor;this.immutable=immutable;}
        String fingerprint(){return descriptor.fingerprint();}
        boolean immutable(){return immutable;}
        EffectiveArtifact model(){return descriptor.model().clone(ConfigurableCloningContext.build().done());}
        CompiledArtifact compiled(){return EffectiveArtifacts.compiled(model());}
        private Content rendered(){return content.get(fingerprint(),key->{
            serializations.incrementAndGet();byte[] bytes=EffectiveArtifactYaml.write(descriptor.model());
            try{return new Content(bytes,HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));}
            catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
        });}
        byte[] bytes(){return rendered().bytes();}
        String sha256(){return rendered().sha256();}
        Resource resource(){var bytes=bytes();var r=Resource.createTransient(()->new ByteArrayInputStream(bytes));r.setName("artifact.yaml");r.setMimeType("application/yaml");r.setFileSize((long)bytes.length);return r;}
    }
    EffectiveDescriptorService(ArtifactBrowser browser){this.browser=browser;}
    private Key key(String repository,String group,String artifact,String version,String token,ArtifactBrowser.Scope scope){
        var freshness=browser.freshness();String binding=freshness.descriptorBinding(scope,token,repository);
        return new Key(binding,freshness.watermark(),epoch.get(),token==null?"$implicit":freshness.modelScope(token,repository),group+":"+artifact+"#"+version);
    }
    private static Key stable(Key key){return new Key(key.binding(),key.generation(),key.epoch(),"$stable",key.identification());}
    private Projection hit(Key key,String repository,String token,Set<String> roles){
        var binding=addresses.getIfPresent(stable(key));
        if(binding==null)binding=addresses.getIfPresent(key);
        if(binding==null)return null;
        var descriptor=models.getIfPresent(binding.fingerprint());if(descriptor==null)return null;
        // An implicit request must still perform the ordinary mutable-input freshness checks.
        // This never extends metadata TTL and does not reparse/recompile unchanged content.
        if(token==null&&!binding.immutable()&&!unchanged(repository,roles,binding.inputs()))return null;
        modelHits.incrementAndGet();return new Projection(descriptor,binding.immutable());
    }
    private boolean unchanged(String repository,Set<String> roles,Map<String,InventoryPart> inputs){
        if(inputs.isEmpty())return false;
        var reads=browser.readBatch(repository,null,roles);
        for(var entry:inputs.entrySet()){
            var previous=entry.getValue();if(previous.getImmutable()&&!previous.getMetadata())continue;
            var query=ListRepositoryPath.T.create();query.setRepositoryName(repository);query.setPath(entry.getKey());query.setFile(true);query.setFetch(true);
            var current=((RepositoryInventory)reads.browse(query)).getFile();
            if(!current.getCanDownload()||!Objects.equals(current.getRevision(),previous.getRevision())||!Objects.equals(current.getChecksums(),previous.getChecksums()))return false;
        }
        return true;
    }
    Maybe<Projection> get(String repository,String group,String artifact,String version,String token,ArtifactBrowser.Scope scope){
        try {
            var key=key(repository,group,artifact,version,token,scope);
            synchronized(locks[Math.floorMod(key.hashCode(),locks.length)]){
                var hit=hit(key,repository,token,scope.roles);if(hit!=null)return Maybe.complete(hit);
                PocidadeArtifactDataResolver[] backend={null};
                var compiled=new ArtifactResolutionService(browser).compile(repository,group,artifact,version,token,scope.roles,value->backend[0]=value);
                if(compiled.isUnsatisfied())return compiled.emptyCast();
                var inputs=backend[0].descriptorStamps();
                return Maybe.complete(remember(key,compiled.get(),inputs));
            }
        }catch(ReasonException e){return e.getReason().asMaybe();}
        catch(UnsatisfiedMaybeTunneling e){return e.getMaybe();}
        catch(Exception e){return Reasons.build(ParseError.T).text("Cannot produce an effective artifact descriptor").cause(com.braintribe.gm.model.reason.essential.InternalError.from(e)).toMaybe();}
    }
    Projection remember(String repository,String token,ArtifactBrowser.Scope scope,CompiledArtifact compiled,Map<String,InventoryPart> inputs){
        return remember(key(repository,compiled.getGroupId(),compiled.getArtifactId(),compiled.getVersion().asString(),token,scope),compiled,inputs);
    }
    private Projection remember(Key key,CompiledArtifact compiled,Map<String,InventoryPart> inputs){
        var known=addresses.getIfPresent(stable(key));if(known==null)known=addresses.getIfPresent(key);
        // Prepare already compiled this model. Same proof + same inputs permits reusing its projection.
        if(known!=null&&sameInputs(known.inputs(),inputs)){
            var model=models.getIfPresent(known.fingerprint());if(model!=null){modelHits.incrementAndGet();return new Projection(model,known.immutable());}
        }
        var proof=!compiled.getInvalid()&&compiled.getDependencyManagementFailure()==null?inputKey(key.identification(),inputs):null;
        String fingerprint=proof==null?null:byInputs.get(proof,ignored->project(compiled).fingerprint());
        var shared=fingerprint==null?null:models.getIfPresent(fingerprint);
        if(shared!=null)modelHits.incrementAndGet();
        var result=shared==null?project(compiled):new Projection(shared,EffectiveArtifacts.hasStableCompilationInputs(compiled));
        var snapshot=new TreeMap<String,InventoryPart>();inputs.forEach((path,stamp)->snapshot.put(path,stamp.clone(ConfigurableCloningContext.build().done())));
        // Failed compilations and incomplete provenance are never address-cache entries.
        if(!compiled.getInvalid()&&compiled.getDependencyManagementFailure()==null&&!snapshot.isEmpty())
            addresses.put(result.immutable()?stable(key):key,new Binding(result.fingerprint(),result.immutable(),Collections.unmodifiableMap(snapshot)));
        return result;
    }
    private static Inputs inputKey(String identification,Map<String,InventoryPart> inputs){
        if(inputs.isEmpty())return null;
        var values=new ArrayList<Input>();
        for(var entry:new TreeMap<>(inputs).entrySet()){
            var stamp=entry.getValue();String hash=stamp.getChecksums().get("sha256");
            if(!stamp.getCanDownload()||hash==null||!hash.matches("[a-fA-F0-9]{64}")||stamp.getPart()==null||stamp.getPart().getArtifact()==null)return null;
            values.add(new Input(entry.getKey(),stamp.getPart().getArtifact().getRepositoryName(),stamp.getRevision(),hash.toLowerCase(Locale.ROOT)));
        }
        return new Inputs(identification,List.copyOf(values));
    }
    private static boolean sameInputs(Map<String,InventoryPart> a,Map<String,InventoryPart> b){
        if(a.isEmpty()||!a.keySet().equals(b.keySet()))return false;
        return a.entrySet().stream().allMatch(e->{var other=b.get(e.getKey());return Objects.equals(e.getValue().getRevision(),other.getRevision())&&Objects.equals(e.getValue().getChecksums(),other.getChecksums());});
    }
    Projection project(CompiledArtifact compiled){
        projections.incrementAndGet();var model=EffectiveArtifacts.from(compiled);String fingerprint=EffectiveArtifactFingerprint.of(model);
        var descriptor=models.get(fingerprint,key->new Descriptor(model,key));
        return new Projection(descriptor,EffectiveArtifacts.hasStableCompilationInputs(compiled));
    }
    void invalidate(boolean documents){epoch.incrementAndGet();addresses.invalidateAll();if(documents){byInputs.invalidateAll();models.invalidateAll();content.invalidateAll();}}
    void discardRendered(){content.invalidateAll();}
}

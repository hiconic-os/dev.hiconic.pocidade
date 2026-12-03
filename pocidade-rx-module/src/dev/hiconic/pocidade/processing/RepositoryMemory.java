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
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;
import com.github.benmanes.caffeine.cache.*;
import com.braintribe.gm.model.reason.essential.InternalError;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.ConfigurableCloningContext;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.configuration.*;

/** Replica-local physical read models. No payloads, sessions, caller roles or composite namespaces.
 * Writers always use ordinary managed sessions. Cache fills never run under a cache mapping lock.
 */
public final class RepositoryMemory implements AutoCloseable {
    private record Owner(Object id,String name,long revision){}
    private record Key(Owner owner,String kind,String group,String artifact,String version){}
    private record CoordinateKey(String group,String artifact){}
    private record NamedCoordinateKey(String group,String artifact,String version){}
    static final class Data {
        private final List<Artifact> artifacts;private final List<Part> parts;
        private volatile Map<CoordinateKey,List<Artifact>> coordinateIndex;
        private volatile Set<NamedCoordinateKey> namedCoordinates;
        Data(List<Artifact> artifacts,List<Part> parts){this.artifacts=artifacts;this.parts=parts;}
        List<Artifact> artifacts(){return artifacts;}List<Part> parts(){return parts;}
        boolean containsNamed(String group,String artifact,String version){
            var index=namedCoordinates;
            if(index==null)synchronized(this){index=namedCoordinates;if(index==null){var keys=new HashSet<NamedCoordinateKey>();for(var p:parts)if(p instanceof NamedPart n)keys.add(new NamedCoordinateKey(n.getGroupId(),n.getArtifactId(),n.getVersion()));namedCoordinates=index=Set.copyOf(keys);}}
            return index.contains(new NamedCoordinateKey(group,artifact,version));
        }
        List<Artifact> coordinates(String group,String artifact){
            var index=coordinateIndex;
            if(index==null)synchronized(this){index=coordinateIndex;if(index==null){var mutable=new HashMap<CoordinateKey,List<Artifact>>();for(var a:artifacts)mutable.computeIfAbsent(new CoordinateKey(a.getGroupId(),a.getArtifactId()),ignored->new ArrayList<>()).add(a);var frozen=new HashMap<CoordinateKey,List<Artifact>>();mutable.forEach((key,values)->frozen.put(key,List.copyOf(values)));coordinateIndex=index=Map.copyOf(frozen);}}
            return index.getOrDefault(new CoordinateKey(group,artifact),List.of());
        }
    }
    private record SeqKey(String owner,String group,String artifact,String version){}
    private record SeqValue(long epoch,long value){}
    private final Supplier<PersistenceGmSession> sessions;
    private final Supplier<RepositoryGraphLoader> graphs;
    private final PocidadeConfiguration config;
    private final Cache<Key,Data> rows;
    private final Cache<SeqKey,SeqValue> sequences=Caffeine.newBuilder().maximumSize(20000).build();
    private final ConcurrentMap<String,Owner> owners=new ConcurrentHashMap<>();
    private final ConcurrentMap<Owner,List<Artifact>> complete=new ConcurrentHashMap<>();
    private final AtomicLong epoch=new AtomicLong(),hits=new AtomicLong(),misses=new AtomicLong(),processed=new AtomicLong(),total=new AtomicLong();
    private final Object journalLock=new Object();private long cursor=-1;private String journalEpoch;
    private volatile String phase="onDemand";private volatile boolean warming,capacityLimited,closed;
    private volatile com.braintribe.gm.model.reason.Reason failure;
    private volatile Consumer<Part> documentWarmer=part->{};
    private final ExecutorService warmup=Executors.newSingleThreadExecutor(task->{var t=new Thread(task,"pocidade-memory-warmup");t.setDaemon(true);return t;});
    public RepositoryMemory(Supplier<PersistenceGmSession> sessions,Supplier<RepositoryGraphLoader> graphs,PocidadeConfiguration config){
        this.sessions=sessions;this.graphs=graphs;this.config=config;
        if(config.getRepositoryMemoryMaxEntries()<1||config.getRepositoryWarmupBatchSize()<1||config.getRepositoryWarmupBatchSize()>10000)throw new IllegalArgumentException("Invalid repository memory capacity/batch size");
        rows=Caffeine.newBuilder().maximumWeight(config.getRepositoryMemoryMaxEntries()).weigher((Key key,Data value)->Math.max(1,value.artifacts().size()+value.parts().size()))
            .recordStats().removalListener((Key key,Data value,RemovalCause cause)->{if(key!=null&&cause.wasEvicted())complete.remove(key.owner());}).build();
    }
    public boolean enabled(){return config.getRepositoryWarmupMode()!=RepositoryWarmupMode.disabled;}
    void setDocumentWarmer(Consumer<Part> warmer){documentWarmer=warmer;}
    private Owner owner(Repository repository){
        var key=new Owner(repository.getId(),repository.getName(),repository.getRevision());
        owners.compute(key.name(),(name,known)->known==null||known.revision()<=key.revision()?key:known);return key;
    }
    private Repository identity(Repository source){
        Repository target=(Repository)source.entityType().create();target.setId(source.getId());target.setName(source.getName());target.setRevision(source.getRevision());target.setFormat(source.getFormat());target.setUseFileCache(source.getUseFileCache());
        target.setNature((RepositoryNature)RepositoryNatures.get(source).entityType().create());return target;
    }
    private Data copy(Data data,Repository repository){
        var context=ConfigurableCloningContext.build().withCanTransferPropertyTest((t,p,origin,clone,ai)->!(p.get(origin) instanceof Repository)).done();
        var stub=identity(repository);var byId=new HashMap<Object,Artifact>();var artifacts=new ArrayList<Artifact>();
        for(var original:data.artifacts()){Artifact a=original.clone(context);a.setRepository(stub);byId.put(a.getId(),a);artifacts.add(a);}
        var parts=new ArrayList<Part>();
        for(var original:data.parts()){
            Part part=original.clone(context);
            if(original.getArtifact()!=null){var a=byId.get(original.getArtifact().getId());if(a==null){a=original.getArtifact().clone(context);a.setRepository(stub);byId.put(a.getId(),a);}part.setArtifact(a);}
            if(part instanceof NamedPart named)named.setRepository(stub);parts.add(part);
        }
        return new Data(List.copyOf(artifacts),List.copyOf(parts));
    }
    private void hydrateArtifacts(PersistenceGmSession session,List<Artifact> artifacts){
        var loader=graphs.get();
        if(loader!=null)loader.artifacts(session,artifacts);
        else for(var artifact:artifacts)artifact.getReleaseMarkers().size();
    }
    private List<Part> hydrate(PersistenceGmSession session,List<Part> parts){
        var loader=graphs.get();if(loader!=null)return loader.parts(session,parts);
        // Standalone clients without a graph adapter still freeze complete descriptor values.
        for(var part:parts)for(var property:part.entityType().getProperties()){
            Object value=property.get(part);if(value instanceof Map<?,?> map)map.size();else if(value instanceof Collection<?> values)values.size();
            if(value instanceof com.braintribe.model.resource.source.ResourceSource source)for(var p:source.entityType().getProperties())p.get(source);
        }
        return parts;
    }
    private Data read(Key key,Repository repository,Supplier<Data> loader){
        var found=rows.getIfPresent(key);if(found!=null){hits.incrementAndGet();return copy(found,repository);}
        misses.incrementAndGet();long before=epoch.get();Data loaded=copy(loader.get(),repository);
        rows.put(key,loaded);if(epoch.get()!=before)rows.asMap().remove(key,loaded);
        return copy(loaded,repository);
    }
    Data artifact(Repository repository,String group,String artifact,String version){
        return read(new Key(owner(repository),"artifact",group,artifact,version),repository,()->{
            var session=sessions.get();Artifact a=(graphs.get()==null?session.query():session.queryDetached()).entities(EntityQueryBuilder.from(Artifact.T).where().conjunction().property("repository.id").eq(repository.getId()).property("groupId").eq(group).property("artifactId").eq(artifact).property("version").eq(version).close().done()).first();
            if(a==null)return new Data(List.of(),List.of());
            hydrateArtifacts(session,List.of(a));
            List<Part> parts=(graphs.get()==null?session.query():session.queryDetached()).entities(EntityQueryBuilder.from(Part.T).where().property("artifact.id").eq(a.getId()).done()).list();
            return new Data(List.of(a),hydrate(session,parts));
        });
    }
    List<Artifact> versions(Repository repository,String group,String artifact){
        return read(new Key(owner(repository),"versions",group,artifact,null),repository,()->{
            var session=sessions.get();List<Artifact> values=(graphs.get()==null?session.query():session.queryDetached()).entities(EntityQueryBuilder.from(Artifact.T).where().conjunction().property("repository.id").eq(repository.getId()).property("groupId").eq(group).property("artifactId").eq(artifact).close().done()).list();
            hydrateArtifacts(session,values);return new Data(values,List.of());
        }).artifacts();
    }
    List<NamedPart> named(Repository repository,String group,String artifact,String version){
        var catalog=rows.getIfPresent(new Key(owner(repository),"browse-named","",null,null));
        // A complete physical name catalog can prove absence. Actual mutable metadata still uses its dedicated loader.
        if(catalog!=null&&!catalog.containsNamed(group,artifact,version)){hits.incrementAndGet();return List.of();}
        var data=read(new Key(owner(repository),"named",group,artifact,version),repository,()->{
            var session=sessions.get();List<Part> values=(graphs.get()==null?session.query():session.queryDetached()).entities(EntityQueryBuilder.from(NamedPart.T).where().conjunction().property("repository.id").eq(repository.getId()).property("groupId").eq(group).property("artifactId").eq(artifact).property("version").eq(version).close().done()).list();
            return new Data(List.of(),hydrate(session,values));
        });
        return data.parts().stream().map(p->(NamedPart)p).toList();
    }
    Part find(Repository owner,String path,MavenPath parsed){
        if(parsed.version()!=null){for(var part:artifact(owner,parsed.group(),parsed.artifact(),parsed.version()).parts())if(ArtifactBrowser.fileName(part).equals(parsed.file()))return part;}
        String[] pieces=path.split("/");int parents=pieces.length-1;
        for(int n=Math.max(1,parents-2);n<=parents;n++){
            String group=String.join(".",Arrays.copyOf(pieces,n)),artifact=n<parents?pieces[n]:null,version=n+1<parents?pieces[n+1]:null;
            for(var part:named(owner,group,artifact,version))if(part.getFileName().equals(parsed.file()))return part;
        }
        return null;
    }
    List<RepositoryMetadata> metadata(Repository owner,String path){
        var parsed=MavenPath.parse(path);String[] pieces=path.split("/");int parents=pieces.length-1;
        var result=new ArrayList<RepositoryMetadata>();
        for(int n=Math.max(1,parents-2);n<=parents;n++)for(var part:named(owner,String.join(".",Arrays.copyOf(pieces,n)),n<parents?pieces[n]:null,n+1<parents?pieces[n+1]:null))
            if(part instanceof RepositoryMetadata metadata&&part.getFileName().equals(parsed.file()))result.add(metadata);
        return result;
    }
    List<Artifact> all(Repository owner){var values=complete.get(owner(owner));return values==null?null:copy(new Data(values,List.of()),owner).artifacts();}
    /** Filter the frozen coordinate inventory before cloning; exact reads must not clone the entire repository. */
    List<Artifact> underPath(Repository owner,String path){
        var values=complete.get(owner(owner));if(values==null)return null;
        var selected=values.stream().filter(a->{
            String base=a.getGroupId().replace('.','/')+"/"+a.getArtifactId()+"/"+a.getVersion();
            return path.isEmpty()||base.equals(path)||base.startsWith(path+"/")||path.startsWith(base+"/");
        }).toList();
        return copy(new Data(selected,List.of()),owner).artifacts();
    }
    /** Physical coordinate catalog, never a cached visibility decision. Reuse a root catalog for narrower paths. */
    List<Artifact> browseCoordinates(Repository repository,String path){
        var warmed=underPath(repository,path);if(warmed!=null)return warmed;
        var root=rows.getIfPresent(new Key(owner(repository),"browse-coordinates","",null,null));
        if(root!=null){hits.incrementAndGet();var selected=root.artifacts().stream().filter(a->under(path,a.getGroupId().replace('.','/')+"/"+a.getArtifactId()+"/"+a.getVersion())).toList();return copy(new Data(selected,List.of()),repository).artifacts();}
        return read(new Key(owner(repository),"browse-coordinates",path,null,null),repository,()->{
            var result=new ArrayList<Artifact>();var session=sessions.get();Object last=null;
            while(true){
                var builder=new com.braintribe.model.processing.query.fluent.SelectQueryBuilder().from(Artifact.T,"a")
                    .select("a","id").select("a","groupId").select("a","artifactId").select("a","version").select("a","state").select("a","locallyPublished")
                    .where().conjunction().property("repository.id").eq(repository.getId());
                MavenPathCandidates.constrain(builder,path,false);if(last!=null)builder.property("id").gt(last);
                List<com.braintribe.model.record.ListRecord> values=session.queryDetached().select(builder.close().orderBy("id").paging(1000,0).done()).list();
                for(var value:values){var row=value.getValues();var a=Artifact.T.create();a.setId(row.get(0));a.setRepository(repository);a.setGroupId((String)row.get(1));a.setArtifactId((String)row.get(2));a.setVersion((String)row.get(3));a.setState((PublicationState)row.get(4));a.setLocallyPublished((Boolean)row.get(5));Artifact.T.getProperty(Artifact.releaseMarkers).setAbsenceInformation(a,com.braintribe.model.generic.GMF.absenceInformation());result.add(a);last=a.getId();}
                if(values.size()<1000)break;
            }
            return new Data(result,List.of());
        }).artifacts();
    }
    /** Only coordinate/state fields: reuse a covering browse projection instead of querying every GAV family again. */
    List<Artifact> coordinateVersions(Repository repository,String group,String artifact){
        var owner=owner(repository);Data catalog=rows.getIfPresent(new Key(owner,"browse-coordinates","",null,null));
        if(catalog==null){String prefix=group.replace('.','/')+"/"+artifact;while(!prefix.isEmpty()){catalog=rows.getIfPresent(new Key(owner,"browse-coordinates",prefix,null,null));if(catalog!=null)break;int slash=prefix.lastIndexOf('/');prefix=slash<0?"":prefix.substring(0,slash);}}
        if(catalog==null)return versions(repository,group,artifact);
        hits.incrementAndGet();return copy(new Data(catalog.coordinates(group,artifact),List.of()),repository).artifacts();
    }
    /** Named-part coordinates remain partial; the caller bulk-fetches only direct file details after filtering. */
    List<NamedPart> browseNamed(Repository repository,String path){
        var root=rows.getIfPresent(new Key(owner(repository),"browse-named","",null,null));
        if(root!=null){hits.incrementAndGet();var selected=root.parts().stream().filter(part->{var n=(NamedPart)part;String full=n.getGroupId().replace('.','/')+"/"+(n.getArtifactId()==null?"":n.getArtifactId()+"/")+(n.getVersion()==null?"":n.getVersion()+"/")+n.getFileName();return under(path,full);}).toList();return copy(new Data(List.of(),selected),repository).parts().stream().map(p->(NamedPart)p).toList();}
        return read(new Key(owner(repository),"browse-named",path,null,null),repository,()->{
            var result=new ArrayList<Part>();var session=sessions.get();Object last=null;
            while(true){var builder=EntityQueryBuilder.from(NamedPart.T).where().conjunction().property("repository.id").eq(repository.getId());MavenPathCandidates.constrain(builder,path,true);if(last!=null)builder.property("id").gt(last);
                List<Part> values=(graphs.get()==null?session.query():session.queryDetached()).entities(builder.close().orderBy("id").paging(200,0).done()).list();if(values.isEmpty())break;
                last=values.get(values.size()-1).getId();result.addAll(values);if(values.size()<200)break;
            }
            return new Data(List.of(),graphs.get()==null?hydrate(session,result):result);
        }).parts().stream().map(p->(NamedPart)p).toList();
    }
    private static boolean under(String path,String full){return path.isEmpty()||full.equals(path)||full.startsWith(path+"/")||path.startsWith(full+"/");}
    long externalSequence(String owner,String group,String artifact,String version,LongSupplier loader){
        long current=epoch.get();var key=new SeqKey(owner,group,artifact,version);var found=sequences.getIfPresent(key);
        if(found!=null&&found.epoch()==current)return found.value();long value=loader.getAsLong();sequences.put(key,new SeqValue(current,value));return value;
    }
    public void invalidate(List<RepositoryCacheNotice> notices){
        if(notices.stream().allMatch(RepositoryCacheNotice::getConfigurationOnly))return;epoch.incrementAndGet();sequences.invalidateAll();
        var changedOwners=new HashSet<String>();boolean allOwners=false;
        for(var notice:notices)if(!notice.getConfigurationOnly()){if(notice.getRepositoryName()==null)allOwners=true;else changedOwners.add(notice.getRepositoryName());}
        final boolean everyOwner=allOwners;
        rows.asMap().keySet().removeIf(key->key.kind().startsWith("browse-")&&(everyOwner||changedOwners.contains(key.owner().name())));
        for(var notice:notices){
            if(notice.getConfigurationOnly())continue;
            if(notice.getWholeRepository()){
                rows.asMap().keySet().removeIf(key->notice.getRepositoryName()==null||key.owner().name().equals(notice.getRepositoryName()));
                complete.keySet().removeIf(key->notice.getRepositoryName()==null||key.name().equals(notice.getRepositoryName()));continue;
            }
            var owner=owners.get(notice.getRepositoryName());if(owner==null)continue;
            if(notice.getVersion()!=null)complete.remove(owner);
            rows.invalidate(new Key(owner,"versions",notice.getGroupId(),notice.getArtifactId(),null));
            rows.invalidate(new Key(owner,"named",notice.getGroupId(),null,null));
            rows.invalidate(new Key(owner,"named",notice.getGroupId(),notice.getArtifactId(),null));
            if(notice.getVersion()!=null){rows.invalidate(new Key(owner,"artifact",notice.getGroupId(),notice.getArtifactId(),notice.getVersion()));rows.invalidate(new Key(owner,"named",notice.getGroupId(),notice.getArtifactId(),notice.getVersion()));}
            else rows.asMap().keySet().removeIf(key->key.owner().name().equals(owner.name())&&Objects.equals(key.group(),notice.getGroupId())&&(notice.getArtifactId()==null||Objects.equals(key.artifact(),notice.getArtifactId())));
        }
    }
    /** Repair missed/out-of-order notifications from the durable journal at public boundaries. */
    public void synchronize(){
        if(!enabled())return;
        synchronized(journalLock){
            var session=sessions.get();var clock=RepositoryJournal.clock(session);long through=clock.getSequence();
            if(journalEpoch==null){journalEpoch=clock.getEpoch();cursor=through;return;}
            if(!journalEpoch.equals(clock.getEpoch())||through<cursor){invalidateAll();journalEpoch=clock.getEpoch();cursor=through;return;}
            while(cursor<through){
                List<RepositoryChangeRecord> changes=(graphs.get()==null?session.query():session.queryDetached()).entities(EntityQueryBuilder.from(RepositoryChangeRecord.T).where().conjunction().property("sequence").gt(cursor).property("sequence").le(through).close().orderBy("sequence").paging(1000,0).done()).list();
                if(changes.isEmpty()){invalidateAll();cursor=through;return;}
                var notices=new ArrayList<RepositoryCacheNotice>();for(var change:changes){var n=RepositoryCacheNotice.T.create();n.setRepositoryName(change.getOwner());n.setGroupId(change.getGroupId());n.setArtifactId(change.getArtifactId());n.setVersion(change.getVersion());n.setSequence(change.getSequence());notices.add(n);cursor=change.getSequence();}invalidate(notices);
            }
        }
    }
    private void invalidateAll(){rows.invalidateAll();complete.clear();sequences.invalidateAll();epoch.incrementAndGet();}
    public void start(){
        if(!enabled()){phase="disabled";return;}synchronize();
        if(config.getRepositoryWarmupMode()==RepositoryWarmupMode.onDemand)return;
        if(config.getRepositoryWarmupBlocking())warm();else warmup.submit(this::warm);
    }
    private void warm(){
        warming=true;phase="structure";processed.set(0);total.set(0);
        try{
            var session=sessions.get();List<Repository> repositories=(graphs.get()==null?session.query():session.queryDetached()).entities(EntityQueryBuilder.from(Repository.T).done()).list();var graph=graphs.get();if(graph!=null)repositories=graph.repositories(session,repositories);
            int batch=config.getRepositoryWarmupBatchSize();long startingEpoch=epoch.get();
            long artifacts=((Number)session.query().select(new com.braintribe.model.processing.query.fluent.SelectQueryBuilder().from(Artifact.T,"a").select().count("a").done()).list().get(0)).longValue();
            long partCount=((Number)session.query().select(new com.braintribe.model.processing.query.fluent.SelectQueryBuilder().from(Part.T,"p").select().count("p").done()).list().get(0)).longValue();total.set(artifacts+partCount);
            for(var repository:repositories){
                if(closed)return;if(RepositoryNatures.stored(repository)==null)continue;
                var summary=new ArrayList<Artifact>();boolean bounded=false;
                for(int offset=0;;offset+=batch){
                    if(closed)return;long batchEpoch=epoch.get();var read=sessions.get();
                    List<Artifact> values=(graphs.get()==null?read.query():read.queryDetached()).entities(EntityQueryBuilder.from(Artifact.T).where().property("repository.id").eq(repository.getId()).orderBy("id").paging(batch,offset).done()).list();if(values.isEmpty())break;
                    hydrateArtifacts(read,values);
                    var ids=values.stream().map(GenericEntity::getId).collect(java.util.stream.Collectors.toSet());List<Part> parts=(graphs.get()==null?read.query():read.queryDetached()).entities(EntityQueryBuilder.from(Part.T).where().property("artifact.id").in(ids).done()).list();parts=hydrate(read,parts);
                    var byArtifact=new HashMap<Object,List<Part>>();for(var part:parts)byArtifact.computeIfAbsent(part.getArtifact().getId(),id->new ArrayList<>()).add(part);
                    for(var a:values){var data=copy(new Data(List.of(a),byArtifact.getOrDefault(a.getId(),List.of())),repository);var key=new Key(owner(repository),"artifact",a.getGroupId(),a.getArtifactId(),a.getVersion());rows.put(key,data);if(epoch.get()!=batchEpoch)rows.asMap().remove(key,data);summary.add(data.artifacts().get(0));processed.addAndGet(1+data.parts().size());}
                    if(processed.get()>=config.getRepositoryMemoryMaxEntries()){bounded=true;capacityLimited=true;break;}
                    if(values.size()<batch)break;
                }
                if(!bounded&&startingEpoch==epoch.get())complete.put(owner(repository),List.copyOf(summary));
                if(bounded)break;
                // Named metadata/literal groups are distinct from artifact-owned conventional parts.
                var groups=new HashSet<List<String>>();
                for(int offset=0;;offset+=batch){
                    if(closed)return;List<NamedPart> parts=sessions.get().queryDetached().entities(EntityQueryBuilder.from(NamedPart.T).where().property("repository.id").eq(repository.getId()).orderBy("id").paging(batch,offset).done()).list();if(parts.isEmpty())break;
                    for(var part:parts){var key=Arrays.asList(part.getGroupId(),part.getArtifactId(),part.getVersion());if(groups.add(key))named(repository,key.get(0),key.get(1),key.get(2));processed.incrementAndGet();}
                    if(processed.get()>=config.getRepositoryMemoryMaxEntries()){capacityLimited=true;break;}if(parts.size()<batch)break;
                }
            }
            synchronize();
            if(config.getRepositoryWarmupMode()==RepositoryWarmupMode.full){phase="documents";for(var data:List.copyOf(rows.asMap().values()))for(var part:data.parts()){if(closed)return;if(part instanceof RepositoryMetadata||"pom".equals(part.getType()))documentWarmer.accept(part);}}
            phase=capacityLimited?"capacityLimited":"ready";
        }catch(Exception e){failure=InternalError.from(e,"Repository warm-up failed; on-demand reads remain available");phase="failed";}finally{warming=false;}
    }
    public RepositoryMemoryStatus status(){
        var result=RepositoryMemoryStatus.T.create();result.setWarmupMode(config.getRepositoryWarmupMode().name());result.setPhase(phase);result.setProcessed(processed.get());result.setTotal(total.get());result.setEntries(rows.estimatedSize());result.setHits(hits.get());result.setMisses(misses.get());result.setEvictions(rows.stats().evictionCount());result.setJournalSequence(cursor);result.setWarming(warming);result.setCapacityLimited(capacityLimited);result.setFailure(failure);return result;
    }
    @Override public void close(){closed=true;warmup.shutdownNow();rows.invalidateAll();complete.clear();}
}

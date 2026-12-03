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
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.Supplier;
import java.util.concurrent.locks.Lock;
import java.util.zip.GZIPInputStream;
import com.braintribe.model.resource.source.ResourceSource;
import javax.xml.parsers.DocumentBuilderFactory;
import com.braintribe.devrock.mc.core.repository.index.*;
import com.braintribe.devrock.model.repository.ResolvingMavenHttpRepository;
import com.braintribe.model.artifact.compiled.CompiledDependencyIdentification;
import com.braintribe.model.artifact.essential.VersionedArtifactIdentification;
import com.braintribe.model.version.Version;
import com.braintribe.gm.model.reason.*;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.client.PocidadeRepositoryClient;

/** Converts independent upstream cursors/sequences into local, transactionally ordered invalidations. */
final class RepositoryChangeSources {
 private final RepositoryIndexSnapshots snapshots;
 List<RepositoryIndexSnapshots.Coordinate> catalog(Repository repository,boolean refresh){
  var nature=RepositoryNatures.proxy(repository);if(nature==null||!(nature.getChangeSource() instanceof ArtifactIndexChangeSource))return List.of();
  if(refresh)refresh(repository,false,0);
  for(int attempt=0;attempt<3;attempt++){
   var saved=state(sessions.get(),repository.getName());if(saved==null||saved.getIndexSource()==null||!fingerprint(repository).equals(saved.getFingerprint()))return List.of();
   String digest=saved.getIndexSha256();
   try{return snapshots.coordinates(saved);
   }catch(Exception failure){var current=state(sessions.get(),repository.getName());if(current!=null&&(!Objects.equals(digest,current.getIndexSha256())||current.getIndexSource()!=null&&!Objects.equals((Object)saved.getIndexSource().getId(),(Object)current.getIndexSource().getId())))continue;throw new IllegalStateException("Cannot read verified artifact-index snapshot",failure);}
  }throw new IllegalStateException("Artifact-index changed repeatedly during retrieval");
 }
 private record Membership(String fingerprint,String inventory,Set<String> coordinates,long checkedAt) {}
 private final java.util.concurrent.ConcurrentMap<String,Membership> memberships=new java.util.concurrent.ConcurrentHashMap<>();
 private void remember(Repository repository,RepositoryUpstreamState state){
  String fingerprint=fingerprint(repository);String inventory=state!=null&&fingerprint.equals(state.getFingerprint())?state.getArtifactInventory():null;
  var old=memberships.get(repository.getName());long checked=state==null||state.getCheckedAt()==null?0:state.getCheckedAt().getTime();
  if(old!=null&&old.fingerprint().equals(fingerprint)&&Objects.equals(old.inventory(),inventory)&&old.checkedAt()==checked)return;
  Set<String> coordinates=old!=null&&old.fingerprint().equals(fingerprint)&&Objects.equals(old.inventory(),inventory)?old.coordinates():inventory==null?null:Set.copyOf(inventory.lines().toList());memberships.put(repository.getName(),new Membership(fingerprint,inventory,coordinates,checked));
 }
 private Membership snapshot(Repository repository){String fingerprint=fingerprint(repository);var current=memberships.get(repository.getName());if(current==null||!current.fingerprint().equals(fingerprint)){remember(repository,state(sessions.get(),repository.getName()));current=memberships.get(repository.getName());}return current;}
 java.util.function.Predicate<RepositoryPolicies.Address> membership(Repository repository){
  var nature=RepositoryNatures.proxy(repository);if(nature==null||!(nature.getChangeSource() instanceof ArtifactIndexChangeSource index)||!index.getCompleteInventory())return address->true;
  var snapshot=snapshot(repository);var known=snapshot==null?null:snapshot.coordinates();
  return address->known==null||address.groupId()==null||address.artifactId()==null||known.contains(address.groupId()+":"+address.artifactId());
 }
 /** Absence excludes only for an explicitly complete, successfully acquired index. */
 boolean permits(Repository repository,RepositoryPolicies.Address address,boolean sealed){
  var nature=RepositoryNatures.proxy(repository);if(nature==null||!(nature.getChangeSource() instanceof ArtifactIndexChangeSource source)||!source.getCompleteInventory()||address.groupId()==null||address.artifactId()==null)return true;
  String fingerprint=fingerprint(repository);var snapshot=memberships.get(repository.getName());
  if(snapshot==null||!snapshot.fingerprint().equals(fingerprint)){remember(repository,state(sessions.get(),repository.getName()));snapshot=memberships.get(repository.getName());}
  if(!sealed&&(snapshot==null||snapshot.coordinates()==null||System.currentTimeMillis()-snapshot.checkedAt()>=Math.max(0,Objects.requireNonNullElse(source.getFreshnessSeconds(),60L))*1000)){
   synchronized(memberships){refresh(repository,false,0);}snapshot=memberships.get(repository.getName());
  }
  return snapshot==null||snapshot.coordinates()==null||snapshot.coordinates().contains(address.groupId()+":"+address.artifactId());
 }
 private final java.util.function.BiFunction<ResolvingMavenHttpRepository,String,PocidadeRepositoryClient> clients;
 private final Supplier<PersistenceGmSession> sessions;private final Lock mutation;private final ProxyCache proxy;
 RepositoryChangeSources(Supplier<PersistenceGmSession> sessions,Lock mutation,ProxyCache proxy){this(sessions,mutation,proxy,PocidadeRepositoryClient::new);}
 RepositoryChangeSources(Supplier<PersistenceGmSession> sessions,Lock mutation,ProxyCache proxy,java.util.function.BiFunction<ResolvingMavenHttpRepository,String,PocidadeRepositoryClient> clients){this.sessions=sessions;this.mutation=mutation;this.proxy=proxy;this.snapshots=new RepositoryIndexSnapshots(proxy);this.clients=clients;}
 private RepositoryUpstreamState state(PersistenceGmSession session,String key){return session.query().entities(EntityQueryBuilder.from(RepositoryUpstreamState.T).where().property("key").eq(key).done()).first();}
 private final java.util.concurrent.ConcurrentMap<String,Object> refreshLocks=new java.util.concurrent.ConcurrentHashMap<>();
 void refresh(Repository repository,boolean force,int depth){synchronized(refreshLocks.computeIfAbsent(repository.getName(),ignored->new Object())){refreshNow(repository,force,depth);}}
 private void refreshNow(Repository repository,boolean force,int depth){
  retryRetired();
        try(var resolutionTrace=ResolutionTrace.phase("source.refresh",repository.getName(),"")){
  var source=RepositoryNatures.proxy(repository).getChangeSource();String key=repository.getName();var old=state(sessions.get(),key);
  reclaim(repository);remember(repository,old);
  String fingerprint=fingerprint(repository);boolean reset=old==null||!fingerprint.equals(old.getFingerprint());
  long window=Math.max(0,Objects.requireNonNullElse(source.getFreshnessSeconds(),60L));
  if(!force&&!reset&&(!(source instanceof ArtifactIndexChangeSource)||old.getArtifactInventory()!=null&&old.getIndexSource()!=null)&&old.getCheckedAt()!=null&&System.currentTimeMillis()-old.getCheckedAt().getTime()<window*1000)return;
  Long expected=old==null||old.getCheckedAt()==null?null:old.getCheckedAt().getTime();
  byte[] snapshot=null;
  var changes=new ArrayList<RepositoryChange>();String cursor=reset?null:old.getCursor(),version=reset?null:old.getIndexVersion(),etag=reset?null:old.getEtag();long sequence=reset?-1:old.getIndexSequence();String inventory=reset?null:old.getArtifactInventory();
  if(source instanceof ArtifactIndexChangeSource index){
   String path=index.getIndexPath();
   if(path==null){String base=index.getGroupId().replace('.','/')+"/"+index.getArtifactId()+"/";var metadata=proxy.readFeed(repository,base+"maven-metadata.xml",null);String next=highest(metadata.bytes(),index);if(next==null)throw new IllegalArgumentException("No artifact-index version satisfies its configured range");if(next.equals(version)&&inventory!=null&&old!=null&&old.getIndexSource()!=null){save(repository,fingerprint,changes,cursor,version,sequence,etag,inventory,null,expected);return;}version=next;path=base+next+"/"+index.getArtifactId()+"-"+next+".gz";etag=null;}
   var response=proxy.readFeed(repository,path,inventory==null||old==null||old.getIndexSource()==null?null:etag);etag=response.etag();
   if(response.status()==200){snapshot=response.bytes();ArtifactIndex parsed;try{parsed=snapshots.verify(repository.getName(),snapshot);}catch(IOException e){throw new IllegalArgumentException("Invalid artifact-index",e);}
    int latest=parsed.getLastSequenceNumber();boolean rebased=latest<sequence;
    if(rebased)reset=true;
    for(String coordinate:parsed.getArtifacts()){var item=parsed.get(coordinate);if(!reset&&item.getSequenceNumber()<=sequence)continue;VersionedArtifactIdentification id=VersionedArtifactIdentification.parse(coordinate);var c=RepositoryChange.T.create();var a=ArtifactCoordinates.T.create();a.setGroupId(id.getGroupId());a.setArtifactId(id.getArtifactId());a.setVersion(id.getVersion());c.setArtifact(a);c.setDeleted(item.getLastOperation()==ArtifactIndexOperation.DELETED);changes.add(c);}
    var known=new TreeSet<String>();known.add(index.getGroupId()+":"+index.getArtifactId());
    for(String coordinate:parsed.getArtifacts()){if(parsed.get(coordinate).getLastOperation()==ArtifactIndexOperation.DELETED)continue;var id=VersionedArtifactIdentification.parse(coordinate);known.add(id.getGroupId()+":"+id.getArtifactId());}
    inventory=String.join("\n",known);sequence=latest;
   }
  }else if(source instanceof PocidadeApiChangeSource api){
   var access=RepositoryUpstreams.access(RepositoryNatures.proxy(repository));if(!(access instanceof PocidadeUpstreamAccess endpoint))throw new IllegalArgumentException("Pocidade change source requires Pocidade upstream access");var remote=ResolvingMavenHttpRepository.T.create();remote.setName(repository.getName());remote.setApiUrl(endpoint.getEndpointUrl());remote.setUrl(RepositoryNatures.proxy(repository).getUpstreamUrl());remote.setRepositoryName(endpoint.getRepositoryName());
   try(var client=clients.apply(remote,proxy.authorization(repository))){
    var opened=client.openScope(cursor,true,depth+1);if(opened.isUnsatisfiedBy(dev.hiconic.pocidade.model.reason.RepositoryCursorInvalid.T)){reset=true;opened=client.openScope(null,true,depth+1);}if(opened.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(opened);
    var page=opened.get().getChanges();int pages=0;while(true){changes.addAll(page.getChanges());cursor=page.getNextCursor();if(!page.getHasMore())break;if(++pages>10000)throw new IllegalArgumentException("Upstream cursor page limit exceeded");var next=client.changes(cursor,opened.get().getToken(),false);if(next.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(next);if(Objects.equals(cursor,next.get().getNextCursor()))throw new IllegalArgumentException("Upstream cursor did not advance");page=next.get();}
   }
  }
  if(reset)invalidateCachedMetadata(repository,changes);
  save(repository,fingerprint,changes,cursor,version,sequence,etag,inventory,snapshot,expected);

        }
}
 private void invalidateCachedMetadata(Repository repository,List<RepositoryChange> changes){
  List<RepositoryMetadata> metadata=sessions.get().query().entities(EntityQueryBuilder.from(RepositoryMetadata.T).where().property("repository.id").eq(repository.getId()).done()).list();
  for(var m:metadata){var c=RepositoryChange.T.create();var a=ArtifactCoordinates.T.create();a.setGroupId(m.getGroupId());a.setArtifactId(m.getArtifactId());a.setVersion(m.getVersion());c.setArtifact(a);changes.add(c);}
 }
 private void save(Repository repository,String fingerprint,List<RepositoryChange> changes,String cursor,String version,long sequence,String etag,String inventory,byte[] snapshot,Long expected){
  ResourceSource stored=null;boolean attached=false;try{
   if(snapshot!=null){var previous=state(sessions.get(),repository.getName());String digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(snapshot));if(previous!=null&&previous.getIndexSource()!=null&&digest.equals(previous.getIndexSha256()))snapshot=null;else stored=snapshots.store(repository.getName(),snapshot);}
  mutation.lock();try(var trace=ResolutionTrace.phase("source.checkpoint",repository.getName(),"")){var session=sessions.get();Repository current=session.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repository.getName()).done()).first();if(current==null||!fingerprint.equals(fingerprint(current)))throw new IllegalArgumentException("Upstream configuration changed during refresh");var target=state(session,repository.getName());
   Long observed=target==null||target.getCheckedAt()==null?null:target.getCheckedAt().getTime();
   // A different replica already committed a refresh: never overwrite its newer snapshot.
   if(!Objects.equals(expected,observed)){if(target!=null)remember(current,target);return;}
   var clock=RepositoryJournal.clock(session);
   for(var change:changes){var a=change.getArtifact();if(a==null||a.getGroupId()==null)throw new IllegalArgumentException("Upstream change lacks coordinates");RepositoryJournal.changed(session,clock,current.getName(),a.getGroupId(),a.getArtifactId(),a.getVersion(),change.getDeleted(),true);}
   if(target==null){target=session.create(RepositoryUpstreamState.T);target.setKey(repository.getName());}if(stored!=null){var source=(ResourceSource)session.create(stored.entityType());for(var property:stored.entityType().getProperties())if(!Set.of("id","globalId","partition").contains(property.getName()))property.set(source,property.get(stored));if(target.getIndexSource()!=null)target.getRetiredIndexSources().add(target.getIndexSource());target.setIndexSource(source);target.setIndexSha256(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(snapshot)));}
   target.setFingerprint(fingerprint);target.setCursor(cursor);target.setIndexVersion(version);target.setIndexSequence(sequence);target.setEtag(etag);target.setArtifactInventory(inventory);target.setCheckedAt(new Date());session.commit();attached=true;remember(current,target);
  }finally{mutation.unlock();}
  }catch(Exception e){if(e instanceof RuntimeException runtime)throw runtime;throw new IllegalStateException("Cannot save artifact-index snapshot",e);}
  finally{if(stored!=null&&!attached)try{snapshots.release(repository.getName(),stored);}catch(IOException cleanup){System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,"Cannot release unattached index snapshot",cleanup);}}
  reclaim(repository);
 }
 void forget(String name){
  var repository=Repository.T.create();repository.setName(name);
  mutation.lock();try{var session=sessions.get();var saved=state(session,name);if(saved==null)return;if(saved.getIndexSource()!=null){saved.getRetiredIndexSources().add(saved.getIndexSource());saved.setIndexSource(null);}saved.setIndexSha256(null);saved.setArtifactInventory(null);saved.setFingerprint("$deleted");session.commit();memberships.remove(name);}finally{mutation.unlock();}
  reclaim(repository);
  mutation.lock();try{var session=sessions.get();var saved=state(session,name);if(saved!=null&&saved.getRetiredIndexSources().isEmpty()){session.deleteEntity(saved,com.braintribe.model.generic.manipulation.DeleteMode.ignoreReferences);session.commit();}}finally{mutation.unlock();}
 }
 private final java.util.concurrent.atomic.AtomicLong lastRetiredSweep=new java.util.concurrent.atomic.AtomicLong();
 private void retryRetired(){long now=System.currentTimeMillis(),previous=lastRetiredSweep.get();if(now-previous<60000||!lastRetiredSweep.compareAndSet(previous,now))return;
  for(RepositoryUpstreamState saved:sessions.get().query().entities(EntityQueryBuilder.from(RepositoryUpstreamState.T).where().property("fingerprint").eq("$deleted").done()).<RepositoryUpstreamState>list())forget(saved.getKey());
 }
 private void reclaim(Repository repository){
  var saved=state(sessions.get(),repository.getName());if(saved==null)return;
  for(var source:new ArrayList<>(saved.getRetiredIndexSources()))try{
   snapshots.release(repository.getName(),source);
   mutation.lock();try{var session=sessions.get();var current=state(session,repository.getName());if(current!=null){current.getRetiredIndexSources().removeIf(old->old.entityType()==source.entityType()&&Objects.equals((Object)old.getId(),(Object)source.getId()));session.commit();session=sessions.get();var entity=session.query().entities(EntityQueryBuilder.from(source.entityType()).where().property("id").eq((Object)source.getId()).done()).first();if(entity!=null)session.deleteEntity((com.braintribe.model.generic.GenericEntity)entity,com.braintribe.model.generic.manipulation.DeleteMode.ignoreReferences);session.commit();}}finally{mutation.unlock();}
  }catch(Exception cleanup){System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,"Index snapshot reclamation will be retried",cleanup);}
 }
 static String highest(byte[] bytes,ArtifactIndexChangeSource source){
  try{var f=DocumentBuilderFactory.newInstance();f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);f.setFeature("http://xml.org/sax/features/external-general-entities",false);f.setFeature("http://xml.org/sax/features/external-parameter-entities",false);var xml=f.newDocumentBuilder().parse(new ByteArrayInputStream(bytes));var versions=xml.getElementsByTagName("version");var range=CompiledDependencyIdentification.parse(source.getGroupId()+":"+source.getArtifactId()+"#"+source.getVersionRange()).getVersion();Version best=null;String text=null;for(int i=0;i<versions.getLength();i++){String value=versions.item(i).getTextContent().trim();if(!value.matches("[A-Za-z0-9_.+\\-]+"))continue;var v=Version.parse(value);if(range.matches(v)&&(best==null||v.compareTo(best)>0)){best=v;text=value;}}return text;}catch(Exception e){throw new IllegalArgumentException("Invalid artifact-index version metadata",e);}
 }
 static String fingerprint(Repository proxy){
  var source=RepositoryNatures.proxy(proxy).getChangeSource();String value=proxy.getId()+"|"+RepositoryNatures.proxy(proxy).getUpstreamUrl()+"|"+proxy.getRevision()+"|"+source.entityType().getTypeSignature()+"|"+source.getCompleteInventory();
  if(source instanceof ArtifactIndexChangeSource i)value+="|"+i.getIndexPath()+"|"+i.getGroupId()+"|"+i.getArtifactId()+"|"+i.getVersionRange();else if(source instanceof PocidadeApiChangeSource a)value+="|"+a.getEndpointUrl()+"|"+a.getRepositoryName();
  try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}
 }
}

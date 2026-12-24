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
import java.util.function.*;
import com.braintribe.logging.Logger;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.manipulation.Manipulation;
import com.braintribe.model.processing.session.api.persistence.*;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.RepositoryCacheNotice;

/** Successful commits produce one bounded, deduplicated batch. No network under writer locks.
 * The durable journal, not multicast delivery, is the recovery authority.
 */
public final class RepositoryCacheNotifications implements AutoCloseable {
 private static final Logger log=Logger.getLogger(RepositoryCacheNotifications.class);
 private static final int MAX_NOTICES=512;
 private final Consumer<List<RepositoryCacheNotice>> local,sender;
 private final LinkedHashMap<String,RepositoryCacheNotice> pending=new LinkedHashMap<>();
 private final ScheduledExecutorService executor;
 private volatile boolean closed;private volatile long retryAfter;private int failures;
 public RepositoryCacheNotifications(int delayMillis,Consumer<List<RepositoryCacheNotice>> local,Consumer<List<RepositoryCacheNotice>> sender){
  if(delayMillis<1||delayMillis>10000)throw new IllegalArgumentException("Invalid cache notification delay");this.local=local;this.sender=sender;
  executor=Executors.newSingleThreadScheduledExecutor(task->{var thread=new Thread(task,"pocidade-cache-invalidations");thread.setDaemon(true);return thread;});
  executor.scheduleWithFixedDelay(this::dispatch,delayMillis,delayMillis,TimeUnit.MILLISECONDS);
 }
 private static String key(RepositoryCacheNotice n){return Objects.toString(n.getRepositoryName(),"*")+"/"+(n.getWholeRepository()?"*":n.getGroupId()+":"+n.getArtifactId()+"#"+n.getVersion());}
 static RepositoryCacheNotice whole(String owner){var n=RepositoryCacheNotice.T.create();n.setRepositoryName(owner);n.setWholeRepository(true);return n;}
 private static void add(Map<String,RepositoryCacheNotice> result,RepositoryCacheNotice notice){
  if(result.containsKey("*/*")){if(!notice.getConfigurationOnly())result.get("*/*").setConfigurationOnly(false);return;}
  String owner=Objects.toString(notice.getRepositoryName(),"*");if(result.containsKey(owner+"/*")){if(!notice.getConfigurationOnly())result.get(owner+"/*").setConfigurationOnly(false);return;}
  if(notice.getWholeRepository()){
   boolean configurationOnly=notice.getConfigurationOnly();
   for(var entry:result.values())if(notice.getRepositoryName()==null||Objects.equals(entry.getRepositoryName(),notice.getRepositoryName()))configurationOnly &= entry.getConfigurationOnly();
   notice.setConfigurationOnly(configurationOnly);
   result.entrySet().removeIf(e->notice.getRepositoryName()==null||Objects.equals(e.getValue().getRepositoryName(),notice.getRepositoryName()));
  }
  result.put(key(notice),notice);
  if(result.size()>MAX_NOTICES){var names=new HashSet<String>();result.values().forEach(n->names.add(n.getRepositoryName()));result.clear();if(names.size()>MAX_NOTICES)result.put("*/*",whole(null));else for(String name:names){var coarse=whole(name);result.put(key(coarse),coarse);}}
 }
 void committed(List<RepositoryCacheNotice> notices){
  if(notices.isEmpty())return;
  try{local.accept(notices);}catch(Exception failure){log.error("Committed repository change could not invalidate local caches; journal catch-up remains active",failure);}
  synchronized(pending){if(closed)return;for(var n:notices)add(pending,n);}
 }
 /** Attach to every repository-writer session, including administrative configuration writes. */
 public PersistenceGmSession watch(PersistenceGmSession session){
  session.listeners().add(new CommitListener(){
   private List<RepositoryCacheNotice> batch=List.of();
   @Override public void onBeforeCommit(PersistenceGmSession ignored,Manipulation manipulation){batch=collect(session,manipulation);}
   @Override public void onAfterCommit(PersistenceGmSession ignored,Manipulation manipulation,Manipulation induced){var ready=batch;batch=List.of();committed(ready);}
  });return session;
 }
 private static List<RepositoryCacheNotice> collect(PersistenceGmSession session,Manipulation manipulation){
  if(manipulation==null)return List.of();var entities=Collections.newSetFromMap(new IdentityHashMap<GenericEntity,Boolean>());
  manipulation.stream().forEach(m->{var entity=m.manipulatedEntity();if(entity instanceof com.braintribe.model.generic.value.EntityReference ref)entity=session.queryCache().entity(ref).find();if(entity!=null)entities.add(entity);});
  var result=new LinkedHashMap<String,RepositoryCacheNotice>();
  // Journal notices have exact committed coordinates and cover reupload/delete/feed changes.
  for(var entity:entities)if(entity instanceof RepositoryChangeRecord r){var n=RepositoryCacheNotice.T.create();n.setRepositoryName(r.getOwner());n.setGroupId(r.getGroupId());n.setArtifactId(r.getArtifactId());n.setVersion(r.getVersion());n.setSequence(r.getSequence());add(result,n);}
  for(var entity:entities){
   // Includes 304 validation timestamps, which do not change content/journal sequence.
   if(entity instanceof Part part){var n=RepositoryCacheNotice.T.create();if(part instanceof NamedPart named){if(named.getRepository()==null)continue;n.setRepositoryName(named.getRepository().getName());n.setGroupId(named.getGroupId());n.setArtifactId(named.getArtifactId());n.setVersion(named.getVersion());}else{var a=part.getArtifact();if(a==null||a.getRepository()==null)continue;n.setRepositoryName(a.getRepository().getName());n.setGroupId(a.getGroupId());n.setArtifactId(a.getArtifactId());n.setVersion(a.getVersion());}add(result,n);}
   else if(entity instanceof AccessPolicyNode||entity instanceof NamedAccessPolicy||entity instanceof SelectionRule||entity instanceof SelectionRulePayload||entity instanceof SelectionRuleReference||entity instanceof RepositorySecurity||entity instanceof Repository||entity instanceof RepositoryNature||entity instanceof RepositoryDelegate||entity instanceof RepositoryRule||entity instanceof ContentSelector||entity instanceof ArtifactFilter){var configuration=whole(null);configuration.setConfigurationOnly(true);add(result,configuration);}
  }
  return List.copyOf(result.values());
 }
 void dispatch(){
  if(closed||System.currentTimeMillis()<retryAfter)return;List<RepositoryCacheNotice> batch;
  synchronized(pending){if(pending.isEmpty())return;batch=List.copyOf(pending.values());pending.clear();}
  try{sender.accept(batch);failures=0;}catch(Exception failure){
   // Collapse retry state instead of accumulating an unbounded failed-delivery queue.
   synchronized(pending){for(var n:batch)add(pending,whole(n.getRepositoryName()));}
   retryAfter=System.currentTimeMillis()+Math.min(60000L,1000L<<Math.min(6,failures++));log.warn("Repository cache multicast failed; journal catch-up remains active",failure);
  }
 }
 public int pending(){synchronized(pending){return pending.size();}}
 @Override public void close(){closed=true;executor.shutdownNow();synchronized(pending){pending.clear();}}
}

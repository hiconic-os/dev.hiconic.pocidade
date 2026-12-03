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
import java.util.concurrent.locks.Lock;
import java.util.function.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.generic.manipulation.DeleteMode;
import dev.hiconic.pocidade.model.*;

/** Shared discovery workspace. Bounded writes and durable cursors belong to the original operation. */
final class OperationPlanStore {
 static final int BATCH=250;
 private final Supplier<PersistenceGmSession> sessions;private final Lock mutation;private final String key,token;
 private final RepositoryDeletionService.Control control;
 OperationPlanStore(Supplier<PersistenceGmSession> sessions,Lock mutation,String key,String token,RepositoryDeletionService.Control control){this.sessions=sessions;this.mutation=mutation;this.key=key;this.token=token;this.control=control;}
 RepositorySyncJob job(PersistenceGmSession s){RepositorySyncJob j=s.query().entities(EntityQueryBuilder.from(RepositorySyncJob.T).where().property("key").eq(key).done()).first();if(j==null||!Objects.equals(token,j.getLeaseOwner())||j.getLeaseUntil()==null||!j.getLeaseUntil().after(new Date()))throw new IllegalStateException("Planning worker lease changed");return j;}
 boolean frozen(){return Boolean.TRUE.equals(job(sessions.get()).getInventoryFrozen());}
 String cursor(){return job(sessions.get()).getPlanningCursor();}
 int count(){return job(sessions.get()).getInventoryArtifacts();}
 String load(String name){var s=sessions.get();job(s);RepositorySyncInventoryPage p=s.query().entities(EntityQueryBuilder.from(RepositorySyncInventoryPage.T).where().conjunction().property("jobKey").eq(key).property("pageKey").eq("planning:"+name).close().done()).first();return p==null?null:p.getPayload();}
 void save(String name,String payload){mutation.lock();try{var s=sessions.get();job(s);RepositorySyncInventoryPage p=s.query().entities(EntityQueryBuilder.from(RepositorySyncInventoryPage.T).where().conjunction().property("jobKey").eq(key).property("pageKey").eq("planning:"+name).close().done()).first();if(p==null){p=s.create(RepositorySyncInventoryPage.T);p.setJobKey(key);p.setPageKey("planning:"+name);}p.setPayload(payload);s.commit();}finally{mutation.unlock();}}
 void resetUnfrozen()throws Exception{if(frozen())return;clear(RepositoryPlanningEntry.T);clear(RepositorySyncItem.T);mutation.lock();try{var s=sessions.get();var j=job(s);j.setPlanningCursor(null);j.setPlanningExamined(0);j.setTotalArtifacts(0);j.setExcludedArtifacts(0);s.commit();}finally{mutation.unlock();}}
 private void clear(com.braintribe.model.generic.reflection.EntityType<?> type)throws Exception{while(true){control.check();mutation.lock();try{var s=sessions.get();job(s);var rows=s.query().entities(EntityQueryBuilder.from(type).where().property("jobKey").eq(key).paging(BATCH,0).done()).list();if(rows.isEmpty())return;for(var row:rows)s.deleteEntity((com.braintribe.model.generic.GenericEntity)row,DeleteMode.ignoreReferences);s.commit();}finally{mutation.unlock();}}}
 void append(List<UpstreamCleanupBackend.Version> values)throws Exception{append(values,(v,row)->{});}
 void append(List<UpstreamCleanupBackend.Version> values,BiConsumer<UpstreamCleanupBackend.Version,RepositoryPlanningEntry> enrich)throws Exception{for(int offset=0;offset<values.size();offset+=BATCH){control.check();mutation.lock();try{var s=sessions.get();job(s);for(var v:values.subList(offset,Math.min(values.size(),offset+BATCH))){UpstreamSyncReflection.validate(v.coordinate());var row=s.create(RepositoryPlanningEntry.T);row.setJobKey(key);row.setCoordinate(v.coordinate());row.setFamily(family(v.coordinate()));row.setSourceIdentity(v.identity());row.setSourceRevision(v.revision());row.setPartCount(v.parts());row.setBytes(v.bytes());enrich.accept(v,row);}s.commit();}finally{mutation.unlock();}}}
 void freeze(int count,String revision,boolean complete)throws Exception{control.check();mutation.lock();try{var s=sessions.get();var j=job(s);j.setInventoryArtifacts(count);j.setInventoryRevision(revision);j.setCompleteInventory(complete);j.setInventoryFrozen(true);s.commit();}finally{mutation.unlock();}}
 static String family(String coordinate){return coordinate.substring(0,coordinate.lastIndexOf('#'));}
 static RuleEvaluator.ArtifactKey id(String coordinate){var a=com.braintribe.model.artifact.essential.VersionedArtifactIdentification.parse(coordinate);return new RuleEvaluator.ArtifactKey(a.getGroupId(),a.getArtifactId(),a.getVersion());}
 /** A full artifact family keeps latest() independent of outer candidate filters. Never loads the repository. */
 @FunctionalInterface interface Family {void accept(List<RepositoryPlanningEntry> rows)throws Exception;}
 void families(String afterCoordinate,Family consumer)throws Exception{
  String previous=null,first=afterCoordinate==null?null:family(afterCoordinate);
  while(true){control.check();var q=EntityQueryBuilder.from(RepositoryPlanningEntry.T).where().conjunction().property("jobKey").eq(key);if(previous!=null)q.property("family").gt(previous);else if(first!=null)q.property("family").ge(first);
   RepositoryPlanningEntry next=sessions.get().query().entities(q.close().orderBy("family").paging(1,0).done()).first();if(next==null)return;String current=next.getFamily();var entries=new ArrayList<RepositoryPlanningEntry>();String coordinate=null;
   while(true){control.check();var page=EntityQueryBuilder.from(RepositoryPlanningEntry.T).where().conjunction().property("jobKey").eq(key).property("family").eq(current);if(coordinate!=null)page.property("coordinate").gt(coordinate);List<RepositoryPlanningEntry> batch=sessions.get().query().entities(page.close().orderBy("coordinate").paging(BATCH,0).done()).list();entries.addAll(batch);if(batch.size()<BATCH)break;coordinate=batch.get(batch.size()-1).getCoordinate();}
   consumer.accept(entries);previous=current;
  }
 }
 @FunctionalInterface interface Selected {void save(PersistenceGmSession session,RepositorySyncJob job,RepositoryPlanningEntry source,RepositorySyncItem target)throws Exception;}
 void select(List<RepositoryPlanningEntry> family,Predicate<RuleEvaluator.ArtifactKey> selected,Selected writer)throws Exception{
  String before=cursor();var remaining=family.stream().filter(row->before==null||row.getCoordinate().compareTo(before)>0).toList();
  for(int offset=0;offset<remaining.size();offset+=BATCH){control.check();mutation.lock();try{var s=sessions.get();var j=job(s);for(var row:remaining.subList(offset,Math.min(remaining.size(),offset+BATCH))){if(selected.test(id(row.getCoordinate()))){var item=s.create(RepositorySyncItem.T);item.setJobKey(key);item.setCoordinate(row.getCoordinate());writer.save(s,j,row,item);j.setTotalArtifacts(j.getTotalArtifacts()+1);}j.setPlanningExamined(Objects.requireNonNullElse(j.getPlanningExamined(),0)+1);j.setPlanningCursor(row.getCoordinate());}j.setExcludedArtifacts(j.getPlanningExamined()-j.getTotalArtifacts());s.commit();}finally{mutation.unlock();}var j=job(sessions.get());control.progress(RepositorySyncPhase.savingPlan,j.getPlanningExamined(),j.getInventoryArtifacts(),null);}
 }
 String selectionRevision()throws Exception{var digest=MessageDigest.getInstance("SHA-256");String after=null;while(true){control.check();var q=EntityQueryBuilder.from(RepositorySyncItem.T).where().conjunction().property("jobKey").eq(key);if(after!=null)q.property("coordinate").gt(after);List<RepositorySyncItem> rows=sessions.get().query().entities(q.close().orderBy("coordinate").paging(BATCH,0).done()).list();for(var row:rows)digest.update((row.getCoordinate()+":"+row.getDeletionRevision()+"\n").getBytes(StandardCharsets.UTF_8));if(rows.size()<BATCH)break;after=rows.get(rows.size()-1).getCoordinate();}return HexFormat.of().formatHex(digest.digest());}
}

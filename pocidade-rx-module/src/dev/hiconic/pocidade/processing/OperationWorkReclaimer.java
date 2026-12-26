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
import java.util.function.Supplier;
import com.braintribe.model.generic.manipulation.DeleteMode;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
/** Bounded housekeeping of terminal workspaces. Selection rows and import path manifests remain until history expires/is removed. */
final class OperationWorkReclaimer {
 private final Supplier<PersistenceGmSession> sessions;private final Lock mutation;
 OperationWorkReclaimer(Supplier<PersistenceGmSession> sessions,Lock mutation){this.sessions=sessions;this.mutation=mutation;}
 void tick(){var q=EntityQueryBuilder.from(RepositorySyncJob.T).where().conjunction().property("status").in(Set.of(RepositorySyncStatus.completed,RepositorySyncStatus.cancelled)).disjunction().property("status").eq(RepositorySyncStatus.cancelled).property("kind").ne(RepositoryOperationKind.sync).property("warningArtifacts").eq(0).property("warningArtifacts").eq(null).close().disjunction().property("workDataReleased").eq(false).property("workDataReleased").eq(null).close().close().orderBy("completedAt").paging(10,0).done();List<RepositorySyncJob> jobs=sessions.get().query().entities(q).list();long until=System.nanoTime()+1_000_000_000L;int budget=2000;
  for(var j:jobs)while(budget>0&&System.nanoTime()<until&&!Thread.currentThread().isInterrupted()){int count=batch(j.getKey());if(count<0)break;budget-=Math.max(count,1);}
 }
 private int batch(String key){mutation.lock();try{var s=sessions.get();RepositorySyncJob job=s.query().entities(EntityQueryBuilder.from(RepositorySyncJob.T).where().property("key").eq(key).done()).first();if(job==null||Boolean.TRUE.equals(job.getWorkDataReleased())||!Set.of(RepositorySyncStatus.completed,RepositorySyncStatus.cancelled).contains(job.getStatus())||job.getLeaseOwner()!=null||Boolean.TRUE.equals(job.getUpstreamMutationStarted())&&!Boolean.TRUE.equals(job.getUpstreamMetadataRepaired()))return -1;
  if(job.getStatus()==RepositorySyncStatus.completed&&job.getKind()==RepositoryOperationKind.sync&&Objects.requireNonNullElse(job.getWarningArtifacts(),0)>0)return -1;
  if(!s.query().entities(EntityQueryBuilder.from(PayloadDeletionTask.T).where().conjunction().property("jobKey").eq(key).property("completed").eq(false).close().paging(1,0).done()).list().isEmpty())return -1;
  for(var type:List.of(RepositoryPlanningEntry.T,RepositorySyncInventoryPage.T,PayloadDeletionTask.T)){var rows=s.query().entities(EntityQueryBuilder.from(type).where().property("jobKey").eq(key).paging(250,0).done()).list();if(!rows.isEmpty()){for(var row:rows)s.deleteEntity((com.braintribe.model.generic.GenericEntity)row,DeleteMode.ignoreReferences);s.commit();return rows.size();}}
  var q=EntityQueryBuilder.from(RepositorySyncItem.T).where().conjunction().property("jobKey").eq(key);if(job.getWorkCleanupCursor()!=null)q.property("coordinate").gt(job.getWorkCleanupCursor());List<RepositorySyncItem> rows=s.query().entities(q.close().orderBy("coordinate").paging(250,0).done()).list();for(var row:rows){if(job.getKind()!=RepositoryOperationKind.dependencyImport){row.getPaths().clear();row.getCompletedPaths().clear();row.getSkippedPaths().clear();}row.getReflectedPaths().clear();row.getOptionalPaths().clear();row.getChecksumAssertions().clear();job.setWorkCleanupCursor(row.getCoordinate());}if(rows.size()<250){job.getCompletedMetadataPaths().clear();job.getSkippedMetadataPaths().clear();job.setWorkDataReleased(true);}s.commit();return rows.isEmpty()?-1:rows.size();
 }finally{mutation.unlock();}}
}

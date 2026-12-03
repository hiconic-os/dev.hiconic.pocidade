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
package dev.hiconic.pocidade.model;
import java.util.Date;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.*;
/** One durable phase summary; the active final entry is updated instead of logging every file. */
public interface RepositorySyncStep extends GenericEntity {
 EntityType<RepositorySyncStep> T=EntityTypes.T(RepositorySyncStep.class);
 RepositorySyncPhase getPhase(); void setPhase(RepositorySyncPhase value);
 RepositorySyncPhase getActivity(); void setActivity(RepositorySyncPhase value);
 RepositoryStepStatus getStatus(); void setStatus(RepositoryStepStatus value);
 Date getStartedAt(); void setStartedAt(Date value);
 Date getUpdatedAt(); void setUpdatedAt(Date value);
 Date getFinishedAt(); void setFinishedAt(Date value);
 /** Nullable for older histories; counters belong to this phase, not today's job totals. */
 Integer getCompletedFiles(); void setCompletedFiles(Integer value);
 Integer getSkippedFiles(); void setSkippedFiles(Integer value);
 Integer getInterruptionCount(); void setInterruptionCount(Integer value);
 Date getLastResumedAt(); void setLastResumedAt(Date value);
 Integer getActivityCompleted(); void setActivityCompleted(Integer value);
 Integer getActivityTotal(); void setActivityTotal(Integer value);
 /** total=0 means the amount of work is not yet known, never zero-percent completion. */
 Integer getProcessedPages(); void setProcessedPages(Integer value);
 int getCompleted(); void setCompleted(int value);
 int getTotal(); void setTotal(int value);
 String getCurrentArtifact(); void setCurrentArtifact(String value);
 String getCurrentPath(); void setCurrentPath(String value);
}

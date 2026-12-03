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
import java.util.*;import com.braintribe.model.generic.GenericEntity;import com.braintribe.model.generic.annotation.meta.*;import com.braintribe.model.generic.reflection.*;
@CompoundUnique({"repositoryName","kind","upstream"})
public interface RepositoryOperationSchedule extends GenericEntity {
 EntityType<RepositoryOperationSchedule> T=EntityTypes.T(RepositoryOperationSchedule.class);
 @Unique @Indexed String getKey();void setKey(String value);
 @Indexed String getRepositoryName();void setRepositoryName(String value);
 RepositoryOperationKind getKind();void setKind(RepositoryOperationKind value);
 long getRevision();void setRevision(long value);
 boolean getEnabled();void setEnabled(boolean value);
 String getSelectionRuleId();void setSelectionRuleId(String value);
 /** Optional retention protection for local native deletion. Each occurrence freezes the current policy. */
 @Indexed String getCleanupPolicyName();void setCleanupPolicyName(String value);
 ScheduleFrequency getFrequency();void setFrequency(ScheduleFrequency value);
 Integer getIntervalMinutes();void setIntervalMinutes(Integer value);
 String getTimeZone();void setTimeZone(String value);
 String getLocalTime();void setLocalTime(String value);
 Set<Integer> getWeekdays();void setWeekdays(Set<Integer> value);
 int getSuccessRetentionDays();void setSuccessRetentionDays(int value);
 int getFailureRetentionDays();void setFailureRetentionDays(int value);
 int getCancelledRetentionDays();void setCancelledRetentionDays(int value);
 @Indexed Date getNextRunAt();void setNextRunAt(Date value);
 Date getLastRunAt();void setLastRunAt(Date value);
 String getLastJobKey();void setLastJobKey(String value);
 String getLastFailure();void setLastFailure(String value);
 Date getRetryAt();void setRetryAt(Date value);
 /** Explicit delegation of the saving caller's repo roles; never supplied by a client. */
 Set<String> getActorRoles();void setActorRoles(Set<String> value);

 /** Local and upstream deletion plans are independent; legacy null means local. */
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getUpstream();void setUpstream(Boolean value);
}

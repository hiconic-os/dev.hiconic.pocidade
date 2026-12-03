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
package dev.hiconic.pocidade.model.api;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.gm.model.reason.Reason;
public interface RepositoryMemoryStatus extends GenericEntity {
 EntityType<RepositoryMemoryStatus> T=EntityTypes.T(RepositoryMemoryStatus.class);
 String getWarmupMode(); void setWarmupMode(String value);
 String getPhase(); void setPhase(String value);
 long getProcessed(); void setProcessed(long value);
 long getTotal(); void setTotal(long value);
 long getEntries(); void setEntries(long value);
 long getHits(); void setHits(long value);
 long getMisses(); void setMisses(long value);
 long getEvictions(); void setEvictions(long value);
 long getJournalSequence(); void setJournalSequence(long value);
 int getPendingNotices(); void setPendingNotices(int value);
 boolean getWarming(); void setWarming(boolean value);
 boolean getCapacityLimited(); void setCapacityLimited(boolean value);
 Reason getFailure(); void setFailure(Reason value);
}

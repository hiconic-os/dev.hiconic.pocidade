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
import java.util.*;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.generic.annotation.*;
import com.braintribe.model.generic.annotation.meta.*;
import dev.hiconic.pocidade.model.*;
import com.braintribe.gm.model.reason.Reason;
public interface CleanupPreview extends GenericEntity {
 EntityType<CleanupPreview> T=EntityTypes.T(CleanupPreview.class);
 String getKey(); void setKey(String value);
 String getPolicyName(); void setPolicyName(String value);
 long getPolicyRevision(); void setPolicyRevision(long value);
 String getTargetRepositoryName(); void setTargetRepositoryName(String value);
 String getTargetRepositoryId(); void setTargetRepositoryId(String value);
 Date getCreatedAt(); void setCreatedAt(Date value);
 boolean getComplete(); void setComplete(boolean value);
 int getCandidateCount(); void setCandidateCount(int value);
 int getProtectedCount(); void setProtectedCount(int value);
 int getUndeterminedCount(); void setUndeterminedCount(int value);
 long getReferencedBytes(); void setReferencedBytes(long value);
 String getPolicySnapshot(); void setPolicySnapshot(String value);
 String getTargetFingerprint(); void setTargetFingerprint(String value);
 List<CleanupViewEvidence> getSources(); void setSources(List<CleanupViewEvidence> value);
 List<Reason> getFailures(); void setFailures(List<Reason> value);
}

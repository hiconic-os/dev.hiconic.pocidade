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
import java.util.*;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.generic.annotation.*;
import com.braintribe.model.generic.annotation.meta.*;

public interface RepositoryUpstreamState extends GenericEntity {
 EntityType<RepositoryUpstreamState> T=EntityTypes.T(RepositoryUpstreamState.class);
 @Unique @Indexed String getKey(); void setKey(String key);
 String getFingerprint(); void setFingerprint(String value);
 String getCursor(); void setCursor(String value);
 String getIndexVersion(); void setIndexVersion(String value);
 long getIndexSequence(); void setIndexSequence(long value);
 Date getCheckedAt(); void setCheckedAt(Date value);
 /** Sorted live groupId:artifactId snapshot from a successfully parsed index; null means unknown. */
 String getArtifactInventory(); void setArtifactInventory(String value);
 /** Verified compressed index snapshot; no per-coordinate persistence entities. */
 com.braintribe.model.resource.source.ResourceSource getIndexSource(); void setIndexSource(com.braintribe.model.resource.source.ResourceSource value);
 String getIndexSha256(); void setIndexSha256(String value);
 /** Superseded snapshots awaiting successful payload reclamation. */
 List<com.braintribe.model.resource.source.ResourceSource> getRetiredIndexSources(); void setRetiredIndexSources(List<com.braintribe.model.resource.source.ResourceSource> value);
 String getEtag(); void setEtag(String value);
}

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
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.*;
/** Existing mc artifact-index gzip format, with per-artifact UPDATED/DELETED sequence records.
 * The format alone does not assert complete inventory; see completeInventory. */
public interface ArtifactIndexChangeSource extends RepositoryChangeSource {
 EntityType<ArtifactIndexChangeSource> T=EntityTypes.T(ArtifactIndexChangeSource.class);
 /** Native artifact-index feeds describe repository membership unless explicitly declared partial. */
 @Override @com.braintribe.model.generic.annotation.Initializer("true")
 boolean getCompleteInventory();
 @com.braintribe.model.generic.annotation.Initializer("'meta'")
 String getGroupId(); void setGroupId(String groupId);
 @com.braintribe.model.generic.annotation.Initializer("'artifact-index'")
 String getArtifactId(); void setArtifactId(String artifactId);
 @com.braintribe.model.generic.annotation.Initializer("'[1,)'")
 String getVersionRange(); void setVersionRange(String range);
 /** Optional fixed-file override. Normally resolve meta:artifact-index#[1,) then its gz part. */
 String getIndexPath(); void setIndexPath(String path);
}

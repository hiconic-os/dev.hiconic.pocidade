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
/** One ordered delegation edge. Its filter applies only along this edge. */
public interface RepositoryDelegate extends GenericEntity {
 EntityType<RepositoryDelegate> T=EntityTypes.T(RepositoryDelegate.class);
 String repository="repository";
 @com.braintribe.model.generic.annotation.meta.Mandatory
 @com.braintribe.model.generic.annotation.meta.Indexed
 Repository getRepository(); void setRepository(Repository value);
 /** New delegations are exclusive on an artifact finding. An omitted/null value also means exclusive. */
 @com.braintribe.model.generic.annotation.Initializer("true")
 Boolean getExclusive(); void setExclusive(Boolean value);
 ArtifactFilter getFilter(); void setFilter(ArtifactFilter value);

 /** Existing metadata is frozen on this repository/delegation path; missing content may still be fetched. */
 @com.braintribe.model.generic.annotation.Initializer("false")
 Boolean getSealed(); void setSealed(Boolean value);

 /** Consumer-side opt-in; requires explicit source consent and only affects browse/download. */
 boolean getUseDelegatedAccess(); void setUseDelegatedAccess(boolean value);
}

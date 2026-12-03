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
import com.braintribe.model.generic.annotation.Abstract;
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.reflection.*;
/** External access configuration, independent of local storage. */
@Abstract
public interface UpstreamNature extends RepositoryNature {
 EntityType<UpstreamNature> T=EntityTypes.T(UpstreamNature.class);
 @com.braintribe.model.generic.annotation.Initializer("false")
 Boolean getSealed(); void setSealed(Boolean value);
 /** Optional responsibility restriction, independent of storage and upload permissions. */
 ArtifactFilter getArtifactFilter(); void setArtifactFilter(ArtifactFilter value);
 /** External change feed; Pocidade access implies its own API when omitted. */
 RepositoryChangeSource getChangeSource(); void setChangeSource(RepositoryChangeSource value);
 RepositoryUpstreamAccess getUpstreamAccess(); void setUpstreamAccess(RepositoryUpstreamAccess value);
 @Mandatory String getUpstreamUrl(); void setUpstreamUrl(String value);
 String getCredentialReference(); void setCredentialReference(String value);
}

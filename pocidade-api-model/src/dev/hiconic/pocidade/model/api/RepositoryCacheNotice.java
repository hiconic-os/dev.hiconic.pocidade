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
public interface RepositoryCacheNotice extends GenericEntity {
 EntityType<RepositoryCacheNotice> T=EntityTypes.T(RepositoryCacheNotice.class);
 String getRepositoryName(); void setRepositoryName(String value);
 String getGroupId(); void setGroupId(String value);
 String getArtifactId(); void setArtifactId(String value);
 String getVersion(); void setVersion(String value);
 /** Whole physical repository; missing repository means all repositories. */
 boolean getWholeRepository(); void setWholeRepository(boolean value);
 boolean getConfigurationOnly(); void setConfigurationOnly(boolean value);
 long getSequence(); void setSequence(long value);
}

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
import com.braintribe.model.generic.annotation.meta.*;
import com.braintribe.model.generic.reflection.*;
/** Owned server-side credentials, deliberately not reachable from repository response graphs. */
public interface ProxyAuthentication extends GenericEntity {
 EntityType<ProxyAuthentication> T=EntityTypes.T(ProxyAuthentication.class);
 String repositoryName="repositoryName";
 @Mandatory @Indexed @Unique @MaxLength(100) String getRepositoryName(); void setRepositoryName(String name);
 @Mandatory @MaxLength(512) String getUsername(); void setUsername(String username);
 @Confidential @MaxLength(8192) String getPassword(); void setPassword(String password);
}

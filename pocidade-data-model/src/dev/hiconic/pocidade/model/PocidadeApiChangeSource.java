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
/** Pocidade-specific change API capability, distinct from future vendor-specific APIs. */
public interface PocidadeApiChangeSource extends RepositoryChangeSource {
 EntityType<PocidadeApiChangeSource> T=EntityTypes.T(PocidadeApiChangeSource.class);
 @com.braintribe.model.generic.annotation.meta.Mandatory
 String getEndpointUrl(); void setEndpointUrl(String url);

 /** Logical upstream repository; if absent, derived from the Maven base URL. */
 String getRepositoryName(); void setRepositoryName(String name);
}

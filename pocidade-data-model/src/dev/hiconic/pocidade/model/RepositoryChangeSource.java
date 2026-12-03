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
/** Upstream change-discovery capability. Null on a repository means none.
 * Refresh scheduling (window/scope/resolution start) is separate from the provider kind. */
@com.braintribe.model.generic.annotation.Abstract
public interface RepositoryChangeSource extends GenericEntity {
 EntityType<RepositoryChangeSource> T=EntityTypes.T(RepositoryChangeSource.class);
 /** True only if this feed covers the complete source inventory. False means changes-only knowledge. */
 boolean getCompleteInventory(); void setCompleteInventory(boolean complete);
 @com.braintribe.model.generic.annotation.Initializer("60L")
 Long getFreshnessSeconds(); void setFreshnessSeconds(Long seconds);
}

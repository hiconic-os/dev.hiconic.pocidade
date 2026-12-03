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
/** Opaque, bounded upstream inventory pages; shared durable checkpoints, not published repository content. */
@CompoundUnique({"jobKey","pageKey"})
public interface RepositorySyncInventoryPage extends GenericEntity {
 EntityType<RepositorySyncInventoryPage> T=EntityTypes.T(RepositorySyncInventoryPage.class);
 @Indexed String getJobKey(); void setJobKey(String value);
 String getPageKey(); void setPageKey(String value);
 String getPayload(); void setPayload(String value);
}

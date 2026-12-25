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
import com.braintribe.model.generic.annotation.*;
import com.braintribe.model.generic.annotation.meta.*;
import java.util.*;
public interface AccessRule extends AccessPolicyNode {
 EntityType<AccessRule> T=EntityTypes.T(AccessRule.class);
 boolean getEveryone(); void setEveryone(boolean value);
 Set<String> getRoles(); void setRoles(Set<String> value);
 /** Explicit opt-out from catalog verification; must be a subset of roles. */
 Set<String> getManualRoles(); void setManualRoles(Set<String> value);
 Set<RepositoryAction> getActions(); void setActions(Set<RepositoryAction> value);
 @Initializer("allow") RuleEffect getEffect(); void setEffect(RuleEffect value);
 boolean getTerminal(); void setTerminal(boolean value);
 String getConditionSource(); void setConditionSource(String value);
 /** Server-bound shared selection-language document; references retain stable rule identities. */
 String getConditionDocument(); void setConditionDocument(String value);
 /** Exact legacy selector retained only when importing an existing rule. */
 ContentSelector getLegacySelector(); void setLegacySelector(ContentSelector value);
}

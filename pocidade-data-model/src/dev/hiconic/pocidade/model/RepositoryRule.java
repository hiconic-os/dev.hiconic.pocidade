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
import com.braintribe.model.generic.annotation.Initializer;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;
import java.util.Set;

public interface RepositoryRule extends GenericEntity {
    EntityType<RepositoryRule> T = EntityTypes.T(RepositoryRule.class);

    String name = "name";
    String getName();
    void setName(String name);

    /** Explicit public audience, including authenticated users. False retains role-based matching. */
    boolean getEveryone();
    void setEveryone(boolean everyone);

    String roles = "roles";
    Set<String> getRoles();
    void setRoles(Set<String> roles);

    String actions = "actions";
    Set<RepositoryAction> getActions();
    void setActions(Set<RepositoryAction> actions);

    String effect = "effect";
    @Initializer("allow")
    RuleEffect getEffect();
    void setEffect(RuleEffect effect);

    String selector = "selector";
    ContentSelector getSelector();
    void setSelector(ContentSelector selector);
}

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
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;
import java.util.List;
import com.braintribe.model.generic.annotation.meta.Unique;

/** Internal policy-library revision and legacy migration state. Never an implicit access policy. */
public interface RepositorySecurity extends GenericEntity {
    EntityType<RepositorySecurity> T = EntityTypes.T(RepositorySecurity.class);

    String key = "key";
    @Unique
    String getKey();
    void setKey(String key);

    String revision = "revision";
    long getRevision();
    void setRevision(long revision);

    /** Legacy global rules, read once during migration and then cleared. */
    String rules = "rules";
    List<RepositoryRule> getRules();
    void setRules(List<RepositoryRule> rules);

    /** Legacy global policy root, cleared after conversion to explicit repository references. */
    AccessPolicyNode getAccessPolicy(); void setAccessPolicy(AccessPolicyNode value);
}

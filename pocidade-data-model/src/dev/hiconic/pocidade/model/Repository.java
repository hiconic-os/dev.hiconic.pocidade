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
/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy at https://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 */
package dev.hiconic.pocidade.model;

import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.annotation.Abstract;
import com.braintribe.model.generic.annotation.SelectiveInformation;
import com.braintribe.model.generic.annotation.meta.Indexed;
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.annotation.meta.Unique;
import java.util.List;
import com.braintribe.model.generic.annotation.Initializer;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;

/**
 * A named repository endpoint within one instance. The name is unique across all repository subtypes.
 */
@SelectiveInformation("${name}")
public interface Repository extends GenericEntity {
    EntityType<Repository> T = EntityTypes.T(Repository.class);

    /** Owned configuration/expertise. Nullable only for legacy records awaiting migration. */
    @Unique
    RepositoryNature getNature(); void setNature(RepositoryNature value);

    String name = "name";

    /** Stable endpoint name; unique within the instance. */
    @Mandatory
    @Indexed
    @Unique
    String getName();
    void setName(String name);

    /** Cache payloads locally on each replica; evaluated on the physical content owner. */
    @Initializer("true")
    Boolean getUseFileCache();
    void setUseFileCache(Boolean value);

    String description = "description";

    /** Optional human-readable description. */
    String getDescription();
    void setDescription(String description);
    String format = "format";
    @Mandatory
    @Initializer("maven")
    PackageFormat getFormat();
    void setFormat(PackageFormat format);

    String rules = "rules";
    /** Applied after global rules; last matching rule wins. */
    List<RepositoryRule> getRules();
    void setRules(List<RepositoryRule> rules);

    String revision = "revision";
    long getRevision();
    void setRevision(long revision);

    /** Null retains the pre-catalog rule list until explicitly upgraded. */
    AccessPolicyNode getAccessPolicy(); void setAccessPolicy(AccessPolicyNode value);
    /** Source-side consent: only these consumer repositories may use delegated read access. */
    java.util.Set<String> getDelegatedReadConsumerIds(); void setDelegatedReadConsumerIds(java.util.Set<String> value);
}

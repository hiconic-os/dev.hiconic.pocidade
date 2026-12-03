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

import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;
import java.util.List;

/**
 * Read-only composition of repository endpoints; never owns or copies parts.
 */
/** Legacy identity subtype. New repositories use Repository with an owned RepositoryNature. */
@Deprecated
public interface VirtualRepository extends Repository {
    EntityType<VirtualRepository> T = EntityTypes.T(VirtualRepository.class);

    String delegates="delegates";
    List<RepositoryDelegate> getDelegates(); void setDelegates(List<RepositoryDelegate> delegates);
    String members = "members";

    /** Ordered repository members. Conflict policy and artifact-based views are deferred. */
    /** Legacy migration field. New writes use delegates and clear members. */
    @Deprecated
    List<Repository> getMembers();
    void setMembers(List<Repository> members);

}

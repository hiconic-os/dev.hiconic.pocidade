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

/**
 * Repository of cached upstream artifacts. Cache presence does not imply a complete upstream inventory.
 */
/** Legacy identity subtype. New repositories use Repository with an owned RepositoryNature. */
@Deprecated
public interface ProxyRepository extends StoredRepository {
    EntityType<ProxyRepository> T = EntityTypes.T(ProxyRepository.class);

    String upstreamUrl = "upstreamUrl";

    /** Base URL of the upstream Maven repository; contains no credentials. */

    String getUpstreamUrl();
    void setUpstreamUrl(String upstreamUrl);

    String credentialReference = "credentialReference";

    /** Optional reference to an external secret/configuration; never a token or password. */
    String getCredentialReference();
    void setCredentialReference(String credentialReference);
}

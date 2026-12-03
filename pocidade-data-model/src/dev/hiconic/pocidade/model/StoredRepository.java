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

import com.braintribe.model.generic.annotation.Abstract;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;

/**
 * Physical owner of artifact records and stored content. Virtual repositories cannot own content.
 */
@Abstract
/** Legacy identity subtype. New repositories use Repository with an owned RepositoryNature. */
@Deprecated
public interface StoredRepository extends Repository {
    EntityType<StoredRepository> T = EntityTypes.T(StoredRepository.class);
    /** Optional upstream change feed. Native local state needs no external feed. */
    RepositoryChangeSource getChangeSource(); void setChangeSource(RepositoryChangeSource source);
    String contentFilter="contentFilter";
    /** Repository-wide content constraint; null means unrestricted. */
    ArtifactFilter getContentFilter(); void setContentFilter(ArtifactFilter value);

 /** Existing metadata is frozen on this repository/delegation path; missing content may still be fetched. */
 @com.braintribe.model.generic.annotation.Initializer("false")
 Boolean getSealed(); void setSealed(Boolean value);
}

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

import java.util.Set;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.annotation.Initializer;
import com.braintribe.model.generic.annotation.SelectiveInformation;
import com.braintribe.model.generic.annotation.meta.IndexClass;
import com.braintribe.model.generic.annotation.meta.CompoundUnique;
import com.braintribe.model.generic.annotation.meta.Indexed;
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;

/**
 * A concrete GAV owned by one physical repository. The same GAV may exist in several repositories.
 * Version is an opaque concrete string, never a dependency range or a lexical sort key.
 */
@SelectiveInformation("${groupId}:${artifactId}#${version}")
@com.braintribe.model.generic.annotation.meta.CompositeIndex({"repository", "groupId", "artifactId", "version"})
@CompoundUnique({"repository", "groupId", "artifactId", "version"})
public interface Artifact extends GenericEntity {
    EntityType<Artifact> T = EntityTypes.T(Artifact.class);

    String repository = "repository";

    /** Physical owner; virtual repository membership is derived. */
    @Mandatory
    @Indexed
    Repository getRepository();
    void setRepository(Repository repository);

    String groupId = "groupId";

    /** Dotted Maven groupId; indexed for equality and segment-prefix browsing. */
    @Mandatory
    @Indexed(type = IndexClass.metric)
    String getGroupId();
    void setGroupId(String groupId);

    String artifactId = "artifactId";

    /** Artifact name within the group. */
    @Mandatory
    @Indexed(type = IndexClass.metric)
    String getArtifactId();
    void setArtifactId(String artifactId);

    String version = "version";

    /** Concrete version; includes the base version for SNAPSHOTs. */
    @Mandatory
    String getVersion();
    void setVersion(String version);

    String releaseMarkers = "releaseMarkers";

    /** Additional release labels; never change GAV, stored bytes or embedded version identity. */
    Set<String> getReleaseMarkers();
    void setReleaseMarkers(Set<String> releaseMarkers);

    /** Explicit local publication; cached proxy records alone never advertise extra versions. */
    Boolean getLocallyPublished(); void setLocallyPublished(Boolean value);

    String state = "state";

    /** Only published artifacts are externally visible. New records start in staging. */
    @Mandatory
    @Initializer("staging")
    PublicationState getState();
    void setState(PublicationState state);
}

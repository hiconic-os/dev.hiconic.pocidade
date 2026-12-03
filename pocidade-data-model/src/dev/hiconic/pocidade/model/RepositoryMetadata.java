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

import com.braintribe.model.generic.annotation.meta.IndexClass;
import com.braintribe.model.generic.annotation.meta.CompoundUnique;
import com.braintribe.model.generic.annotation.meta.Indexed;
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;

/**
 * Maven metadata at group, artifact or base-version scope; not an artificial artifact or folder.
 * Virtual endpoints derive filtered metadata instead of owning stored metadata.
 */
@CompoundUnique({"repository", "groupId", "artifactId", "version"})
public interface RepositoryMetadata extends NamedPart {
    EntityType<RepositoryMetadata> T = EntityTypes.T(RepositoryMetadata.class);

    @Override
    @com.braintribe.model.generic.annotation.Initializer("'maven-metadata.xml'")
    String getFileName();

    @com.braintribe.model.generic.annotation.meta.Unique
    MetadataContribution getLocalContribution(); void setLocalContribution(MetadataContribution value);

    String repository = "repository";

    /** Physical owner. */
    @Mandatory
    @Indexed
    Repository getRepository();
    void setRepository(Repository repository);

    String groupId = "groupId";

    /** Group scope, also for plugin-prefix metadata. */
    @Mandatory
    @Indexed(type = IndexClass.metric)
    String getGroupId();
    void setGroupId(String groupId);

    String artifactId = "artifactId";

    /** Null for group metadata. */
    @Indexed(type = IndexClass.metric)
    String getArtifactId();
    void setArtifactId(String artifactId);

    String version = "version";

    /** Null unless this is version-scoped metadata; requires artifactId. */
    String getVersion();
    void setVersion(String version);

 /** Upstream change watermark observed before the last successful validation. */
 Long getValidatedThroughSequence(); void setValidatedThroughSequence(Long value);
}

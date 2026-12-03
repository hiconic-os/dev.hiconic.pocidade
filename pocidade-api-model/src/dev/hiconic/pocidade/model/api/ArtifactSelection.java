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
package dev.hiconic.pocidade.model.api;

import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;

public interface ArtifactSelection extends GenericEntity {
    EntityType<ArtifactSelection> T = EntityTypes.T(ArtifactSelection.class);

    String repositoryName = "repositoryName";
    @Mandatory
    String getRepositoryName();
    void setRepositoryName(String repositoryName);

    String groupIdPattern = "groupIdPattern";
    String getGroupIdPattern();
    void setGroupIdPattern(String groupIdPattern);

    String artifactIdPattern = "artifactIdPattern";
    String getArtifactIdPattern();
    void setArtifactIdPattern(String artifactIdPattern);

    String versionRange = "versionRange";
    @Mandatory
    String getVersionRange();
    void setVersionRange(String versionRange);
}

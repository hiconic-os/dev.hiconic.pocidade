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

public interface ContentSelector extends GenericEntity {
    EntityType<ContentSelector> T = EntityTypes.T(ContentSelector.class);

    String name = "name";
    String getName();
    void setName(String name);

    String groupIdPattern = "groupIdPattern";
    String getGroupIdPattern();
    void setGroupIdPattern(String groupIdPattern);

    String artifactIdPattern = "artifactIdPattern";
    String getArtifactIdPattern();
    void setArtifactIdPattern(String artifactIdPattern);

    String versionPattern = "versionPattern";
    String getVersionPattern();
    void setVersionPattern(String versionPattern);

    String classifierPattern = "classifierPattern";
    String getClassifierPattern();
    void setClassifierPattern(String classifierPattern);

    String typePattern = "typePattern";
    String getTypePattern();
    void setTypePattern(String typePattern);
}

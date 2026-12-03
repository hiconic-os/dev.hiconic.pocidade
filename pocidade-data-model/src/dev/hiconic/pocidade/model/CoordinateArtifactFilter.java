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
import com.braintribe.model.generic.reflection.*;
/** Full-match Java regexes; versionRange uses the existing VersionExpression semantics.
 * Null fields impose no constraint. An empty regex matches only an empty value. */
public interface CoordinateArtifactFilter extends ArtifactFilter {
 EntityType<CoordinateArtifactFilter> T=EntityTypes.T(CoordinateArtifactFilter.class);
 String groupIdPattern="groupIdPattern";
 String getGroupIdPattern(); void setGroupIdPattern(String value);
 String artifactIdPattern="artifactIdPattern";
 String getArtifactIdPattern(); void setArtifactIdPattern(String value);
 String versionRange="versionRange";
 String getVersionRange(); void setVersionRange(String value);
 String classifierPattern="classifierPattern";
 String getClassifierPattern(); void setClassifierPattern(String value);
 String typePattern="typePattern";
 String getTypePattern(); void setTypePattern(String value);
}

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
import com.braintribe.model.generic.annotation.meta.*;
import com.braintribe.model.generic.reflection.*;
/** Literal file at a coordinate scope. Exact filename is authoritative; inherited conventional addressing fields are unused.
 * Version is null for artifact-level files. No synthetic Artifact is required for that scope.
 */
@com.braintribe.model.generic.annotation.meta.CompositeIndex({"repository", "groupId", "artifactId", "version", "fileName"})
@CompoundUnique({"repository", "groupId", "artifactId", "version", "fileName"})
public interface NamedPart extends Part {
    EntityType<NamedPart> T = EntityTypes.T(NamedPart.class);
    String repository="repository", groupId="groupId", artifactId="artifactId", version="version", fileName="fileName";
    @Mandatory @Indexed Repository getRepository();
    void setRepository(Repository repository);
    @Mandatory @Indexed(type=IndexClass.metric) String getGroupId();
    void setGroupId(String groupId);
    @Indexed(type=IndexClass.metric) String getArtifactId();
    void setArtifactId(String artifactId);
    String getVersion();
    void setVersion(String version);
    @Mandatory String getFileName();
    void setFileName(String fileName);
}

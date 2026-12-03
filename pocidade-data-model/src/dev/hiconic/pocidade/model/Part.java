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

import com.braintribe.model.generic.annotation.Initializer;
import com.braintribe.model.generic.annotation.meta.CompoundUnique;
import com.braintribe.model.generic.annotation.meta.Indexed;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;

/**
 * A conventional artifact part, or the common supertype of a literal NamedPart.
 * The empty classifier is represented by an empty string, not null. Signatures may use types such as jar.asc.
 */
@CompoundUnique({"artifact", "classifier", "type", "resolvedVersion"})
public interface Part extends StoredContent {
    EntityType<Part> T = EntityTypes.T(Part.class);

    String artifact = "artifact";

    /** Owning artifact; its repository owns this part. */
    @Indexed
    Artifact getArtifact();
    void setArtifact(Artifact artifact);

    String classifier = "classifier";

    /** Classifier or empty string for the primary part. */
    @Initializer("''")
    String getClassifier();
    void setClassifier(String classifier);

    String type = "type";

    /** Literal filename extension, e.g. jar, pom, tar.gz or jar.asc; not Maven packaging. */
    String getType();
    void setType(String type);

    String resolvedVersion = "resolvedVersion";

    /** Concrete filename version, e.g. timestamped SNAPSHOT. Equals artifact.version for ordinary releases. */
    String getResolvedVersion();
    void setResolvedVersion(String resolvedVersion);
}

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
import java.util.*;import com.braintribe.model.generic.GenericEntity;import com.braintribe.model.generic.reflection.*;
/** Selection overlays the frozen graph and file manifest; it never reruns a version range. */
public interface DependencyImportSelection extends GenericEntity {
 EntityType<DependencyImportSelection> T=EntityTypes.T(DependencyImportSelection.class);
 String getKey();void setKey(String value);
 String getExpectedPlanRevision();void setExpectedPlanRevision(String value);
 Set<String> getExcludedArtifacts();void setExcludedArtifacts(Set<String> value);
 Set<String> getExcludedParts();void setExcludedParts(Set<String> value);
}

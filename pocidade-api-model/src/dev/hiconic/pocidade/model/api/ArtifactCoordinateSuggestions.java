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
import java.util.List;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.*;
public interface ArtifactCoordinateSuggestions extends GenericEntity {
 EntityType<ArtifactCoordinateSuggestions> T=EntityTypes.T(ArtifactCoordinateSuggestions.class);
 List<String> getSuggestions(); void setSuggestions(List<String> value);
 /** Computed across every matching visible candidate, independently of the popup limit. */
 String getCommonPrefix(); void setCommonPrefix(String value);
 /** True only when one full versioned coordinate matches, even if suggestions list a structural level. */
 boolean getUnique(); void setUnique(boolean value);
 boolean getHasMore(); void setHasMore(boolean value);
}

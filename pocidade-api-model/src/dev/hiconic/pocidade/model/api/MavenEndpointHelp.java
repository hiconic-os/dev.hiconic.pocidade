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
import com.braintribe.model.generic.reflection.*;
public interface MavenEndpointHelp extends GenericEntity {
 EntityType<MavenEndpointHelp> T=EntityTypes.T(MavenEndpointHelp.class);
 String getDescription(); void setDescription(String description);
 java.util.Map<String,String> getParameters(); void setParameters(java.util.Map<String,String> parameters);
 java.util.Map<String,String> getHeaders(); void setHeaders(java.util.Map<String,String> headers);
 java.util.Map<String,String> getMethods(); void setMethods(java.util.Map<String,String> methods);
 java.util.List<String> getExamples(); void setExamples(java.util.List<String> examples);
 java.util.List<String> getRepresentations(); void setRepresentations(java.util.List<String> representations);
}

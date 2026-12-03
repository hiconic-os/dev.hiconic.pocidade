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
import com.braintribe.model.generic.annotation.Initializer;
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.service.api.ServiceRequest;
import hiconic.rx.webapi.model.annotation.RequestMapping;
import hiconic.rx.webapi.model.meta.HttpRequestMethod;
/** Graph-only resolution. Per-coordinate read policies apply to all POM and metadata accesses. */
@RequestMapping(path="resolve",method=HttpRequestMethod.POST)
public interface ResolveArtifacts extends ResolutionRequest {
 EntityType<ResolveArtifacts> T=EntityTypes.T(ResolveArtifacts.class);
 @Mandatory String getRepositoryName(); void setRepositoryName(String value);
 @Mandatory List<String> getTerminals(); void setTerminals(List<String> value);
 @Initializer("classpath") ResolutionMode getMode(); void setMode(ResolutionMode value);
 @Initializer("compile") ResolutionScope getScope(); void setScope(ResolutionScope value);
 @Initializer("true") boolean getRespectExclusions(); void setRespectExclusions(boolean value);
 boolean getIncludeParents(); void setIncludeParents(boolean value);
 boolean getIncludeImports(); void setIncludeImports(boolean value);
 @Override EvalContext<ArtifactResolutionResult> eval(Evaluator<ServiceRequest> evaluator);
}

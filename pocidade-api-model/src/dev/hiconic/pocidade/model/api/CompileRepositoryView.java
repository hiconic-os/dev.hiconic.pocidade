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
import com.braintribe.model.artifact.analysis.AnalysisArtifactResolution;
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.service.api.ServiceRequest;
/** Compile a supplied definition analysis for inspection. Never installs it as an active repository overlay. */
@hiconic.rx.webapi.model.annotation.RequestMapping(path="repositories/view/compile",method=hiconic.rx.webapi.model.meta.HttpRequestMethod.POST)
public interface CompileRepositoryView extends RepositoryAdminRequest {
 EntityType<CompileRepositoryView> T=EntityTypes.T(CompileRepositoryView.class);
 @Mandatory String getName(); void setName(String value);
 @Mandatory AnalysisArtifactResolution getResolution(); void setResolution(AnalysisArtifactResolution value);
 @Override EvalContext<CompiledRepositoryView> eval(Evaluator<ServiceRequest> evaluator);
}

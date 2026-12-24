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
import com.braintribe.model.generic.*;
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.service.api.ServiceRequest;
import dev.hiconic.pocidade.model.*;
import java.util.*;
import hiconic.rx.webapi.model.annotation.RequestMapping;
import hiconic.rx.webapi.model.meta.HttpRequestMethod;
@RequestMapping(path="access-policy/inspect",method=HttpRequestMethod.POST)
public interface InspectAccessPolicy extends RepositoryAdminRequest {
 EntityType<InspectAccessPolicy> T=EntityTypes.T(InspectAccessPolicy.class);
 String getRepositoryName(); void setRepositoryName(String value);
 /** Optional unsaved root; omitted means current effective repository policy. */
 AccessPolicyNode getPolicy(); void setPolicy(AccessPolicyNode value);
 Set<String> getRoles(); void setRoles(Set<String> value);
 RepositoryAction getAction(); void setAction(RepositoryAction value);
 String getGroupId(); void setGroupId(String value);
 String getArtifactId(); void setArtifactId(String value);
 String getVersion(); void setVersion(String value);
 String getClassifier(); void setClassifier(String value);
 String getType(); void setType(String value);
 @Override EvalContext<AccessPolicyEvaluation> eval(Evaluator<ServiceRequest> evaluator);
}

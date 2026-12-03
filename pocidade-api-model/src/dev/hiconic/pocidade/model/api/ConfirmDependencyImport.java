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
import com.braintribe.model.generic.reflection.*;import com.braintribe.model.generic.eval.*;import com.braintribe.model.service.api.ServiceRequest;
@hiconic.rx.webapi.model.annotation.RequestMapping(path="imports/dependencies/confirm",method=hiconic.rx.webapi.model.meta.HttpRequestMethod.POST)
public interface ConfirmDependencyImport extends RepositoryAdminRequest {
 EntityType<ConfirmDependencyImport> T=EntityTypes.T(ConfirmDependencyImport.class);
 @com.braintribe.model.generic.annotation.Initializer("false")
 boolean getAcknowledgeWarnings();void setAcknowledgeWarnings(boolean value);
 String getKey();void setKey(String value);
 String getExpectedPlanRevision();void setExpectedPlanRevision(String value);
 @Override EvalContext<dev.hiconic.pocidade.model.RepositorySyncJob> eval(Evaluator<ServiceRequest> evaluator);
}

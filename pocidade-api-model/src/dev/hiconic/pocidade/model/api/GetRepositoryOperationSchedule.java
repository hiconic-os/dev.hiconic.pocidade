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
import com.braintribe.model.generic.reflection.*;
@hiconic.rx.webapi.model.annotation.RequestMapping(path="operations/schedule/get",method=hiconic.rx.webapi.model.meta.HttpRequestMethod.POST)
public interface GetRepositoryOperationSchedule extends RepositoryAdminRequest {
 EntityType<GetRepositoryOperationSchedule> T=EntityTypes.T(GetRepositoryOperationSchedule.class);
 String getRepositoryName();void setRepositoryName(String value);dev.hiconic.pocidade.model.RepositoryOperationKind getKind();void setKind(dev.hiconic.pocidade.model.RepositoryOperationKind value);
 @Override com.braintribe.model.generic.eval.EvalContext<dev.hiconic.pocidade.model.RepositoryOperationSchedule> eval(com.braintribe.model.generic.eval.Evaluator<com.braintribe.model.service.api.ServiceRequest> evaluator);

 boolean getUpstream();void setUpstream(boolean value);
}

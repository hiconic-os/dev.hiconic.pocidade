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
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.service.api.ServiceRequest;
import dev.hiconic.pocidade.model.RepositorySyncJob;
@hiconic.rx.webapi.model.annotation.RequestMapping(path="repository/syncs",method=hiconic.rx.webapi.model.meta.HttpRequestMethod.GET)
public interface ListRepositorySyncs extends RepositoryAdminRequest {
 EntityType<ListRepositorySyncs> T=EntityTypes.T(ListRepositorySyncs.class);
 String getRepositoryName(); void setRepositoryName(String value);
 @com.braintribe.model.generic.annotation.Initializer("50") int getLimit(); void setLimit(int value);
 int getOffset(); void setOffset(int value);
 @Override EvalContext<RepositorySyncPage> eval(Evaluator<ServiceRequest> evaluator);
}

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
import com.braintribe.model.generic.annotation.Initializer;
import com.braintribe.model.service.api.ServiceRequest;
import hiconic.rx.webapi.model.annotation.RequestMapping;
import hiconic.rx.webapi.model.meta.HttpRequestMethod;
@RequestMapping(path="administration/memory/clear",method=HttpRequestMethod.POST)
public interface ClearRepositoryCaches extends RepositoryAdminRequest {
 EntityType<ClearRepositoryCaches> T=EntityTypes.T(ClearRepositoryCaches.class);
 /** Null means all repositories; a composite/view includes its physical delegates. */
 String getRepositoryName(); void setRepositoryName(String value);
 boolean getIncludeDocuments(); void setIncludeDocuments(boolean value);
 @Initializer("true") boolean getCluster(); void setCluster(boolean value);
 @Override EvalContext<Boolean> eval(Evaluator<ServiceRequest> evaluator);
}

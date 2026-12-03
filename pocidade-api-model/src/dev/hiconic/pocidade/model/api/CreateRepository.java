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

import hiconic.rx.webapi.model.annotation.RequestMapping;
import hiconic.rx.webapi.model.meta.HttpRequestMethod;
import com.braintribe.model.generic.eval.EvalContext;
import com.braintribe.model.generic.eval.Evaluator;
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;
import com.braintribe.model.service.api.ServiceRequest;
import dev.hiconic.pocidade.model.Repository;

@RequestMapping(path = "repository", method = HttpRequestMethod.POST)
public interface CreateRepository extends RepositoryAdminRequest {
    EntityType<CreateRepository> T = EntityTypes.T(CreateRepository.class);

    String repository = "repository";
    @Mandatory
    Repository getRepository();
    void setRepository(Repository repository);

    /** Optional initial proxy authentication, committed with the repository. */
    String getUsername(); void setUsername(String value);
    @com.braintribe.model.generic.annotation.meta.Confidential
    String getPassword(); void setPassword(String value);

    @Override EvalContext<Repository> eval(Evaluator<ServiceRequest> evaluator);
}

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
@RequestMapping(path="access-policies",method=HttpRequestMethod.GET)
public interface ListAccessPolicies extends RepositoryAdminRequest {
 EntityType<ListAccessPolicies> T=EntityTypes.T(ListAccessPolicies.class);
 String getRepositoryName(); void setRepositoryName(String value);
 String getQuery(); void setQuery(String value);
 boolean getAllScopes(); void setAllScopes(boolean value);
 boolean getTemplates(); void setTemplates(boolean value);
 int getOffset(); void setOffset(int value);
 @com.braintribe.model.generic.annotation.Initializer("50") int getLimit(); void setLimit(int value);
 @Override EvalContext<AccessPolicyPage> eval(Evaluator<ServiceRequest> evaluator);
}

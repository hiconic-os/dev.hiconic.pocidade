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
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.service.api.ServiceRequest;
@RequestMapping(path="repository/authentication",method=HttpRequestMethod.PUT)
public interface UpdateProxyAuthentication extends RepositoryAdminRequest {
 EntityType<UpdateProxyAuthentication> T=EntityTypes.T(UpdateProxyAuthentication.class);
 @Mandatory String getName(); void setName(String name);

 long getExpectedRevision(); void setExpectedRevision(long revision);
 boolean getRemove(); void setRemove(boolean remove);
 String getUsername(); void setUsername(String username);
 /** Null keeps the current password; an explicit value replaces it. Required for initial setup. */
 @com.braintribe.model.generic.annotation.meta.Confidential
 String getPassword(); void setPassword(String password);
 @Override EvalContext<ProxyAuthenticationStatus> eval(Evaluator<ServiceRequest> evaluator);
 /** Select the separate destructive-management credential instead of the read credential. */
 boolean getAdministration();void setAdministration(boolean value);
}

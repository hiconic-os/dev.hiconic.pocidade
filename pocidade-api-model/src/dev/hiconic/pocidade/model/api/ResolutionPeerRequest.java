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
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.service.api.*;
import hiconic.rx.webapi.model.annotation.RequestMapping;
import hiconic.rx.webapi.model.meta.HttpRequestMethod;
/** Internal trusted-peer envelope, deliberately outside the public PocidadeRequest hierarchy. */
public interface ResolutionPeerRequest extends AuthorizedRequest, NonInterceptableRequest, DomainRequest {
 EntityType<ResolutionPeerRequest> T=EntityTypes.T(ResolutionPeerRequest.class);
 String getToken(); void setToken(String value);
 String getPrincipal(); void setPrincipal(String value);
 java.util.Set<String> getRoles(); void setRoles(java.util.Set<String> value);
 ResolutionOperationAction getAction(); void setAction(ResolutionOperationAction value);
 long getKnownRevision(); void setKnownRevision(long value);
 @Override default boolean system(){return true;}
}

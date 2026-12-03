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
import java.util.List;
import com.braintribe.model.service.api.DomainRequest;
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.service.api.ServiceRequest;
/** Internal-domain notification, not an ordinary repository content/admin operation. */
public interface InvalidateRepositoryCaches extends DomainRequest {
 EntityType<InvalidateRepositoryCaches> T=EntityTypes.T(InvalidateRepositoryCaches.class);
 String getAccessId(); void setAccessId(String value);
 String getSourceNodeId(); void setSourceNodeId(String value);
 boolean getResetScopes(); void setResetScopes(boolean value);
 boolean getIncludeDocuments(); void setIncludeDocuments(boolean value);
 List<RepositoryCacheNotice> getNotices(); void setNotices(List<RepositoryCacheNotice> value);
 @Override EvalContext<Boolean> eval(Evaluator<ServiceRequest> evaluator);
}

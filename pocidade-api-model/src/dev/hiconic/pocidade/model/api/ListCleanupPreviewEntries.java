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
import java.util.*;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.generic.annotation.*;
import com.braintribe.model.generic.annotation.meta.*;
import dev.hiconic.pocidade.model.*;
import com.braintribe.gm.model.reason.Reason;
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.service.api.ServiceRequest;
@hiconic.rx.webapi.model.annotation.RequestMapping(path="cleanup/entries",method=hiconic.rx.webapi.model.meta.HttpRequestMethod.GET)
public interface ListCleanupPreviewEntries extends RepositoryAdminRequest {
 EntityType<ListCleanupPreviewEntries> T=EntityTypes.T(ListCleanupPreviewEntries.class);
 @Mandatory String getKey(); void setKey(String value);
 CleanupDecision getDecision(); void setDecision(CleanupDecision value);
 String getQuery(); void setQuery(String value);
 @Initializer("'artifact'") String getOrderBy(); void setOrderBy(String value);
 boolean getDescending(); void setDescending(boolean value);
 int getOffset(); void setOffset(int value);
 @Initializer("50") int getLimit(); void setLimit(int value);
 @Override EvalContext<CleanupEntryPage> eval(Evaluator<ServiceRequest> evaluator);
}

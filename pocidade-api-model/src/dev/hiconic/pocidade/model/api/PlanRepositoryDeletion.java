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
import com.braintribe.model.generic.annotation.meta.*;
import com.braintribe.model.generic.reflection.*;
@hiconic.rx.webapi.model.annotation.RequestMapping(path="deletions/plan",method=hiconic.rx.webapi.model.meta.HttpRequestMethod.POST)
public interface PlanRepositoryDeletion extends RepositoryAdminRequest {
 EntityType<PlanRepositoryDeletion> T=EntityTypes.T(PlanRepositoryDeletion.class);
 @Mandatory String getRepositoryName(); void setRepositoryName(String value);
  String getSelectionRuleId(); void setSelectionRuleId(String value);
  String getSelectionSource(); void setSelectionSource(String value);
 @Override com.braintribe.model.generic.eval.EvalContext<dev.hiconic.pocidade.model.RepositorySyncJob> eval(com.braintribe.model.generic.eval.Evaluator<com.braintribe.model.service.api.ServiceRequest> evaluator);
 /** Default false preserves local deletion. */
 boolean getUpstream();void setUpstream(boolean value);
 /** Optional client-generated UUID; repeat requests return the same compatible operation. */
 String getIdempotencyKey();void setIdempotencyKey(String value);
 /** Optional retention policy; its immutable snapshot is evaluated inside this deletion operation. */
 String getCleanupPolicyName();void setCleanupPolicyName(String value);
}

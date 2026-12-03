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
import java.util.Map;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.resource.Resource;
import com.braintribe.model.service.api.ServiceRequest;
/** Publish to a physical native or proxy repository. Uses the caller's publish permission. */
@hiconic.rx.webapi.model.annotation.RequestMapping(path="artifacts/publication",method=hiconic.rx.webapi.model.meta.HttpRequestMethod.POST)
public interface PublishRepositoryPart extends RepositoryContentRequest {
 EntityType<PublishRepositoryPart> T=EntityTypes.T(PublishRepositoryPart.class);
 String getRepositoryName(); void setRepositoryName(String value);
 RepositoryPartAddress getPart(); void setPart(RepositoryPartAddress value);
 /** Transport adapter alternative to part; exactly one must be supplied. XML establishes metadata scope. */
 String getPath(); void setPath(String value);
 Resource getData(); void setData(Resource value);
 Map<String,String> getExpectedChecksums(); void setExpectedChecksums(Map<String,String> value);
 @Override EvalContext<PublicationResult> eval(Evaluator<ServiceRequest> evaluator);
}

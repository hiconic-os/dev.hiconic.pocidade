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
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.service.api.ServiceRequest;
import dev.hiconic.pocidade.model.*;
@hiconic.rx.webapi.model.annotation.RequestMapping(path="repositories/view-completion",method=hiconic.rx.webapi.model.meta.HttpRequestMethod.GET)
public interface CompleteViewDependencies extends RepositoryAdminRequest {
 EntityType<CompleteViewDependencies> T=EntityTypes.T(CompleteViewDependencies.class);
String getRepositoryName(); void setRepositoryName(String value);
 String getPrefix(); void setPrefix(String value);
 @Override EvalContext<ViewArtifactSuggestions> eval(Evaluator<ServiceRequest> evaluator);
}

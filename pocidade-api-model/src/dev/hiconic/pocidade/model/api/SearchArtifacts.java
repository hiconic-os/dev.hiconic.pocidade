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

import java.util.List;
import java.util.Set;
import java.util.Map;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.annotation.Abstract;
import com.braintribe.model.generic.annotation.Initializer;
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.eval.EvalContext;
import com.braintribe.model.generic.eval.Evaluator;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;
import com.braintribe.model.service.api.ServiceRequest;
import com.braintribe.model.pagination.HasPagination;
import com.braintribe.model.pagination.Paginated;
import hiconic.rx.webapi.model.annotation.RequestMapping;
import hiconic.rx.webapi.model.meta.HttpRequestMethod;
import dev.hiconic.pocidade.model.PublicationState;

@RequestMapping(path = "artifacts/search", method = HttpRequestMethod.GET)
public interface SearchArtifacts extends ArtifactBrowseRequest {
    EntityType<SearchArtifacts> T = EntityTypes.T(SearchArtifacts.class);

    String query = "query";
    String getQuery();
    void setQuery(String query);

    @Initializer("artifacts")
    ArtifactSearchMode getMode();
    void setMode(ArtifactSearchMode mode);
    String getGroupId();
    void setGroupId(String groupId);
    String getArtifactId();
    void setArtifactId(String artifactId);
    String getVersion();
    void setVersion(String version);

    /** Optional saved selection rule, evaluated over visible known versions before search terms and pagination. */
    String getSelectionRuleId();
    void setSelectionRuleId(String selectionRuleId);

    @Override EvalContext<ArtifactSearchPage> eval(Evaluator<ServiceRequest> evaluator);
    @com.braintribe.model.generic.annotation.Initializer("groupId")
    ArtifactOrder getOrderBy();
    void setOrderBy(ArtifactOrder orderBy);
    boolean getDescending();
    void setDescending(boolean descending);
}

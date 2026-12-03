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

import com.braintribe.model.generic.annotation.Initializer;
import hiconic.rx.webapi.model.annotation.RequestMapping;
import hiconic.rx.webapi.model.meta.HttpRequestMethod;
import com.braintribe.model.generic.eval.EvalContext;
import com.braintribe.model.generic.eval.Evaluator;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;
import com.braintribe.model.service.api.ServiceRequest;
import dev.hiconic.pocidade.model.PackageFormat;

@RequestMapping(path = "repositories", method = HttpRequestMethod.GET)
public interface ListRepositories extends RepositoryAdminRequest {
    EntityType<ListRepositories> T = EntityTypes.T(ListRepositories.class);

    String format = "format";
    PackageFormat getFormat();
    void setFormat(PackageFormat format);

    String offset = "offset";
    @Initializer("0")
    int getOffset();
    void setOffset(int offset);

    String limit = "limit";
    @Initializer("50")
    int getLimit();
    void setLimit(int limit);

    /** Name substring, or full-name glob when * or ? occurs. Applied before pagination. */
    String getQuery();
    void setQuery(String query);

    @Override EvalContext<RepositoryPage> eval(Evaluator<ServiceRequest> evaluator);
    @com.braintribe.model.generic.annotation.Initializer("name")
    RepositoryOrder getOrderBy();
    void setOrderBy(RepositoryOrder orderBy);
    boolean getDescending();
    void setDescending(boolean descending);
}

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
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;
import dev.hiconic.pocidade.model.Repository;
import java.util.List;

public interface RepositoryPage extends GenericEntity {
    EntityType<RepositoryPage> T = EntityTypes.T(RepositoryPage.class);

    String repositories = "repositories";
    List<Repository> getRepositories();
    void setRepositories(List<Repository> repositories);

    String hasMore = "hasMore";
    boolean getHasMore();
    void setHasMore(boolean hasMore);
}

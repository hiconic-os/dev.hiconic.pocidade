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
package dev.hiconic.pocidade.model;
import java.util.*;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.generic.annotation.*;
import com.braintribe.model.generic.annotation.meta.*;

/** Legacy identity subtype. New repositories use Repository with an owned RepositoryNature. */
@Deprecated
public interface ViewRepository extends Repository {
 EntityType<ViewRepository> T=EntityTypes.T(ViewRepository.class);
  @Indexed Repository getBase(); void setBase(Repository value);
  List<String> getViewDependencies(); void setViewDependencies(List<String> value);
 @Initializer("any") ViewQuality getQuality(); void setQuality(ViewQuality value);
 @Initializer("false") Boolean getDevelopmentMode(); void setDevelopmentMode(Boolean value);
 /** View repository names/selectors are mapped explicitly onto nodes in the base graph. */
 Map<String,String> getRepositoryMappings(); void setRepositoryMappings(Map<String,String> value);
 @Initializer("60L") Long getRefreshSeconds(); void setRefreshSeconds(Long value);
}

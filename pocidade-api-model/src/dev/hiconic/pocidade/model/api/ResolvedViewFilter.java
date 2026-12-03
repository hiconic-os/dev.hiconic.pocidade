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
import dev.hiconic.pocidade.model.*;
import java.util.*;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.generic.annotation.*;
import com.braintribe.model.generic.annotation.meta.*;

public interface ResolvedViewFilter extends ArtifactFilter {
 EntityType<ResolvedViewFilter> T=EntityTypes.T(ResolvedViewFilter.class);
 /** Transient compiled mc filter; never a stored repository configuration. */
 @Mandatory com.braintribe.devrock.model.repository.filters.ArtifactFilter getDefinition(); void setDefinition(com.braintribe.devrock.model.repository.filters.ArtifactFilter value);
 String getGeneration(); void setGeneration(String value);
}

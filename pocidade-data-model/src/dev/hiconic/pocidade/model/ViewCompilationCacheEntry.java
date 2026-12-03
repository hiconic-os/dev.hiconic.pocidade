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

import java.util.Date;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.annotation.meta.*;
import com.braintribe.model.generic.reflection.*;

/** Disposable compiler artifact. Its payload is opaque to the data model, never a live view projection. */
public interface ViewCompilationCacheEntry extends GenericEntity {
 EntityType<ViewCompilationCacheEntry> T=EntityTypes.T(ViewCompilationCacheEntry.class);
 @Indexed @Unique @Mandatory String getKey(); void setKey(String value);
 @Mandatory String getCompilerFormat(); void setCompilerFormat(String value);
 @Indexed @Mandatory String getRepositoryName(); void setRepositoryName(String value);
 @Mandatory String getPayload(); void setPayload(String value);
 @Mandatory String getPayloadSha256(); void setPayloadSha256(String value);
 @Indexed @Mandatory Date getCreatedAt(); void setCreatedAt(Date value);
}

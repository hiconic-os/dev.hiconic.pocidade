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
import java.util.Map;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.annotation.meta.*;
import com.braintribe.model.generic.reflection.*;
/** Assertions uploaded before their base content. Never exposed as downloadable content. */
@CompoundUnique({"repository","path"})
public interface PendingChecksum extends GenericEntity {
 EntityType<PendingChecksum> T=EntityTypes.T(PendingChecksum.class);
 @Indexed Repository getRepository(); void setRepository(Repository value);
 String getPath(); void setPath(String value);
 Map<String,String> getChecksums(); void setChecksums(Map<String,String> value);
}

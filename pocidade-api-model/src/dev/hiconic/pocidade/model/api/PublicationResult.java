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
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.*;
import dev.hiconic.pocidade.model.ContentOrigin;
public interface PublicationResult extends GenericEntity {
 EntityType<PublicationResult> T=EntityTypes.T(PublicationResult.class);
 String getPath(); void setPath(String value);
 boolean getCreated(); void setCreated(boolean value);
 boolean getUnchanged(); void setUnchanged(boolean value);
 Long getSize(); void setSize(Long value);
 Map<String,String> getChecksums(); void setChecksums(Map<String,String> value);
 ContentOrigin getOrigin(); void setOrigin(ContentOrigin value);
}

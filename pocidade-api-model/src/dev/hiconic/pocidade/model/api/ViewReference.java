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

public interface ViewReference extends GenericEntity {
 EntityType<ViewReference> T=EntityTypes.T(ViewReference.class);
 String getOwnerRepository(); void setOwnerRepository(String value);
 String getGroupId(); void setGroupId(String value);
 String getArtifactId(); void setArtifactId(String value);
 String getVersion(); void setVersion(String value);
 /** definition, descriptor or lock; kept separate for future retention reasoning. */
 String getKind(); void setKind(String value);
 /** Quality of the view issuing this reference; null/any means not classified. */
 ViewQuality getQuality(); void setQuality(ViewQuality value);
 String getRequestedVersion(); void setRequestedVersion(String value);
 String getVia(); void setVia(String value);
}

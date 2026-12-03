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

public interface RepositoryChangeRecord extends GenericEntity {
 EntityType<RepositoryChangeRecord> T=EntityTypes.T(RepositoryChangeRecord.class);
 @Indexed long getSequence(); void setSequence(long sequence);
 @Indexed String getOwner(); void setOwner(String owner);
 @Indexed String getGroupId(); void setGroupId(String value);
 @Indexed String getArtifactId(); void setArtifactId(String value);
 String getVersion(); void setVersion(String value);
 boolean getDeleted(); void setDeleted(boolean value);
 boolean getExternalInvalidation(); void setExternalInvalidation(boolean value);
}

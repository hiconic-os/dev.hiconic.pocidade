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
import com.braintribe.model.generic.annotation.meta.*;
import com.braintribe.model.generic.reflection.*;

public interface StoragePayload extends GenericEntity {
 EntityType<StoragePayload> T=EntityTypes.T(StoragePayload.class);
 @Unique @Indexed String getKey(); void setKey(String value);
  com.braintribe.model.resource.source.ResourceSource getSource(); void setSource(com.braintribe.model.resource.source.ResourceSource value);
  Set<com.braintribe.model.resource.source.ResourceSource> getSources(); void setSources(Set<com.braintribe.model.resource.source.ResourceSource> value);
  long getReferences(); void setReferences(long value);
  boolean getDeleting(); void setDeleting(boolean value);
  Date getDeletionLeaseUntil(); void setDeletionLeaseUntil(Date value);
 String getDeletionOwner(); void setDeletionOwner(String value);
}

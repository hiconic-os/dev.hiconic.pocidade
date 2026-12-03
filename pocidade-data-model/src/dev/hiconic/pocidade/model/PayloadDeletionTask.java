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

@CompoundUnique({"jobKey","payloadKey"})
public interface PayloadDeletionTask extends GenericEntity {
 EntityType<PayloadDeletionTask> T=EntityTypes.T(PayloadDeletionTask.class);
 @Indexed String getJobKey(); void setJobKey(String value);
 @Indexed String getPayloadKey(); void setPayloadKey(String value);
  boolean getCompleted(); void setCompleted(boolean value);
  boolean getRetained(); void setRetained(boolean value);
  long getBytes(); void setBytes(long value);
}

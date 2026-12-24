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
import com.braintribe.model.generic.*;
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.service.api.ServiceRequest;
import dev.hiconic.pocidade.model.*;
import java.util.*;
public interface AccessPolicyTraceEntry extends GenericEntity {
 EntityType<AccessPolicyTraceEntry> T=EntityTypes.T(AccessPolicyTraceEntry.class);
 String getPath(); void setPath(String value);
 String getName(); void setName(String value);
 String getKind(); void setKind(String value);
 String getResult(); void setResult(String value);
 String getExplanation(); void setExplanation(String value);
 boolean getTerminal(); void setTerminal(boolean value);
 String getPolicyId(); void setPolicyId(String value);
 long getRevision(); void setRevision(long value);
}

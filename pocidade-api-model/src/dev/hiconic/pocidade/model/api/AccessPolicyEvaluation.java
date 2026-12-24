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
public interface AccessPolicyEvaluation extends GenericEntity {
 EntityType<AccessPolicyEvaluation> T=EntityTypes.T(AccessPolicyEvaluation.class);
 boolean getAllowed(); void setAllowed(boolean value);
 boolean getDecided(); void setDecided(boolean value);
 boolean getTerminal(); void setTerminal(boolean value);
 String getRulePath(); void setRulePath(String value);
 String getError(); void setError(String value);
 List<AccessPolicyTraceEntry> getEntries(); void setEntries(List<AccessPolicyTraceEntry> value);
}

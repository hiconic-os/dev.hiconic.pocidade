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
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.service.api.*;
import hiconic.rx.webapi.model.annotation.RequestMapping;
import hiconic.rx.webapi.model.meta.HttpRequestMethod;
public interface ResolutionOperationStatus extends GenericEntity {
 EntityType<ResolutionOperationStatus> T=EntityTypes.T(ResolutionOperationStatus.class);
 String getToken(); void setToken(String value);
 ResolutionOperationState getState(); void setState(ResolutionOperationState value);
 long getRevision(); void setRevision(long value);
 boolean getUnchanged(); void setUnchanged(boolean value);
 long getStartedAt(); void setStartedAt(long value);
 long getExpiresAt(); void setExpiresAt(long value);
 ResolveArtifacts getRequest(); void setRequest(ResolveArtifacts value);
 java.util.List<ResolutionOperationPhase> getPhases(); void setPhases(java.util.List<ResolutionOperationPhase> value);
 com.braintribe.gm.model.reason.Reason getFailure(); void setFailure(com.braintribe.gm.model.reason.Reason value);
}

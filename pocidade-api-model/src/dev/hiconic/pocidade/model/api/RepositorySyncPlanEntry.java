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
import java.util.*;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.*;
public interface RepositorySyncPlanEntry extends GenericEntity {
 EntityType<RepositorySyncPlanEntry> T=EntityTypes.T(RepositorySyncPlanEntry.class);
 ArtifactCoordinates getArtifact(); void setArtifact(ArtifactCoordinates value);
 String getWarning(); void setWarning(String value);
 List<String> getFailedPaths();void setFailedPaths(List<String> value);
 List<com.braintribe.gm.model.reason.Reason> getTransferFailures();void setTransferFailures(List<com.braintribe.gm.model.reason.Reason> value);
 String getExplanation(); void setExplanation(String value);
 long getPartCount(); void setPartCount(long value);
 long getLogicalBytes(); void setLogicalBytes(long value);
 boolean getCompleted();void setCompleted(boolean value);
 boolean getDescriptorOnly();void setDescriptorOnly(boolean value);
 String getLicenseInfo();void setLicenseInfo(String value);
}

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
public interface ArtifactInspection extends GenericEntity {
 EntityType<ArtifactInspection> T=EntityTypes.T(ArtifactInspection.class);
 ArtifactCoordinates getArtifact();void setArtifact(ArtifactCoordinates value);
 java.util.List<LicenseObservation> getLicenses();void setLicenses(java.util.List<LicenseObservation> value);
 java.util.List<PartObservation> getParts();void setParts(java.util.List<PartObservation> value);
 boolean getDescriptorOnly();void setDescriptorOnly(boolean value);
 String getWarning();void setWarning(String value);
 @com.braintribe.model.generic.annotation.Initializer("true") boolean getSelected();void setSelected(boolean value);
 int getExistingParts();void setExistingParts(int value);
}

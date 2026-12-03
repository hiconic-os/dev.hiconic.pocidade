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
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.annotation.meta.*;
import com.braintribe.model.generic.reflection.*;
/** Temporary frozen discovery inventory. Selected results live separately in RepositorySyncItem. */
@CompoundUnique({"jobKey","coordinate"})
@CompositeIndex({"jobKey","family","coordinate"})
public interface RepositoryPlanningEntry extends GenericEntity {
 EntityType<RepositoryPlanningEntry> T=EntityTypes.T(RepositoryPlanningEntry.class);
 @Indexed String getJobKey();void setJobKey(String value);
 String getFamily();void setFamily(String value);
 String getCoordinate();void setCoordinate(String value);
 String getSourceIdentity();void setSourceIdentity(String value);
 String getSourceRevision();void setSourceRevision(String value);
 Long getPartCount();void setPartCount(Long value);
 Long getBytes();void setBytes(Long value);
 /** Structured license observations, including declaring coordinates; not an approval verdict. */
 String getLicenseInfo();void setLicenseInfo(String value);
 /** This coordinate is required only as a POM input, not as an enriched solution. */
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getDescriptorOnly();void setDescriptorOnly(Boolean value);
}

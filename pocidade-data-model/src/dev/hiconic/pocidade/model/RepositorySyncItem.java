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
@CompoundUnique({"jobKey","coordinate"})
public interface RepositorySyncItem extends GenericEntity {
 EntityType<RepositorySyncItem> T=EntityTypes.T(RepositorySyncItem.class);
 @Indexed String getJobKey(); void setJobKey(String value);
 String getSelectionExplanation(); void setSelectionExplanation(String value);
 String getCoordinate(); void setCoordinate(String value);
 boolean getDiscovered(); void setDiscovered(boolean value);
 boolean getCompleted(); void setCompleted(boolean value);
 /** Checksum assertions from authenticated upstream inventory, keyed by full checksum path. */
 Map<String,String> getChecksumAssertions(); void setChecksumAssertions(Map<String,String> value);
 Set<String> getReflectedPaths(); void setReflectedPaths(Set<String> value);
 List<String> getPaths(); void setPaths(List<String> value);
 Set<String> getOptionalPaths(); void setOptionalPaths(Set<String> value);
 Set<String> getSkippedPaths(); void setSkippedPaths(Set<String> value);
 Set<String> getCompletedPaths(); void setCompletedPaths(Set<String> value);
 String getDeletionRevision(); void setDeletionRevision(String value);
 @com.braintribe.model.generic.annotation.Initializer("0L") Long getPlannedParts(); void setPlannedParts(Long value);
 @com.braintribe.model.generic.annotation.Initializer("0L") Long getPlannedBytes(); void setPlannedBytes(Long value);
 /** Stable backend-specific version identity; no credentials. */
 String getUpstreamVersionId();void setUpstreamVersionId(String value);
 /** Idempotent child operation on a remote Pocidade, shared by a bounded batch. */
 String getRemoteDeletionKey();void setRemoteDeletionKey(String value);
 /** Structured license observations, including declaring coordinates; not an approval verdict. */
 /** Coordinate-level sync warning; completed means examined, not that payloads were copied. */
 @MaxLength(4096) String getSyncWarning(); void setSyncWarning(String value);
 /** Bounded path-to-Reason document; failed files remain outside completedPaths. */
 @MaxLength(1048576) String getTransferFailures();void setTransferFailures(String value);
 String getImportWarning();void setImportWarning(String value);
 String getLicenseInfo();void setLicenseInfo(String value);
 /** This coordinate is required only as a POM input, not as an enriched solution. */
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getDescriptorOnly();void setDescriptorOnly(Boolean value);
 java.util.Set<String> getImportExistingPaths();void setImportExistingPaths(java.util.Set<String> value);
}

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

public interface CleanupPolicy extends GenericEntity {
 EntityType<CleanupPolicy> T=EntityTypes.T(CleanupPolicy.class);
 @Indexed @Unique @Mandatory String getName(); void setName(String value);
 long getRevision(); void setRevision(long value);
 @Indexed @Mandatory String getTargetRepositoryName(); void setTargetRepositoryName(String value);
 String getGroupIdPattern(); void setGroupIdPattern(String value);
 String getArtifactIdPattern(); void setArtifactIdPattern(String value);
 String getVersionRange(); void setVersionRange(String value);
 @Initializer("7") int getMinimumAgeDays(); void setMinimumAgeDays(int value);
 @Initializer("minor") CleanupLatestStrategy getLatestStrategy(); void setLatestStrategy(CleanupLatestStrategy value);
 @Initializer("true") boolean getProtectReleaseMarkers(); void setProtectReleaseMarkers(boolean value);
 @Initializer("true") boolean getProtectRelatedViews(); void setProtectRelatedViews(boolean value);
 @Initializer("any") ViewQuality getRelatedViewQuality(); void setRelatedViewQuality(ViewQuality value);
 Set<String> getSelectedViewRepositories(); void setSelectedViewRepositories(Set<String> value);
 List<CleanupViewRoot> getAdditionalViewRoots(); void setAdditionalViewRoots(List<CleanupViewRoot> value);
}

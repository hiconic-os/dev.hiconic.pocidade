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
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;
import java.util.List;

public interface ArtifactDeletionPlan extends GenericEntity {
    EntityType<ArtifactDeletionPlan> T = EntityTypes.T(ArtifactDeletionPlan.class);

    String artifacts = "artifacts";
    List<ArtifactAddress> getArtifacts();
    void setArtifacts(List<ArtifactAddress> artifacts);

    String partCount = "partCount";
    long getPartCount();
    void setPartCount(long partCount);

    String logicalBytes = "logicalBytes";
    long getLogicalBytes();
    void setLogicalBytes(long logicalBytes);

    String confirmationToken = "confirmationToken";
    String getConfirmationToken();
    void setConfirmationToken(String confirmationToken);
}

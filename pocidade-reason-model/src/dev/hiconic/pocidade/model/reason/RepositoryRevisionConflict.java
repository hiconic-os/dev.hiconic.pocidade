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
package dev.hiconic.pocidade.model.reason;

import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;

public interface RepositoryRevisionConflict extends RepositoryReason {
    EntityType<RepositoryRevisionConflict> T = EntityTypes.T(RepositoryRevisionConflict.class);

    String expectedRevision = "expectedRevision";
    long getExpectedRevision();
    void setExpectedRevision(long expectedRevision);

    String actualRevision = "actualRevision";
    long getActualRevision();
    void setActualRevision(long actualRevision);
}

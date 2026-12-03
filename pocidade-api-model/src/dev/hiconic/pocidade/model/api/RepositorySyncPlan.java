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
public interface RepositorySyncPlan extends com.braintribe.model.pagination.Paginated {
 EntityType<RepositorySyncPlan> T=EntityTypes.T(RepositorySyncPlan.class);
 String getKey(); void setKey(String value);
 String getRepositoryName(); void setRepositoryName(String value);
 String getSelectionName(); void setSelectionName(String value);
 String getSelectionSource(); void setSelectionSource(String value);
 String getSelectionFingerprint(); void setSelectionFingerprint(String value);
 boolean getReady(); void setReady(boolean value);
 int getInventoryArtifacts(); void setInventoryArtifacts(int value);
 int getTotalArtifacts(); void setTotalArtifacts(int value);
 int getExcludedArtifacts(); void setExcludedArtifacts(int value);
 List<RepositorySyncPlanEntry> getItems(); void setItems(List<RepositorySyncPlanEntry> value);
 String getCleanupPolicySnapshot();void setCleanupPolicySnapshot(String value);
 DependencyImportSpecification getDependencyImport();void setDependencyImport(DependencyImportSpecification value);
}

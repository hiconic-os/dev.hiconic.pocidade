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
import com.braintribe.model.generic.base.EnumBase;
import com.braintribe.model.generic.reflection.*;
public enum RepositorySyncPhase implements EnumBase<RepositorySyncPhase>{
 queued, resolvingDependencies, reviewingImport, importingParts, savingInventory, readingInventory, readingPartInventory, restoringInventory, evaluatingRule, checkingViews, resolvingViewDependencies, savingPlan, synchronizing, reflectingParts, downloadingParts, refreshingMetadata, verifyingInventory, indexingPayloadReferences, preparingDeletion, deletingArtifacts, releasingPayloads, deletingUpstreamVersions, repairingUpstreamMetadata;
 public static final EnumType<RepositorySyncPhase> T=EnumTypes.T(RepositorySyncPhase.class);
 @Override public EnumType<RepositorySyncPhase> type(){return T;}
}

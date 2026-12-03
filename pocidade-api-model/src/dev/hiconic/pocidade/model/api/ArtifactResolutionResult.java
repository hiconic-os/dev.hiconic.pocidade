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
import com.braintribe.model.artifact.analysis.AnalysisArtifactResolution;
/** Serializable graph response shared by the UI and remote consumers; no part payloads. */
public interface ArtifactResolutionResult extends GenericEntity {
 EntityType<ArtifactResolutionResult> T=EntityTypes.T(ArtifactResolutionResult.class);
 String getRepositoryName(); void setRepositoryName(String value);
 ResolveArtifacts getRequest(); void setRequest(ResolveArtifacts value);
 AnalysisArtifactResolution getResolution(); void setResolution(AnalysisArtifactResolution value);
 /** Exact POM inputs observed by MC for an import, including redirects and compiler-only dependencies. */
 java.util.List<InventoryPart> getDescriptorInputs(); void setDescriptorInputs(java.util.List<InventoryPart> value);
 java.util.List<ArtifactInspection> getInspections();void setInspections(java.util.List<ArtifactInspection> value);
 long getElapsedMillis(); void setElapsedMillis(long value);
 DependencyImportSelection getImportSelection();void setImportSelection(DependencyImportSelection value);
}

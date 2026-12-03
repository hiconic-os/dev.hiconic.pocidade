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
import java.util.*;import com.braintribe.model.generic.GenericEntity;import com.braintribe.model.generic.reflection.*;
/** Credentials/session are deliberately absent from persisted import inputs. */
public interface DependencyImportSpecification extends GenericEntity {
 EntityType<DependencyImportSpecification> T=EntityTypes.T(DependencyImportSpecification.class);
 @com.braintribe.model.generic.annotation.Initializer("any")
 dev.hiconic.pocidade.model.ImportLicenseExpectation getLicenseExpectation();void setLicenseExpectation(dev.hiconic.pocidade.model.ImportLicenseExpectation value);
 String getSourceRepositoryName();void setSourceRepositoryName(String value);
 String getTargetRepositoryName();void setTargetRepositoryName(String value);
 List<String> getTerminals();void setTerminals(List<String> value);
 @com.braintribe.model.generic.annotation.Initializer("transitive") ResolutionMode getMode();void setMode(ResolutionMode value);
 @com.braintribe.model.generic.annotation.Initializer("runtime") ResolutionScope getScope();void setScope(ResolutionScope value);
 /** Empty parts/mandatoryParts reflect all available files. POMs are always retained. */
 List<String> getParts();void setParts(List<String> value);
 List<String> getMandatoryParts();void setMandatoryParts(List<String> value);
 @com.braintribe.model.generic.annotation.Initializer("{runtime}") java.util.Set<ResolutionScope> getScopes();void setScopes(java.util.Set<ResolutionScope> value);
 boolean getIncludeOptional();void setIncludeOptional(boolean value);
}

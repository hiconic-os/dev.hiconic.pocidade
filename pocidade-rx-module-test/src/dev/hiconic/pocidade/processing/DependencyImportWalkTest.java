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
package dev.hiconic.pocidade.processing;
import org.junit.Test;import static org.junit.Assert.*;import java.util.*;import dev.hiconic.pocidade.model.api.*;import com.braintribe.model.artifact.analysis.AnalysisDependency;
public class DependencyImportWalkTest {
 private AnalysisDependency dependency(String scope,boolean optional){var d=AnalysisDependency.T.create();d.setScope(scope);d.setOptional(optional);return d;}
 @Test public void runtimeDownloadExcludesTestProvidedAndOptionalButKeepsStructuralInputs(){var spec=DependencyImportSpecification.T.create();assertEquals(Set.of(ResolutionScope.runtime),spec.getScopes());for(String scope:List.of("compile","runtime","parent","import","relocation"))assertTrue(scope,DependencyImportWalk.accepts(dependency(scope,false),spec));for(String scope:List.of("test","provided","system"))assertFalse(scope,DependencyImportWalk.accepts(dependency(scope,false),spec));assertFalse(DependencyImportWalk.accepts(dependency("compile",true),spec));spec.setIncludeOptional(true);assertTrue(DependencyImportWalk.accepts(dependency("runtime",true),spec));assertFalse(DependencyImportWalk.accepts(dependency("test",true),spec));}
 @Test public void explicitlySelectedScopesAreCombinedWithoutClasspathClashRules(){var spec=DependencyImportSpecification.T.create();spec.setScopes(Set.of(ResolutionScope.compile,ResolutionScope.test));assertTrue(DependencyImportWalk.accepts(dependency("provided",false),spec));assertTrue(DependencyImportWalk.accepts(dependency("test",false),spec));assertFalse(DependencyImportWalk.accepts(dependency("runtime",false),spec));var context=DependencyImportWalk.context(spec);assertTrue(context.includeParentDependencies());assertTrue(context.includeImportDependencies());assertTrue(context.includeRelocationDependencies());assertTrue(context.lenient());}
}

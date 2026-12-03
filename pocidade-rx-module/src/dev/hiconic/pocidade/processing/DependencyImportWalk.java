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
import java.util.*;import com.braintribe.devrock.mc.api.transitive.*;import com.braintribe.model.artifact.analysis.AnalysisDependency;import dev.hiconic.pocidade.model.api.*;
/** Jinni download-artifacts semantics, without classpath clash reduction. */
final class DependencyImportWalk {
 static boolean accepts(AnalysisDependency d,DependencyImportSpecification spec){
  String scope=Objects.requireNonNullElse(d.getScope(),"compile");
  if(scope.equals("parent")||scope.equals("import")||scope.equals("relocation"))return true;
  if(d.getOptional()&&!spec.getIncludeOptional())return false;
  for(var selected:spec.getScopes())if(switch(selected){case compile->scope.equals("compile")||scope.equals("provided");case runtime->scope.equals("compile")||scope.equals("runtime");case test->scope.equals("compile")||scope.equals("test");})return true;
  return false;
 }
 static TransitiveResolutionContext context(DependencyImportSpecification spec){return TransitiveResolutionContext.build().includeParentDependencies(true).includeImportDependencies(true).includeRelocationDependencies(true).includeStandardDependencies(true).respectExclusions(true).dependencyFilter(d->accepts(d,spec)).lenient(true).done();}
}

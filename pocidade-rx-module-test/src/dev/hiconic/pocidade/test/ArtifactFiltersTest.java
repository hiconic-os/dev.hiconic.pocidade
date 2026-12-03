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
package dev.hiconic.pocidade.test;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.processing.*;
import dev.hiconic.pocidade.model.reason.InvalidArtifactFilter;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
public class ArtifactFiltersTest {
 @Test public void compositionAndPartialMetadataCoordinatesUseThreeValuedLogic() {
  var c=CoordinateArtifactFilter.T.create();c.setGroupIdPattern("dev\\.company(?:\\..*)?");c.setVersionRange("[1.0,2.0)");c.setClassifierPattern("");ArtifactFilters.validate(c);
  assertTrue(ArtifactFilters.permits(c,new RepositoryPolicies.Address("dev.company","lib","1.2","","jar")));
  assertFalse(ArtifactFilters.permits(c,new RepositoryPolicies.Address("dev.company","lib","2.0","","jar")));
  assertFalse(ArtifactFilters.permits(c,new RepositoryPolicies.Address("dev.other","lib","1.2","","jar")));
  assertFalse(ArtifactFilters.permits(c,new RepositoryPolicies.Address("dev.company","lib","1.2","sources","jar")));
  var unknown=new RepositoryPolicies.Address("dev.company","lib",null,null,null);
  assertEquals(ArtifactFilters.Match.unknown,ArtifactFilters.evaluate(c,unknown));
  var not=ArtifactFilterGroup.T.create();not.setOperator(FilterOperator.not);not.setOperands(List.of(c));ArtifactFilters.validate(not);
  assertEquals(ArtifactFilters.Match.unknown,ArtifactFilters.evaluate(not,unknown));
  var any=ArtifactFilterGroup.T.create();any.setOperator(FilterOperator.any);any.setOperands(List.of());assertFalse(ArtifactFilters.permits(any,unknown));
  any.setOperator(FilterOperator.all);assertTrue(ArtifactFilters.permits(any,unknown));
 }
 @Test public void invalidPatternsRangesAndCyclesHaveTypedReasons() {
  var c=CoordinateArtifactFilter.T.create();c.setGroupIdPattern("[");invalid(c);
  c.setGroupIdPattern(null);c.setVersionRange("");invalid(c);
  var g=ArtifactFilterGroup.T.create();g.setOperands(List.of(g));invalid(g);
  g.setOperands(List.of());g.setOperator(FilterOperator.not);invalid(g);
 }
 private void invalid(ArtifactFilter filter){try{ArtifactFilters.validate(filter);fail();}catch(UnsatisfiedMaybeTunneling e){assertTrue(e.getMaybe().whyUnsatisfied() instanceof InvalidArtifactFilter);}}
}

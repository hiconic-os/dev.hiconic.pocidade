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
import static org.junit.Assert.*;
import org.junit.Test;
import dev.hiconic.pocidade.model.*;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
public class ArtifactRuleCompilerTest {
 @Test public void sharedGrammarPreservesGlobSegmentsNegationAndUnknownVersions(){
  var filter=ArtifactRuleCompiler.compile(RuleLanguage.parse("(groupId is \"com.aspose\" or groupId matches \"com.aspose.**\") and not artifactId is \"excluded\" and version in \"[1.0,2.0)\"",id->null));
  assertEquals(ArtifactFilters.Match.yes,ArtifactFilters.evaluate(filter,new RepositoryPolicies.Address("com.aspose.deep.group","lib","1.4",null,null)));
  assertEquals(ArtifactFilters.Match.unknown,ArtifactFilters.evaluate(filter,new RepositoryPolicies.Address("com.aspose","lib",null,null,null)));
  assertEquals(ArtifactFilters.Match.no,ArtifactFilters.evaluate(filter,new RepositoryPolicies.Address("com.other","lib",null,null,null)));
  assertEquals(ArtifactFilters.Match.no,ArtifactFilters.evaluate(filter,new RepositoryPolicies.Address("com.aspose","excluded","1.4",null,null)));
 }
 @Test public void fuzzyRangesKeepTheirPrefixMeaning(){var filter=ArtifactRuleCompiler.compile(RuleLanguage.parse("version in \"1.2~\"",id->null));assertEquals(ArtifactFilters.Match.yes,ArtifactFilters.evaluate(filter,new RepositoryPolicies.Address("g","a","1.2.17",null,null)));assertEquals(ArtifactFilters.Match.no,ArtifactFilters.evaluate(filter,new RepositoryPolicies.Address("g","a","1.3.0",null,null)));}
 @Test public void aggregateRulesAreRejectedEvenInsideBooleanExpressions(){for(String source:new String[]{"latest(\"#.#~\")","groupId is \"test\" and requiredByViews(artifactId matches \"*-view\")"})try{ArtifactRuleCompiler.compile(RuleLanguage.parse(source,id->null));fail(source);}catch(UnsatisfiedMaybeTunneling expected){assertTrue(expected.getMaybe().whyUnsatisfied() instanceof dev.hiconic.pocidade.model.reason.InvalidSelectionRule);}}
 @Test public void serverIgnoresSpoofedExpandedSource(){var rule=RuleArtifactFilter.T.create();rule.setSource("groupId is \"allowed\"");rule.setExpandedSource("groupId matches \"**\"");ArtifactRuleCompiler.prepare(rule,null,java.util.Set.of(),null);assertEquals(ArtifactFilters.Match.no,ArtifactFilters.evaluate(rule,new RepositoryPolicies.Address("other","lib",null,null,null)));}
 @Test public void newDelegatesAreExclusiveAndNativeHasNoRoutingConfiguration(){assertEquals(Boolean.TRUE,RepositoryDelegate.T.create().getExclusive());assertNull(NativeNature.T.findProperty("contentFilter"));assertNull(NativeNature.T.findProperty("dominanceFilter"));assertNull(NativeNature.T.findProperty("changeSource"));}
}

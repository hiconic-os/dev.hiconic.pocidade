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
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import dev.hiconic.pocidade.model.*;

public class AccessPolicyEvaluatorTest {
 private static final RepositoryPolicies.Address ADDRESS=new RepositoryPolicies.Address("org.example","library","1.0","","jar");
 private AccessRule rule(String name,RuleEffect effect,boolean terminal,String... roles){var r=AccessRule.T.create();r.setName(name);r.setEffect(effect);r.setTerminal(terminal);r.setEveryone(roles.length==0);r.setRoles(new HashSet<>(List.of(roles)));r.setActions(EnumSet.of(RepositoryAction.download));return r;}
 private AccessPolicySequence sequence(AccessPolicyNode... rules){var s=AccessPolicySequence.T.create();s.setPolicies(new ArrayList<>(List.of(rules)));return s;}
 private AccessPolicyEvaluator.Lookup lookup(Map<String,NamedAccessPolicy> named){return new AccessPolicyEvaluator.Lookup(){public NamedAccessPolicy policy(String id){return named.get(id);}public boolean content(AccessRule r,RepositoryPolicies.Address a){return true;}};}
 private AccessPolicyEvaluator.Result eval(AccessPolicyNode a,AccessPolicyNode b,String... roles){return AccessPolicyEvaluator.evaluate(a,b,Set.of(roles),RepositoryAction.download,ADDRESS,lookup(Map.of()),true);}
 @Test public void cascadeKeepsLastMatchingDecisionWithoutImplicitSpecificity(){
  var first=rule("public",RuleEffect.allow,false);var second=rule("blocked",RuleEffect.deny,false,"blocked");var third=rule("exception",RuleEffect.allow,false,"trusted");
  assertTrue(eval(sequence(first,second,third),sequence(),"blocked","trusted").allowed());
  var deny=eval(sequence(first,second,third),sequence(),"blocked");assertFalse(deny.allowed());assertTrue(deny.decided());assertEquals("overridden",deny.steps().get(1).result());
  assertFalse(eval(sequence(),sequence()).allowed());assertFalse(eval(sequence(),sequence()).decided());
 }
 @Test public void terminalDecisionStopsOuterAndLocalSequences(){
  var nested=sequence(rule("suspended",RuleEffect.deny,true,"suspended"));
  var result=eval(sequence(nested,rule("reader",RuleEffect.allow,false,"reader")),sequence(rule("local",RuleEffect.allow,false)),"suspended","reader");
  assertFalse(result.allowed());assertTrue(result.terminal());assertEquals(2,result.steps().stream().filter(step->step.result().equals("skipped")).count());
  assertTrue(eval(sequence(rule("override",RuleEffect.allow,true)),sequence(rule("later deny",RuleEffect.deny,true))).allowed());
 }
 @Test public void referencesPreserveAbstentionAndRevision(){
  var named=NamedAccessPolicy.T.create();named.setPolicyId("shared");named.setRevision(7);named.setPolicy(sequence(rule("writers",RuleEffect.allow,false,"writer")));
  var reference=AccessPolicyReference.T.create();reference.setPolicyId("shared");
  var result=AccessPolicyEvaluator.evaluate(sequence(rule("base",RuleEffect.allow,false),reference),sequence(),Set.of("reader"),RepositoryAction.download,ADDRESS,lookup(Map.of("shared",named)),true);
  assertTrue(result.allowed());assertEquals(7,result.steps().stream().filter(step->step.kind().equals("reference")).findFirst().get().revision());
 }
 @Test public void missingAndCyclicReferencesFailClosedEvenAfterAnAllow(){
  var reference=AccessPolicyReference.T.create();reference.setPolicyId("missing");
  var result=eval(sequence(rule("allow",RuleEffect.allow,false),reference),sequence());assertFalse(result.allowed());assertNotNull(result.error());
  var self=sequence();self.getPolicies().add(self);assertFalse(eval(self,sequence()).allowed());assertNotNull(eval(self,sequence()).error());
 }
 @Test public void compiledDefinitionsAreReusedAcrossRolesAndInvalidatedExplicitly(){
  var repository=Repository.T.create();repository.setName("one");repository.setRevision(1);
  var cache=new AccessPolicyCache();var global=sequence();var local=sequence(rule("readers",RuleEffect.allow,false,"reader"));
  var first=cache.get(null,repository,1,local);assertSame(first,cache.get(null,repository,1,local));
  for(int i=0;i<10000;i++){assertTrue(first.decide(Set.of("reader"),RepositoryAction.download,ADDRESS).allowed());assertFalse(first.decide(Set.of("other"),RepositoryAction.download,ADDRESS).allowed());}
  assertNotSame(first,cache.get(null,repository,2,local));cache.invalidate();assertNotSame(first,cache.get(null,repository,1,local));
 }
 @Test public void legacyPatternsPreserveTheirExactMeaningInTheCompiledProgram(){
  var old=RepositoryRule.T.create();old.setName("legacy");old.setEveryone(true);old.setEffect(RuleEffect.allow);old.setActions(EnumSet.of(RepositoryAction.download));var selector=ContentSelector.T.create();selector.setGroupIdPattern("org\\.example(?:\\..*)?");selector.setClassifierPattern("");old.setSelector(selector);
  var global=sequence();var local=AccessPolicyEvaluator.legacy(List.of(old));var snapshot=new AccessPolicySnapshot(null,List.of(global,local));
  for(String group:List.of("org.example","org.example.deep","org.examples","com.other"))for(String classifier:List.of("","sources")){var address=new RepositoryPolicies.Address(group,"lib","1",classifier,"jar");assertEquals(RepositoryPolicies.decide(List.of(),List.of(old),Set.of(),RepositoryAction.download,address).allowed(),snapshot.decide(Set.of(),RepositoryAction.download,address).allowed());}
 }
 @Test public void nestedSequencesFlattenToTheSameDecisions(){
  var a=rule("a",RuleEffect.allow,false,"a");var b=rule("b",RuleEffect.deny,false,"b");var c=rule("c",RuleEffect.allow,false,"c");
  for(var roles:List.of(Set.<String>of(),Set.of("a"),Set.of("a","b"),Set.of("a","b","c"))){
   var flat=AccessPolicyEvaluator.evaluate(sequence(a,b,c),sequence(),roles,RepositoryAction.download,ADDRESS,lookup(Map.of()),false);
   var nested=AccessPolicyEvaluator.evaluate(sequence(sequence(a),sequence(b,sequence(c))),sequence(),roles,RepositoryAction.download,ADDRESS,lookup(Map.of()),false);
   assertEquals(flat.allowed(),nested.allowed());assertEquals(flat.decided(),nested.decided());
  }
 }
 private String condition(String source){
  var document=dev.hiconic.pocidade.model.api.RuleDocument.T.create();document.setFormatVersion(1);document.setExpression(RuleLanguage.parse(source,name->null));
  var output=new java.io.ByteArrayOutputStream();new com.braintribe.codec.marshaller.yaml.YamlMarshaller().marshall(output,document);return output.toString(java.nio.charset.StandardCharsets.UTF_8);
 }
 @Test public void partConditionsRemainUnknownRatherThanMatchingByNegationWhenFactsAreMissing(){
  var rule=rule("non-source",RuleEffect.allow,false);rule.setConditionDocument(condition("not classifier is \"sources\" and type is \"jar\""));
  var program=new AccessPolicySnapshot(null,List.of(sequence(rule)));
  assertFalse(program.decide(Set.of(),RepositoryAction.download,new RepositoryPolicies.Address("g","a","1",null,"jar")).allowed());
  assertTrue(program.decide(Set.of(),RepositoryAction.download,new RepositoryPolicies.Address("g","a","1","","jar")).allowed());
  assertFalse(program.decide(Set.of(),RepositoryAction.download,new RepositoryPolicies.Address("g","a","1","sources","jar")).allowed());
 }
 @Test public void aggregateConditionsCannotEnterTheAuthorizationProgram(){
  var rule=rule("invalid",RuleEffect.allow,false);rule.setConditionDocument(condition("latest(\"#.#~\")"));
  try{new AccessPolicySnapshot(null,List.of(sequence(rule)));fail("Aggregate selection must be rejected");}catch(IllegalArgumentException expected){}
 }
 @Test public void compiledAndExplainedDecisionsAgreeForNestedTerminalRules(){
  var roots=List.<AccessPolicyNode>of(sequence(rule("base",RuleEffect.allow,false),sequence(rule("blocked",RuleEffect.deny,true,"blocked"))),sequence(rule("writer",RuleEffect.allow,false,"writer")));
  var program=new AccessPolicySnapshot(null,roots);
  for(var roles:List.of(Set.<String>of(),Set.of("writer"),Set.of("blocked"),Set.of("writer","blocked"))){var trace=AccessPolicyEvaluator.evaluate(program.roots().get(0),program.roots().get(1),roles,RepositoryAction.download,ADDRESS,program,true);assertEquals(trace.allowed(),program.decide(roles,RepositoryAction.download,ADDRESS).allowed());}
 }

}

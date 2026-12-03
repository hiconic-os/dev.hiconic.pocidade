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
import java.util.*;
import org.junit.Test;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.rule.*;
public class RuleLanguageTest {
 private static RuleExpression parse(String text){return RuleLanguage.parse(text,key->key.equals("known")?"stable-id":null);}
 private static RuleEvaluator.ArtifactKey a(String group,String artifact,String version){return new RuleEvaluator.ArtifactKey(group,artifact,version);}
 private static Set<RuleEvaluator.ArtifactKey> selected(String source,RuleEvaluator.ArtifactKey... items){return new RuleEvaluator(List.of(items),id->parse("groupId is \"foo\""),c->Set.of()).evaluate(parse(source));}
 @Test public void wordsParenthesesAndNotHavePredictablePrecedence(){var root=parse("not groupId is \"foo\" and artifactId matches \"*-view\" or groupId is \"bar\"");String text=RuleLanguage.format(root,id->"known");assertEquals(text,RuleLanguage.format(parse(text),id->"known"));var foo=a("foo","app-view","1.0");var other=a("other","app-view","1.0");var bar=a("bar","anything","1.0");assertEquals(Set.of(other,bar),selected(text,foo,other,bar));}
 @Test public void groupGlobsDistinguishOneSegmentAndDeepDescendants(){var direct=a("foo.bar.tools","a","1");var deep=a("foo.bar.tools.internal","a","1");var base=a("foo.bar","a","1");assertEquals(Set.of(direct),selected("groupId matches \"foo.bar.*\"",direct,deep,base));assertEquals(Set.of(direct,deep),selected("groupId matches \"foo.bar.**\"",direct,deep,base));}
 @Test public void latestPatternsUseVersionOrderingAndArtifactIdentity(){var old=a("foo","a","1.0.2");var latest=a("foo","a","1.0.10");var next=a("foo","a","1.1.0");var other=a("foo","b","1.0.1");assertEquals(Set.of(latest,next,other),selected("latest(\"#.#~\")",old,latest,next,other));assertEquals(Set.of(latest,other),selected("latest(\"[1.0,1.1)\")",old,latest,next,other));assertEquals(Set.of(latest,other),selected("latest(\"1.0~\")",old,latest,next,other));assertEquals(Set.of(next,other),selected("latest(\"~\")",old,latest,next,other));}
 @Test public void andDoesNotNarrowTheUniverseSeenByLatest(){var older=a("foo","a","1.0");var newer=a("foo","a","1.8");assertTrue(selected("version in \"[1.0,1.5)\" and latest(\"#~\")",older,newer).isEmpty());assertTrue(selected("latest(\"#~\") and version in \"[1.0,1.5)\"",older,newer).isEmpty());}
 @Test public void referencesResolveToStableIdsAndQuotedStringsKeepTheirContent(){var e=parse("@known and artifactId is \"quote\\\"slash\\\\\"");String text=RuleLanguage.format(e,id->"known");assertEquals(text,RuleLanguage.format(parse(text),id->"known"));assertEquals(Set.of("stable-id"),RuleLanguage.references(e));}
 @Test public void diagnosticsRejectUnknownNamesFieldsAndUnspecifiedQualifierPatterns(){for(String source:List.of("@missing","unknown is \"x\"","groupId in \"x\"","latest(\"#.#.#-#~\")","groupId matches \"unterminated")){try{parse(source);fail(source);}catch(UnsatisfiedMaybeTunneling expected){assertTrue(expected.getMaybe().whyUnsatisfied() instanceof dev.hiconic.pocidade.model.reason.InvalidSelectionRule);}}}
 @Test public void releaseViewCandidatesSeeFullUniverseBeforeOuterGroupFilter(){
  var gm=a("gm","lib","1.0");var view=a("release.other","platform-release","2.0");var root=parse("groupId is \"gm\" and requiredByViews(artifactId matches \"*-release\", quality: \"release\")");var called=new java.util.concurrent.atomic.AtomicBoolean();var evaluator=new RuleEvaluator(List.of(gm,view),id->null,(candidates,quality)->{called.set(true);assertEquals(Set.of(view),candidates);assertEquals(RuleViewQuality.release,quality);return Set.of(gm);});assertEquals(Set.of(gm),evaluator.evaluate(root));assertTrue(called.get());String printed=RuleLanguage.format(root,id->id);assertEquals(printed,RuleLanguage.format(parse(printed),id->id));assertTrue(evaluator.explanation(root,gm).contains("requiredByViews"));
 }
}

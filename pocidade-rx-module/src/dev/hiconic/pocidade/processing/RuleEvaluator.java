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
import java.util.function.*;
import java.util.regex.Pattern;
import com.braintribe.model.version.Version;
import dev.hiconic.pocidade.model.rule.*;
/** Every operand sees one universe. Only aggregate results are retained for selection explanations. */
final class RuleEvaluator {
 record ArtifactKey(String groupId,String artifactId,String version){String coordinate(){return groupId+":"+artifactId+"#"+version;}}
 private final Set<ArtifactKey> universe;private final Function<String,RuleExpression> rules;
 private final BiFunction<Set<ArtifactKey>,RuleViewQuality,Set<ArtifactKey>> views;
 private final Map<String,Set<ArtifactKey>> memo=new HashMap<>();private final Set<String> path=new HashSet<>();
 private final Map<RuleExpression,Set<ArtifactKey>> aggregates=new IdentityHashMap<>();
 private final Map<RuleComparison,Predicate<ArtifactKey>> comparisons=new IdentityHashMap<>();
 private Function<RuleViews,Set<ArtifactKey>> preparedViews;
 RuleEvaluator withViewSelections(Function<RuleViews,Set<ArtifactKey>> value){preparedViews=value;return this;}
 private Function<ArtifactKey,String> viewWitness=item->null;
 RuleEvaluator(Collection<ArtifactKey> universe,Function<String,RuleExpression> rules,Function<Set<ArtifactKey>,Set<ArtifactKey>> views){this(universe,rules,(items,quality)->views.apply(items));}
 RuleEvaluator(Collection<ArtifactKey> universe,Function<String,RuleExpression> rules,BiFunction<Set<ArtifactKey>,RuleViewQuality,Set<ArtifactKey>> views){this.universe=Set.copyOf(universe);this.rules=rules;this.views=views;}
 RuleEvaluator viewWitness(Function<ArtifactKey,String> witness){viewWitness=witness;return this;}
 Set<ArtifactKey> evaluate(RuleExpression expression){RuleLanguage.validate(expression);return select(expression,0);}
 private static void check(){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException("Rule selection interrupted");}
 private Predicate<ArtifactKey> comparison(RuleComparison c){return comparisons.computeIfAbsent(c,rule->{var glob=rule.getOperator()==RuleComparisonOperator.matches?glob(rule.getValue(),rule.getField()==RuleField.groupId):null;var version=rule.getField()==RuleField.version?RuleLanguage.range(rule.getValue()):null;return item->{String value=switch(rule.getField()){case groupId->item.groupId();case artifactId->item.artifactId();case version->item.version();case classifier,type->throw new IllegalArgumentException("Part fields require the access-condition profile");};return version!=null?version.matches(Version.parse(value)):glob!=null?glob.matcher(value).matches():rule.getValue().equals(value);};});}
 private Set<ArtifactKey> select(RuleExpression expression,int depth){check();if(depth>64)RuleLanguage.invalid("depth","Evaluation exceeds maximum reference depth",1,1);
  if(expression instanceof RuleReference r){var cached=memo.get(r.getRuleId());if(cached!=null)return cached;if(!path.add(r.getRuleId()))RuleLanguage.invalid("cycle","Cyclic rule reference",1,1);try{var selected=Set.copyOf(select(rules.apply(r.getRuleId()),depth+1));memo.put(r.getRuleId(),selected);return selected;}finally{path.remove(r.getRuleId());}}
  if(expression instanceof RuleComparison c){var result=new HashSet<ArtifactKey>();var predicate=comparison(c);for(var item:universe){check();if(predicate.test(item))result.add(item);}return result;}
  if(expression instanceof RuleLatest l){var pattern=LatestVersionPattern.parse(l.getPattern());var best=new HashMap<String,Version>();var buckets=new HashMap<ArtifactKey,String>();for(var item:universe){check();Version version=Version.parse(item.version());String bucket=pattern.bucket(version);if(bucket==null)continue;String key=item.groupId()+":"+item.artifactId()+"#"+bucket;buckets.put(item,key);var previous=best.get(key);if(previous==null||version.compareTo(previous)>0)best.put(key,version);}var result=new HashSet<ArtifactKey>();buckets.forEach((item,bucket)->{if(Version.parse(item.version()).compareTo(best.get(bucket))==0)result.add(item);});aggregates.put(l,result);return result;}
  if(expression instanceof RuleViews v){var selected=new HashSet<>(preparedViews==null?views.apply(Set.copyOf(select(v.getCandidates(),depth+1)),Objects.requireNonNullElse(v.getQuality(),RuleViewQuality.any)):preparedViews.apply(v));selected.retainAll(universe);aggregates.put(v,selected);return selected;}
  var b=(RuleBoolean)expression;Set<ArtifactKey> result=null;for(var child:b.getOperands()){var selected=select(child,depth+1);if(b.getOperator()==RuleBooleanOperator.not){result=new HashSet<>(universe);result.removeAll(selected);}else if(result==null)result=new HashSet<>(selected);else if(b.getOperator()==RuleBooleanOperator.all)result.retainAll(selected);else result.addAll(selected);}return result==null?Set.of():result;
 }
 private boolean matches(RuleExpression e,ArtifactKey item){if(e instanceof RuleComparison c)return comparison(c).test(item);if(e instanceof RuleLatest||e instanceof RuleViews)return aggregates.getOrDefault(e,Set.of()).contains(item);if(e instanceof RuleReference r)return memo.getOrDefault(r.getRuleId(),Set.of()).contains(item);var b=(RuleBoolean)e;return switch(b.getOperator()){case all->b.getOperands().stream().allMatch(c->matches(c,item));case any->b.getOperands().stream().anyMatch(c->matches(c,item));case not->!matches(b.getOperands().get(0),item);};}
 String explanation(RuleExpression expression,ArtifactKey item){var lines=new LinkedHashSet<String>();explain(expression,item,lines,0);String text=String.join("\n",lines);return text.length()<=16384?text:text.substring(0,16384)+"\n…";}
 private void explain(RuleExpression e,ArtifactKey item,Set<String> lines,int depth){check();if(depth>64||!matches(e,item))return;if(e instanceof RuleBoolean b&&b.getOperator()!=RuleBooleanOperator.not){for(var child:b.getOperands())explain(child,item,lines,depth+1);return;}if(e instanceof RuleReference r){explain(rules.apply(r.getRuleId()),item,lines,depth+1);return;}String text=RuleLanguage.format(e,id->id);if(e instanceof RuleLatest latest){String range=LatestVersionPattern.parse(latest.getPattern()).bucket(Version.parse(item.version()));text+=" → "+range;}else if(e instanceof RuleViews){String witness=viewWitness.apply(item);if(witness!=null)text+=" → "+witness;}lines.add(text);}
 static Pattern glob(String expression,boolean segments){var pattern=new StringBuilder("^");for(int i=0;i<expression.length();i++){char c=expression.charAt(i);if(c=='*'){boolean deep=i+1<expression.length()&&expression.charAt(i+1)=='*';if(deep)i++;pattern.append(segments&&!deep?"[^.]*":".*");}else if(c=='?')pattern.append(segments?"[^.]":".");else pattern.append(Pattern.quote(String.valueOf(c)));}return Pattern.compile(pattern+"$");}
}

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

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import com.braintribe.codec.marshaller.yaml.YamlMarshaller;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.rule.*;
import dev.hiconic.pocidade.model.api.RuleDocument;

/** Request snapshot: all persistence reads happen before parallel authorization checks. */
final class AccessPolicySnapshot implements AccessPolicyEvaluator.Lookup {
 private final Map<String,NamedAccessPolicy> policies=new HashMap<>();
 private final Map<String,RuleExpression> expressions=new HashMap<>();
 private final Map<AccessRule,Function<RepositoryPolicies.Address,Boolean>> conditions=new IdentityHashMap<>();
 private PersistenceGmSession session;
 private final List<AccessPolicyNode> roots;
 private record Instruction(String name,boolean everyone,Set<String> roles,Set<RepositoryAction> actions,boolean allowed,boolean terminal,Function<RepositoryPolicies.Address,Boolean> condition){}
 private final List<Instruction> program=new ArrayList<>();private final Map<String,RuleExpression> overrides;
 AccessPolicySnapshot(PersistenceGmSession session,Collection<AccessPolicyNode> roots){this(session,roots,Map.of(),Map.of());}
 AccessPolicySnapshot(PersistenceGmSession session,Collection<AccessPolicyNode> roots,Map<String,RuleExpression> overrides){this(session,roots,overrides,Map.of());}
 AccessPolicySnapshot(PersistenceGmSession session,Collection<AccessPolicyNode> roots,Map<String,RuleExpression> overrides,Map<String,NamedAccessPolicy> policyOverrides){
  this.session=session;this.overrides=overrides;policies.putAll(policyOverrides);this.roots=roots.stream().map(AccessPolicySnapshot::detached).toList();var path=Collections.newSetFromMap(new IdentityHashMap<AccessPolicyNode,Boolean>());
  for(var root:this.roots)prepare(root,path,new HashSet<>(),0,new int[1]);
  this.session=null;
 }
 @Override public NamedAccessPolicy policy(String id){return policies.get(id);}
 @Override public boolean content(AccessRule rule,RepositoryPolicies.Address address){var predicate=conditions.get(rule);return predicate!=null&&Boolean.TRUE.equals(predicate.apply(address));}
 private void prepare(AccessPolicyNode node,Set<AccessPolicyNode> path,Set<String> references,int depth,int[] count){
  if(node==null)return;if(depth>32||++count[0]>2048||!path.add(node))throw new IllegalArgumentException("Cyclic or excessive access policy");
  try{
   if(node instanceof AccessPolicySequence sequence){for(var child:sequence.getPolicies()){if(child==null)throw new IllegalArgumentException("Missing policy node");prepare(child,path,references,depth+1,count);}}
   else if(node instanceof AccessPolicyReference ref){
    if(ref.getPolicyId()==null||!references.add(ref.getPolicyId()))throw new IllegalArgumentException("Cyclic or missing policy reference");
    try{var target=policies.get(ref.getPolicyId());if(target==null){target=session.query().entities(EntityQueryBuilder.from(NamedAccessPolicy.T).where().property("policyId").eq(ref.getPolicyId()).done()).first();if(target==null)throw new IllegalArgumentException("Referenced access policy does not exist");target=detached(target);policies.put(ref.getPolicyId(),target);}prepare(target.getPolicy(),path,references,depth+1,count);}finally{references.remove(ref.getPolicyId());}
   }else if(node instanceof AccessRule rule){
    if(rule.getEffect()==null||rule.getActions().isEmpty()||!rule.getEveryone()&&rule.getRoles().isEmpty()||rule.getRoles().stream().anyMatch(value->value==null||value.isBlank()))throw new IllegalArgumentException("Access rule requires effect, actions and a nonempty audience");
    if(rule.getActions().contains(null))throw new IllegalArgumentException("Invalid action");
    var source=rule.getConditionDocument();
    if(source==null&&rule.getConditionSource()!=null&&!rule.getConditionSource().isBlank())throw new IllegalArgumentException("Unbound access condition");
    conditions.computeIfAbsent(rule,key->{var expression=source==null?(Function<RepositoryPolicies.Address,Boolean>)(address->true):compile(document(source),new HashSet<>(),0,new int[1]);
     var selector=rule.getLegacySelector();
     if(selector==null)return expression;
     var patterns=new java.util.regex.Pattern[5];String[] values={selector.getGroupIdPattern(),selector.getArtifactIdPattern(),selector.getVersionPattern(),selector.getClassifierPattern(),selector.getTypePattern()};
     for(int i=0;i<5;i++)if(values[i]!=null)patterns[i]=java.util.regex.Pattern.compile(values[i]);
     return address->{String[] actual={address.groupId(),address.artifactId(),address.version(),address.classifier(),address.type()};for(int i=0;i<5;i++)if(patterns[i]!=null&&(actual[i]==null||!patterns[i].matcher(actual[i]).matches()))return false;return expression.apply(address);};
    });
    program.add(new Instruction(rule.getName(),rule.getEveryone(),Set.copyOf(rule.getRoles()),Set.copyOf(rule.getActions()),rule.getEffect()==RuleEffect.allow,rule.getTerminal(),conditions.get(rule)));
   }else throw new IllegalArgumentException("Unsupported access policy node");
  }finally{path.remove(node);}
 }
 List<AccessPolicyNode> roots(){return roots;}
 private static <E extends com.braintribe.model.generic.GenericEntity>E detached(E entity){if(entity==null)return null;var context=new com.braintribe.model.generic.reflection.StandardCloningContext();context.setAbsenceResolvable(true);return entity.clone(context);}
 RepositoryPolicies.Decision decide(Set<String> roles,RepositoryAction action,RepositoryPolicies.Address address){
  boolean allowed=false;String winner=null;
  for(var rule:program)if(rule.actions().contains(action)&&audience(rule,roles)&&Boolean.TRUE.equals(rule.condition().apply(address))){allowed=rule.allowed();winner=rule.name();if(rule.terminal())break;}
  return new RepositoryPolicies.Decision(allowed,winner);
 }
 private static boolean audience(Instruction rule,Set<String> roles){if(rule.everyone())return true;for(String role:rule.roles())if(roles.contains(role))return true;return false;}
 static RuleExpression document(String payload){
  if(payload==null||payload.length()>1048576)throw new IllegalArgumentException("Invalid access condition document");
  var value=new YamlMarshaller().unmarshall(new ByteArrayInputStream(payload.getBytes(StandardCharsets.UTF_8)));
  if(!(value instanceof RuleDocument document)||document.getFormatVersion()!=1)throw new IllegalArgumentException("Unsupported access condition document");
  RuleLanguage.validate(document.getExpression());return document.getExpression();
 }
 private RuleExpression expression(String id){
  if(overrides.containsKey(id))return overrides.get(id);
  return expressions.computeIfAbsent(id,key->{var value=session.query().entities(EntityQueryBuilder.from(SelectionRulePayload.T).where().property("ruleId").eq(key).done()).<SelectionRulePayload>first();if(value==null)throw new IllegalArgumentException("Referenced content rule is missing");return document(value.getPayload());});
 }
 private Function<RepositoryPolicies.Address,Boolean> compile(RuleExpression node,Set<String> references,int depth,int[] count){
  if(node==null||depth>32||++count[0]>2048)throw new IllegalArgumentException("Excessive access condition");
  if(node instanceof RuleReference ref){if(!references.add(ref.getRuleId()))throw new IllegalArgumentException("Content rule reference cycle");try{return compile(expression(ref.getRuleId()),references,depth+1,count);}finally{references.remove(ref.getRuleId());}}
  if(node instanceof RuleBoolean group){var children=group.getOperands().stream().map(child->compile(child,references,depth+1,count)).toList();
   return address->{if(group.getOperator()==RuleBooleanOperator.not){var value=children.get(0).apply(address);return value==null?null:!value;}boolean unknown=false;for(var child:children){var value=child.apply(address);if(value==null)unknown=true;else if(group.getOperator()==RuleBooleanOperator.all&&!value)return false;else if(group.getOperator()==RuleBooleanOperator.any&&value)return true;}return unknown?null:group.getOperator()==RuleBooleanOperator.all;};
  }
  if(!(node instanceof RuleComparison comparison))throw new IllegalArgumentException("Access conditions permit coordinate/part comparisons and boolean combinations only; latest and requiredByViews are not available");
  var pattern=comparison.getOperator()==RuleComparisonOperator.matches?RuleEvaluator.glob(comparison.getValue(),comparison.getField()==RuleField.groupId):null;
  var version=comparison.getField()==RuleField.version?RuleLanguage.range(comparison.getValue()):null;
  return address->{String value=switch(comparison.getField()){case groupId->address.groupId();case artifactId->address.artifactId();case version->address.version();case classifier->address.classifier();case type->address.type();};if(value==null)return null;return version!=null?version.matches(com.braintribe.model.version.Version.parse(value)):pattern!=null?pattern.matcher(value).matches():comparison.getValue().equals(value);};
 }
}

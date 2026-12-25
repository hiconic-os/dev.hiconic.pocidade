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
import dev.hiconic.pocidade.model.*;

/** An ordered cascade. Abstention is preserved through every nested sequence/reference. */
public final class AccessPolicyEvaluator {
 private AccessPolicyEvaluator(){}
 public record Step(String path,String name,String kind,String result,String explanation,boolean terminal,String policyId,long revision){}
 public record Result(boolean allowed,boolean decided,boolean terminal,String rulePath,List<Step> steps,String error){}
 public interface Lookup { NamedAccessPolicy policy(String id); boolean content(AccessRule rule,RepositoryPolicies.Address address); }
 public static Result evaluate(AccessPolicyNode policy,Set<String> roles,RepositoryAction action,RepositoryPolicies.Address address,Lookup lookup,boolean explain){
  var state=new State(roles,action,address,lookup,explain);
  try{state.visit(policy,"repository",0);return state.result(null);}catch(RuntimeException failure){return state.result("Policy evaluation failed: "+failure.getClass().getSimpleName());}
 }
 public static Result evaluate(AccessPolicyNode global,AccessPolicyNode local,Set<String> roles,RepositoryAction action,RepositoryPolicies.Address address,Lookup lookup,boolean explain){
  var state=new State(roles,action,address,lookup,explain);
  try {state.visit(global,"global",0);state.visit(local,"repository",0);return state.result(null);}
  catch(RuntimeException failure){return state.result("Policy evaluation failed: "+failure.getClass().getSimpleName());}
 }
 public static AccessPolicySequence legacy(List<RepositoryRule> rules){
  var sequence=AccessPolicySequence.T.create();sequence.setName("Existing access rules");
  for(var old:rules==null?List.<RepositoryRule>of():rules){var rule=AccessRule.T.create();rule.setName(old.getName());rule.setEveryone(old.getEveryone());rule.setRoles(old.getRoles());rule.setManualRoles(new HashSet<>(old.getRoles()));rule.setActions(old.getActions());rule.setEffect(old.getEffect());rule.setLegacySelector(old.getSelector());sequence.getPolicies().add(rule);}return sequence;
 }
 private static final class State {
  final Set<String> roles;final RepositoryAction action;final RepositoryPolicies.Address address;final Lookup lookup;final boolean explain;
  final List<Step> steps=new ArrayList<>();final Set<AccessPolicyNode> path=Collections.newSetFromMap(new IdentityHashMap<>());final Set<String> references=new HashSet<>();
  boolean allowed,decided,terminal;String rulePath;int nodes,winning=-1;
  State(Set<String> roles,RepositoryAction action,RepositoryPolicies.Address address,Lookup lookup,boolean explain){this.roles=roles;this.action=action;this.address=address;this.lookup=lookup;this.explain=explain;}
  void step(AccessPolicyNode node,String at,String kind,String result,String why,boolean stop,String id,long revision){if(explain)steps.add(new Step(at,node.getName(),kind,result,why,stop,id,revision));}
  void visit(AccessPolicyNode node,String at,int depth){
   if(node==null)return;if(++nodes>2048||depth>32||!path.add(node))throw new IllegalArgumentException("Cyclic or excessive access policy");
   try {
    if(terminal){step(node,at,"skipped","skipped","An earlier terminal rule stopped the entire cascade",false,null,0);return;}
    if(node instanceof AccessPolicySequence sequence){step(node,at,"sequence","entered","Ordered sequence",false,null,0);int index=0;for(var child:sequence.getPolicies()){if(child==null)throw new IllegalArgumentException("Missing policy node");visit(child,at+"/"+(index++),depth+1);}return;}
    if(node instanceof AccessPolicyReference ref){
     if(ref.getPolicyId()==null||!references.add(ref.getPolicyId()))throw new IllegalArgumentException("Cyclic policy reference");
     try {var target=lookup.policy(ref.getPolicyId());if(target==null)throw new IllegalArgumentException("Referenced policy is missing");step(node,at,"reference","entered","Referenced policy",false,target.getPolicyId(),target.getRevision());visit(target.getPolicy(),at+"/@"+target.getPolicyId(),depth+1);}finally{references.remove(ref.getPolicyId());}return;
    }
    if(!(node instanceof AccessRule rule))throw new IllegalArgumentException("Unsupported policy node");
    String miss=!rule.getActions().contains(action)?"Action does not match":!rule.getEveryone()&&rule.getRoles().stream().noneMatch(roles::contains)?"Audience does not match":!lookup.content(rule,address)?"Content condition does not match":null;
    if(miss!=null){step(node,at,"rule","abstain",miss,false,null,0);return;}
    if(rule.getEffect()==null)throw new IllegalArgumentException("Missing rule effect");
    if(explain&&winning>=0){var previous=steps.get(winning);steps.set(winning,new Step(previous.path(),previous.name(),previous.kind(),"overridden","A later matching rule replaced this decision",previous.terminal(),previous.policyId(),previous.revision()));}
    allowed=rule.getEffect()==RuleEffect.allow;decided=true;terminal=rule.getTerminal();rulePath=at;winning=steps.size();
    step(node,at,"rule",allowed?"allow":"deny",terminal?"Terminal decision; evaluation stops":"Matching rule",terminal,null,0);
   }finally{path.remove(node);}
  }
  Result result(String error){return new Result(error==null&&decided&&allowed,decided,terminal,rulePath,List.copyOf(steps),error);}
 }
}

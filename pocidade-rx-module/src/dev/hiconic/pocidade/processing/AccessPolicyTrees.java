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
import com.braintribe.model.generic.manipulation.DeleteMode;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
/** Owned embedded trees are copied; named policy references keep stable IDs. */
final class AccessPolicyTrees {
 private AccessPolicyTrees(){}
 static void bind(AccessPolicyNode root,String repository,Set<String> roles,SelectionRuleService selections){bind(root,repository,roles,selections,Collections.newSetFromMap(new IdentityHashMap<>()),0,new int[1]);}
 private static void bind(AccessPolicyNode node,String repository,Set<String> roles,SelectionRuleService selections,Set<AccessPolicyNode> path,int depth,int[] count){
  if(node==null||depth>32||++count[0]>2048||!path.add(node))throw new IllegalArgumentException("Missing, cyclic or excessive access policy");
  try{if(node.getName()!=null&&node.getName().length()>200)throw new IllegalArgumentException("Policy name exceeds 200 characters");
   if(node instanceof AccessRule rule){rule.setConditionDocument(selections==null?null:selections.bindAccessCondition(rule.getConditionSource(),repository,roles));if(selections==null&&rule.getConditionSource()!=null&&!rule.getConditionSource().isBlank())throw new IllegalArgumentException("Content rule service required");}
   else if(node instanceof AccessPolicySequence sequence)for(var child:sequence.getPolicies())bind(child,repository,roles,selections,path,depth+1,count);
   else if(!(node instanceof AccessPolicyReference))throw new IllegalArgumentException("Unknown access policy node");
  }finally{path.remove(node);}
 }
 static AccessPolicyNode copy(PersistenceGmSession session,AccessPolicyNode source){
  if(source==null)return null;
  AccessPolicyNode result;
  if(source instanceof AccessRule rule){var target=session.create(AccessRule.T);target.setEveryone(rule.getEveryone());target.setRoles(new HashSet<>(rule.getRoles()));target.setManualRoles(new HashSet<>(rule.getManualRoles()));target.setActions(new HashSet<>(rule.getActions()));target.setEffect(rule.getEffect());target.setTerminal(rule.getTerminal());target.setConditionSource(rule.getConditionSource());target.setConditionDocument(rule.getConditionDocument());
   if(rule.getLegacySelector()!=null){var value=rule.getLegacySelector();var selector=session.create(ContentSelector.T);selector.setName(value.getName());selector.setGroupIdPattern(value.getGroupIdPattern());selector.setArtifactIdPattern(value.getArtifactIdPattern());selector.setVersionPattern(value.getVersionPattern());selector.setClassifierPattern(value.getClassifierPattern());selector.setTypePattern(value.getTypePattern());target.setLegacySelector(selector);}result=target;
  }else if(source instanceof AccessPolicySequence sequence){var target=session.create(AccessPolicySequence.T);target.setPolicies(sequence.getPolicies().stream().map(child->copy(session,child)).toList());result=target;}
  else if(source instanceof AccessPolicyReference ref){var target=session.create(AccessPolicyReference.T);target.setPolicyId(ref.getPolicyId());result=target;}
  else throw new IllegalArgumentException("Unknown access policy node");
  result.setName(source.getName());return result;
 }
 static int count(AccessPolicyNode node){if(node==null)return 0;if(node instanceof AccessPolicySequence sequence)return sequence.getPolicies().stream().mapToInt(AccessPolicyTrees::count).sum();return 1;}
 static void delete(PersistenceGmSession session,AccessPolicyNode node){
  if(node==null)return;if(node instanceof AccessPolicySequence sequence)for(var child:List.copyOf(sequence.getPolicies()))delete(session,child);
  if(node instanceof AccessRule rule&&rule.getLegacySelector()!=null)session.deleteEntity(rule.getLegacySelector(),DeleteMode.ignoreReferences);
  session.deleteEntity(node,DeleteMode.ignoreReferences);
 }
}

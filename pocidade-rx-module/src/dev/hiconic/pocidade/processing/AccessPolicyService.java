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
import java.util.concurrent.locks.Lock;
import java.util.function.Supplier;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.*;
import com.braintribe.gm.model.security.reason.Forbidden;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.manipulation.DeleteMode;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.rule.RuleExpression;

/** Catalog administration and access probes. The hot authorization path never calls this service. */
public final class AccessPolicyService {
 private final Supplier<PersistenceGmSession> sessions;private final Lock mutation;private final ArtifactBrowser browser;
 AccessPolicyService(Supplier<PersistenceGmSession> sessions,Lock mutation,ArtifactBrowser browser){this.sessions=sessions;this.mutation=mutation;this.browser=browser;}
 private static void require(boolean value,String text){if(!value)throw new IllegalArgumentException(text);}
 private static void denied(String text){throw new UnsatisfiedMaybeTunneling(Reasons.build(Forbidden.T).text(text).toMaybe());}
 private static <E extends GenericEntity>E detached(E entity){if(entity==null)return null;var context=new com.braintribe.model.generic.reflection.StandardCloningContext();context.setAbsenceResolvable(true);return entity.clone(context);}
 void manage(String repository,Set<String> roles){
  if(repository==null){if(!browser.configurationAdministrator(roles))denied("Shared access policy management requires repository administration");return;}
  var session=sessions.get();var target=session.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repository).done()).<Repository>first();require(target!=null,"Repository does not exist");
  // Deliberately before graph compilation: a broken policy/delegation must remain repairable.
  if(browser.configurationAdministrator(roles))return;
  var scope=browser.scope(session,repository,roles,false,true);if(!scope.decide(target,roles,RepositoryAction.manage,new RepositoryPolicies.Address(null,null,null,null,null)).allowed())denied("Repository management is required");
 }
 private NamedAccessPolicy find(String id){return find(sessions.get(),id);}
 private NamedAccessPolicy find(PersistenceGmSession session,String id){var row=session.query().entities(EntityQueryBuilder.from(NamedAccessPolicy.T).where().property("policyId").eq(id).done()).<NamedAccessPolicy>first();require(row!=null,"Access policy does not exist");return row;}
 AccessPolicyNode effective(Repository repository){return repository.getAccessPolicy()==null?AccessPolicyEvaluator.legacy(repository.getRules()):repository.getAccessPolicy();}
 public RepositoryRolePage roles(ListRepositoryRoles request,Set<String> actor){manage(request.getRepositoryName(),actor);return browser.roleDirectory.page(request);}
 public AccessPolicyPage list(ListAccessPolicies request,Set<String> roles){
  require(request.getOffset()>=0&&request.getLimit()>0&&request.getLimit()<=200,"Offset/limit must be nonnegative and 1..200");
  if(!request.getAllScopes())manage(request.getRepositoryName(),roles);
  var rows=request.getTemplates()?templates():sessions.get().query().entities(EntityQueryBuilder.from(NamedAccessPolicy.T).orderBy("key").done()).<NamedAccessPolicy>list();
  String search=Objects.requireNonNullElse(request.getQuery(),"").toLowerCase(Locale.ROOT);var selected=new ArrayList<NamedAccessPolicy>();int visible=0;
  for(var row:rows){if(!request.getTemplates()&&!request.getAllScopes()&&row.getRepositoryName()!=null&&!Objects.equals(row.getRepositoryName(),request.getRepositoryName()))continue;
   try{manage(row.getRepositoryName(),roles);}catch(UnsatisfiedMaybeTunneling denied){continue;}
   if(!(row.getKey()+" "+Objects.toString(row.getName(),"")+" "+Objects.toString(row.getDescription(),"")).toLowerCase(Locale.ROOT).contains(search))continue;
   if(visible++<request.getOffset())continue;selected.add(detached(row));if(selected.size()>request.getLimit())break;
  }
  var page=AccessPolicyPage.T.create();page.setHasMore(selected.size()>request.getLimit());page.setItems(selected.stream().limit(request.getLimit()).toList());return page;
 }
 public AccessPolicyDetails get(String id,Set<String> roles){var row=find(id);manage(row.getRepositoryName(),roles);var result=AccessPolicyDetails.T.create();var copy=detached(row);refreshSources(copy.getPolicy(),copy.getRepositoryName(),roles);result.setPolicy(copy);result.setUsedBy(visibleUsers(id,roles));return result;}
 void refreshSources(AccessPolicyNode node,String repository,Set<String> roles){
  if(node instanceof AccessRule rule&&rule.getConditionDocument()!=null)rule.setConditionSource(browser.rules().accessConditionSource(rule.getConditionDocument(),repository,roles));
  else if(node instanceof AccessPolicySequence sequence)for(var child:sequence.getPolicies())refreshSources(child,repository,roles);
 }
 private List<String> visibleUsers(String id,Set<String> roles){
  var result=new ArrayList<String>();for(String user:usedBy(id))try{String repository=user.startsWith("repository:")?user.substring(11):user.startsWith("policy:")?find(user.substring(7)).getRepositoryName():null;manage(repository,roles);result.add(user);}catch(UnsatisfiedMaybeTunneling inaccessible){}return result;
 }
 private void references(AccessPolicyNode node,String repository,Map<String,NamedAccessPolicy> overrides,Set<String> path,int depth){
  if(node==null||depth>32)throw new IllegalArgumentException("Invalid access policy");
  if(node instanceof AccessPolicySequence sequence)for(var child:sequence.getPolicies())references(child,repository,overrides,path,depth+1);
  else if(node instanceof AccessPolicyReference ref){require(path.add(ref.getPolicyId()),"Access policy reference cycle");try{var target=overrides.containsKey(ref.getPolicyId())?overrides.get(ref.getPolicyId()):find(ref.getPolicyId());require(target.getRepositoryName()==null||Objects.equals(target.getRepositoryName(),repository),"A policy may reference global policies or policies of its own repository only");references(target.getPolicy(),repository,overrides,path,depth+1);}finally{path.remove(ref.getPolicyId());}}
 }
 void prepare(AccessPolicyNode root,String repository,Set<String> roles){AccessPolicyTrees.bind(root,repository,roles,browser.rules());validate(root,repository,Map.of());browser.roleDirectory.validate(root,this::find);}
 private void validate(AccessPolicyNode root,String repository,Map<String,NamedAccessPolicy> overrides){references(root,repository,overrides,new HashSet<>(),0);new AccessPolicySnapshot(sessions.get(),List.of(root),Map.of(),overrides);}
 private List<Repository> repositories(){return sessions.get().query().entities(EntityQueryBuilder.from(Repository.T).done()).list();}
 private List<NamedAccessPolicy> catalog(){return sessions.get().query().entities(EntityQueryBuilder.from(NamedAccessPolicy.T).done()).list();}
 public AccessPolicyDetails save(NamedAccessPolicy input,Set<String> roles){
  require(input!=null&&input.getKey()!=null&&input.getKey().matches("[A-Za-z][A-Za-z0-9._-]{0,99}"),"Policy key must start with a letter and contain letters, digits, dot, underscore or hyphen");
  require(input.getName()==null||input.getName().length()<=200,"Policy name exceeds 200 characters");
  require(input.getDescription()==null||input.getDescription().length()<=4000,"Policy description exceeds 4000 characters");manage(input.getRepositoryName(),roles);
  mutation.lock();String id=input.getPolicyId()==null?UUID.randomUUID().toString():input.getPolicyId();
  try{var session=sessions.get();var old=input.getPolicyId()==null?null:find(session,id);require(old==null?input.getRevision()==0:old.getRevision()==input.getRevision(),"Access policy changed; reload before saving");if(old!=null)require(Objects.equals(old.getRepositoryName(),input.getRepositoryName()),"Policy scope cannot be changed; clone it instead");
   for(var row:catalog())require(row.getPolicyId().equals(id)||!Objects.equals(row.getRepositoryName(),input.getRepositoryName())||!row.getKey().equals(input.getKey()),"Policy key already exists in this scope");
   AccessPolicyTrees.bind(input.getPolicy(),input.getRepositoryName(),roles,browser.rules());input.setPolicyId(id);var overrides=Map.of(id,input);validate(input.getPolicy(),input.getRepositoryName(),overrides);browser.roleDirectory.validate(input.getPolicy(),key->overrides.containsKey(key)?overrides.get(key):find(key));
   for(var row:catalog())if(!row.getPolicyId().equals(id))validate(row.getPolicy(),row.getRepositoryName(),overrides);
   for(var repository:repositories())validate(effective(repository),repository.getName(),overrides);
   var target=old==null?session.create(NamedAccessPolicy.T):old;var previous=target.getPolicy();target.setPolicyId(id);target.setKey(input.getKey());target.setName(input.getName());target.setDescription(input.getDescription());target.setRepositoryName(input.getRepositoryName());target.setRevision(old==null?1:old.getRevision()+1);target.setPolicy(AccessPolicyTrees.copy(session,input.getPolicy()));AccessPolicyTrees.delete(session,previous);bumpSecurityRevision(session);session.commit();
  }finally{mutation.unlock();}return get(id,roles);
 }
 private boolean uses(AccessPolicyNode root,String target,Set<String> seen){
  if(root instanceof AccessPolicyReference ref){if(ref.getPolicyId().equals(target))return true;if(!seen.add(ref.getPolicyId()))return false;return uses(find(ref.getPolicyId()).getPolicy(),target,seen);}
  if(root instanceof AccessPolicySequence sequence)return sequence.getPolicies().stream().anyMatch(child->uses(child,target,new HashSet<>(seen)));return false;
 }
 private List<String> usedBy(String id){var users=new ArrayList<String>();for(var repo:repositories())if(uses(effective(repo),id,new HashSet<>()))users.add("repository:"+repo.getName());for(var row:catalog())if(!row.getPolicyId().equals(id)&&uses(row.getPolicy(),id,new HashSet<>()))users.add("policy:"+row.getPolicyId());return users;}
 public boolean delete(String id,long revision,Set<String> roles){mutation.lock();try{var session=sessions.get();var row=find(session,id);manage(row.getRepositoryName(),roles);require(row.getRevision()==revision,"Policy changed; reload before deleting");require(usedBy(id).isEmpty(),"Access policy is referenced; remove its references first");AccessPolicyTrees.delete(session,row.getPolicy());session.deleteEntity(row,DeleteMode.ignoreReferences);bumpSecurityRevision(session);session.commit();return true;}finally{mutation.unlock();}}
 public AccessPolicyEvaluation inspect(InspectAccessPolicy request,Set<String> roles){return inspect(request,roles,false);}
 AccessPolicyEvaluation inspectForAudit(InspectAccessPolicy request){return inspect(request,Set.of(),true);}
 private AccessPolicyEvaluation inspect(InspectAccessPolicy request,Set<String> roles,boolean internal){
  if(!internal)manage(request.getRepositoryName(),roles);require(request.getAction()!=null,"An action is required");
  AccessPolicyNode first=AccessPolicySequence.T.create(),last=AccessPolicySequence.T.create();
  if(request.getRepositoryName()!=null){var repo=sessions.get().query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(request.getRepositoryName()).done()).<Repository>first();require(repo!=null,"Repository does not exist");last=request.getPolicy()==null?effective(repo):request.getPolicy();}
  else if(request.getPolicy()!=null)last=request.getPolicy();
  if(request.getPolicy()!=null)prepare(request.getPolicy(),request.getRepositoryName(),roles);
  var snapshot=new AccessPolicySnapshot(sessions.get(),List.of(first,last));var result=AccessPolicyEvaluator.evaluate(snapshot.roots().get(1),request.getRoles(),request.getAction(),new RepositoryPolicies.Address(request.getGroupId(),request.getArtifactId(),request.getVersion(),request.getClassifier(),request.getType()),snapshot,true);
  var response=AccessPolicyEvaluation.T.create();response.setAllowed(result.allowed());response.setDecided(result.decided());response.setTerminal(result.terminal());response.setRulePath(result.rulePath());response.setError(result.error());
  for(var item:result.steps()){var entry=AccessPolicyTraceEntry.T.create();entry.setPath(item.path());entry.setName(item.name());entry.setKind(item.kind());entry.setResult(item.result());entry.setExplanation(item.explanation());entry.setTerminal(item.terminal());entry.setPolicyId(item.policyId());entry.setRevision(item.revision());response.getEntries().add(entry);}
  if(request.getRepositoryName()!=null){
   var scope=browser.scope(sessions.get(),request.getRepositoryName(),request.getRoles(),false,true);
   var address=new RepositoryPolicies.Address(request.getGroupId(),request.getArtifactId(),request.getVersion(),request.getClassifier(),request.getType());
   var decisions=new HashMap<String,Boolean>();decisions.put(request.getRepositoryName(),result.allowed());boolean any=false;int branchNumber=0;
   for(var paths:scope.paths.values())for(var branch:paths){boolean allowed=true;String prefix="branch/"+(branchNumber++);
    for(var check:RepositoryDelegation.checks(branch.repositories(),branch.edges(),request.getAction())){
     String name=check.repository().getName();boolean permitted;
     if(check.delegated())permitted=true;
     else permitted=decisions.computeIfAbsent(name,key->{var local=new AccessPolicySnapshot(sessions.get(),List.of(AccessPolicySequence.T.create(),effective(check.repository())));var evaluation=AccessPolicyEvaluator.evaluate(local.roots().get(1),request.getRoles(),request.getAction(),address,local,true);
      for(var step:evaluation.steps()){var entry=AccessPolicyTraceEntry.T.create();entry.setPath(prefix+"/"+name+"/"+step.path());entry.setName(step.name());entry.setKind(step.kind());entry.setResult(step.result());entry.setExplanation(step.explanation());entry.setTerminal(step.terminal());entry.setPolicyId(step.policyId());entry.setRevision(step.revision());response.getEntries().add(entry);}return evaluation.allowed();});
     var entry=AccessPolicyTraceEntry.T.create();entry.setPath(prefix+"/"+name);entry.setName(name);entry.setKind("delegation");entry.setResult(permitted?"allow":"deny");entry.setExplanation(check.delegated()?"Source consent and consumer opt-in authorize this read edge":"Caller permissions apply to this repository");response.getEntries().add(entry);allowed&=permitted;
    }any|=allowed;
   }
   response.setAllowed(any);if(!any)response.setRulePath("repository-delegation");
  }
  return response;
 }
 static void bumpSecurityRevision(PersistenceGmSession session){
  var global=session.query().entities(EntityQueryBuilder.from(RepositorySecurity.T).where().property("key").eq("global").done()).<RepositorySecurity>first();
  if(global==null){global=session.create(RepositorySecurity.T);global.setKey("global");}global.setRevision(global.getRevision()+1);
 }
 private List<AccessPolicyNode> allRoots(){var roots=new ArrayList<AccessPolicyNode>();for(var repo:repositories())roots.add(effective(repo));for(var policy:catalog())roots.add(policy.getPolicy());return roots;}
 private boolean expressionUses(RuleExpression expression,String id,Set<String> seen){
  if(expression instanceof dev.hiconic.pocidade.model.rule.RuleReference ref){if(ref.getRuleId().equals(id))return true;if(!seen.add(ref.getRuleId()))return false;var payload=sessions.get().query().entities(EntityQueryBuilder.from(SelectionRulePayload.T).where().property("ruleId").eq(ref.getRuleId()).done()).<SelectionRulePayload>first();return payload!=null&&expressionUses(AccessPolicySnapshot.document(payload.getPayload()),id,seen);}
  if(expression instanceof dev.hiconic.pocidade.model.rule.RuleBoolean group)return group.getOperands().stream().anyMatch(child->expressionUses(child,id,new HashSet<>(seen)));return false;
 }
 private boolean nodeUsesContent(AccessPolicyNode root,String id){if(root instanceof AccessRule rule)return rule.getConditionDocument()!=null&&expressionUses(AccessPolicySnapshot.document(rule.getConditionDocument()),id,new HashSet<>());if(root instanceof AccessPolicySequence sequence)return sequence.getPolicies().stream().anyMatch(child->nodeUsesContent(child,id));return false;}
 boolean contentRuleInUse(String id){return allRoots().stream().anyMatch(root->nodeUsesContent(root,id));}
 void validateContentChange(String id,RuleExpression expression,PersistenceGmSession writer){var roots=allRoots();if(roots.stream().noneMatch(root->nodeUsesContent(root,id)))return;try{new AccessPolicySnapshot(sessions.get(),roots,Map.of(id,expression));}catch(IllegalArgumentException profile){RuleLanguage.invalid("profile","Rule is referenced by access policies: "+profile.getMessage(),1,1);}bumpSecurityRevision(writer);}
 static List<NamedAccessPolicy> templates(){
  var result=new ArrayList<NamedAccessPolicy>();
  for(String kind:List.of("public-read","allow-all","deny-all","role-read","role-publish","blocked-role")){
   var item=NamedAccessPolicy.T.create();item.setPolicyId("template:"+kind);item.setKey(kind);var rule=AccessRule.T.create();rule.setName(kind.equals("allow-all")?"Allow everything":kind);rule.setEffect(kind.equals("deny-all")||kind.equals("blocked-role")?RuleEffect.deny:RuleEffect.allow);rule.setEveryone(kind.equals("public-read")||kind.equals("allow-all")||kind.equals("deny-all"));rule.setTerminal(kind.equals("blocked-role"));
   rule.setActions(kind.equals("allow-all")||kind.equals("deny-all")||kind.equals("blocked-role")?EnumSet.allOf(RepositoryAction.class):kind.equals("role-publish")?EnumSet.of(RepositoryAction.publish):EnumSet.of(RepositoryAction.browse,RepositoryAction.download));item.setName(rule.getName());item.setPolicy(rule);result.add(item);
  }return result;
 }
}

// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.processing;

import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;
import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;

public class AccessPolicyCatalogTest extends AbstractRxTest {
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private AccessRule read(String role){var rule=AccessRule.T.create();rule.setRoles(new HashSet<>(Set.of(role)));rule.setManualRoles(Set.of(role));rule.setActions(new HashSet<>(Set.of(RepositoryAction.download)));return rule;}
 private NamedAccessPolicy named(String key,AccessPolicyNode root){var value=NamedAccessPolicy.T.create();value.setKey(key);value.setPolicy(root);return value;}
 @Test public void allowEverythingTemplateCoversEveryActionWithoutStoppingLaterRules(){
  var template=AccessPolicyService.templates().stream().filter(value->value.getKey().equals("allow-all")).findFirst().orElseThrow();
  var rule=(AccessRule)template.getPolicy();assertFalse(rule.getEveryone());assertEquals(RuleEffect.allow,rule.getEffect());assertEquals(EnumSet.allOf(RepositoryAction.class),rule.getActions());assertFalse(rule.getTerminal());assertTrue(rule.getRoles().isEmpty());assertNull(rule.getConditionSource());
 }
 @Test public void sharedUpdatesPersistRejectConflictsAndRespectReferenceDeletion(){
  var mutation=new ReentrantLock();var browser=new ArtifactBrowser(this::session,()->true,mutation,()->platformContract.serviceProcessing().systemEvaluator());var service=browser.accessPolicies();var roles=Set.of("repo-admin");
  var input=named("catalog-"+UUID.randomUUID(),read("reader"));input.setDescription("Detailed policy description. ".repeat(80));var first=service.save(input,roles).getPolicy();assertEquals(input.getDescription(),first.getDescription());assertEquals(1,first.getRevision());
  var ref=AccessPolicyReference.T.create();ref.setPolicyId(first.getPolicyId());var dependent=service.save(named("dependent-"+UUID.randomUUID(),ref),roles).getPolicy();
  assertTrue(service.get(first.getPolicyId(),roles).getUsedBy().contains("policy:"+dependent.getPolicyId()));
  try{service.delete(first.getPolicyId(),1,roles);fail("Referenced policy must not be deleted");}catch(IllegalArgumentException expected){}
  var stale=service.get(first.getPolicyId(),roles).getPolicy();first.setPolicy(read("other"));var updated=service.save(first,roles).getPolicy();assertEquals(2,updated.getRevision());
  var snapshot=new AccessPolicySnapshot(session(),List.of(ref));assertFalse(snapshot.decide(Set.of("reader"),RepositoryAction.download,new RepositoryPolicies.Address(null,null,null,null,null)).allowed());assertTrue(snapshot.decide(Set.of("other"),RepositoryAction.download,new RepositoryPolicies.Address(null,null,null,null,null)).allowed());
  try{service.save(stale,roles);fail("Stale revision must fail");}catch(IllegalArgumentException expected){}
  var cycle=AccessPolicyReference.T.create();cycle.setPolicyId(dependent.getPolicyId());updated.setPolicy(cycle);try{service.save(updated,roles);fail("Reference cycle must fail");}catch(IllegalArgumentException expected){}
  assertTrue(service.delete(dependent.getPolicyId(),dependent.getRevision(),roles));assertTrue(service.delete(first.getPolicyId(),2,roles));
 }
 @Test public void contentReferencesFollowRenamesAndRejectAggregateEdits(){
  var mutation=new ReentrantLock();var browser=new ArtifactBrowser(this::session,()->true,mutation,()->platformContract.serviceProcessing().systemEvaluator());var roles=Set.of("repo-admin");
  var save=SaveSelectionRule.T.create();save.setKey("content-"+UUID.randomUUID());save.setName("Content");save.setSource("groupId is \"org.example\"");var content=browser.rules().save(save,roles).getRule();
  var rule=read("reader");rule.setConditionSource("@"+content.getKey());var policy=browser.accessPolicies().save(named("consumer-"+UUID.randomUUID(),rule),roles).getPolicy();
  save.setRuleId(content.getRuleId());save.setExpectedRevision(content.getRevision());save.setKey(content.getKey()+"-renamed");save.setSource("groupId is \"org.other\"");var renamed=browser.rules().save(save,roles).getRule();
  var loaded=browser.accessPolicies().get(policy.getPolicyId(),roles).getPolicy();assertTrue(((AccessRule)loaded.getPolicy()).getConditionSource().contains(renamed.getKey()));
  var snapshot=new AccessPolicySnapshot(session(),List.of(loaded.getPolicy()));assertTrue(snapshot.decide(Set.of("reader"),RepositoryAction.download,new RepositoryPolicies.Address("org.other","a","1","","jar")).allowed());assertFalse(snapshot.decide(Set.of("reader"),RepositoryAction.download,new RepositoryPolicies.Address("org.example","a","1","","jar")).allowed());
  save.setExpectedRevision(renamed.getRevision());save.setSource("latest(\"#.#~\")");try{browser.rules().save(save,roles);fail("An access condition must not turn into an aggregate");}catch(com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling expected){}
  var delete=DeleteSelectionRule.T.create();delete.setRuleId(renamed.getRuleId());delete.setExpectedRevision(renamed.getRevision());try{browser.rules().delete(delete,roles);fail("Referenced selection rules must not be deleted");}catch(IllegalArgumentException expected){}
 }

 @Test public void permissionProbeChecksBothSidesOfAStoredDelegate(){
  var mutation=new ReentrantLock();var admin=new RepositoryAdministration(this::session,mutation);var browser=new ArtifactBrowser(this::session,()->true,mutation,()->platformContract.serviceProcessing().systemEvaluator());
  var source=Repository.T.create();source.setName("source-"+UUID.randomUUID());source.setFormat(PackageFormat.maven);source.setNature(NativeNature.T.create());var deny=read("reader");deny.setEffect(RuleEffect.deny);source.setAccessPolicy(deny);source=admin.save(source,true);
  var consumer=Repository.T.create();consumer.setName("consumer-"+UUID.randomUUID());consumer.setFormat(PackageFormat.maven);consumer.setAccessPolicy(read("reader"));var composite=CompositeNature.T.create();var edge=RepositoryDelegate.T.create();edge.setRepository(source);composite.getDelegates().add(edge);consumer.setNature(composite);consumer=admin.save(consumer,true);
  var probe=InspectAccessPolicy.T.create();probe.setRepositoryName(consumer.getName());probe.setRoles(Set.of("reader"));probe.setAction(RepositoryAction.download);assertFalse(browser.accessPolicies().inspect(probe,Set.of("repo-admin")).getAllowed());
  source.getDelegatedReadConsumerIds().add(consumer.getId().toString());admin.save(source,false);
  assertFalse(browser.accessPolicies().inspect(probe,Set.of("repo-admin")).getAllowed());
  ((CompositeNature)consumer.getNature()).getDelegates().get(0).setUseDelegatedAccess(true);admin.save(consumer,false);var result=browser.accessPolicies().inspect(probe,Set.of("repo-admin"));assertTrue(result.getAllowed());assertTrue(result.getEntries().stream().anyMatch(entry->entry.getExplanation().contains("Source consent")));
 }

}

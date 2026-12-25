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

/** Exercises the additive upgrade against real persistence, not just transient entities. */
public class AccessPolicyMigrationTest extends AbstractRxTest {
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 @Test public void upgradePreservesIdentityContentAndPermissionsAndIsIdempotent(){
  var session=session();var repository=session.create(Repository.T);repository.setName("policy-migration-"+UUID.randomUUID());repository.setFormat(PackageFormat.maven);repository.setNature(session.create(NativeNature.T));repository.setRevision(17);
  var allow=session.create(RepositoryRule.T);allow.setName("Readers");allow.setEveryone(false);allow.setRoles(new HashSet<>(Set.of("reader")));allow.setActions(new HashSet<>(Set.of(RepositoryAction.browse,RepositoryAction.download)));allow.setEffect(RuleEffect.allow);
  var selector=session.create(ContentSelector.T);selector.setGroupIdPattern("org\\.example(?:\\..*)?");allow.setSelector(selector);repository.getRules().add(allow);
  var deny=session.create(RepositoryRule.T);deny.setName("Suspended");deny.setRoles(new HashSet<>(Set.of("suspended")));deny.setActions(new HashSet<>(Set.of(RepositoryAction.download)));deny.setEffect(RuleEffect.deny);repository.getRules().add(deny);
  var artifact=session.create(Artifact.T);artifact.setRepository(repository);artifact.setGroupId("org.example");artifact.setArtifactId("library");artifact.setVersion("1.0");artifact.setState(PublicationState.published);session.commit();
  Object repositoryId=repository.getId(),artifactId=artifact.getId();var old=List.copyOf(repository.getRules());
  var admin=new RepositoryAdministration(this::session,new ReentrantLock());admin.migrateAccessPolicies();var upgraded=admin.get(repository.getName());assertEquals(repositoryId,upgraded.getId());assertEquals(18,upgraded.getRevision());assertNotNull(upgraded.getAccessPolicy());assertTrue(upgraded.getRules().isEmpty());
  var global=AccessPolicySequence.T.create();var program=new AccessPolicySnapshot(null,List.of(global,upgraded.getAccessPolicy()));
  for(var roles:List.of(Set.<String>of(),Set.of("reader"),Set.of("reader","suspended")))for(var action:RepositoryAction.values())for(var group:List.of("org.example","org.example.deep","org.other")){
   var address=new RepositoryPolicies.Address(group,"library","1.0","","jar");assertEquals(RepositoryPolicies.decide(List.of(),old,roles,action,address).allowed(),program.decide(roles,action,address).allowed());
  }
  admin.migrateAccessPolicies();assertEquals(18,admin.get(repository.getName()).getRevision());assertNotNull(session().query().entities(com.braintribe.model.processing.query.fluent.EntityQueryBuilder.from(Artifact.T).where().property("id").eq(artifactId).done()).first());
 }
 @Test public void globalRulesBecomeVisibleReferencesOnExistingRepositoriesOnly(){
  var s=session();RepositorySecurity state=s.query().entities(com.braintribe.model.processing.query.fluent.EntityQueryBuilder.from(RepositorySecurity.T).where().property("key").eq("global").done()).first();if(state==null){state=s.create(RepositorySecurity.T);state.setKey("global");}state.setRevision(4);
  var old=s.create(AccessRule.T);old.setRoles(Set.of("reader"));old.setActions(EnumSet.of(RepositoryAction.download));old.setEffect(RuleEffect.allow);var stopped=s.create(AccessRule.T);stopped.setRoles(Set.of("suspended"));stopped.setActions(Set.of(RepositoryAction.download));stopped.setEffect(RuleEffect.deny);stopped.setTerminal(true);var former=s.create(AccessPolicySequence.T);former.getPolicies().add(old);former.getPolicies().add(stopped);state.setAccessPolicy(former);
  var repo=s.create(Repository.T);repo.setName("inherited-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);repo.setNature(s.create(NativeNature.T));repo.setRevision(5);var local=s.create(AccessPolicySequence.T);var trusted=s.create(AccessRule.T);trusted.setRoles(Set.of("trusted"));trusted.setActions(Set.of(RepositoryAction.download));trusted.setEffect(RuleEffect.allow);local.getPolicies().add(trusted);repo.setAccessPolicy(local);s.commit();Object id=repo.getId();
  var before=new ArtifactBrowser.Scope(session(),repo.getName(),Set.of("reader"),false,true);assertFalse("Even pending legacy globals must never be applied implicitly",before.decide(repo,Set.of("reader"),RepositoryAction.download,new RepositoryPolicies.Address("g","a","1",null,null)).allowed());
  var admin=new RepositoryAdministration(this::session,new ReentrantLock());admin.migrateAccessPolicies();var loaded=admin.get(repo.getName());assertEquals(id,loaded.getId());assertEquals(6,loaded.getRevision());var root=(AccessPolicySequence)loaded.getAccessPolicy();assertTrue(root.getPolicies().get(0) instanceof AccessPolicyReference);var reference=(AccessPolicyReference)root.getPolicies().get(0);
  var snapshot=new AccessPolicySnapshot(session(),List.of(root));var address=new RepositoryPolicies.Address("g","a","1",null,null);assertTrue(snapshot.decide(Set.of("reader"),RepositoryAction.download,address).allowed());assertFalse(snapshot.decide(Set.of(),RepositoryAction.download,address).allowed());assertFalse("Migrated terminal denial must stop later local grants",snapshot.decide(Set.of("reader","suspended","trusted"),RepositoryAction.download,address).allowed());assertTrue(snapshot.decide(Set.of("trusted"),RepositoryAction.download,address).allowed());
  assertNull(admin.security().getAccessPolicy());assertTrue(admin.security().getRules().isEmpty());long revision=admin.security().getRevision();assertEquals(0,admin.migrateAccessPolicies());assertEquals(revision,admin.security().getRevision());assertEquals(6,admin.get(repo.getName()).getRevision());
  var fresh=Repository.T.create();fresh.setName("fresh-"+UUID.randomUUID());fresh.setFormat(PackageFormat.maven);fresh.setNature(NativeNature.T.create());fresh=admin.save(fresh,true);var untouched=new AccessPolicySnapshot(session(),List.of(fresh.getAccessPolicy()));assertFalse(untouched.decide(Set.of("reader"),RepositoryAction.download,address).allowed());
  var shared=session().query().entities(com.braintribe.model.processing.query.fluent.EntityQueryBuilder.from(NamedAccessPolicy.T).where().property("policyId").eq(reference.getPolicyId()).done()).<NamedAccessPolicy>first();assertNotNull(shared);assertNull(shared.getRepositoryName());
 }

 @Test public void legacyFreeFormRolesAreMarkedManualOnlyOnce(){
  var s=session();var previous=s.query().entities(com.braintribe.model.processing.query.fluent.EntityQueryBuilder.from(RepositorySecurity.T).where().property("key").eq("role-bindings-v1").done()).<RepositorySecurity>first();if(previous!=null)s.deleteEntity(previous,com.braintribe.model.generic.manipulation.DeleteMode.ignoreReferences);var first=s.create(AccessRule.T);first.setRoles(Set.of("legacy-future"));first.setActions(Set.of(RepositoryAction.download));s.commit();var admin=new RepositoryAdministration(this::session,new ReentrantLock());admin.migrateAccessRoleBindings();var loaded=session().query().entities(com.braintribe.model.processing.query.fluent.EntityQueryBuilder.from(AccessRule.T).where().property("id").eq(first.getId()).done()).<AccessRule>first();assertEquals(Set.of("legacy-future"),loaded.getManualRoles());var next=session();var verified=next.create(AccessRule.T);verified.setRoles(Set.of("verified-later"));verified.setActions(Set.of(RepositoryAction.download));next.commit();admin.migrateAccessRoleBindings();assertTrue(session().query().entities(com.braintribe.model.processing.query.fluent.EntityQueryBuilder.from(AccessRule.T).where().property("id").eq(verified.getId()).done()).<AccessRule>first().getManualRoles().isEmpty());
 }

}

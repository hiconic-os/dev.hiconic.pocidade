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
}

// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.processing;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;
import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.processing.service.common.context.UserSessionAspect;
import com.braintribe.model.processing.service.commons.StandardServiceRequestContextBuilder;
import com.braintribe.model.processing.service.common.eval.ConfigurableServiceRequestEvaluator;
import com.braintribe.model.usersession.UserSession;
import com.braintribe.model.user.User;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;

public class RepositoryConfigurationRecoveryTest extends AbstractRxTest {
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private com.braintribe.model.processing.service.api.ServiceRequestContext actor(String role){var builder=new StandardServiceRequestContextBuilder(new ConfigurableServiceRequestEvaluator());var user=User.T.create();user.setName("recovery-test");var session=UserSession.T.create();session.setUser(user);session.setEffectiveRoles(Set.of(role));builder.set(UserSessionAspect.class,session);return builder.build();}
 @Test public void configurationRecoveryDoesNotGrantContentOrOperationalManagement(){
  var lock=new ReentrantLock();var admin=new RepositoryAdministration(this::session,lock);var browser=new ArtifactBrowser(this::session,()->true,lock,()->platformContract.serviceProcessing().systemEvaluator());
  var repo=Repository.T.create();repo.setName("locked-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);repo.setNature(NativeNature.T.create());var deny=AccessRule.T.create();deny.setEveryone(true);deny.setTerminal(true);deny.setEffect(RuleEffect.deny);deny.setActions(EnumSet.allOf(RepositoryAction.class));repo.setAccessPolicy(deny);repo=admin.save(repo,true);
  var processor=new RepositoryProcessor(admin,browser);var get=GetRepository.T.create();get.setName(repo.getName());assertTrue(processor.processReasoned(actor("repo-admin"),get).isSatisfied());assertTrue(processor.processReasoned(actor("reader"),get).isUnsatisfied());
  var scope=browser.scope(session(),repo.getName(),Set.of("repo-admin"),false,true);var address=new RepositoryPolicies.Address("g","a","1.0",null,null);
  for(var action:RepositoryAction.values())assertFalse("Recovery must not grant "+action,scope.decide(repo,Set.of("repo-admin"),action,address).allowed());
  browser.setConfiguration(dev.hiconic.pocidade.model.configuration.PocidadeConfiguration.T.create());var sync=StartRepositorySync.T.create();sync.setRepositoryName(repo.getName());var rejected=processor.processReasoned(actor("repo-admin"),sync);browser.closeSync();assertTrue("Recovery alone does not permit a synchronization",rejected.isUnsatisfied());assertTrue(rejected.whyUnsatisfied() instanceof com.braintribe.gm.model.security.reason.Forbidden);
  browser.setConfigurationAdministratorRoles(Set.of("platform-supervisor","repo-admin"));assertTrue(processor.processReasoned(actor("platform-supervisor"),get).isSatisfied());assertTrue(processor.processReasoned(actor("repo-admin"),get).isSatisfied());assertTrue(processor.processReasoned(actor("admin"),get).isUnsatisfied());browser.setConfigurationAdministratorRoles(Set.of("platform-supervisor"));assertTrue("No reserved repo-admin recovery when omitted",processor.processReasoned(actor("repo-admin"),get).isUnsatisfied());browser.setConfigurationAdministratorRoles(Set.of("platform-supervisor","repo-admin"));
  // Repair a missing reference without compiling the broken policy first.
  var s=session();var broken=(Repository)s.query().entities(com.braintribe.model.processing.query.fluent.EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();var ref=s.create(AccessPolicyReference.T);ref.setPolicyId("missing-policy");broken.setAccessPolicy(ref);s.commit();
  var loaded=(Repository)processor.processReasoned(actor("repo-admin"),get).get();loaded.setAccessPolicy(AccessPolicySequence.T.create());var update=UpdateRepository.T.create();update.setRepository(loaded);assertTrue(processor.processReasoned(actor("repo-admin"),update).isSatisfied());
  assertTrue("Removed global writes must stay disabled",processor.processReasoned(actor("repo-admin"),UpdateRepositorySecurity.T.create()).isUnsatisfied());
 }
 @Test public void anOrdinaryExplicitManagerStillUsesRepositoryRules(){
  var lock=new ReentrantLock();var admin=new RepositoryAdministration(this::session,lock);var browser=new ArtifactBrowser(this::session,()->true,lock,()->platformContract.serviceProcessing().systemEvaluator());var repo=Repository.T.create();repo.setName("manager-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);repo.setNature(NativeNature.T.create());var grant=AccessRule.T.create();grant.setRoles(Set.of("maintainer"));grant.setActions(Set.of(RepositoryAction.manage));repo.setAccessPolicy(grant);repo=admin.save(repo,true);browser.accessPolicies().manage(repo.getName(),Set.of("maintainer"));
  var scope=browser.scope(session(),repo.getName(),Set.of("maintainer"),false,true);assertFalse(scope.decide(repo,Set.of("maintainer"),RepositoryAction.download,new RepositoryPolicies.Address(null,null,null,null,null)).allowed());
 }
}

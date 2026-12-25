// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.processing;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;
import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.user.Role;
import dev.hiconic.pocidade.model.*;
public class RoleBindingPersistenceTest extends AbstractRxTest {
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 @Test public void verificationAndExplicitManualIntentPersistAndUnknownSavesAreAtomic(){
  var browser=new ArtifactBrowser(this::session,()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());var directory=new ArrayList<Role>();var known=Role.T.create();known.setName("reader");directory.add(known);browser.setRoleDirectory(()->directory);var rule=AccessRule.T.create();rule.setRoles(Set.of("reader"));rule.setActions(Set.of(RepositoryAction.download));var value=NamedAccessPolicy.T.create();value.setKey("role-bindings-"+UUID.randomUUID());value.setPolicy(rule);var service=browser.accessPolicies();var saved=service.save(value,Set.of("repo-admin")).getPolicy();assertTrue(((AccessRule)saved.getPolicy()).getManualRoles().isEmpty());directory.clear();try{service.save(saved,Set.of("repo-admin"));fail("Missing catalog role needs explicit intent");}catch(IllegalArgumentException expected){}assertEquals(saved.getRevision(),service.get(saved.getPolicyId(),Set.of("repo-admin")).getPolicy().getRevision());
  ((AccessRule)saved.getPolicy()).setManualRoles(Set.of("reader"));saved=service.save(saved,Set.of("repo-admin")).getPolicy();assertEquals(Set.of("reader"),((AccessRule)saved.getPolicy()).getManualRoles());var copied=AccessPolicyTrees.copy(session(),saved.getPolicy());assertEquals(Set.of("reader"),((AccessRule)copied).getManualRoles());
 }
 @Test public void configurationDefaultsDoNotImplicitlyIncludePlatformAdministrators(){var config=dev.hiconic.pocidade.model.configuration.PocidadeConfiguration.T.create();assertEquals(Set.of("repo-admin"),config.getRepositoryConfigurationAdminRoles());}
}

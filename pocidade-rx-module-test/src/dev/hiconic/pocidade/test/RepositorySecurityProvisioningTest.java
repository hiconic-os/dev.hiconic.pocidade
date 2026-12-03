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
package dev.hiconic.pocidade.test;
import static org.junit.Assert.*;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.processing.*;
public class RepositorySecurityProvisioningTest extends AbstractRxTest {
 @Test public void provisionsOnceAndNeverRestoresRemovedPrivileges(){
  var admin=new RepositoryAdministration(()->resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade"),new ReentrantLock());
  assertEquals(0,admin.security().getRevision());admin.provisionSecurity(Set.of("repo-admin"));var first=admin.security();assertEquals(1,first.getRevision());assertTrue(RepositoryPolicies.decide(first.getRules(),List.of(),Set.of("repo-admin"),RepositoryAction.manage,new RepositoryPolicies.Address(null,null,null,null,null)).allowed());assertFalse(RepositoryPolicies.decide(first.getRules(),List.of(),Set.of(),RepositoryAction.manage,new RepositoryPolicies.Address(null,null,null,null,null)).allowed());
  var deny=RepositoryRule.T.create();deny.setName("local-denial");deny.setEffect(RuleEffect.deny);deny.setRoles(Set.of("repo-admin"));deny.setActions(Set.of(RepositoryAction.manage));assertFalse(RepositoryPolicies.decide(first.getRules(),List.of(deny),Set.of("repo-admin"),RepositoryAction.manage,new RepositoryPolicies.Address(null,null,null,null,null)).allowed());
  first.getRules().clear();var changed=admin.updateSecurity(first);admin.provisionSecurity(Set.of("repo-admin","admin"));assertEquals(changed.getRevision(),admin.security().getRevision());assertTrue(admin.security().getRules().isEmpty());
 }
}

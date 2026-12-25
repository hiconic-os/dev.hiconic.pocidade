// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.processing;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import com.braintribe.model.user.Role;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
public class RepositoryRoleDirectoryTest {
 private Role role(String name){var value=Role.T.create();value.setName(name);value.setId("id:"+name);return value;}
 private AccessRule rule(String name){var value=AccessRule.T.create();value.setRoles(Set.of(name));value.setActions(Set.of(RepositoryAction.download));return value;}
 private void rejected(Runnable operation){try{operation.run();fail("Expected validation failure");}catch(IllegalArgumentException expected){}}
 @Test public void knownRolesRequireTheActiveCatalogAndManualNamesRequireAnExplicitSubset(){
  var directory=new RepositoryRoleDirectory();directory.setProvider(()->List.of(role("reader")));var value=rule("reader");directory.validate(value,id->null);value.setRoles(Set.of("future"));rejected(()->directory.validate(value,id->null));value.setManualRoles(Set.of("future"));directory.validate(value,id->null);value.setManualRoles(Set.of("unselected"));rejected(()->directory.validate(value,id->null));
 }
 @Test public void unavailableDirectoryStillAllowsExplicitManualBindingsButNeverPretendsToVerify(){
  var directory=new RepositoryRoleDirectory();var value=rule("future");rejected(()->directory.validate(value,id->null));value.setManualRoles(Set.of("future"));directory.validate(value,id->null);var page=ListRepositoryRoles.T.create();assertFalse(directory.page(page).getAvailable());
 }
 @Test public void catalogDeletionAndReferencedDefinitionsAreRecheckedWhenSaving(){
  var directory=new RepositoryRoleDirectory();var names=new ArrayList<Role>();names.add(role("reader"));directory.setProvider(()->names);var definition=NamedAccessPolicy.T.create();definition.setPolicyId("shared");definition.setPolicy(rule("reader"));var ref=AccessPolicyReference.T.create();ref.setPolicyId("shared");directory.validate(ref,id->definition);names.clear();rejected(()->directory.validate(ref,id->definition));((AccessRule)definition.getPolicy()).setManualRoles(Set.of("reader"));directory.validate(ref,id->definition);
 }
 @Test public void retainedRolesAreInactiveForAnEveryoneAudience(){var directory=new RepositoryRoleDirectory();var value=rule("later");value.setEveryone(true);directory.validate(value,id->null);value.setEveryone(false);rejected(()->directory.validate(value,id->null));}
 @Test public void catalogUsesStablePagingAndExactNameLookupWithoutExposingUsers(){
  var directory=new RepositoryRoleDirectory();directory.setProvider(()->List.of(role("z"),role("alpha"),role("beta")));var request=ListRepositoryRoles.T.create();request.setLimit(2);var first=directory.page(request);assertTrue(first.getAvailable());assertTrue(first.getHasMore());assertEquals(List.of("alpha","beta"),first.getRoles().stream().map(RepositoryRole::getName).toList());request.setOffset(2);assertEquals("z",directory.page(request).getRoles().get(0).getName());request.setOffset(0);request.setNames(Set.of("beta","unknown"));assertEquals(List.of("beta"),directory.page(request).getRoles().stream().map(RepositoryRole::getName).toList());
 }
}

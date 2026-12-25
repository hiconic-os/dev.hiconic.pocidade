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
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;
import static org.junit.Assert.*;
import com.braintribe.gm.model.reason.Maybe;
import com.braintribe.gm.model.reason.essential.NotFound;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.reason.*;
import dev.hiconic.pocidade.processing.*;

public class RepositoryAdministrationTest extends AbstractRxTest {
    @Test public void remoteDefaultsArePrivateAndExplicit(){
        var input=Repository.T.create();input.setName("remote-private-"+UUID.randomUUID());input.setFormat(PackageFormat.maven);var nature=RemoteNature.T.create();nature.setUpstreamUrl("https://example.test/maven/");input.setNature(nature);input.setRules(List.of());input.setAccessPolicy(AccessPolicySequence.T.create());var saved=administration().save(input,true);assertTrue(saved.getNature() instanceof RemoteNature);assertEquals(2,((AccessPolicySequence)saved.getAccessPolicy()).getPolicies().size());var global=RepositoryRule.T.create();global.setEveryone(true);global.setEffect(RuleEffect.allow);global.setActions(Set.of(RepositoryAction.download));var address=new RepositoryPolicies.Address("example","artifact","1.0",null,null);assertFalse(policyDecision(global,saved,Set.of(),address));assertTrue(policyDecision(global,saved,Set.of("repo-admin"),address));
    }
    private boolean policyDecision(RepositoryRule global,Repository repository,Set<String> roles,RepositoryPolicies.Address address){
        return AccessPolicyEvaluator.evaluate(AccessPolicyEvaluator.legacy(List.of(global)),repository.getAccessPolicy(),roles,RepositoryAction.download,address,new AccessPolicyEvaluator.Lookup(){
            public NamedAccessPolicy policy(String id){return null;}
            public boolean content(AccessRule rule,RepositoryPolicies.Address value){return RepositoryPolicies.matches(rule.getLegacySelector(),value);}
        },false).allowed();
    }
    @Test public void persistsCachePolicyIndependentlyOfRepositoryNature(){
        var admin=administration();var input=Repository.T.create();input.setName("cache-policy-"+UUID.randomUUID());input.setFormat(PackageFormat.maven);input.setNature(NativeNature.T.create());input.setUseFileCache(false);
        var saved=admin.save(input,true);assertEquals(Boolean.FALSE,admin.get(saved.getName()).getUseFileCache());saved.setUseFileCache(true);admin.save(saved,false);assertEquals(Boolean.TRUE,admin.get(saved.getName()).getUseFileCache());
    }
    @Test public void repositoryPickerFiltersBeforePaginationAndTreatsRegexCharactersLiterally(){
        var admin=administration();String prefix="picker-"+UUID.randomUUID();for(String suffix:List.of("-release-a","-release-b","-dev",".release")){var repo=NativeRepository.T.create();repo.setName(prefix+suffix);repo.setFormat(PackageFormat.maven);admin.save(repo,true);}
        var query=ListRepositories.T.create();query.setQuery(prefix+"-release-?");query.setLimit(1);var processor=new RepositoryProcessor(admin);
        var first=(RepositoryPage)processor.processReasoned(null,query).get();assertEquals(prefix+"-release-a",first.getRepositories().get(0).getName());assertTrue(first.getHasMore());query.setOffset(1);var second=(RepositoryPage)processor.processReasoned(null,query).get();assertEquals(prefix+"-release-b",second.getRepositories().get(0).getName());assertFalse(second.getHasMore());
        query.setQuery(prefix+".release");query.setOffset(0);assertEquals(prefix+".release",((RepositoryPage)processor.processReasoned(null,query).get()).getRepositories().get(0).getName());
        query.setQuery(prefix.toUpperCase(java.util.Locale.ROOT));query.setLimit(50);assertEquals(4,((RepositoryPage)processor.processReasoned(null,query).get()).getRepositories().size());
    }
    private RepositoryAdministration administration() {
        AccessContract access = resolveExportContract(AccessContract.class);
        return new RepositoryAdministration(() -> access.systemSessionFactory().newSession("pocidade"), new ReentrantLock());
    }
    @Test public void crudPersistsAndReturnsStructuredConflicts() {
        RepositoryAdministration admin = administration(); RepositoryProcessor processor = new RepositoryProcessor(admin);
        NativeRepository input = NativeRepository.T.create(); input.setName("native-" + UUID.randomUUID());
        input.setFormat(PackageFormat.maven); input.setRules(List.of());
        Repository created = admin.save(input, true);
        Repository reloaded = administration().get(input.getName());
        assertEquals((Object) created.getId(), (Object) reloaded.getId()); assertEquals(1, reloaded.getRevision());
        UpdateRepository stale = UpdateRepository.T.create(); stale.setRepository(input);
        Maybe<?> conflict = processor.processReasoned(null, stale);
        assertTrue(conflict.isUnsatisfied()); assertTrue(conflict.whyUnsatisfied() instanceof RepositoryRevisionConflict);
        admin.delete(created.getName(), created.getRevision());
        GetRepository missing = GetRepository.T.create(); missing.setName(created.getName());
        assertTrue(processor.processReasoned(null, missing).whyUnsatisfied() instanceof NotFound);
    }
    @Test public void referencedRepositoriesCannotBeDeletedAndCyclesAreRejected() {
        var admin = administration(); String suffix = UUID.randomUUID().toString();
        var nativeRepo = NativeRepository.T.create(); nativeRepo.setName("native-" + suffix); nativeRepo.setFormat(PackageFormat.maven); admin.save(nativeRepo, true);
        var virtual = VirtualRepository.T.create(); virtual.setName("virtual-" + suffix); virtual.setFormat(PackageFormat.maven); virtual.setDelegates(java.util.stream.Stream.of(nativeRepo).map(member->{var edge=RepositoryDelegate.T.create();edge.setRepository(member);edge.setExclusive(false);return edge;}).toList());
        Repository savedVirtual = admin.save(virtual, true);
        var request = DeleteRepository.T.create(); request.setName(nativeRepo.getName()); request.setExpectedRevision(1);
        assertTrue(new RepositoryProcessor(admin).processReasoned(null, request).whyUnsatisfied() instanceof RepositoryInUse);
        var second = VirtualRepository.T.create(); second.setName("second-" + suffix); second.setFormat(PackageFormat.maven); second.setDelegates(java.util.stream.Stream.of(savedVirtual).map(member->{var edge=RepositoryDelegate.T.create();edge.setRepository(member);edge.setExclusive(false);return edge;}).toList());
        var savedSecond = admin.save(second, true);
        var cycleInput = VirtualRepository.T.create(); cycleInput.setName(savedVirtual.getName()); cycleInput.setFormat(PackageFormat.maven);
        cycleInput.setRevision(savedVirtual.getRevision()); cycleInput.setDelegates(java.util.stream.Stream.of(savedSecond).map(member->{var edge=RepositoryDelegate.T.create();edge.setRepository(member);edge.setExclusive(false);return edge;}).toList());
        var cycleRequest = UpdateRepository.T.create(); cycleRequest.setRepository(cycleInput);
        assertTrue(new RepositoryProcessor(admin).processReasoned(null, cycleRequest).whyUnsatisfied() instanceof RepositoryCycle);
        admin.delete(savedSecond.getName(), savedSecond.getRevision());
        admin.delete(savedVirtual.getName(), savedVirtual.getRevision()); admin.delete(nativeRepo.getName(), 1);
    }
    @Test public void invalidRegexHasDedicatedReason() {
        var policy = Repository.T.create();policy.setName("invalid-regex-"+UUID.randomUUID());policy.setFormat(PackageFormat.maven);policy.setNature(NativeNature.T.create()); var rule = RepositoryRule.T.create(); rule.setName("broken");
        rule.setRoles(java.util.Set.of("ci")); rule.setActions(java.util.Set.of(RepositoryAction.download));
        var selector = ContentSelector.T.create(); selector.setGroupIdPattern("["); rule.setSelector(selector); policy.setRules(List.of(rule));
        var request = CreateRepository.T.create(); request.setRepository(policy);
        var result = new RepositoryProcessor(administration()).processReasoned(null, request);
        assertTrue(result.isUnsatisfied()); assertTrue(result.whyUnsatisfied() instanceof InvalidRepositoryRule);
        assertEquals("broken", ((InvalidRepositoryRule) result.whyUnsatisfied()).getRuleName());
    }
    @Test public void persistsGeneralChangeSourceCapabilitiesAndDetachesRuleCollections() {
        var admin=administration();var repo=ProxyRepository.T.create();repo.setName("change-source-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);repo.setUpstreamUrl("https://example.invalid/maven/");
        var source=ArtifactIndexChangeSource.T.create();source.setFreshnessSeconds(120L);source.setCompleteInventory(true);repo.setChangeSource(source);
        var rule=RepositoryRule.T.create();rule.setName("readers");rule.setEffect(RuleEffect.allow);rule.setRoles(java.util.Set.of("repo-admin"));rule.setActions(java.util.Set.of(RepositoryAction.download));repo.setRules(List.of(rule));
        var saved=admin.save(repo,true);assertTrue(((ProxyNature)saved.getNature()).getChangeSource() instanceof ArtifactIndexChangeSource);assertNotNull(((ProxyNature)saved.getNature()).getChangeSource().getId());assertTrue(((ProxyNature)saved.getNature()).getChangeSource().getCompleteInventory());assertNull(((ArtifactIndexChangeSource)((ProxyNature)saved.getNature()).getChangeSource()).getIndexPath());assertEquals("[1,)",((ArtifactIndexChangeSource)((ProxyNature)saved.getNature()).getChangeSource()).getVersionRange());assertEquals(java.util.Set.of("repo-admin"),((AccessRule)((AccessPolicySequence)admin.get(repo.getName()).getAccessPolicy()).getPolicies().get(0)).getRoles());
        var api=PocidadeApiChangeSource.T.create();api.setEndpointUrl("https://example.invalid/api/v1/pocidade/changes");repo.setChangeSource(api);repo.setRevision(saved.getRevision());saved=admin.save(repo,false);assertTrue(((ProxyNature)saved.getNature()).getChangeSource() instanceof PocidadeApiChangeSource);
        repo.setRevision(saved.getRevision());api.setEndpointUrl("https://user:secret@example.invalid/api");try{admin.save(repo,false);fail();}catch(IllegalArgumentException expected){}
    }

    @Test public void createsProxyAndCredentialsTogetherAndRejectsInvalidInputBeforePublication(){
        var admin=administration();var input=ProxyRepository.T.create();input.setName("atomic-auth-"+UUID.randomUUID());input.setFormat(PackageFormat.maven);input.setUpstreamUrl("https://example.invalid/maven/");
        assertThrows(IllegalArgumentException.class,()->admin.save(input,true,"bad:user","secret"));assertThrows(com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling.class,()->admin.get(input.getName()));
        assertThrows(IllegalArgumentException.class,()->admin.save(input,true,"user",null));assertThrows(com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling.class,()->admin.get(input.getName()));
        var request=CreateRepository.T.create();request.setRepository(input);request.setUsername("publisher");request.setPassword("fixture-secret");var result=new RepositoryProcessor(admin).processReasoned(null,request);assertTrue(result.isSatisfied());var saved=(Repository)result.get();assertEquals(1,saved.getRevision());assertTrue(admin.authentication(input.getName()).getPasswordConfigured());assertEquals("publisher",admin.authentication(input.getName()).getUsername());assertNull(((ProxyNature)saved.getNature()).getCredentialReference());assertFalse(saved.entityType().getProperties().stream().anyMatch(p->p.getName().equals("password")));
        var nativeRepo=NativeRepository.T.create();nativeRepo.setName("invalid-auth-"+UUID.randomUUID());nativeRepo.setFormat(PackageFormat.maven);assertThrows(IllegalArgumentException.class,()->admin.save(nativeRepo,true,"user","secret"));assertThrows(com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling.class,()->admin.get(nativeRepo.getName()));
    }
}

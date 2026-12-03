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
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import com.braintribe.model.resource.source.FileSystemSource;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.processing.ArtifactBrowser;
import dev.hiconic.pocidade.processing.RepositoryPolicies;

public class ArtifactBrowserTest extends AbstractRxTest {
    @Test public void savedSearchRuleFiltersVersionsBeforePagingAndLatestIgnoresSearchTerms(){
        var access=resolveExportContract(AccessContract.class);var s=access.systemSessionFactory().newSession("pocidade");String suffix=UUID.randomUUID().toString();var repo=repository(s,"saved-search-"+suffix);rule(s,repo,RuleEffect.allow,null,null);for(String version:List.of("1.0.1","1.0.2","2.0.1","2.0.2"))part(s,artifact(s,repo,"test.search","lib",version),"");s.commit();var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true);
        var save=SaveSelectionRule.T.create();save.setKey("latest-"+suffix);save.setSource("latest(\"#.#~\")");var saved=browser.rules().save(save,Set.of("repo-admin","developer"));var query=SearchArtifacts.T.create();query.setRepositoryName(repo.getName());query.setSelectionRuleId(saved.getRule().getRuleId());query.setMode(ArtifactSearchMode.versionedArtifacts);query.setPageLimit(1);
        var page=(ArtifactSearchPage)browser.browse(query,Set.of("repo-admin","developer"));assertEquals("1.0.2",((ArtifactVersionInfo)page.getRows().get(0)).getVersion());assertTrue(page.getHasMore());query.setPageOffset(1);page=(ArtifactSearchPage)browser.browse(query,Set.of("repo-admin","developer"));assertEquals("2.0.2",((ArtifactVersionInfo)page.getRows().get(0)).getVersion());assertFalse(page.getHasMore());query.setPageOffset(0);query.setQuery("1.0.1");assertTrue(((ArtifactSearchPage)browser.browse(query,Set.of("repo-admin","developer"))).getRows().isEmpty());
    }
    @Test public void repositoryGlobsUnionCandidatesWithoutBypassingContentRights() {
        var access=resolveExportContract(AccessContract.class);var s=access.systemSessionFactory().newSession("pocidade");String prefix="pick-"+UUID.randomUUID();
        var a=repository(s,prefix+"-release-a");var b=repository(s,prefix+"-release-b");var other=repository(s,prefix+"-dev");
        rule(s,a,RuleEffect.allow,null,null);rule(s,b,RuleEffect.allow,null,null);rule(s,b,RuleEffect.deny,"secret",null);rule(s,other,RuleEffect.allow,null,null);
        part(s,artifact(s,a,"test.picker","a","1.0"),"");part(s,artifact(s,b,"test.picker","b","1.0"),"");part(s,artifact(s,b,"test.picker","secret","1.0"),"");part(s,artifact(s,other,"test.picker","dev","1.0"),"");s.commit();
        var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true);var query=SearchArtifacts.T.create();query.setRepositoryName(prefix+"-release-?");
        var result=(ArtifactSearchPage)browser.browse(query,Set.of("developer"));assertEquals(Set.of("a","b"),result.getRows().stream().map(ArtifactSearchRow::getArtifactId).collect(java.util.stream.Collectors.toSet()));
        assertTrue(((ArtifactSearchPage)browser.browse(query,Set.of("unrelated"))).getRows().isEmpty());query.setRepositoryName(prefix+"-release-a");assertEquals(List.of("a"),((ArtifactSearchPage)browser.browse(query,Set.of("developer"))).getRows().stream().map(ArtifactSearchRow::getArtifactId).toList());
    }
    @Test public void searchIsBoundInTheActualServiceDomain() {
        var request = SearchArtifacts.T.create();
        request.setQuery("not-existing-" + UUID.randomUUID()); request.setPageLimit(1);
        var evaluation = request.eval(platformContract.serviceProcessing().systemEvaluator());
        evaluation.setAttribute(com.braintribe.model.processing.service.api.aspect.DomainIdAspect.class, "pocidade");
        var result = evaluation.getReasoned();
        if (result.isUnsatisfied()) fail(result.whyUnsatisfied().stringify());
        assertTrue(result.get().getRows().isEmpty());
    }

    @Test public void paginatesVisibleGroupsAcrossBatchesAndDoesNotLeakDeniedParts() {
        AccessContract access = resolveExportContract(AccessContract.class);
        PersistenceGmSession session = access.systemSessionFactory().newSession("pocidade");
        String suffix = UUID.randomUUID().toString(), group = "test." + suffix;
        NativeRepository first = repository(session, "first-" + suffix), second = repository(session, "second-" + suffix);
        rule(session, first, RuleEffect.allow, null, null);
        rule(session, second, RuleEffect.allow, null, null);
        rule(session, first, RuleEffect.deny, "a-hidden", null);
        rule(session, first, RuleEffect.deny, null, "sources");
        artifact(session, first, group, "a-hidden", "1.0");
        for (int i = 0; i < 205; i++) artifact(session, first, group, "b-first", String.format("1.%03d", i));
        artifact(session, second, group, "b-first", "1.000");
        Artifact withParts = artifact(session, first, group, "c-second", "1.0");
        part(session, withParts, ""); part(session, withParts, "sources");
        artifact(session, first, group, "d-third", "1.0");
        var virtual = session.create(VirtualRepository.T); virtual.setName("virtual-" + suffix); virtual.setFormat(PackageFormat.maven);
        virtual.setDelegates(java.util.stream.Stream.of(first, second).map(member->{var edge=session.create(RepositoryDelegate.T);edge.setRepository(member);edge.setExclusive(false);return edge;}).toList()); rule(session, virtual, RuleEffect.allow, null, null); rule(session, virtual, RuleEffect.deny, "d-third", null);
        session.commit();
        ArtifactBrowser browser = new ArtifactBrowser(() -> access.systemSessionFactory().newSession("pocidade"), () -> true);
        var search = SearchArtifacts.T.create(); search.setQuery(group); search.setPageLimit(1);
        var page = (ArtifactSearchPage) browser.browse(search, Set.of("developer"));
        assertEquals(List.of("b-first"), page.getRows().stream().map(ArtifactSearchRow::getArtifactId).toList()); assertTrue(page.getHasMore());
        assertEquals(205, ((ArtifactGroup) page.getRows().get(0)).getVersions().size());
        search.setPageOffset(1); page = (ArtifactSearchPage) browser.browse(search, Set.of("developer"));
        assertEquals("c-second", page.getRows().get(0).getArtifactId()); assertTrue(page.getHasMore());
        search.setPageOffset(2); page = (ArtifactSearchPage) browser.browse(search, Set.of("developer"));
        assertEquals("d-third", page.getRows().get(0).getArtifactId()); assertFalse(page.getHasMore());
        search.setPageOffset(0); search.setPageLimit(0); search.setRepositoryName(virtual.getName());
        page = (ArtifactSearchPage) browser.browse(search, Set.of("developer"));
        assertEquals(List.of("b-first", "c-second"), page.getRows().stream().map(ArtifactSearchRow::getArtifactId).toList());
        search.setRepositoryName(null);
        page = (ArtifactSearchPage) browser.browse(search, Set.of("unprivileged")); assertTrue(page.getRows().isEmpty()); assertFalse(page.getHasMore());
        search.setQuery(group + " a-hidden"); page = (ArtifactSearchPage) browser.browse(search, Set.of("developer")); assertTrue(page.getRows().isEmpty());
        var versions = SearchArtifacts.T.create(); versions.setMode(ArtifactSearchMode.versionedArtifacts); versions.setGroupId(group); versions.setArtifactId("b-first"); versions.setPageLimit(1);
        var versionPage = (ArtifactSearchPage) browser.browse(versions, Set.of("developer")); assertEquals(1, versionPage.getRows().size()); assertTrue(versionPage.getHasMore());
        assertEquals(2, ((ArtifactVersionInfo) versionPage.getRows().get(0)).getOccurrences().size());
        var parts = ListArtifactParts.T.create(); var address = ArtifactAddress.T.create(); address.setRepositoryName(first.getName()); address.setGroupId(group); address.setArtifactId("c-second"); address.setVersion("1.0"); parts.setArtifact(address);
        var partPage = (ArtifactPartPage) browser.browse(parts, Set.of("developer"));
        assertEquals(1, partPage.getParts().size()); assertEquals("", partPage.getParts().get(0).getClassifier()); assertFalse(partPage.getHasMore());
        assertTrue(((ArtifactPartPage) browser.browse(parts, Set.of("unprivileged"))).getParts().isEmpty());
        var globalVersions = SearchArtifacts.T.create(); globalVersions.setQuery(group); globalVersions.setMode(ArtifactSearchMode.versionedArtifacts); globalVersions.setPageLimit(0);
        var globalPage = (ArtifactSearchPage) browser.browse(globalVersions, Set.of("developer"));
        assertEquals(207, globalPage.getRows().size()); assertFalse(globalPage.getHasMore());
        globalVersions.setVersion("1.0"); globalPage = (ArtifactSearchPage) browser.browse(globalVersions, Set.of("developer"));
        assertEquals(List.of("c-second", "d-third"), globalPage.getRows().stream().map(ArtifactSearchRow::getArtifactId).toList());
        assertTrue(((ArtifactSearchPage)browser.process(null, search).get()).getRows().isEmpty());
    }
    @Test public void partDeletionChecksPermissionsAndRevisionAndRetainsSharedSources() {
        AccessContract access=resolveExportContract(AccessContract.class);
        var session=access.systemSessionFactory().newSession("pocidade");
        var repo=repository(session,"parts-"+UUID.randomUUID());rule(session,repo,RuleEffect.allow,null,null);
        repo.getRules().get(0).setActions(EnumSet.of(RepositoryAction.browse,RepositoryAction.download,RepositoryAction.delete));
        var artifact=artifact(session,repo,"test.parts","shared-source","1.0");
        var first=part(session,artifact,"");first.setCreatedAt(new Date(1700000000000L));
        var second=part(session,artifact,"sources");second.setSource(first.getSource());session.commit();
        Object sourceId=first.getSource().getId(),secondId=second.getId();
        var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true,new java.util.concurrent.locks.ReentrantLock(),()->{throw new AssertionError("Deleting a logical part must not call payload storage");});
        var address=ArtifactAddress.T.create();address.setRepositoryName(repo.getName());address.setGroupId("test.parts");address.setArtifactId("shared-source");address.setVersion("1.0");
        var list=ListArtifactParts.T.create();list.setArtifact(address);
        var info=((ArtifactPartPage)browser.browse(list,Set.of("developer"))).getParts().get(0);
        assertTrue(info.getCanDownload());assertTrue(info.getCanDelete());assertEquals(first.getCreatedAt(),info.getCreatedAt());
        var selector=ArtifactPartAddress.T.create();selector.setArtifact(address);selector.setClassifier("");selector.setType("jar");selector.setResolvedVersion("1.0");
        var download=DownloadArtifactPart.T.create();download.setPart(selector);
        assertTrue(browser.partAction(download,Set.of("outsider")).whyUnsatisfied() instanceof com.braintribe.gm.model.security.reason.Forbidden);
        var delete=DeleteArtifactPart.T.create();delete.setPart(selector);delete.setExpectedRevision(info.getRevision());
        assertTrue(browser.partAction(delete,Set.of("outsider")).whyUnsatisfied() instanceof com.braintribe.gm.model.security.reason.Forbidden);
        download.setExpectedRevision(info.getRevision());
        first.setSize(1L);session.commit();
        assertTrue(browser.partAction(download,Set.of("developer")).whyUnsatisfied() instanceof dev.hiconic.pocidade.model.reason.PartRevisionConflict);
        assertTrue(browser.partAction(delete,Set.of("developer")).whyUnsatisfied() instanceof dev.hiconic.pocidade.model.reason.PartRevisionConflict);
        info=((ArtifactPartPage)browser.browse(list,Set.of("developer"))).getParts().get(0);delete.setExpectedRevision(info.getRevision());
        var result=browser.partAction(delete,Set.of("developer"));if(result.isUnsatisfied())fail(result.whyUnsatisfied().stringify());
        assertTrue(((ArtifactPartDeletion)result.get()).getDeleted());assertTrue(((ArtifactPartDeletion)result.get()).getPayloadRetained());
        var verify=access.systemSessionFactory().newSession("pocidade");
        assertNotNull(verify.query().entity(FileSystemSource.T,sourceId).require());
        assertEquals(sourceId,(Object)verify.query().entity(Part.T,secondId).require().getSource().getId());
        assertEquals(1,((ArtifactPartPage)browser.browse(list,Set.of("developer"))).getParts().size());
    }

    @Test public void namedFilesKeepTheirExactAddressAndMetadataScope() {
        AccessContract access=resolveExportContract(AccessContract.class);
        var session=access.systemSessionFactory().newSession("pocidade");
        var repo=repository(session,"named-"+UUID.randomUUID());rule(session,repo,RuleEffect.allow,null,null);
        repo.getRules().get(0).setActions(EnumSet.of(RepositoryAction.browse,RepositoryAction.download,RepositoryAction.delete));
        var artifact=artifact(session,repo,"test.named","library","1.0-SNAPSHOT");
        var pom=part(session,artifact,"");pom.setType("pom");
        var source=pom.getSource();
        var ga=session.create(RepositoryMetadata.T);ga.setRepository(repo);ga.setGroupId("test.named");ga.setArtifactId("library");ga.setSource(source);ga.setSize(10L);
        var gav=session.create(RepositoryMetadata.T);gav.setRepository(repo);gav.setGroupId("test.named");gav.setArtifactId("library");gav.setVersion("1.0-SNAPSHOT");gav.setSource(source);gav.setSize(20L);
        var license=session.create(NamedPart.T);license.setRepository(repo);license.setGroupId("test.named");license.setArtifactId("library");license.setVersion("1.0-SNAPSHOT");license.setFileName("LICENSE.txt");license.setSource(source);license.setSize(30L);
        session.commit();
        var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true);
        var address=ArtifactAddress.T.create();address.setRepositoryName(repo.getName());address.setGroupId("test.named");address.setArtifactId("library");
        var list=ListArtifactParts.T.create();list.setArtifact(address);
        var page=(ArtifactPartPage)browser.browse(list,Set.of("developer"));
        assertEquals(1,page.getParts().size());assertEquals("maven-metadata.xml",page.getParts().get(0).getFileName());assertTrue(page.getParts().get(0).getMetadata());assertFalse(page.getParts().get(0).getCanDelete());
        address.setVersion("1.0-SNAPSHOT");page=(ArtifactPartPage)browser.browse(list,Set.of("developer"));
        assertEquals(List.of("library-1.0-SNAPSHOT-artifact.yaml","library-1.0-SNAPSHOT.pom","maven-metadata.xml","LICENSE.txt"),page.getParts().stream().map(ArtifactPartInfo::getFileName).toList());
        assertTrue(page.getParts().get(0).getPotential());assertNull(page.getParts().get(0).getSize());var info=page.getParts().stream().filter(p->p.getFileName().equals("LICENSE.txt")).findFirst().orElseThrow();assertEquals("LICENSE",info.getClassifier());assertEquals("txt",info.getType());assertTrue(info.getLiteral());assertTrue(info.getCanPreview());
        assertTrue(((ArtifactPartPage)browser.browse(list,Set.of("outsider"))).getParts().isEmpty());
        list.setOrderBy(PartOrder.size);list.setDescending(true);list.setPageLimit(1);page=(ArtifactPartPage)browser.browse(list,Set.of("developer"));assertEquals("LICENSE.txt",page.getParts().get(0).getFileName());assertTrue(page.getHasMore());
        var selector=ArtifactPartAddress.T.create();selector.setArtifact(address);selector.setFileName("LICENSE.txt");
        var delete=DeleteArtifactPart.T.create();delete.setPart(selector);delete.setExpectedRevision(info.getRevision());
        assertTrue(browser.partAction(delete,Set.of("outsider")).isUnsatisfied());
        var result=browser.partAction(delete,Set.of("developer"));if(result.isUnsatisfied())fail(result.whyUnsatisfied().stringify());
        list.setPageLimit(0);assertEquals(3,((ArtifactPartPage)browser.browse(list,Set.of("developer"))).getParts().size());
        selector.setFileName("../LICENSE.txt");assertTrue(browser.partAction(delete,Set.of("developer")).whyUnsatisfied() instanceof com.braintribe.gm.model.reason.essential.InvalidArgument);
        var overview=GetArtifactOverview.T.create();overview.setGroupId("test.named");overview.setArtifactId("library");assertEquals(List.of(repo.getName()),((ArtifactOverview)browser.browse(overview,Set.of("developer"))).getRepositories());
        assertTrue(((ArtifactOverview)browser.browse(overview,Set.of("outsider"))).getRepositories().isEmpty());
    }

    @Test public void contentRequestsAllowAnonymousCallersOnlyWhenPolicyGrantsIt() {
        AccessContract access=resolveExportContract(AccessContract.class);
        var session=access.systemSessionFactory().newSession("pocidade");
        var repo=repository(session,"public-"+UUID.randomUUID());rule(session,repo,RuleEffect.allow,null,null);
        var a=artifact(session,repo,"test.public","library","1.0");part(session,a,"");session.commit();
        var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true);
        var request=SearchArtifacts.T.create();request.setRepositoryName(repo.getName());
        assertFalse(request instanceof com.braintribe.model.service.api.AuthorizedRequest);
        assertTrue(request instanceof com.braintribe.model.service.api.AuthorizableRequest);
        assertTrue(((ArtifactSearchPage)browser.process(null,request).get()).getRows().isEmpty());
        repo.getRules().get(0).setEveryone(true);repo.getRules().get(0).setRoles(Set.of());session.commit();
        var result=browser.process(null,request);if(result.isUnsatisfied())fail(result.whyUnsatisfied().stringify());
        assertEquals(1,((ArtifactSearchPage)result.get()).getRows().size());
        RepositoryPolicies.validate(repo.getRules());
    }

    @Test public void naturalOrderPutsDescriptorsFirstAndCompletionMarkersLast() {
        var descriptor=Part.T.create();descriptor.setClassifier("artifact");descriptor.setType("yaml");
        var pom=Part.T.create();pom.setType("pom");
        var jar=Part.T.create();jar.setType("jar");
        var marker=Part.T.create();marker.setType("publish-complete");
        var license=NamedPart.T.create();license.setFileName("LICENSE.txt");
        var files=new java.util.ArrayList<Part>(List.of(marker,license,jar,pom,descriptor));
        files.sort(ArtifactBrowser.partComparator(PartOrder.natural,false));
        assertEquals(List.of(descriptor,pom,jar,license,marker),files);
    }

    private NativeRepository repository(PersistenceGmSession s, String name) {
        var repo = s.create(NativeRepository.T); repo.setName(name); repo.setFormat(PackageFormat.maven); return repo;
    }
    private void rule(PersistenceGmSession s, Repository repo, RuleEffect effect, String name, String classifier) {
        var rule = s.create(RepositoryRule.T); rule.setRoles(Set.of("developer")); rule.setActions(Set.of(RepositoryAction.browse)); rule.setEffect(effect);
        if (name != null || classifier != null) { var selector = s.create(ContentSelector.T); selector.setArtifactIdPattern(name); selector.setClassifierPattern(classifier); rule.setSelector(selector); }
        repo.getRules().add(rule);
    }
    private Artifact artifact(PersistenceGmSession s, StoredRepository repo, String group, String name, String version) {
        var a = s.create(Artifact.T); a.setRepository(repo); a.setGroupId(group); a.setArtifactId(name); a.setVersion(version); a.setState(PublicationState.published); return a;
    }
    private Part part(PersistenceGmSession s, Artifact artifact, String classifier) {
        var source = s.create(FileSystemSource.T); source.setPath("unused-test-locator");
        var part = s.create(Part.T); part.setArtifact(artifact); part.setClassifier(classifier); part.setType("jar"); part.setResolvedVersion(artifact.getVersion()); part.setSource(source); part.setSize(0L); return part;
    }
}

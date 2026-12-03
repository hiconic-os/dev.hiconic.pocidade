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
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.resource.source.FileSystemSource;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.reason.RepositoryNotFound;
import dev.hiconic.pocidade.processing.ArtifactBrowser;
public class MavenInventoryTest extends AbstractRxTest {
 @Test public void folderOptimizationStillChecksPartSpecificBrowseRights(){
  var access=resolveExportContract(AccessContract.class);var session=access.systemSessionFactory().newSession("pocidade");var repo=session.create(NativeRepository.T);repo.setName("part-sensitive-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);
  var allow=session.create(RepositoryRule.T);allow.setEveryone(true);allow.setEffect(RuleEffect.allow);allow.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));var selector=session.create(ContentSelector.T);selector.setTypePattern("pom");allow.setSelector(selector);repo.getRules().add(allow);
  fixture(session,repo,"dev.sensitive","visible","1.0","","pom");fixture(session,repo,"dev.sensitive","hidden","1.0","","jar");session.commit();var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true);var request=ListRepositoryPath.T.create();request.setRepositoryName(repo.getName());request.setPath("dev/sensitive/");assertEquals(List.of("visible"),names(inspect(browser,request)));
 }
 @Test public void inventoryListsOnlyImmediateVisibleChildrenAndResolvesFiles() {
  var access=resolveExportContract(AccessContract.class);var session=access.systemSessionFactory().newSession("pocidade");
  var repo=session.create(NativeRepository.T);repo.setName("inventory-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);
  var allow=session.create(RepositoryRule.T);allow.setEveryone(true);allow.setEffect(RuleEffect.allow);allow.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));repo.getRules().add(allow);
  fixture(session,repo,"dev.test","library","1.0","", "pom");fixture(session,repo,"dev.test.tools","compiler","2.0","sources","jar");
  var hidden=fixture(session,repo,"dev.hidden","secret","1.0","","jar");
  var deny=session.create(RepositoryRule.T);deny.setEveryone(true);deny.setEffect(RuleEffect.deny);deny.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));
  var selector=session.create(ContentSelector.T);selector.setGroupIdPattern("dev.hidden");deny.setSelector(selector);repo.getRules().add(deny);
  var meta=session.create(RepositoryMetadata.T);meta.setRepository(repo);meta.setGroupId("dev.test");meta.setArtifactId("library");meta.setSize(10L);meta.setSource(hidden.getSource());
  var license=session.create(NamedPart.T);license.setRepository(repo);license.setGroupId("dev.test");license.setArtifactId("library");license.setVersion("1.0");license.setFileName("LICENSE.txt");license.setSize(10L);license.setSource(hidden.getSource());session.commit();
  var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true);
  var request=ListRepositoryPath.T.create();request.setRepositoryName(repo.getName());request.setPath("dev/");
  var result=inspect(browser,request);assertTrue(result.getDirectory());assertEquals(List.of("test"),names(result));assertTrue(result.getEntries().get(0) instanceof InventoryFolder);
  request.setPath("dev/test/");result=inspect(browser,request);assertEquals(List.of("library","tools"),names(result));
  request.setPageLimit(1);result=inspect(browser,request);assertTrue(result.getHasMore());request.setPageOffset(1);result=inspect(browser,request);assertEquals(List.of("tools"),names(result));assertFalse(result.getHasMore());request.setPageOffset(0);request.setPageLimit(50);
  request.setPath("dev/test/library/");result=inspect(browser,request);assertEquals(List.of("1.0","maven-metadata.xml"),names(result));assertTrue(((InventoryPart)result.getEntries().get(1)).getMetadata());
  request.setPath("dev/test/library/1.0/");result=inspect(browser,request);assertEquals(List.of("library-1.0-artifact.yaml","library-1.0.pom","LICENSE.txt"),names(result));assertTrue(result.getCompletePartInventory());assertTrue(((InventoryPart)result.getEntries().get(0)).getPotential());assertNull(((InventoryPart)result.getEntries().get(0)).getRevision());
  request.setPath("dev/test/library/1.0/LICENSE.txt");result=inspect(browser,request);assertFalse(result.getDirectory());assertEquals("LICENSE.txt",result.getFile().getPart().getFileName());assertTrue(result.getFile().getLiteral());
  request.setPath("dev/test/library/1.0/library-1.0.pom");result=inspect(browser,request);assertEquals("pom",result.getFile().getPart().getType());assertTrue(result.getFile().getCanDownload());assertTrue(result.getFile().getPubliclyDownloadable());assertTrue(result.getFile().getImmutable());
  request.setPath("dev/hidden/");assertTrue(browser.process(null,request).whyUnsatisfied() instanceof com.braintribe.gm.model.security.reason.MissingCredentials);
  for(String path:List.of("../dev","dev//test","dev/./test","dev/../test","dev\\test")) {request.setPath(path);assertTrue(browser.process(null,request).whyUnsatisfied() instanceof com.braintribe.gm.model.reason.essential.InvalidArgument);}
  request.setPath("nothing/");assertTrue(browser.process(null,request).whyUnsatisfied() instanceof com.braintribe.gm.model.reason.essential.NotFound);
  request.setRepositoryName("not-existing-"+UUID.randomUUID());assertTrue(browser.process(null,request).whyUnsatisfied() instanceof RepositoryNotFound);
 }
 @Test public void virtualFilesUseFirstAccessibleMemberAndDownloadOnlyDoesNotGrantListing() {
  var access=resolveExportContract(AccessContract.class);var s=access.systemSessionFactory().newSession("pocidade");String suffix=UUID.randomUUID().toString();
  var first=s.create(NativeRepository.T);first.setName("first-"+suffix);first.setFormat(PackageFormat.maven);
  var second=s.create(NativeRepository.T);second.setName("second-"+suffix);second.setFormat(PackageFormat.maven);
  var virtual=s.create(VirtualRepository.T);virtual.setName("virtual-"+suffix);virtual.setFormat(PackageFormat.maven);virtual.setDelegates(java.util.stream.Stream.of(first,second).map(member->{var edge=s.create(RepositoryDelegate.T);edge.setRepository(member);edge.setExclusive(false);return edge;}).toList());
  for(Repository repo:List.of(first,second,virtual)){var r=s.create(RepositoryRule.T);r.setEveryone(true);r.setEffect(RuleEffect.allow);r.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));repo.getRules().add(r);}
  fixture(s,first,"dev.test","shared","1.0","","jar");fixture(s,second,"dev.test","shared","1.0","","jar");s.commit();
  var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true);var request=ListRepositoryPath.T.create();request.setRepositoryName(virtual.getName());request.setPath("dev/test/shared/1.0/shared-1.0.jar");
  var result=inspect(browser,request);assertEquals(first.getName(),result.getFile().getPart().getArtifact().getRepositoryName());
  first.getRules().get(0).setEffect(RuleEffect.deny);s.commit();result=inspect(browser,request);assertEquals(second.getName(),result.getFile().getPart().getArtifact().getRepositoryName());
  second.getRules().get(0).setActions(Set.of(RepositoryAction.download));s.commit();result=inspect(browser,request);assertTrue(result.getFile().getCanDownload());request.setPath("dev/test/shared/1.0/");assertTrue(browser.process(null,request).isUnsatisfied());
 }
 @Test public void cacheEligibilityDistinguishesPrivateReleaseSnapshotStagingAndMetadata() {
  var access=resolveExportContract(AccessContract.class);var s=access.systemSessionFactory().newSession("pocidade");
  var repo=s.create(NativeRepository.T);repo.setName("cache-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);
  var rule=s.create(RepositoryRule.T);rule.setRoles(Set.of("developer"));rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));rule.setEffect(RuleEffect.allow);repo.getRules().add(rule);
  var release=fixture(s,repo,"dev.cache","library","1.0","","pom");
  fixture(s,repo,"dev.cache","library","2.0-SNAPSHOT","","pom");
  var staging=fixture(s,repo,"dev.cache","library","3.0","","pom");staging.getArtifact().setState(PublicationState.staging);
  var meta=s.create(RepositoryMetadata.T);meta.setRepository(repo);meta.setGroupId("dev.cache");meta.setArtifactId("library");meta.setSource(release.getSource());meta.setSize(1L);s.commit();
  var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true);
  var request=ListRepositoryPath.T.create();request.setRepositoryName(repo.getName());
  for(String version:List.of("1.0","2.0-SNAPSHOT","3.0")) {
   request.setPath("dev/cache/library/"+version+"/library-"+version+".pom");
   var file=((RepositoryInventory)browser.browse(request,Set.of("developer"))).getFile();
   assertEquals(version.equals("1.0"),file.getImmutable());assertFalse(file.getPubliclyDownloadable());assertNotNull(file.getRevision());
  }
  request.setPath("dev/cache/library/maven-metadata.xml");assertFalse(((RepositoryInventory)browser.browse(request,Set.of("developer"))).getFile().getImmutable());
  rule.setEveryone(true);s.commit();assertTrue(inspect(browser,request).getFile().getPubliclyDownloadable());
 }
 @Test public void semanticLocationUsesVisibleCoordinatesAndFallsBackOnCollisions() {
  var access=resolveExportContract(AccessContract.class);var s=access.systemSessionFactory().newSession("pocidade");
  var repo=s.create(NativeRepository.T);repo.setName("location-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);
  var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse));repo.getRules().add(rule);
  fixture(s,repo,"dev.test","library","1.0","","pom");
  fixture(s,repo,"dev.test.library","hidden","2.0","","pom");
  var metadata=s.create(RepositoryMetadata.T);metadata.setRepository(repo);metadata.setGroupId("org.named");metadata.setArtifactId("standalone");metadata.setSize(1L);var source=s.create(FileSystemSource.T);source.setPath("unused");metadata.setSource(source);
  var deny=s.create(RepositoryRule.T);deny.setEveryone(true);deny.setEffect(RuleEffect.deny);deny.setActions(Set.of(RepositoryAction.browse));
  var selector=s.create(ContentSelector.T);selector.setGroupIdPattern("dev.test.library");deny.setSelector(selector);repo.getRules().add(deny);s.commit();
  var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true);
  var request=ListRepositoryPath.T.create();request.setRepositoryName(repo.getName());request.setPageLimit(1);
  request.setPath("dev/");assertEquals("dev",inspect(browser,request).getLocation().getGroupId());
  request.setPath("dev/test/library/");var location=inspect(browser,request).getLocation();assertEquals("dev.test",location.getGroupId());assertEquals("library",location.getArtifactId());assertNull(location.getVersion());
  request.setPath("dev/test/library/1.0/");assertEquals("1.0",inspect(browser,request).getLocation().getVersion());
  repo.getRules().remove(deny);s.commit();request.setPath("dev/test/library/");assertNull(inspect(browser,request).getLocation());
  request.setPath("org/named/standalone/");location=inspect(browser,request).getLocation();assertEquals("org.named",location.getGroupId());assertEquals("standalone",location.getArtifactId());
  request.setPath("");assertNull(inspect(browser,request).getLocation());
 }
 private RepositoryInventory inspect(ArtifactBrowser browser,ListRepositoryPath request){try{return (RepositoryInventory)browser.browse(request,Set.of());}catch(UnsatisfiedMaybeTunneling failure){throw new AssertionError(request.getPath()+": "+failure.getMaybe().whyUnsatisfied().stringify(),failure);}}
 private List<String> names(RepositoryInventory inventory){return inventory.getEntries().stream().map(InventoryEntry::getName).toList();}
 private Part fixture(PersistenceGmSession s,StoredRepository repo,String group,String name,String version,String classifier,String type){var a=s.create(Artifact.T);a.setRepository(repo);a.setGroupId(group);a.setArtifactId(name);a.setVersion(version);a.setState(PublicationState.published);var source=s.create(FileSystemSource.T);source.setPath("unused");var p=s.create(Part.T);p.setArtifact(a);p.setClassifier(classifier);p.setType(type);p.setResolvedVersion(version);p.setSize(10L);p.setSource(source);return p;}
}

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
import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;
import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.resource.source.FileSystemSource;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.reason.RepositoryContentConflict;
import dev.hiconic.pocidade.processing.*;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
public class RepositoryFiltersTest extends AbstractRxTest {
 @Test public void filtersIntersectAlongBranchesWithoutBypassingSecurityOrChangingPrecedence() {
  var access=resolveExportContract(AccessContract.class);var s=access.systemSessionFactory().newSession("pocidade");String suffix=UUID.randomUUID().toString();
  var a=repo(s,"a-"+suffix);var b=repo(s,"b-"+suffix);var p=part(s,a,"dev.company","1.0");part(s,a,"dev.other","1.0");part(s,b,"dev.company","1.0");
  a.setContentFilter(copy(s,filter("dev\\.company"))); // Deliberately seed an inconsistent legacy record to verify reads cannot bypass the constraint.
  var root=s.create(VirtualRepository.T);root.setName("virtual-"+suffix);root.setFormat(PackageFormat.maven);allow(s,root);
  root.setDelegates(List.of(delegate(s,a,filter("dev\\.other")),delegate(s,b,null),delegate(s,a,filter("dev\\.company"))));s.commit();
  var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true);
  var req=ListRepositoryPath.T.create();req.setRepositoryName(root.getName());req.setPath("dev/company/lib/1.0/lib-1.0.pom");
  var file=((RepositoryInventory)browser.browse(req,Set.of())).getFile();assertEquals(b.getName(),file.getPart().getArtifact().getRepositoryName());
  req.setPath("dev/");assertEquals(List.of("company","other"),((RepositoryInventory)browser.browse(req,Set.of())).getEntries().stream().map(InventoryEntry::getName).toList());
  var download=DownloadArtifactPart.T.create();download.setRepositoryName(root.getName());var selector=ArtifactPartAddress.T.create();var address=ArtifactAddress.T.create();address.setRepositoryName(a.getName());address.setGroupId("dev.other");address.setArtifactId("lib");address.setVersion("1.0");selector.setArtifact(address);selector.setClassifier("");selector.setType("pom");selector.setResolvedVersion("1.0");download.setPart(selector);
  assertFalse(browser.partAction(download,Set.of()).whyUnsatisfied() instanceof com.braintribe.gm.model.reason.essential.NotFound);
  b.getRules().get(0).setEffect(RuleEffect.deny);s.commit();req.setPath("dev/company/lib/1.0/lib-1.0.pom");file=((RepositoryInventory)browser.browse(req,Set.of())).getFile();assertEquals(a.getName(),file.getPart().getArtifact().getRepositoryName());
  // Disabling role security still leaves content constraints active.
  req.setRepositoryName(a.getName());req.setPath("dev/other/lib/1.0/lib-1.0.pom");assertTrue(new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->false).process(null,req).isSatisfied());
 }
 @Test public void nativeHasNoContentConstraintAndDelegateFiltersAreOwned() {
  var access=resolveExportContract(AccessContract.class);var s=access.systemSessionFactory().newSession("pocidade");var nativeRepo=repo(s,"admin-filter-"+UUID.randomUUID());part(s,nativeRepo,"dev.company","1.0");s.commit();
  var admin=new RepositoryAdministration(()->access.systemSessionFactory().newSession("pocidade"),new ReentrantLock());
  var incoming=NativeRepository.T.create();incoming.setName(nativeRepo.getName());incoming.setFormat(PackageFormat.maven);incoming.setContentFilter(filter("dev\\.other"));
  var saved=admin.save(incoming,false);assertTrue(saved.getNature() instanceof NativeNature);assertNull(saved.getNature().entityType().findProperty("contentFilter"));
  var virtual=VirtualRepository.T.create();virtual.setName("virtual-admin-"+UUID.randomUUID());virtual.setFormat(PackageFormat.maven);virtual.setDelegates(java.util.stream.Stream.of(saved).map(member->{var edge=RepositoryDelegate.T.create();edge.setRepository(member);edge.setExclusive(false);return edge;}).toList());
  var migrated=admin.save(virtual,true);assertEquals(saved.getName(),((CompositeNature)migrated.getNature()).getDelegates().get(0).getRepository().getName());
  var update=VirtualRepository.T.create();update.setName(migrated.getName());update.setFormat(PackageFormat.maven);update.setRevision(migrated.getRevision());var d=RepositoryDelegate.T.create();d.setRepository(saved);d.setFilter(filter("dev\\.company"));update.setDelegates(List.of(d));
  var group=ArtifactFilterGroup.T.create();group.setOperator(FilterOperator.all);group.setOperands(List.of(d.getFilter()));d.setFilter(group);
  var reloaded=admin.save(update,false);assertNotNull(((CompositeNature)reloaded.getNature()).getDelegates().get(0).getFilter().getId());
  assertTrue(((CompositeNature)reloaded.getNature()).getDelegates().get(0).getFilter() instanceof ArtifactFilterGroup);
  update.setRevision(reloaded.getRevision());d.setFilter(null);var cleared=admin.save(update,false);assertNull(((CompositeNature)cleared.getNature()).getDelegates().get(0).getFilter());

  try{admin.delete(saved.getName(),saved.getRevision());fail();}catch(UnsatisfiedMaybeTunneling e){assertTrue(e.getMaybe().whyUnsatisfied() instanceof dev.hiconic.pocidade.model.reason.RepositoryInUse);}
 }
 private NativeRepository repo(PersistenceGmSession s,String name){var r=s.create(NativeRepository.T);r.setName(name);r.setFormat(PackageFormat.maven);allow(s,r);return r;}
 private void allow(PersistenceGmSession s,Repository repo){var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));repo.getRules().add(rule);}
 private CoordinateArtifactFilter filter(String group){var f=CoordinateArtifactFilter.T.create();f.setGroupIdPattern(group);return f;}
 private ArtifactFilter copy(PersistenceGmSession s,ArtifactFilter f){return ArtifactFilters.copy(s,f);}
 private RepositoryDelegate delegate(PersistenceGmSession s,Repository repo,ArtifactFilter filter){var d=s.create(RepositoryDelegate.T);d.setRepository(repo);d.setExclusive(false);d.setFilter(copy(s,filter));return d;}
 private Part part(PersistenceGmSession s,StoredRepository repo,String group,String version){var a=s.create(Artifact.T);a.setRepository(repo);a.setGroupId(group);a.setArtifactId("lib");a.setVersion(version);a.setState(PublicationState.published);var p=s.create(Part.T);p.setArtifact(a);p.setClassifier("");p.setType("pom");p.setResolvedVersion(version);var source=s.create(FileSystemSource.T);source.setPath("unused");p.setSource(source);p.setSize(1L);return p;}
}

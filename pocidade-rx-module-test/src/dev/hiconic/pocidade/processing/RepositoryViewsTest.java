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
package dev.hiconic.pocidade.processing;

import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import hiconic.rx.resource.model.api.StoreResourcePayload;
import com.braintribe.codec.marshaller.yaml.YamlMarshaller;
import com.braintribe.gm.model.reason.*;
import com.braintribe.model.resource.Resource;
import com.braintribe.model.resource.CallStreamCapture;
import com.braintribe.model.resource.source.ResourceSource;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.reason.*;

public class RepositoryViewsTest extends AbstractRxTest {
 @Test public void cursorAdvancesPastVersionsExcludedByReleaseViewWithoutReportingNews(){
  var s=session();var owner=nativeRepo(s);artifact(s,owner,"app","1.0","");definition(s,owner,"release","1.0",true,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:release#1.0");s.commit();var b=browser();
  var open=OpenResolutionScope.T.create();open.setRepositoryName(view.getName());var initial=b.freshness().open(open,Set.of());
  var write=session();var clock=RepositoryJournal.clock(write);RepositoryJournal.changed(write,clock,owner.getName(),"test.views","app","2.0",false,false);write.commit();
  var query=GetRepositoryChanges.T.create();query.setRepositoryName(view.getName());query.setRefresh(false);query.setCursor(initial.getChanges().getNextCursor());var result=b.freshness().changes(query,Set.of());assertTrue(result.getChanges().isEmpty());assertFalse(result.getHasMore());
  var again=GetRepositoryChanges.T.create();again.setRepositoryName(view.getName());again.setRefresh(false);again.setCursor(result.getNextCursor());assertTrue(b.freshness().changes(again,Set.of()).getChanges().isEmpty());
 }
 @Test public void repositoryPatternPreparesViewsAndPreservesTheirVersionOverlay(){
  var s=session();var owner=nativeRepo(s);artifact(s,owner,"app","1.0","");artifact(s,owner,"app","2.0","");definition(s,owner,"release","1.0",true,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:release#1.0");String prefix="picker-view-"+UUID.randomUUID();view.setName(prefix+"-release");s.commit();var b=browser();
  var query=SearchArtifacts.T.create();query.setRepositoryName(prefix+"-*");query.setMode(ArtifactSearchMode.versionedArtifacts);query.setArtifactId("app");var result=(ArtifactSearchPage)b.browse(query,Set.of());assertEquals(1,result.getRows().size());assertEquals("1.0",((ArtifactVersionInfo)result.getRows().get(0)).getVersion());
 }
 private final ReentrantLock mutation=new ReentrantLock();
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private ArtifactBrowser browser(){var b=new ArtifactBrowser(this::session,()->true,mutation,()->platformContract.serviceProcessing().systemEvaluator());var config=dev.hiconic.pocidade.model.configuration.PocidadeConfiguration.T.create();config.setStorageId("pocidade-parts");b.setConfiguration(config);return b;}
 private void configure(PersistenceGmSession s,Repository r){r.setName("views-"+UUID.randomUUID());r.setFormat(PackageFormat.maven);var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));r.getRules().add(rule);}
 private NativeRepository nativeRepo(PersistenceGmSession s){var r=s.create(NativeRepository.T);configure(s,r);return r;}
 private CompositeRepository composite(PersistenceGmSession s,Repository... repositories){var r=s.create(CompositeRepository.T);configure(s,r);for(var member:repositories){var d=s.create(RepositoryDelegate.T);d.setRepository(member);d.setExclusive(false);r.getDelegates().add(d);}return r;}
 private Artifact artifact(PersistenceGmSession s,StoredRepository owner,String name,String version,String deps){var a=s.create(Artifact.T);a.setRepository(owner);a.setGroupId("test.views");a.setArtifactId(name);a.setVersion(version);a.setState(PublicationState.published);part(s,a,"","pom","<project><modelVersion>4.0.0</modelVersion><groupId>test.views</groupId><artifactId>"+name+"</artifactId><version>"+version+"</version><packaging>pom</packaging>"+deps+"</project>");return a;}
 private void part(PersistenceGmSession s,Artifact a,String classifier,String type,String text){var store=StoreResourcePayload.T.create();store.setDomainId("pocidade");store.setStorageId("pocidade-parts");byte[] bytes=text.getBytes(StandardCharsets.UTF_8);store.setData(Resource.createTransient(()->new ByteArrayInputStream(bytes)));var result=store.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned();assertTrue(result.isSatisfied());var source=(ResourceSource)s.create(result.get().getResourceSource().entityType());for(var p:source.entityType().getProperties())if(!Set.of("id","globalId","partition").contains(p.getName()))p.set(source,p.get(result.get().getResourceSource()));var p=s.create(Part.T);p.setArtifact(a);p.setClassifier(classifier);p.setType(type);p.setResolvedVersion(a.getVersion());p.setSource(source);p.setSize((long)bytes.length);}
 private void definition(PersistenceGmSession s,StoredRepository owner,String name,String version,boolean release,List<String> locks,String dependencies){var a=artifact(s,owner,name,version,dependencies);var view=com.braintribe.devrock.model.repositoryview.RepositoryView.T.create();if(release)view.setRelease(com.braintribe.devrock.model.repositoryview.Release.T.create());var repository=com.braintribe.devrock.model.repository.MavenHttpRepository.T.create();repository.setName("published");repository.setUrl("https://ignored.invalid/");var filter=com.braintribe.devrock.model.repository.filters.LockArtifactFilter.T.create();filter.getLocks().addAll(locks);repository.setArtifactFilter(filter);view.getRepositories().add(repository);var out=new ByteArrayOutputStream();new YamlMarshaller().marshall(out,view);part(s,a,"repositoryview","yaml",out.toString(StandardCharsets.UTF_8));}
 private ViewRepository view(PersistenceGmSession s,Repository base,String dependency){var r=s.create(ViewRepository.T);configure(s,r);r.setBase(base);r.getViewDependencies().add(dependency);r.getRepositoryMappings().put("published",base.getName());return r;}
 private String text(ArtifactBrowser browser,String repository,String path){var request=DownloadRepositoryFile.T.create();request.setRepositoryName(repository);request.setPath(path);request.setFile(true);try(var stream=((Resource)browser.browse(request,Set.of())).openStream()){return new String(stream.readAllBytes(),StandardCharsets.UTF_8);}catch(UnsatisfiedMaybeTunneling e){System.err.println(e.getMaybe().whyUnsatisfied().stringify());throw e;}catch(IOException e){throw new RuntimeException(e);}}
 private RepositoryViewInspection inspect(ArtifactBrowser b,String name,boolean refresh){try{return b.views().inspect(name,Set.of(),refresh);}catch(UnsatisfiedMaybeTunneling e){System.err.println(e.getMaybe().whyUnsatisfied().stringify());throw e;}}
 private void expect(Class<?> type,Runnable runnable){try{runnable.run();fail("Expected "+type.getSimpleName());}catch(UnsatisfiedMaybeTunneling e){assertTrue(e.getMaybe().whyUnsatisfied().stringify(),type.isInstance(e.getMaybe().whyUnsatisfied()));}}
 private static String app(String version){return "test/views/app/"+version+"/app-"+version+".pom";}
 @Test public void metadataSearchAndDirectPartAccessUseTheSameOverlay(){
  var s=session();var owner=nativeRepo(s);artifact(s,owner,"app","1.0","");artifact(s,owner,"app","2.0","");definition(s,owner,"release","1.0",true,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:release#1.0");s.commit();var b=browser();
  String xml=text(b,view.getName(),"test/views/app/maven-metadata.xml");assertTrue(xml.contains("<version>1.0</version>"));assertFalse(xml.contains("<version>2.0</version>"));assertTrue(text(b,view.getName(),app("1.0")).contains("<version>1.0</version>"));expect(com.braintribe.gm.model.reason.essential.NotFound.class,()->text(b,view.getName(),app("2.0")));
  var query=SearchArtifacts.T.create();query.setRepositoryName(view.getName());query.setMode(ArtifactSearchMode.versionedArtifacts);query.setArtifactId("app");var result=(ArtifactSearchPage)b.browse(query,Set.of());assertEquals(1,result.getRows().size());
  var address=ArtifactAddress.T.create();address.setRepositoryName(owner.getName());address.setGroupId("test.views");address.setArtifactId("app");address.setVersion("2.0");var part=ArtifactPartAddress.T.create();part.setArtifact(address);part.setType("pom");part.setClassifier("");var download=DownloadArtifactPart.T.create();download.setRepositoryName(view.getName());download.setPart(part);assertTrue(b.partAction(download,Set.of()).isUnsatisfied());
  var bulk=BulkDownload.T.create();bulk.setRepositoryName(view.getName());var entry=BulkDownloadEntry.T.create();var coordinates=ArtifactCoordinates.T.create();coordinates.setGroupId("test.views");coordinates.setArtifactId("app");coordinates.setVersion("2.0");var target=ConventionalRepositoryPartAddress.T.create();target.setArtifact(coordinates);target.setType("pom");entry.setPart(target);var capture=CallStreamCapture.T.create();capture.setGlobalId(UUID.randomUUID().toString());var out=new ByteArrayOutputStream();capture.setOutputStreamProvider(()->out);entry.setCapture(capture);bulk.getEntries().add(entry);var receipt=new BulkDownloadService(b).transfer(null,bulk).get();assertFalse(receipt.getEntries().get(0).getTransferred());assertEquals(0,out.size());
  var inspection=inspect(b,view.getName(),false);assertTrue(inspection.getReferences().stream().anyMatch(r->r.getKind().equals("lock")&&r.getOwnerRepository().equals(owner.getName())&&r.getVersion().equals("1.0")));assertTrue(inspection.getViewArtifacts().contains("test.views:release#1.0"));
 }
 @Test public void developmentOverlayOpensUnknownGroupsButKeepsKnownGroupsRestricted(){
  var s=session();var owner=nativeRepo(s);artifact(s,owner,"app","1.0","");artifact(s,owner,"app","2.0","");var other=artifact(s,owner,"extra","1.0","");other.setGroupId("other.group");definition(s,owner,"dev","1.0",false,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:dev#1.0");view.setDevelopmentMode(true);s.commit();var b=browser();assertTrue(text(b,view.getName(),"other/group/extra/1.0/extra-1.0.pom").contains("extra"));expect(com.braintribe.gm.model.reason.essential.NotFound.class,()->text(b,view.getName(),app("2.0")));
 }
 @Test public void definitionsBypassContentFiltersButNeverSecurityRules(){
  var s=session();var owner=nativeRepo(s);artifact(s,owner,"app","1.0","");definition(s,owner,"dev","1.0",false,List.of("test.views:app#1.0"),"");var constraint=s.create(CoordinateArtifactFilter.T);constraint.setArtifactIdPattern("app");owner.setContentFilter(constraint);var view=view(s,owner,"test.views:dev#[1,2)");s.commit();var b=browser();assertTrue(text(b,view.getName(),app("1.0")).contains("<version>1.0</version>"));
  var deny=s.create(RepositoryRule.T);deny.setEveryone(true);deny.setEffect(RuleEffect.deny);deny.setActions(Set.of(RepositoryAction.download));var selector=s.create(ContentSelector.T);selector.setArtifactIdPattern("dev");deny.setSelector(selector);owner.getRules().add(deny);s.commit();
  try{inspect(b,view.getName(),true);fail();}catch(UnsatisfiedMaybeTunneling expected){assertTrue(expected.getMaybe().whyUnsatisfied().stringify(),expected.getMaybe().whyUnsatisfied() instanceof InvalidRepositoryView);}
 }
 @Test public void recursiveViewsIntersectAndCompositeBranchesRetainTheirOwnFilters(){
  var s=session();var owner=nativeRepo(s);for(String v:List.of("1.0","2.0","3.0"))artifact(s,owner,"app",v,"");definition(s,owner,"inner","1.0",true,List.of("test.views:app#1.0","test.views:app#2.0"),"");definition(s,owner,"outer","1.0",true,List.of("test.views:app#2.0","test.views:app#3.0"),"");var inner=view(s,owner,"test.views:inner#1.0");var outer=view(s,inner,"test.views:outer#1.0");var root=composite(s,composite(s,outer));s.commit();var b=browser();assertTrue(text(b,root.getName(),app("2.0")).contains("2.0"));expect(com.braintribe.gm.model.reason.essential.NotFound.class,()->text(b,root.getName(),app("1.0")));expect(com.braintribe.gm.model.reason.essential.NotFound.class,()->text(b,root.getName(),app("3.0")));
  var usage=b.views().usage(owner.getName());assertTrue(usage.getDependents().contains(root.getName()));assertEquals(Set.of(inner.getName(),outer.getName()),new HashSet<>(usage.getViewRepositories()));
 }
 @Test public void dynamicRefreshPreservesUnchangedGenerationAndRebasesScopesWhenSelectionChanges(){
  var s=session();var owner=nativeRepo(s);artifact(s,owner,"app","1.0","");artifact(s,owner,"app","2.0","");definition(s,owner,"dev","1.0",false,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:dev#[1,2)");s.commit();var b=browser();var initial=inspect(b,view.getName(),true);assertEquals(initial.getFingerprint(),inspect(b,view.getName(),true).getFingerprint());var open=OpenResolutionScope.T.create();open.setRepositoryName(view.getName());var scope=b.freshness().open(open,Set.of());
  definition(s,owner,"dev","1.1",false,List.of("test.views:app#2.0"),"");s.commit();assertEquals(initial.getFingerprint(),inspect(b,view.getName(),false).getFingerprint());var updated=b.freshness().open(open,Set.of());assertNotEquals(initial.getFingerprint(),inspect(b,view.getName(),false).getFingerprint());assertTrue(text(b,view.getName(),app("2.0")).contains("2.0"));
  var query=ListRepositoryPath.T.create();query.setRepositoryName(view.getName());query.setPath(app("1.0"));query.setFile(true);query.setResolutionScope(scope.getToken());expect(FreshnessScopeExpired.class,()->b.browse(query,Set.of()));assertNotEquals(scope.getToken(),updated.getToken());var changes=GetRepositoryChanges.T.create();changes.setRepositoryName(view.getName());changes.setRefresh(false);changes.setCursor(scope.getChanges().getNextCursor());expect(RepositoryCursorInvalid.class,()->b.freshness().changes(changes,Set.of()));
 }
 @Test public void releaseQualityRejectsRangesAndNonReleaseDependenciesAndNonViews(){
  var s=session();var owner=nativeRepo(s);artifact(s,owner,"app","1.0","");definition(s,owner,"dev","1.0",false,List.of("test.views:app#1.0"),"");definition(s,owner,"release","1.0",true,List.of("test.views:app#1.0"),"<dependencies><dependency><groupId>test.views</groupId><artifactId>dev</artifactId><version>1.0</version></dependency></dependencies>");var range=view(s,owner,"test.views:dev#[1,2)");range.setQuality(ViewQuality.release);var invalid=view(s,owner,"test.views:release#1.0");var notView=view(s,owner,"test.views:app#1.0");s.commit();var b=browser();expect(InvalidRepositoryView.class,()->inspect(b,range.getName(),true));expect(InvalidRepositoryView.class,()->inspect(b,invalid.getName(),true));expect(InvalidRepositoryView.class,()->inspect(b,notView.getName(),true));
 }
 @Test public void composedReleaseViewsKeepProtectionQualityAndResolvedDependencyEdges(){
  var s=session();var owner=nativeRepo(s);artifact(s,owner,"app","1.0","");artifact(s,owner,"app","2.0","");definition(s,owner,"child","1.0",true,List.of("test.views:app#1.0"),"");definition(s,owner,"root","1.0",true,List.of("test.views:app#2.0"),"<dependencies><dependency><groupId>test.views</groupId><artifactId>child</artifactId><version>1.0</version></dependency></dependencies>");var view=view(s,owner,"test.views:root#1.0");view.setQuality(ViewQuality.release);s.commit();var b=browser();var result=inspect(b,view.getName(),true);assertEquals(2,result.getViewArtifacts().size());assertTrue(result.getReferences().stream().anyMatch(r->"viewDependency".equals(r.getKind())&&"child".equals(r.getArtifactId())&&"1.0".equals(r.getRequestedVersion())&&r.getQuality()==ViewQuality.release));assertTrue(result.getReferences().stream().anyMatch(r->"lock".equals(r.getKind())&&"test.views:child#1.0".equals(r.getVia())&&r.getQuality()==ViewQuality.release));assertTrue(text(b,view.getName(),app("1.0")).contains("1.0"));assertTrue(text(b,view.getName(),app("2.0")).contains("2.0"));
 }
 @Test public void deletingAViewAndRecreationDoesNotReuseItsInMemoryCache(){
  var s=session();var owner=nativeRepo(s);definition(s,owner,"dev","1.0",false,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:dev#1.0");s.commit();var b=browser();inspect(b,view.getName(),false);var admin=new RepositoryAdministration(this::session,mutation);var copy=(ViewRepository)admin.get(view.getName());admin.delete(copy.getName(),copy.getRevision());copy.setId(null);copy.setRevision(0);admin.save(copy,true);assertFalse(inspect(b,view.getName(),false).getReferences().isEmpty());
 }
 @Test public void administrationRejectsCrossKindCyclesAndDeletingBases(){
  var s=session();var owner=nativeRepo(s);definition(s,owner,"dev","1.0",false,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:dev#1.0");var composite=composite(s,view);s.commit();var admin=new RepositoryAdministration(this::session,mutation);
  ViewRepository changed=(ViewRepository)admin.get(view.getName());changed.setBase(admin.get(composite.getName()));expect(RepositoryCycle.class,()->admin.save(changed,false));expect(RepositoryInUse.class,()->admin.delete(owner.getName(),owner.getRevision()));
  var suggestions=browser().views().complete(owner.getName(),"test.views:dev",Set.of());assertEquals(List.of("test.views:dev#1.0"),suggestions.getCoordinates());
 }
 @Test public void compiledViewsAreTransientDetachedValuesAndCanBeRebuiltOnAnotherReplica(){
  var s=session();var owner=nativeRepo(s);artifact(s,owner,"app","1.0","");definition(s,owner,"dev","1.0",false,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:dev#1.0");s.commit();var b=browser();
  var first=inspect(b,view.getName(),false);assertNull(first.getId());assertFalse(first.getConstraints().isEmpty());first.getReferences().forEach(r->assertNull(r.getId()));first.getConstraints().forEach(c->{assertNull(c.getId());assertNull(c.getFilter().getId());assertNotNull(c.getFilter().getDefinition());});String fingerprint=first.getFingerprint();
  var compiled=b.views().ensure(view.getName(),Set.of(),true).get(view.getName());assertSame("A fresh unchanged analysis reuses its compilation",compiled,b.views().ensure(view.getName(),Set.of(),true).get(view.getName()));
  first.getConstraints().clear();first.getReferences().clear();var again=inspect(b,view.getName(),false);assertFalse(again.getConstraints().isEmpty());assertFalse(again.getReferences().isEmpty());assertEquals(fingerprint,inspect(browser(),view.getName(),false).getFingerprint());
  var resolve=ResolveArtifacts.T.create();resolve.setRepositoryName(owner.getName());resolve.getTerminals().add("test.views:dev#1.0");resolve.setMode(ResolutionMode.transitive);resolve.setIncludeParents(true);resolve.setIncludeImports(true);var analysis=new ArtifactResolutionService(b).resolveDefinitions(resolve,Set.of(),backend->{}).get();
  var compile=CompileRepositoryView.T.create();compile.setName(view.getName());compile.setResolution(analysis.getResolution());var result=b.views().compile(compile,Set.of());assertNull(result.getId());assertEquals(again.getViewArtifacts(),result.getViewArtifacts());assertEquals(again.getConstraints().size(),result.getConstraints().size());result.getConstraints().clear();assertFalse(inspect(b,view.getName(),false).getConstraints().isEmpty());
  compile.getResolution().getTerminals().clear();expect(InvalidRepositoryView.class,()->b.views().compile(compile,Set.of()));
 }
 @Test public void scopeCompilationsSurviveReplicaHopsAndDoNotUseTheUnscopedRefreshWindow(){
  var s=session();var owner=nativeRepo(s);artifact(s,owner,"app","1.0","");artifact(s,owner,"app","2.0","");definition(s,owner,"dev","1.0",false,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:dev#[1,2)");view.setRefreshSeconds(0L);s.commit();var a=browser();var b=browser();inspect(b,view.getName(),false);
  var open=OpenResolutionScope.T.create();open.setRepositoryName(view.getName());var old=a.freshness().open(open,Set.of());definition(s,owner,"dev","1.1",false,List.of("test.views:app#2.0"),"");s.commit();var fresh=a.freshness().open(open,Set.of());
  var adopted=b.freshness().scopeFor(fresh.getToken(),view.getName(),Set.of());var same=b.freshness().scopeFor(fresh.getToken(),view.getName(),Set.of());assertSame(adopted.viewResults.get(view.getName()),same.viewResults.get(view.getName()));
  var request=ListRepositoryPath.T.create();request.setRepositoryName(view.getName());request.setPath(app("2.0"));request.setFile(true);request.setResolutionScope(fresh.getToken());assertNotNull(((RepositoryInventory)b.browse(request,Set.of())).getFile());
  expect(FreshnessScopeExpired.class,()->browser().freshness().validateScope(old.getToken(),view.getName(),Set.of()));expect(FreshnessScopeExpired.class,()->a.freshness().validateScope(old.getToken(),view.getName(),Set.of()));
 }

 @Test public void compilerCacheDistinguishesOriginsEvenWhenViewCoordinatesAreIdentical(){
  var s=session();var first=nativeRepo(s);var second=nativeRepo(s);artifact(s,first,"app","1.0","");artifact(s,first,"app","2.0","");definition(s,first,"dev","1.0",false,List.of("test.views:app#1.0"),"");definition(s,second,"dev","1.0",false,List.of("test.views:app#2.0"),"");var base=composite(s,first,second);var view=view(s,base,"test.views:dev#1.0");s.commit();var b=browser();var before=inspect(b,view.getName(),true);assertTrue(text(b,view.getName(),app("1.0")).contains("1.0"));
  Collections.reverse(base.getDelegates());base.setRevision(base.getRevision()+1);s.commit();var after=inspect(b,view.getName(),true);assertEquals(before.getViewArtifacts(),after.getViewArtifacts());assertNotEquals(before.getFingerprint(),after.getFingerprint());assertTrue(text(b,view.getName(),app("2.0")).contains("2.0"));expect(com.braintribe.gm.model.reason.essential.NotFound.class,()->text(b,view.getName(),app("1.0")));
 }
 @Test public void unchangedRangeSelectionReusesCompilationDespiteNewUnselectedVersions(){
  var s=session();var owner=nativeRepo(s);artifact(s,owner,"app","1.0","");artifact(s,owner,"app","2.0","");definition(s,owner,"dev","1.1",false,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:dev#[1,2)");s.commit();var b=browser();var initial=b.views().ensure(view.getName(),Set.of(),true).get(view.getName());
  definition(s,owner,"dev","0.9",false,List.of("test.views:app#2.0"),"");s.commit();assertSame(initial,b.views().ensure(view.getName(),Set.of(),true).get(view.getName()));
  definition(s,owner,"dev","1.2",false,List.of("test.views:app#2.0"),"");s.commit();var changed=b.views().ensure(view.getName(),Set.of(),true).get(view.getName());assertNotSame(initial,changed);assertEquals(List.of("test.views:dev#1.2"),changed.getViewArtifacts());
 }

 private List<ViewCompilationCacheEntry> cacheEntries(String repository){return session().query().entities(EntityQueryBuilder.from(ViewCompilationCacheEntry.T).where().property("repositoryName").eq(repository).done()).list();}
 @Test public void persistedCompilerCacheSurvivesServiceRestartWithoutPersistingItsModelGraph(){
  var s=session();var owner=nativeRepo(s);artifact(s,owner,"app","1.0","");definition(s,owner,"dev","1.0",false,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:dev#1.0");s.commit();var initial=inspect(browser(),view.getName(),true);var rows=cacheEntries(view.getName());assertEquals(1,rows.size());var row=rows.get(0);assertEquals(RepositoryViewCompilationCache.FORMAT,row.getCompilerFormat());assertTrue(row.getPayload().length()>255);assertEquals(RepositoryViewCompilationCache.digest(row.getPayload().getBytes(StandardCharsets.UTF_8)),row.getPayloadSha256());
  var mark=session();ViewCompilationCacheEntry entry=mark.query().entities(EntityQueryBuilder.from(ViewCompilationCacheEntry.T).where().property("key").eq(row.getKey()).done()).first();entry.setCreatedAt(new Date(0));mark.commit();
  var restarted=inspect(browser(),view.getName(),true);assertEquals(initial.getFingerprint(),restarted.getFingerprint());assertEquals(initial.getEvaluatedAt(),restarted.getEvaluatedAt());assertEquals(new Date(0),cacheEntries(view.getName()).get(0).getCreatedAt());assertNull(restarted.getId());restarted.getReferences().forEach(ref->assertNull(ref.getId()));restarted.getConstraints().forEach(c->{assertNull(c.getId());assertNull(c.getFilter().getId());});
 }
 @Test public void corruptIncompatibleAndMisboundCompilerCacheEntriesAreRebuiltAndRepaired(){
  var s=session();var owner=nativeRepo(s);definition(s,owner,"dev","1.0",false,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:dev#1.0");s.commit();String expected=inspect(browser(),view.getName(),true).getFingerprint();var cache=new RepositoryViewCompilationCache(this::session,mutation);
  for(int mode=0;mode<4;mode++){
   var write=session();ViewCompilationCacheEntry row=write.query().entities(EntityQueryBuilder.from(ViewCompilationCacheEntry.T).where().property("repositoryName").eq(view.getName()).done()).first();String key=row.getKey();
   if(mode==0)row.setPayload(row.getPayload()+"damaged");
   if(mode==1)row.setCompilerFormat("obsolete-compiler-format");
   if(mode==2){var wrong=new ByteArrayOutputStream();new YamlMarshaller().marshall(wrong,Repository.T.create());row.setPayload(RepositoryViewCompilationCache.FORMAT+"\n"+key+"\n"+wrong.toString(StandardCharsets.UTF_8));row.setPayloadSha256(RepositoryViewCompilationCache.digest(row.getPayload().getBytes(StandardCharsets.UTF_8)));}
   if(mode==3){row.setPayload(row.getPayload().replace(key,"0".repeat(64)));row.setPayloadSha256(RepositoryViewCompilationCache.digest(row.getPayload().getBytes(StandardCharsets.UTF_8)));}
   write.commit();assertNull(cache.load(key,view.getName()));assertEquals(expected,inspect(browser(),view.getName(),true).getFingerprint());assertNotNull(cache.load(key,view.getName()));assertEquals(1,cacheEntries(view.getName()).size());
  }
 }
 @Test public void concurrentReplicasPublishOneSharedCompilerCacheEntry()throws Exception{
  var s=session();var owner=nativeRepo(s);definition(s,owner,"dev","1.0",false,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:dev#1.0");s.commit();var a=browser();var b=browser();var start=new java.util.concurrent.CountDownLatch(1);var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
  try{var one=pool.submit(()->{start.await();return inspect(a,view.getName(),true);});var two=pool.submit(()->{start.await();return inspect(b,view.getName(),true);});start.countDown();assertEquals(one.get(30,java.util.concurrent.TimeUnit.SECONDS).getFingerprint(),two.get(30,java.util.concurrent.TimeUnit.SECONDS).getFingerprint());}finally{pool.shutdownNow();}
  var entries=cacheEntries(view.getName());assertEquals(1,entries.size());assertNotNull(new RepositoryViewCompilationCache(this::session,mutation).load(entries.get(0).getKey(),view.getName()));
 }
 @Test public void compilerCacheSeparatesRolesAndNeverPromotesSuppliedOrValidationAnalyses(){
  var s=session();var owner=nativeRepo(s);definition(s,owner,"dev","1.0",false,List.of("test.views:app#1.0"),"");var view=view(s,owner,"test.views:dev#1.0");s.commit();var b=browser();b.views().inspect(view.getName(),Set.of(),true);b.views().inspect(view.getName(),Set.of("other-role"),true);assertEquals(2,cacheEntries(view.getName()).size());
  b.views().validate(view,Set.of("validation-only"));assertEquals(2,cacheEntries(view.getName()).size());var resolve=ResolveArtifacts.T.create();resolve.setRepositoryName(owner.getName());resolve.getTerminals().add("test.views:dev#1.0");resolve.setMode(ResolutionMode.transitive);var analysis=new ArtifactResolutionService(b).resolveDefinitions(resolve,Set.of(),backend->{}).get();var compile=CompileRepositoryView.T.create();compile.setName(view.getName());compile.setResolution(analysis.getResolution());b.views().compile(compile,Set.of("caller-analysis"));assertEquals(2,cacheEntries(view.getName()).size());
 }
 @Test public void unavailableCompilerCacheIsOnlyACacheMiss(){
  var cache=new RepositoryViewCompilationCache(()->{throw new IllegalStateException("Simulated cache access outage");},mutation);assertNull(cache.load("0".repeat(64),"unavailable"));var value=CompiledRepositoryView.T.create();value.setRepositoryName("unavailable");value.setFingerprint("0".repeat(64));value.setEvaluatedAt(new Date());cache.store("0".repeat(64),value);
 }

}

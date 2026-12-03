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
import java.util.*;import java.io.*;import java.nio.charset.StandardCharsets;import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;import hiconic.rx.access.module.api.AccessContract;import hiconic.rx.resource.model.api.StoreResourcePayload;
import com.braintribe.model.resource.*;import com.braintribe.model.resource.source.ResourceSource;import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;import dev.hiconic.pocidade.model.api.*;import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;import dev.hiconic.pocidade.processing.*;
public class RepositoryMemoryTest extends AbstractRxTest {
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private ArtifactBrowser browser(){var b=new ArtifactBrowser(this::session,()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());var c=PocidadeConfiguration.T.create();c.setStorageId("pocidade-parts");b.setConfiguration(c);return b;}
 private void allow(PersistenceGmSession s,Repository r){var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));r.getRules().add(rule);}
 private NativeRepository repo(PersistenceGmSession s){var r=s.create(NativeRepository.T);r.setName("resolver-"+UUID.randomUUID());r.setFormat(PackageFormat.maven);allow(s,r);return r;}
 private void pom(PersistenceGmSession s,StoredRepository r,String name,String version,String dependencies){
  String xml="<project><modelVersion>4.0.0</modelVersion><groupId>test.resolve</groupId><artifactId>"+name+"</artifactId><version>"+version+"</version>"+dependencies+"</project>";
  var store=StoreResourcePayload.T.create();store.setDomainId("pocidade");store.setStorageId("pocidade-parts");store.setData(Resource.createTransient(()->new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))));var stored=store.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned();if(stored.isUnsatisfied())throw new AssertionError(stored.whyUnsatisfied().stringify());
  var source=(ResourceSource)s.create(stored.get().getResourceSource().entityType());for(var p:source.entityType().getProperties())if(!Set.of("id","globalId","partition").contains(p.getName()))p.set(source,p.get(stored.get().getResourceSource()));
  var a=s.create(Artifact.T);a.setRepository(r);a.setGroupId("test.resolve");a.setArtifactId(name);a.setVersion(version);a.setState(PublicationState.published);var part=s.create(Part.T);part.setArtifact(a);part.setResolvedVersion(version);part.setType("pom");part.setSource(source);part.setSize((long)xml.length());
  try{part.getChecksums().put("sha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(xml.getBytes(StandardCharsets.UTF_8))));}catch(Exception e){throw new AssertionError(e);}
 }
 private static String dep(String name,String version,String scope){return "<dependency><groupId>test.resolve</groupId><artifactId>"+name+"</artifactId><version>"+version+"</version>"+(scope==null?"":"<scope>"+scope+"</scope>")+"</dependency>";}
 private ResolveArtifacts request(String repo,ResolutionMode mode,String terminal){var r=ResolveArtifacts.T.create();r.setRepositoryName(repo);r.setMode(mode);r.getTerminals().add("test.resolve:"+terminal);return r;}
 private ArtifactResolutionResult resolve(ResolveArtifacts r){var result=new ArtifactResolutionService(browser()).resolve(r,Set.of());if(result.isUnsatisfied())throw new AssertionError(result.whyUnsatisfied().stringify());return result.get();}
 private Set<String> names(ArtifactResolutionResult r){var names=new HashSet<String>();for(var a:r.getResolution().getSolutions())names.add(a.getArtifactId()+"#"+a.getVersion());return names;}


 @Test public void preparedInventoriesReuseKeyedMemoryAndMatchVisibleBrowseParts(){
  var s=session();var repo=repo(s);pom(s,repo,"lib","1.0","");pom(s,repo,"sibling","1.0","");
  var license=s.create(NamedPart.T);license.setRepository(repo);license.setGroupId("test.resolve");license.setArtifactId("lib");license.setVersion("1.0");license.setFileName("LICENSE.txt");license.setSize(10L);var source=s.create(com.braintribe.model.resource.source.FileSystemSource.T);source.setPath("/not-opened-by-inventory");license.setSource(source);
  var denied=s.create(RepositoryRule.T);denied.setEveryone(true);denied.setEffect(RuleEffect.deny);denied.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));var selector=s.create(ContentSelector.T);selector.setTypePattern("jar");denied.setSelector(selector);repo.getRules().add(denied);s.commit();
  var config=PocidadeConfiguration.T.create();try(var memory=new RepositoryMemory(this::session,()->null,config)){
   var b=browser();b.setMemory(memory,null);var open=OpenResolutionScope.T.create();open.setRepositoryName(repo.getName());var token=b.freshness().open(open,Set.of()).getToken();
   var query=ListRepositoryPath.T.create();query.setRepositoryName(repo.getName());query.setResolutionScope(token);query.setFetch(false);query.setPageLimit(0);query.setPath("test/resolve/lib/1.0/");
   var expected=(RepositoryInventory)b.browse(query,Set.of());var coordinates=ArtifactCoordinates.T.create();coordinates.setGroupId("test.resolve");coordinates.setArtifactId("lib");coordinates.setVersion("1.0");var reads=b.readBatch(repo.getName(),token,Set.of());var actual=reads.inventory(coordinates);
   assertEquals(expected.getEntries().stream().filter(e->!(e instanceof InventoryChecksum)&&!e.getName().endsWith("-artifact.yaml")).map(InventoryEntry::getPath).toList(),actual.getEntries().stream().map(InventoryEntry::getPath).toList());assertTrue(actual.getEntries().stream().anyMatch(e->e.getName().equals("LICENSE.txt")));assertFalse(actual.getEntries().stream().anyMatch(e->e instanceof InventoryChecksum));assertFalse("Preparation must not recursively enumerate its effective descriptor",actual.getEntries().stream().anyMatch(e->e.getName().endsWith("-artifact.yaml")));assertTrue(actual.getEntries().stream().filter(e->e.getName().endsWith(".pom")).map(e->(InventoryPart)e).allMatch(e->e.getChecksums().containsKey("sha256")));
   long misses=memory.status().getMisses(),hits=b.resolutionModels().inventoryHits.get();reads.inventory(coordinates);assertEquals("Prepared inventories reuse exact physical coordinate keys",misses,memory.status().getMisses());assertTrue(b.resolutionModels().inventoryHits.get()>hits);
   hits=b.resolutionModels().inventoryHits.get();b.readBatch(repo.getName(),token,Set.of()).inventory(coordinates);assertTrue("The same logical scope reuses overviews across request-local batches",b.resolutionModels().inventoryHits.get()>hits);
  }
 }
 @Test public void warmedFolderProjectionFiltersBeforeCopyAndRetainsIsolation(){
  var s=session();var repo=repo(s);pom(s,repo,"lib","1.0","");pom(s,repo,"lib-extra","1.0","");pom(s,repo,"other","2.0","");s.commit();browser().freshness().ensureJournal();
  var config=PocidadeConfiguration.T.create();config.setRepositoryWarmupMode(dev.hiconic.pocidade.model.configuration.RepositoryWarmupMode.structure);config.setRepositoryWarmupBlocking(true);
  try(var memory=new RepositoryMemory(this::session,()->null,config)){
   memory.start();var exact=memory.underPath(repo,"test/resolve/lib/1.0/lib-1.0.pom");assertNotNull(exact);assertEquals(1,exact.size());assertEquals("lib",exact.get(0).getArtifactId());
   exact.get(0).setArtifactId("mutated");assertEquals("lib",memory.underPath(repo,"test/resolve/lib").get(0).getArtifactId());
   assertEquals(3,memory.underPath(repo,"test/resolve").size());assertTrue(memory.underPath(repo,"test/resolve/lib/10").isEmpty());assertTrue(memory.underPath(repo,"missing").isEmpty());
  }
 }
 @Test public void physicalReadsAreSharedIsolatedAndJournalRecoversMissedNotifications(){
  var s=session();var repo=repo(s);pom(s,repo,"lib","1.0","");s.commit();var browser=browser();browser.freshness().ensureJournal();
  var config=PocidadeConfiguration.T.create();config.setRepositoryWarmupMode(dev.hiconic.pocidade.model.configuration.RepositoryWarmupMode.onDemand);
  var calls=new java.util.concurrent.atomic.AtomicInteger();
  try(var a=new RepositoryMemory(()->{calls.incrementAndGet();return session();},()->null,config);var b=new RepositoryMemory(this::session,()->null,config)){
   a.synchronize();b.synchronize();var first=a.artifact(repo,"test.resolve","lib","1.0");var second=b.artifact(repo,"test.resolve","lib","1.0");assertEquals(1,first.parts().size());assertNotNull(first.parts().get(0).getSource().getId());
   int before=calls.get();first.parts().get(0).setSize(999999L);assertNotEquals(Long.valueOf(999999),a.artifact(repo,"test.resolve","lib","1.0").parts().get(0).getSize());assertEquals("Repeated descriptor reads must not query DB",before,calls.get());
   s=session();var managed=(StoredRepository)s.query().entity(repo.reference()).find();pom(s,managed,"lib","1.1","");RepositoryJournal.changed(s,repo.getName(),"test.resolve","lib","1.1",false,false);s.commit();
   // No multicast delivered. Both replicas repair the gap from the durable journal.
   a.synchronize();b.synchronize();assertEquals(2,a.versions(repo,"test.resolve","lib").size());assertEquals(2,b.versions(repo,"test.resolve","lib").size());
   var notice=RepositoryCacheNotice.T.create();notice.setRepositoryName(repo.getName());notice.setGroupId("test.resolve");notice.setArtifactId("lib");notice.setVersion("1.0");notice.setSequence(1);
   a.invalidate(List.of(notice));a.invalidate(List.of(notice));assertEquals(1,a.artifact(repo,"test.resolve","lib","1.0").parts().size());
  }
 }
 @Test public void browseCatalogsReusePhysicalRootAcrossPathsAndRepairMissedNotifications(){
  var s=session();var repo=repo(s);pom(s,repo,"lib","1.0","");var note=s.create(NamedPart.T);note.setRepository(repo);note.setGroupId("test.resolve");note.setFileName("NOTICE.txt");note.setSize(0L);s.commit();browser().freshness().ensureJournal();
  var config=PocidadeConfiguration.T.create();var calls=new java.util.concurrent.atomic.AtomicInteger();
  try(var memory=new RepositoryMemory(()->{calls.incrementAndGet();return session();},()->null,config);var replica=new RepositoryMemory(this::session,()->null,config)){
   memory.synchronize();replica.synchronize();assertEquals(1,memory.browseCoordinates(repo,"").size());assertEquals(1,memory.browseNamed(repo,"").size());replica.browseCoordinates(repo,"");replica.browseNamed(repo,"");int before=calls.get();
   assertEquals(1,memory.coordinateVersions(repo,"test.resolve","lib").size());assertTrue(Artifact.T.getProperty(Artifact.releaseMarkers).isAbsent(memory.coordinateVersions(repo,"test.resolve","lib").get(0)));assertTrue(memory.coordinateVersions(repo,"test.resolve","missing").isEmpty());assertTrue(memory.named(repo,"not.present","missing",null).isEmpty());var rows=memory.browseCoordinates(repo,"test/resolve");assertEquals(1,rows.size());rows.get(0).setArtifactId("tampered");var names=memory.browseNamed(repo,"test/resolve");assertEquals(1,names.size());names.get(0).setFileName("tampered");
   assertEquals("lib",memory.browseCoordinates(repo,"test/resolve/lib").get(0).getArtifactId());assertEquals("NOTICE.txt",memory.browseNamed(repo,"").get(0).getFileName());assertEquals("Narrower browse must reuse the physical root without new sessions",before,calls.get());
   var write=session();var managed=(StoredRepository)write.query().entity(repo.reference()).find();pom(write,managed,"new","1.0","");var extra=write.create(NamedPart.T);extra.setRepository(managed);extra.setGroupId("other");extra.setFileName("LICENSE.txt");extra.setSize(0L);RepositoryJournal.changed(write,repo.getName(),"test.resolve","new","1.0",false,false);write.commit();
   // No multicast was delivered; the shared durable journal must still expire both local browse catalogs.
   memory.synchronize();replica.synchronize();assertEquals(2,memory.browseCoordinates(repo,"").size());assertEquals(2,replica.browseCoordinates(repo,"").size());assertEquals(2,memory.browseNamed(repo,"").size());assertEquals(2,replica.browseNamed(repo,"").size());
   var purge=RepositoryCacheNotice.T.create();purge.setRepositoryName(repo.getName());purge.setWholeRepository(true);memory.invalidate(List.of(purge));assertEquals(2,memory.browseCoordinates(repo,"").size());
  }
 }
 @Test public void folderPruningPreservesAmbiguousGroupAndArtifactBoundaries(){
  var s=session();var repo=repo(s);
  var a=s.create(Artifact.T);a.setRepository(repo);a.setGroupId("com.foo");a.setArtifactId("bar");a.setVersion("1.0");a.setState(PublicationState.published);
  var b=s.create(Artifact.T);b.setRepository(repo);b.setGroupId("com");b.setArtifactId("foo");b.setVersion("bar");b.setState(PublicationState.published);s.commit();
  var browser=browser();var query=ListRepositoryPath.T.create();query.setRepositoryName(repo.getName());query.setPath("com/foo/");
  try(var memory=new RepositoryMemory(this::session,()->null,PocidadeConfiguration.T.create())){
   browser.setMemory(memory,null);var result=(RepositoryInventory)browser.browse(query,Set.of());assertNull("Both visible interpretations must survive pruning",result.getLocation());assertTrue(result.getEntries().stream().anyMatch(e->e instanceof InventoryFolder&&e.getName().equals("bar")));
  }finally{browser.closeSync();}
 }
 @Test public void browseCatalogKeysetPagingDoesNotSkipArtifactsOrNamedParts(){
  var s=session();var repo=repo(s);
  for(int i=0;i<1003;i++){var a=s.create(Artifact.T);a.setRepository(repo);a.setGroupId("paged.catalog");a.setArtifactId("lib-"+i);a.setVersion("1.0");a.setState(PublicationState.published);}
  for(int i=0;i<203;i++){var n=s.create(NamedPart.T);n.setRepository(repo);n.setGroupId("paged.catalog");n.setFileName("NOTICE-"+i+".txt");n.setSize(0L);}s.commit();
  try(var memory=new RepositoryMemory(this::session,()->null,PocidadeConfiguration.T.create())){
   assertEquals(1003,memory.browseCoordinates(repo,"").stream().map(Artifact::getArtifactId).distinct().count());assertEquals(203,memory.browseNamed(repo,"").stream().map(NamedPart::getFileName).distinct().count());
  }
 }
 @Test public void committedBulkProducesOneDeduplicatedBatchAndRollbackProducesNone(){
  var s=session();var repo=repo(s);s.commit();var local=new ArrayList<List<RepositoryCacheNotice>>();var sent=new ArrayList<List<RepositoryCacheNotice>>();
  try(var notices=new RepositoryCacheNotifications(10000,b->local.add(List.copyOf(b)),b->sent.add(List.copyOf(b)))){
   s=notices.watch(session());var managed=(StoredRepository)s.query().entity(repo.reference()).find();
   for(int i=0;i<20;i++){pom(s,managed,"a"+i,"1.0","");RepositoryJournal.changed(s,repo.getName(),"test.resolve","a"+i,"1.0",false,false);}s.commit();
   assertEquals(1,local.size());assertEquals(20,local.get(0).size());notices.dispatch();assertEquals(1,sent.size());assertEquals(20,sent.get(0).size());
   s=notices.watch(session());var pending=s.create(NativeRepository.T);pending.setName("not-committed-"+UUID.randomUUID());pending.setFormat(PackageFormat.maven);
   s.listeners().add(new com.braintribe.model.processing.session.api.persistence.CommitListener(){public void onBeforeCommit(PersistenceGmSession session,com.braintribe.model.generic.manipulation.Manipulation m){throw new IllegalStateException("Reject test transaction");}public void onAfterCommit(PersistenceGmSession session,com.braintribe.model.generic.manipulation.Manipulation m,com.braintribe.model.generic.manipulation.Manipulation induced){}});
   try{s.commit();fail("Rejected commit must fail");}catch(Exception expected){}
   notices.dispatch();assertEquals("Failed commits must publish neither local nor cluster invalidation",1,local.size());assertEquals(1,sent.size());
  }
 }
 @Test public void boundedWorkingSetNeverTurnsEvictionIntoFalseNotFoundAndWarmupIsOptional(){
  var s=session();var repo=repo(s);pom(s,repo,"a","1.0","");pom(s,repo,"b","1.0","");s.commit();browser().freshness().ensureJournal();
  var config=PocidadeConfiguration.T.create();config.setRepositoryMemoryMaxEntries(2);config.setRepositoryWarmupMode(dev.hiconic.pocidade.model.configuration.RepositoryWarmupMode.structure);config.setRepositoryWarmupBlocking(true);config.setRepositoryWarmupBatchSize(1);
  try(var memory=new RepositoryMemory(this::session,()->null,config)){
   memory.start();assertFalse(memory.status().getWarming());assertTrue(memory.status().getCapacityLimited());assertEquals(1,memory.artifact(repo,"test.resolve","a","1.0").parts().size());assertEquals(1,memory.artifact(repo,"test.resolve","b","1.0").parts().size());assertEquals(1,memory.artifact(repo,"test.resolve","a","1.0").parts().size());
  }
 }
 @Test public void successfulConfigurationCommitDoesNotDiscardPhysicalContents(){
  var s=session();var repo=repo(s);pom(s,repo,"a","1.0","");s.commit();browser().freshness().ensureJournal();var config=PocidadeConfiguration.T.create();
  try(var memory=new RepositoryMemory(this::session,()->null,config);var notices=new RepositoryCacheNotifications(10000,memory::invalidate,b->{})){
   memory.synchronize();memory.artifact(repo,"test.resolve","a","1.0");long misses=memory.status().getMisses();s=notices.watch(session());var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.download));s.commit();memory.artifact(repo,"test.resolve","a","1.0");assertEquals(misses,memory.status().getMisses());
  }
 }
 @Test public void coarseningNeverLosesContentInvalidationAndRetriesRemainBounded(){
  var sent=new ArrayList<List<RepositoryCacheNotice>>();
  try(var notices=new RepositoryCacheNotifications(10000,b->{},b->sent.add(List.copyOf(b)))){
   var fine=RepositoryCacheNotice.T.create();fine.setRepositoryName("one");fine.setGroupId("g");fine.setArtifactId("a");fine.setVersion("1");notices.committed(List.of(fine));
   var configuration=RepositoryCacheNotifications.whole(null);configuration.setConfigurationOnly(true);notices.committed(List.of(configuration));notices.dispatch();
   assertEquals(1,sent.get(0).size());assertFalse("A later coarse configuration notice must retain earlier content invalidation",sent.get(0).get(0).getConfigurationOnly());
  }
  try(var notices=new RepositoryCacheNotifications(10000,b->{},b->{throw new IllegalStateException("Offline peer");})){
   var batch=new ArrayList<RepositoryCacheNotice>();for(int i=0;i<1000;i++){var n=RepositoryCacheNotice.T.create();n.setRepositoryName("one");n.setGroupId("g");n.setArtifactId("a"+i);batch.add(n);}notices.committed(batch);assertTrue(notices.pending()<=512);notices.dispatch();assertEquals(1,notices.pending());
  }
 }
 @Test public void cachedLocatorUsesAuthoritativeFreshnessConfigurationInsteadOfItsIdentityStub(){
  var s=session();var repo=s.create(Repository.T);repo.setName("indexed-memory-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);var nature=s.create(ProxyNature.T);nature.setUpstreamUrl("https://unused.invalid/");var feed=s.create(ArtifactIndexChangeSource.T);feed.setIndexPath("index.gz");nature.setChangeSource(feed);repo.setNature(nature);allow(s,repo);
  var source=s.create(com.braintribe.model.resource.source.FileSystemSource.T);source.setPath("/not-opened-by-freshness");var metadata=s.create(RepositoryMetadata.T);metadata.setRepository(repo);metadata.setGroupId("test.resolve");metadata.setArtifactId("lib");metadata.setSource(source);metadata.setLastValidatedAt(new Date(0));metadata.setValidatedThroughSequence(0L);s.commit();
  var config=PocidadeConfiguration.T.create();var freshness=new RepositoryFreshness(this::session,()->true,new ReentrantLock(),config);freshness.ensureJournal();
  try(var memory=new RepositoryMemory(this::session,()->null,config)){
   var cached=(RepositoryMetadata)memory.named(repo,"test.resolve","lib",null).get(0);assertNull("Locator identities deliberately contain no upstream configuration",RepositoryNatures.upstream(cached.getRepository()).getChangeSource());
   var open=OpenResolutionScope.T.create();open.setRepositoryName(repo.getName());open.setTransitive(true);var token=freshness.open(open,Set.of()).getToken();var scope=freshness.scopeFor(token,repo.getName(),Set.of());
   assertTrue("An unchanged indexed descriptor stays fresh even when its locator has a slim owner",freshness.fresh(cached,scope,repo.getName(),token));
   s=session();RepositoryJournal.changed(s,repo.getName(),"test.resolve","lib",null,false,true);s.commit();assertFalse("Actual journal invalidation still refreshes the metadata",freshness.fresh(cached,scope,repo.getName(),token));
   open.setTransitive(false);token=freshness.open(open,Set.of()).getToken();assertFalse("Single-lookup scopes still refresh indexed metadata",freshness.fresh(cached,freshness.scopeFor(token,repo.getName(),Set.of()),repo.getName(),token));
  }
 }
}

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
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.ReentrantLock;
import java.util.zip.GZIPOutputStream;
import com.sun.net.httpserver.HttpServer;
import org.junit.Test;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import com.braintribe.gm.model.reason.*;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;
import dev.hiconic.pocidade.model.reason.*;

public class RepositoryFreshnessTest extends AbstractRxTest {
 private final ReentrantLock mutation=new ReentrantLock();
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private ArtifactBrowser browser(){return browser(PocidadeConfiguration.T.create());}
 private ArtifactBrowser browser(PocidadeConfiguration config){config.setStorageId("pocidade-parts");var b=new ArtifactBrowser(this::session,()->true,mutation,()->platformContract.serviceProcessing().systemEvaluator());b.setConfiguration(config);return b;}
 private void configure(PersistenceGmSession s,Repository repository){repository.setName("fresh-"+UUID.randomUUID());repository.setFormat(PackageFormat.maven);var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.download,RepositoryAction.browse));repository.getRules().add(rule);}
 private NativeRepository nativeRepo(PersistenceGmSession s){var r=s.create(NativeRepository.T);configure(s,r);return r;}
 private ProxyRepository proxy(PersistenceGmSession s,String url,boolean indexed){var r=s.create(ProxyRepository.T);configure(s,r);r.setUpstreamUrl(url);if(indexed){var source=s.create(ArtifactIndexChangeSource.T);source.setIndexPath("feed.gz");source.setCompleteInventory(true);r.setChangeSource(source);}return r;}
 private VirtualRepository virtual(PersistenceGmSession s,Repository... repos){var r=s.create(VirtualRepository.T);configure(s,r);for(var repo:repos){var delegate=s.create(RepositoryDelegate.T);delegate.setRepository(repo);r.getDelegates().add(delegate);}return r;}
 private Artifact artifact(PersistenceGmSession s,StoredRepository repository,String name,String version){var a=s.create(Artifact.T);a.setRepository(repository);a.setGroupId("test.fresh");a.setArtifactId(name);a.setVersion(version);a.setState(PublicationState.published);RepositoryChangeClock clock=s.query().entities(EntityQueryBuilder.from(RepositoryChangeClock.T).where().property("key").eq("repository-changes").done()).first();if(clock!=null&&clock.getSeeded())RepositoryJournal.changed(s,clock,repository.getName(),a.getGroupId(),name,version,false,false);return a;}
 private RepositoryFreshnessScope open(ArtifactBrowser browser,String repo,boolean transitive){var r=OpenResolutionScope.T.create();r.setRepositoryName(repo);r.setTransitive(transitive);return browser.freshness().open(r,Set.of());}
 private RepositoryChanges changes(ArtifactBrowser browser,String repo,String cursor,int limit){var r=GetRepositoryChanges.T.create();r.setRepositoryName(repo);r.setCursor(cursor);r.setLimit(limit);r.setRefresh(false);return browser.freshness().changes(r,Set.of());}
 private RepositoryInventory metadata(ArtifactBrowser b,String repo,String token){var r=ListRepositoryPath.T.create();r.setRepositoryName(repo);r.setPath("test/fresh/lib/maven-metadata.xml");r.setFile(true);r.setResolutionScope(token);return (RepositoryInventory)b.browse(r,Set.of());}
 private RepositoryMetadata storedMetadata(PersistenceGmSession s,Repository repo){return s.query().entities(EntityQueryBuilder.from(RepositoryMetadata.T).where().conjunction().property("repository.id").eq(repo.getId()).property("fileName").eq("maven-metadata.xml").close().done()).first();}
 private void validatedAt(Repository repo,Date value){var s=session();storedMetadata(s,repo).setLastValidatedAt(value);s.commit();}
 private void expect(Class<?> type,Runnable action){try{action.run();fail("Expected "+type.getSimpleName());}catch(UnsatisfiedMaybeTunneling e){assertTrue(e.getMaybe().whyUnsatisfied().stringify(),type.isInstance(e.getMaybe().whyUnsatisfied()));}}
 private static byte[] gzip(String text)throws IOException{var bytes=new ByteArrayOutputStream();try(var gzip=new GZIPOutputStream(bytes)){gzip.write(text.getBytes(StandardCharsets.UTF_8));}return bytes.toByteArray();}
 private static final class Upstream implements AutoCloseable {
  final HttpServer server;final AtomicInteger metadata=new AtomicInteger(),indexes=new AtomicInteger(),parts=new AtomicInteger();final AtomicInteger version=new AtomicInteger(1);final AtomicBoolean missingMetadata=new AtomicBoolean(),extraArtifact=new AtomicBoolean(),invalidIndex=new AtomicBoolean();
  Upstream()throws Exception{server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/",exchange->{String path=exchange.getRequestURI().getPath();byte[] bytes;String etag="\"v"+version.get()+"\"";
   if(path.endsWith("feed.gz")){indexes.incrementAndGet();bytes=gzip((version.get()==1?"0 test.fresh:lib#1.0 U\n":"1 test.fresh:lib#2.0 U\n0 test.fresh:lib#1.0 U\n")+(extraArtifact.get()?"2 test.fresh:added#1.0 U\n":""));}
   else if(path.endsWith("maven-metadata.xml")){metadata.incrementAndGet();if(missingMetadata.get()){exchange.sendResponseHeaders(404,-1);exchange.close();return;}bytes=("<metadata><groupId>test.fresh</groupId><artifactId>lib</artifactId><versioning><versions><version>1.0</version>"+(version.get()>1?"<version>2.0</version>":"")+"</versions></versioning></metadata>").getBytes(StandardCharsets.UTF_8);}
   else{parts.incrementAndGet();bytes="fixed part bytes".getBytes(StandardCharsets.UTF_8);}
   if(path.endsWith("feed.gz")&&invalidIndex.get())bytes=new byte[]{1,2,3};
   exchange.getResponseHeaders().set("ETag",etag);if(etag.equals(exchange.getRequestHeaders().getFirst("If-None-Match"))){exchange.sendResponseHeaders(304,-1);exchange.close();return;}dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);exchange.close();});server.start();}
  String url(){return "http://127.0.0.1:"+server.getAddress().getPort()+"/";}
  public void close(){server.stop(0);}
 }
 private RepositoryInventory directory(ArtifactBrowser b,String repo,String path){var request=ListRepositoryPath.T.create();request.setRepositoryName(repo);request.setPath(path);return (RepositoryInventory)b.browse(request,Set.of());}
 @Test public void metadataProofChecksUnindexedUpstreamAndDetectsNewVersions()throws Exception {
  try(var upstream=new Upstream()){
   var s=session();var proxy=proxy(s,upstream.url(),false);s.commit();var b=browser();var initial=metadata(b,proxy.getName(),null).getFile();
   var a=ArtifactCoordinates.T.create();a.setGroupId("test.fresh");a.setArtifactId("lib");var address=NamedRepositoryPartAddress.T.create();address.setArtifact(a);address.setFileName("maven-metadata.xml");
   var stamp=PreparedFile.T.create();stamp.setPart(address);stamp.getChecksums().putAll(initial.getChecksums());
   var request=OpenResolutionScope.T.create();request.setRepositoryName(proxy.getName());request.setTransitive(true);request.setLeaseSeconds(3600);request.getKnownMetadata().add(stamp);RepositoryScopeValidation.validate(request);
   var first=RepositoryScopeValidation.prove(b,request,b.freshness().open(request,Set.of()),Set.of());assertTrue(first.getKnownMetadataUnchanged());assertEquals(2,upstream.metadata.get());assertTrue(first.getExpiresAt().getTime()>System.currentTimeMillis()+3500000);
   upstream.version.set(2);var second=RepositoryScopeValidation.prove(b,request,b.freshness().open(request,Set.of()),Set.of());assertFalse("An empty change feed cannot hide unindexed metadata changes",second.getKnownMetadataUnchanged());assertEquals(3,upstream.metadata.get());
   stamp.getChecksums().put("sha256","invalid");try{RepositoryScopeValidation.validate(request);fail("Invalid proof should be rejected");}catch(IllegalArgumentException expected){}
  }
 }
 @Test public void indexCatalogBrowsesUnfetchedCoordinatesAndSurvivesReplicaRestart()throws Exception{
  try(var upstream=new Upstream()){
   var s=session();var repo=proxy(s,upstream.url(),true);var root=virtual(s,repo);s.commit();var b=browser();
   assertTrue(directory(b,root.getName(),"test/fresh/").getEntries().stream().anyMatch(e->e.getName().equals("lib")));
   assertTrue(directory(b,root.getName(),"test/fresh/lib/").getEntries().stream().anyMatch(e->e.getName().equals("1.0")));
   assertEquals(1,upstream.indexes.get());assertEquals(0,upstream.metadata.get());assertEquals(0,upstream.parts.get());
   assertTrue("Catalog must not masquerade as stored artifacts",session().query().entities(EntityQueryBuilder.from(Artifact.T).where().property("repository.id").eq(repo.getId()).done()).list().isEmpty());
   var state=(RepositoryUpstreamState)session().query().entities(EntityQueryBuilder.from(RepositoryUpstreamState.T).where().property("key").eq(repo.getName()).done()).first();assertNotNull(state.getIndexSource());String checksum=state.getIndexSha256();
   var replica=browser();assertTrue(directory(replica,root.getName(),"test/fresh/lib/").getEntries().stream().anyMatch(e->e.getName().equals("1.0")));assertEquals("Durable snapshot avoids another upstream fetch within the window",1,upstream.indexes.get());
   upstream.version.set(2);open(b,root.getName(),true);assertTrue(directory(replica,root.getName(),"test/fresh/lib/").getEntries().stream().anyMatch(e->e.getName().equals("2.0")));
   state=(RepositoryUpstreamState)session().query().entities(EntityQueryBuilder.from(RepositoryUpstreamState.T).where().property("key").eq(repo.getName()).done()).first();assertNotEquals(checksum,state.getIndexSha256());assertTrue("Superseded snapshot payload is reclaimed",state.getRetiredIndexSources().isEmpty());assertEquals(0,upstream.metadata.get());
  }
 }
 @Test public void failedIndexReplacementRetainsTheVerifiedSnapshot()throws Exception{
  try(var upstream=new Upstream()){
   var s=session();var repo=proxy(s,upstream.url(),true);s.commit();var b=browser();directory(b,repo.getName(),"test/fresh/lib/");
   var query=EntityQueryBuilder.from(RepositoryUpstreamState.T).where().property("key").eq(repo.getName()).done();var before=(RepositoryUpstreamState)session().query().entities(query).first();String digest=before.getIndexSha256();
   upstream.version.set(2);upstream.invalidIndex.set(true);try{open(b,repo.getName(),true);fail("Invalid index accepted");}catch(IllegalArgumentException expected){}
   var after=(RepositoryUpstreamState)session().query().entities(query).first();assertEquals(digest,after.getIndexSha256());assertTrue(after.getRetiredIndexSources().isEmpty());
   assertTrue(directory(browser(),repo.getName(),"test/fresh/lib/").getEntries().stream().anyMatch(e->e.getName().equals("1.0")));
  }
 }
 @Test public void deletingARepositoryReleasesItsSnapshot()throws Exception{
  try(var upstream=new Upstream()){
   var s=session();var repo=proxy(s,upstream.url(),true);s.commit();var b=browser();directory(b,repo.getName(),"test/fresh/lib/");
   new RepositoryAdministration(this::session,mutation).delete(repo.getName(),repo.getRevision());b.freshness().forgetRepository(repo.getName());
   assertNull(session().query().entities(EntityQueryBuilder.from(RepositoryUpstreamState.T).where().property("key").eq(repo.getName()).done()).first());
  }
 }
 @Test public void routedScopesRetainTheAdmittedFreshnessProof(){
  var s=session();var first=nativeRepo(s);var second=nativeRepo(s);artifact(s,first,"lib","1.0");var root=virtual(s,first,second);s.commit();var b=browser();
  var token=open(b,root.getName(),true).getToken();var scope=b.freshness().scopeFor(token,root.getName(),Set.of());assertNotNull(scope.freshnessProof);
  assertSame(scope.freshnessProof,scope.only(first.getName()).freshnessProof);
  assertSame(scope.freshnessProof,scope.union(List.of(scope.only(first.getName()))).freshnessProof);
  var routed=b.routeCoordinates(scope,root.getName(),"test.fresh","lib","1.0",false,token);
  assertSame("Routing narrows the same admitted operation, rather than creating a new freshness scope",scope.freshnessProof,routed.freshnessProof);
  assertEquals(Set.of(first.getName()),routed.owners.keySet());
 }
 @Test public void stampedBulkDeliversPreparedMetadataWithoutStartingAFreshnessCycle()throws Exception {
  try(var upstream=new Upstream()){
   var s=session();var proxy=proxy(s,upstream.url(),false);s.commit();var b=browser();metadata(b,proxy.getName(),null);assertEquals(1,upstream.metadata.get());
   var token=open(b,proxy.getName(),false).getToken();var cached=ListRepositoryPath.T.create();cached.setRepositoryName(proxy.getName());cached.setResolutionScope(token);cached.setPath("test/fresh/lib/maven-metadata.xml");cached.setFetch(false);cached.setFile(true);
   var file=((RepositoryInventory)b.browse(cached,Set.of())).getFile();upstream.version.set(2);
   var bulk=BulkDownload.T.create();bulk.setRepositoryName(proxy.getName());bulk.setResolutionScope(token);var entry=BulkDownloadEntry.T.create();var a=ArtifactCoordinates.T.create();a.setGroupId("test.fresh");a.setArtifactId("lib");var address=NamedRepositoryPartAddress.T.create();address.setArtifact(a);address.setFileName("maven-metadata.xml");entry.setPart(address);entry.setExpectedRevision(file.getRevision());entry.setExpectedSha256(file.getChecksums().get("sha256"));
   var output=new ByteArrayOutputStream();var capture=com.braintribe.model.resource.CallStreamCapture.T.create();capture.setGlobalId(UUID.randomUUID().toString());capture.setOutputStreamProvider(()->output);entry.setCapture(capture);bulk.getEntries().add(entry);
   var result=new BulkDownloadService(b).transfer(null,bulk).get();assertTrue(result.getEntries().get(0).getFailure()==null?"":result.getEntries().get(0).getFailure().stringify(),result.getComplete());assertFalse(output.toString(StandardCharsets.UTF_8).contains("<version>2.0</version>"));assertEquals("Delivery must not ask upstream for a newer metadata revision",1,upstream.metadata.get());
   metadata(b,proxy.getName(),open(b,proxy.getName(),true).getToken());assertEquals(2,upstream.metadata.get());
  }
 }
 @Test public void completeIndexRejectsForeignCoordinatesAndSurvivesReplicaRestart()throws Exception {
  try(var upstream=new Upstream()){
   var s=session();var proxy=proxy(s,upstream.url(),true);var root=virtual(s,proxy);s.commit();var b=browser();var token=open(b,root.getName(),true).getToken();
   var foreign=new RepositoryPolicies.Address("third.party","unrelated",null,null,null);
   assertFalse(b.freshness().scopeFor(token,root.getName(),Set.of()).eligible(proxy.getName(),foreign));
   var request=ListRepositoryPath.T.create();request.setRepositoryName(root.getName());request.setResolutionScope(token);request.setPath("third/party/unrelated/1.0/unrelated-1.0.pom");request.setFile(true);
   expect(com.braintribe.gm.model.reason.essential.NotFound.class,()->b.browse(request,Set.of()));assertEquals(0,upstream.metadata.get());assertEquals(0,upstream.parts.get());
   var restored=browser();var next=open(restored,root.getName(),false).getToken();assertFalse(restored.freshness().scopeFor(next,root.getName(),Set.of()).eligible(proxy.getName(),foreign));
   assertEquals("A persisted snapshot needs no second feed fetch inside the window",1,upstream.indexes.get());
  }
 }
 @Test public void membershipSnapshotSurvivesRefreshAndHeartbeatWithinItsLogicalScope()throws Exception {
  try(var upstream=new Upstream()){
   var s=session();var proxy=proxy(s,upstream.url(),true);s.commit();var b=browser();var original=open(b,proxy.getName(),true);var added=new RepositoryPolicies.Address("test.fresh","added",null,null,null);
   assertFalse(b.freshness().scopeFor(original.getToken(),proxy.getName(),Set.of()).eligible(proxy.getName(),added));
   upstream.extraArtifact.set(true);upstream.version.set(2);var current=open(b,proxy.getName(),true);assertTrue(b.freshness().scopeFor(current.getToken(),proxy.getName(),Set.of()).eligible(proxy.getName(),added));
   assertFalse("Another resolution's refresh must not replace an existing scope's membership snapshot",b.freshness().scopeFor(original.getToken(),proxy.getName(),Set.of()).eligible(proxy.getName(),added));
   var heartbeat=RenewResolutionScope.T.create();heartbeat.setRepositoryName(proxy.getName());heartbeat.setResolutionScope(original.getToken());var renewed=b.freshness().renew(heartbeat,Set.of());
   assertFalse(b.freshness().scopeFor(renewed.getToken(),proxy.getName(),Set.of()).eligible(proxy.getName(),added));
  }
 }
 @Test public void partialIndexDoesNotExcludeAndLocallyPublishedArtifactsExtendCompleteIndex()throws Exception {
  try(var upstream=new Upstream()){
   var s=session();var proxy=proxy(s,upstream.url(),true);proxy.getChangeSource().setCompleteInventory(false);s.commit();var b=browser();var token=open(b,proxy.getName(),true).getToken();
   var unknown=new RepositoryPolicies.Address("test.fresh","local",null,null,null);
   assertTrue(b.freshness().scopeFor(token,proxy.getName(),Set.of()).eligible(proxy.getName(),unknown));
   var update=session();Repository current=update.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(proxy.getName()).done()).first();RepositoryNatures.proxy(current).getChangeSource().setCompleteInventory(true);var local=artifact(update,(StoredRepository)current,"local","1.0");local.setLocallyPublished(true);update.commit();
   var complete=open(b,proxy.getName(),true).getToken();assertTrue(b.freshness().scopeFor(complete,proxy.getName(),Set.of()).eligible(proxy.getName(),unknown));
   assertFalse(b.freshness().scopeFor(complete,proxy.getName(),Set.of()).eligible(proxy.getName(),new RepositoryPolicies.Address("third.party","absent",null,null,null)));
  }
 }
 @Test public void unrelatedRepositoryHistoryDoesNotConsumeTheSelectedOwnersPage(){var s=session();var unrelated=nativeRepo(s);var target=nativeRepo(s);s.commit();var b=browser();b.freshness().ensureJournal();var write=session();var clock=RepositoryJournal.clock(write);for(int i=0;i<240;i++)RepositoryJournal.changed(write,clock,unrelated.getName(),"test.noise","lib","1."+i,false,false);RepositoryJournal.changed(write,clock,target.getName(),"test.fresh","wanted","1.0",false,false);write.commit();var page=changes(b,target.getName(),null,2);assertEquals(1,page.getChanges().size());assertEquals("wanted",page.getChanges().get(0).getArtifact().getArtifactId());assertFalse(page.getHasMore());}
 @Test public void indexedScopesRefreshTheFeedOnceAndOnlyChangedMetadata()throws Exception{
  try(var upstream=new Upstream()){var s=session();var proxy=proxy(s,upstream.url(),true);var root=virtual(s,proxy);s.commit();var browser=browser();
   metadata(browser,root.getName(),null);metadata(browser,root.getName(),null);assertEquals(1,upstream.metadata.get());assertEquals("Responsibility is acquired on the first unscoped read",1,upstream.indexes.get());
   var first=open(browser,root.getName(),true);metadata(browser,root.getName(),first.getToken());metadata(browser,root.getName(),first.getToken());assertEquals(2,upstream.indexes.get());assertEquals(1,upstream.metadata.get());
   var second=open(browser,root.getName(),true);metadata(browser,root.getName(),second.getToken());assertEquals(3,upstream.indexes.get());assertEquals("Unchanged feed must reuse metadata across scopes",1,upstream.metadata.get());
   upstream.version.set(2);var third=open(browser,root.getName(),true);assertEquals("Refreshing the index invalidates without eagerly loading artifact metadata",1,upstream.metadata.get());metadata(browser,root.getName(),null);assertEquals("Known invalidation must override even an unexpired window",2,upstream.metadata.get());metadata(browser,root.getName(),third.getToken());assertEquals(4,upstream.indexes.get());assertEquals(2,upstream.metadata.get());
   var delta=changes(browser,root.getName(),second.getChanges().getNextCursor(),100);assertTrue(delta.getChanges().stream().anyMatch(c->"2.0".equals(c.getArtifact().getVersion())));
  }
 }
 @Test public void unindexedMetadataRefreshesPerScopeAndSealedDelegatesFreezeIt()throws Exception{
  try(var upstream=new Upstream()){var s=session();var proxy=proxy(s,upstream.url(),false);var root=virtual(s,proxy);proxy.setSealed(null);root.getDelegates().get(0).setSealed(null);s.commit();var browser=browser();
   var first=open(browser,root.getName(),true);metadata(browser,root.getName(),first.getToken());metadata(browser,root.getName(),first.getToken());assertEquals(1,upstream.metadata.get());
   var second=open(browser,root.getName(),true);metadata(browser,root.getName(),second.getToken());assertEquals(2,upstream.metadata.get());metadata(browser,root.getName(),null);assertEquals(2,upstream.metadata.get());
   root.getDelegates().get(0).setSealed(true);s.commit();upstream.version.set(2);metadata(browser,root.getName(),null);var sealed=open(browser,root.getName(),true);metadata(browser,root.getName(),sealed.getToken());assertEquals(2,upstream.metadata.get());
   expect(FreshnessScopeExpired.class,()->metadata(browser,root.getName(),first.getToken()));
  }
 }
 @Test public void unscopedMetadataUsesAFixedDurableWindowAndRevalidatesAfterExpiry()throws Exception{
  try(var upstream=new Upstream()){var s=session();var proxy=proxy(s,upstream.url(),false);var root=virtual(s,proxy);s.commit();var b=browser();
   metadata(b,root.getName(),null);assertEquals(1,upstream.metadata.get());Date fixed=new Date(System.currentTimeMillis()-30000);validatedAt(proxy,fixed);
   upstream.version.set(2);metadata(b,root.getName(),null);metadata(browser(),root.getName(),null);assertEquals("Fresh metadata is reused on another replica too",1,upstream.metadata.get());assertEquals("Reads must not slide the window",fixed,storedMetadata(session(),proxy).getLastValidatedAt());
   validatedAt(proxy,new Date(System.currentTimeMillis()-61000));metadata(b,root.getName(),null);assertEquals(2,upstream.metadata.get());assertTrue(storedMetadata(session(),proxy).getLastValidatedAt().after(fixed));
   Date refreshed=storedMetadata(session(),proxy).getLastValidatedAt();metadata(b,root.getName(),null);assertEquals(2,upstream.metadata.get());assertEquals(refreshed,storedMetadata(session(),proxy).getLastValidatedAt());
   validatedAt(proxy,new Date(System.currentTimeMillis()-61000));metadata(b,root.getName(),null);assertEquals("304 is a successful new validation",3,upstream.metadata.get());metadata(b,root.getName(),null);assertEquals(3,upstream.metadata.get());
  }
 }
 @Test public void newScopesAndExplicitRefreshBypassAnOtherwiseFreshWindow()throws Exception{
  try(var upstream=new Upstream()){var s=session();var proxy=proxy(s,upstream.url(),false);s.commit();var b=browser();
   metadata(b,proxy.getName(),null);assertEquals(1,upstream.metadata.get());var first=open(b,proxy.getName(),false);metadata(b,proxy.getName(),first.getToken());metadata(b,proxy.getName(),first.getToken());assertEquals(2,upstream.metadata.get());
   var second=open(b,proxy.getName(),false);metadata(b,proxy.getName(),second.getToken());assertEquals(3,upstream.metadata.get());metadata(b,proxy.getName(),null);assertEquals(3,upstream.metadata.get());
   var force=ListRepositoryPath.T.create();force.setRepositoryName(proxy.getName());force.setPath("test/fresh/lib/maven-metadata.xml");force.setRefreshMetadata(true);b.browse(force,Set.of());assertEquals(4,upstream.metadata.get());metadata(b,proxy.getName(),null);assertEquals(4,upstream.metadata.get());
  }
 }
 @Test public void parallelUnscopedRequestsCoalesceAndZeroDisablesTheWindow()throws Exception{
  try(var upstream=new Upstream()){var s=session();var proxy=proxy(s,upstream.url(),false);s.commit();var b=browser();var pool=Executors.newFixedThreadPool(5);
   try{var jobs=new ArrayList<Future<RepositoryInventory>>();for(int i=0;i<10;i++)jobs.add(pool.submit(()->metadata(b,proxy.getName(),null)));for(var job:jobs)assertNotNull(job.get(10,TimeUnit.SECONDS).getFile());assertEquals(1,upstream.metadata.get());}finally{pool.shutdownNow();}
   var config=PocidadeConfiguration.T.create();config.setProxyMutableTtlSeconds(0L);var noWindow=browser(config);metadata(noWindow,proxy.getName(),null);metadata(noWindow,proxy.getName(),null);assertEquals(3,upstream.metadata.get());
  }
 }
 @Test public void confirmedMissingMetadataIsReusedButNewScopesAndChangesBypassIt()throws Exception{
  try(var upstream=new Upstream()){var s=session();var proxy=proxy(s,upstream.url(),true);s.commit();var b=browser();upstream.missingMetadata.set(true);
   expect(com.braintribe.gm.model.reason.essential.NotFound.class,()->metadata(b,proxy.getName(),null));expect(com.braintribe.gm.model.reason.essential.NotFound.class,()->metadata(b,proxy.getName(),null));assertEquals(1,upstream.metadata.get());
   upstream.missingMetadata.set(false);var scope=open(b,proxy.getName(),false);assertNotNull(metadata(b,proxy.getName(),scope.getToken()).getFile());metadata(b,proxy.getName(),scope.getToken());assertEquals("New scope bypasses a remembered 404",2,upstream.metadata.get());
   var other=proxy(s,upstream.url(),true);s.commit();upstream.missingMetadata.set(true);expect(com.braintribe.gm.model.reason.essential.NotFound.class,()->metadata(b,other.getName(),null));assertEquals(3,upstream.metadata.get());
   upstream.missingMetadata.set(false);upstream.version.set(2);open(b,other.getName(),true);assertNotNull(metadata(b,other.getName(),null).getFile());assertEquals("A known feed change invalidates the remembered 404",4,upstream.metadata.get());
  }
 }
 @Test public void definitionWalksBypassTheWindowWithoutRecursiveViewPreparationAndRespectSealing()throws Exception{
  try(var upstream=new Upstream()){var s=session();var proxy=proxy(s,upstream.url(),false);s.commit();var b=browser();metadata(b,proxy.getName(),null);assertEquals(1,upstream.metadata.get());
   b.freshness().setViewPreparation((repository,roles,force)->{throw new AssertionError("Definition reads must not recursively prepare their own views");});
   var request=ListRepositoryPath.T.create();request.setRepositoryName(proxy.getName());request.setPath("test/fresh/lib/maven-metadata.xml");assertNotNull(b.browseDefinition(request,Set.of()));assertEquals(2,upstream.metadata.get());
   proxy.setSealed(true);s.commit();assertNotNull(b.browseDefinition(request,Set.of()));assertEquals("A definition walk still respects a sealed delegate",2,upstream.metadata.get());
  }
 }
 @Test public void parallelScopeQueriesCoalesceAndPinnedDownloadsDoNotRefreshAgain()throws Exception{
  try(var upstream=new Upstream()){var s=session();var proxy=proxy(s,upstream.url(),false);s.commit();var browser=browser();var scope=open(browser,proxy.getName(),false);var pool=Executors.newFixedThreadPool(5);
   try{var jobs=new ArrayList<Future<RepositoryInventory>>();for(int i=0;i<10;i++)jobs.add(pool.submit(()->metadata(browser,proxy.getName(),scope.getToken())));for(var job:jobs)assertNotNull(job.get(10,TimeUnit.SECONDS).getFile());assertEquals(1,upstream.metadata.get());}finally{pool.shutdownNow();}
   var file=metadata(browser,proxy.getName(),scope.getToken()).getFile();var request=DownloadRepositoryFile.T.create();request.setRepositoryName(proxy.getName());request.setPath(file.getPath());request.setExpectedRevision(file.getRevision());request.setResolutionScope(scope.getToken());browser.browse(request,Set.of());assertEquals(1,upstream.metadata.get());
   request.setResolutionScope(null);browser.browse(request,Set.of());assertEquals("Explicitly pinned bytes do not trigger a second validation",1,upstream.metadata.get());
  }
 }
 @Test public void cursorPagingIsStableAndSurvivesServiceRestart()throws Exception{
  var s=session();var repository=nativeRepo(s);artifact(s,repository,"a","1.0");artifact(s,repository,"b","1.0");artifact(s,repository,"c","1.0");s.commit();var browser=browser();var first=changes(browser,repository.getName(),null,1);assertTrue(first.getHasMore());
  mutation.lock();try{var write=session();var owner=(StoredRepository)write.query().entities(EntityQueryBuilder.from(StoredRepository.T).where().property("name").eq(repository.getName()).done()).first();artifact(write,owner,"later","1.0");write.commit();}finally{mutation.unlock();}
  var seen=new HashSet<String>();for(var c:first.getChanges())seen.add(c.getArtifact().getArtifactId());String cursor=first.getNextCursor();boolean more=true;while(more){var page=changes(browser,repository.getName(),cursor,1);for(var c:page.getChanges())seen.add(c.getArtifact().getArtifactId());cursor=page.getNextCursor();more=page.getHasMore();}assertEquals(Set.of("a","b","c"),seen);
  var restarted=browser();var next=changes(restarted,repository.getName(),cursor,10);assertEquals(List.of("later"),next.getChanges().stream().map(c->c.getArtifact().getArtifactId()).toList());assertTrue(next.getCompleteInventory());
  final String token=cursor;expect(RepositoryCursorInvalid.class,()->changes(restarted,repository.getName(),token.substring(0,token.length()/2)+"bad",10));
  var head=GetRepositoryChanges.T.create();head.setRepositoryName(repository.getName());head.setStartAtHead(true);head.setRefresh(false);assertTrue(restarted.freshness().changes(head,Set.of()).getChanges().isEmpty());
 }
 @Test public void virtualCursorMergesSourcesAndDoesNotExposeDeniedArtifacts()throws Exception{
  var s=session();var a=nativeRepo(s);var b=nativeRepo(s);artifact(s,a,"visible","1.0");artifact(s,b,"secret","1.0");b.getRules().get(0).setEffect(RuleEffect.deny);var root=virtual(s,a,b);s.commit();var browser=browser();var seen=new ArrayList<String>();String cursor=null;boolean more=true;while(more){var page=changes(browser,root.getName(),cursor,1);page.getChanges().forEach(c->seen.add(c.getArtifact().getArtifactId()));cursor=page.getNextCursor();more=page.getHasMore();}assertEquals(List.of("visible"),seen);
  final String saved=cursor;expect(RepositoryCursorInvalid.class,()->changes(browser,a.getName(),saved,100));
 }
 @Test public void independentIndexSequencesAreMergedAndRestartDoesNotReplayThem()throws Exception{
  try(var first=new Upstream();var second=new Upstream()){
   var s=session();var a=proxy(s,first.url(),true);var b=proxy(s,second.url(),true);var root=virtual(s,a,b);s.commit();var browser=browser();
   var initial=open(browser,root.getName(),true);String cursor=initial.getChanges().getNextCursor();
   first.version.set(2);open(browser,root.getName(),true);var one=changes(browser,root.getName(),cursor,100);assertEquals(1,one.getChanges().size());
   second.version.set(2);open(browser,root.getName(),true);var two=changes(browser,root.getName(),one.getNextCursor(),100);assertEquals(1,two.getChanges().size());
   var restarted=browser();open(restarted,root.getName(),true);assertTrue(changes(restarted,root.getName(),two.getNextCursor(),100).getChanges().isEmpty());
  }
 }
 @Test public void pocidadeApiSourceConsumesDurableUpstreamCursorWithoutFeedback()throws Exception{
  var s=session();var nativeOwner=nativeRepo(s);artifact(s,nativeOwner,"lib","1.0");var target=proxy(s,"http://unused.invalid/maven/source",false);var source=s.create(PocidadeApiChangeSource.T);source.setEndpointUrl("http://unused.invalid/rpc");source.setRepositoryName(nativeOwner.getName());target.setChangeSource(source);var root=virtual(s,target);s.commit();
  var upstream=browser();var downstream=browser();var config=PocidadeConfiguration.T.create();config.setStorageId("pocidade-parts");
  var cache=new ProxyCache(this::session,()->platformContract.serviceProcessing().systemEvaluator(),mutation,config,downstream.freshness());
  downstream.freshness().setSources(new RepositoryChangeSources(this::session,mutation,cache,(remote,authorization)->{
   var evaluator=new com.braintribe.model.processing.service.common.eval.ConfigurableServiceRequestEvaluator();
   evaluator.setServiceProcessor(new com.braintribe.model.processing.service.api.ReasonedServiceProcessor<com.braintribe.model.service.api.ServiceRequest,Object>(){
    public Maybe<?> processReasoned(com.braintribe.model.processing.service.api.ServiceRequestContext context,com.braintribe.model.service.api.ServiceRequest request){
     if(request instanceof OpenResolutionScope open)return Maybe.complete(upstream.freshness().open(open,Set.of()));
     return Maybe.complete(upstream.freshness().changes((GetRepositoryChanges)request,Set.of()));
    }
   });return new dev.hiconic.pocidade.client.PocidadeRepositoryClient(remote.getRepositoryName(),evaluator);
  }));
  var initial=open(downstream,root.getName(),true);assertFalse(initial.getChanges().getCompleteInventory());String cursor=initial.getChanges().getNextCursor();
  open(downstream,root.getName(),true);assertTrue(changes(downstream,root.getName(),cursor,100).getChanges().isEmpty());
  var write=session();StoredRepository owner=write.query().entities(EntityQueryBuilder.from(StoredRepository.T).where().property("name").eq(nativeOwner.getName()).done()).first();artifact(write,owner,"lib","2.0");write.commit();
  open(downstream,root.getName(),true);var delta=changes(downstream,root.getName(),cursor,100);assertEquals(1,delta.getChanges().size());assertEquals("2.0",delta.getChanges().get(0).getArtifact().getVersion());
 }

 @Test public void expiredScopesAreExplicitReasonsAndPartBytesStayImmutable()throws Exception{
  try(var upstream=new Upstream()){var s=session();var proxy=proxy(s,upstream.url(),false);s.commit();var config=PocidadeConfiguration.T.create();config.setFreshnessScopeSeconds(1L);var browser=browser(config);var scope=open(browser,proxy.getName(),false);Thread.sleep(1100);expect(FreshnessScopeExpired.class,()->metadata(browser,proxy.getName(),scope.getToken()));
   var request=ListRepositoryPath.T.create();request.setRepositoryName(proxy.getName());request.setPath("test/fresh/lib/1.0-SNAPSHOT/lib-1.0-SNAPSHOT.jar");request.setFile(true);browser.browse(request,Set.of());upstream.version.set(2);browser.browse(request,Set.of());assertEquals(1,upstream.parts.get());
  }
 }
 @Test public void authenticatedScopesRefreshOnceOnEachReplicaAndKeepTheirOriginalExpiry()throws Exception{
  try(var upstream=new Upstream()){var s=session();var proxy=proxy(s,upstream.url(),true);s.commit();var issuer=browser();var scope=open(issuer,proxy.getName(),true);assertEquals(1,upstream.indexes.get());
   var replica=browser();metadata(replica,proxy.getName(),scope.getToken());metadata(replica,proxy.getName(),scope.getToken());assertEquals(2,upstream.indexes.get());
   var third=browser();var pool=Executors.newFixedThreadPool(4);try{var calls=new ArrayList<Future<RepositoryInventory>>();for(int i=0;i<8;i++)calls.add(pool.submit(()->metadata(third,proxy.getName(),scope.getToken())));for(var call:calls)assertNotNull(call.get(15,TimeUnit.SECONDS).getFile());}finally{pool.shutdownNow();}assertEquals("One admission refresh per replica, even for simultaneous first requests",3,upstream.indexes.get());
   var cold=browser();expect(FreshnessScopeExpired.class,()->cold.freshness().validateScope(scope.getToken(),proxy.getName(),Set.of("other-role")));expect(FreshnessScopeExpired.class,()->cold.freshness().validateScope(scope.getToken()+"tampered",proxy.getName(),Set.of()));assertEquals(3,upstream.indexes.get());
   var shortConfig=PocidadeConfiguration.T.create();shortConfig.setFreshnessScopeSeconds(1L);var shortLived=open(browser(shortConfig),proxy.getName(),false);var shortReplica=browser();shortReplica.freshness().validateScope(shortLived.getToken(),proxy.getName(),Set.of());Thread.sleep(1100);expect(FreshnessScopeExpired.class,()->shortReplica.freshness().validateScope(shortLived.getToken(),proxy.getName(),Set.of()));expect(FreshnessScopeExpired.class,()->browser().freshness().validateScope(shortLived.getToken(),proxy.getName(),Set.of()));assertEquals(3,upstream.indexes.get());
  }
 }

 private RepositoryFreshnessScope renew(ArtifactBrowser browser,String repository,String token){var r=RenewResolutionScope.T.create();r.setRepositoryName(repository);r.setResolutionScope(token);return browser.freshness().renew(r,Set.of());}
 @Test public void heartbeatPreservesFreshnessAndCompiledIdentityAcrossTokenRotationAndReplicas()throws Exception{
  try(var upstream=new Upstream()){var s=session();var proxy=proxy(s,upstream.url(),true);s.commit();var owner=browser();var peer=browser();var first=open(owner,proxy.getName(),true);metadata(owner,proxy.getName(),first.getToken());metadata(peer,proxy.getName(),first.getToken());assertEquals(2,upstream.indexes.get());
   String identity=owner.freshness().modelScope(first.getToken(),proxy.getName());int metadataReads=upstream.metadata.get();Thread.sleep(10);var renewed=renew(owner,proxy.getName(),first.getToken());assertNotEquals(first.getToken(),renewed.getToken());assertTrue(renewed.getExpiresAt().after(first.getExpiresAt()));assertEquals(identity,owner.freshness().modelScope(renewed.getToken(),proxy.getName()));
   metadata(owner,proxy.getName(),renewed.getToken());metadata(peer,proxy.getName(),renewed.getToken());assertEquals("Renewal is not a new upstream refresh on an admitted replica",2,upstream.indexes.get());assertEquals(metadataReads,upstream.metadata.get());assertEquals(identity,peer.freshness().modelScope(renewed.getToken(),proxy.getName()));
   var different=open(owner,proxy.getName(),true);assertNotEquals(identity,owner.freshness().modelScope(different.getToken(),proxy.getName()));
  }
 }
 @Test public void renewalKeepsAdmittedWorkAliveButDoesNotReviveAnExpiredBearer()throws Exception{
  var s=session();var repo=nativeRepo(s);s.commit();var config=PocidadeConfiguration.T.create();config.setFreshnessScopeSeconds(2L);var b=browser(config);var original=open(b,repo.getName(),false);var admitted=b.freshness().scopeFor(original.getToken(),repo.getName(),Set.of());
  Thread.sleep(1100);var renewed=renew(b,repo.getName(),original.getToken());Thread.sleep(1100);expect(FreshnessScopeExpired.class,()->b.freshness().validateScope(original.getToken(),repo.getName(),Set.of()));b.freshness().validateScope(renewed.getToken(),repo.getName(),Set.of());
  assertTrue(b.freshness().once(original.getToken(),admitted,repo.getName(),repo.getName(),"admitted",()->true));expect(FreshnessScopeExpired.class,()->renew(b,repo.getName(),original.getToken()));
 }

 @Test public void freshMetadataDoesNotBuildAnotherReadSessionButForcedRefreshStillDoes()throws Exception{
  try(var upstream=new Upstream()){
   var s=session();var repo=proxy(s,upstream.url(),false);s.commit();var config=PocidadeConfiguration.T.create();config.setProxyMutableTtlSeconds(60L);var b=browser(config);
   try{
    metadata(b,repo.getName(),null);assertEquals(1,upstream.metadata.get());
    var reads=new AtomicInteger();var cache=new ProxyCache(()->{reads.incrementAndGet();return session();},()->platformContract.serviceProcessing().systemEvaluator(),mutation,config,b.freshness());
    var request=ListRepositoryPath.T.create();request.setRepositoryName(repo.getName());request.setPath("test/fresh/lib/maven-metadata.xml");request.setFile(true);request.setFetch(true);
    var scope=b.freshness().scopeFor(null,repo.getName(),Set.of());assertFalse(cache.ensure(scope,request));assertEquals("Fresh metadata must not rebuild the policy graph",0,reads.get());assertEquals(1,upstream.metadata.get());
    request.setRefreshMetadata(true);upstream.version.set(2);assertTrue(cache.ensure(scope,request));assertTrue(reads.get()>0);assertEquals(2,upstream.metadata.get());
    s=session();var managed=(ProxyRepository)s.query().entity(repo.reference()).find();managed.setSealed(true);s.commit();
    request.setRefreshMetadata(false);reads.set(0);scope=b.freshness().scopeFor(null,repo.getName(),Set.of());assertFalse(cache.ensure(scope,request));assertEquals("Sealed metadata must not rebuild the policy graph",0,reads.get());
    config.setFreshnessScopeSeconds(1L);String token=open(b,repo.getName(),true).getToken();var admitted=b.freshness().scopeFor(token,repo.getName(),Set.of());request.setResolutionScope(token);Thread.sleep(1100);
    expect(FreshnessScopeExpired.class,()->cache.ensure(admitted,request));
   }finally{b.closeSync();}
  }
 }

 @Test public void routingSelectionsAreRequestOwnedDefensiveAndInvalidatedByContent(){
  var s=session();var first=nativeRepo(s);var second=nativeRepo(s);artifact(s,second,"lib","1.0");var root=virtual(s,first,second);s.commit();var b=browser();
  try{
   var scope=b.freshness().scopeFor(null,root.getName(),Set.of());var calls=new AtomicInteger();scope.membership=(r,a,sealed)->{calls.incrementAndGet();return true;};
   var selected=b.routeCoordinates(scope,root.getName(),"test.fresh","lib","1.0",false,null);assertEquals(Set.of(second.getName()),selected.owners.keySet());int before=calls.get();assertTrue(before>0);
   selected.owners.clear();assertEquals("Returned scopes cannot mutate the memoized selection",Set.of(second.getName()),b.routeCoordinates(scope,root.getName(),"test.fresh","lib","2.0",false,null).owners.keySet());assertEquals(before,calls.get());
   b.routeCoordinates(scope,root.getName(),"test.fresh","lib",null,true,null);assertTrue("Fetch policy has its own selection",calls.get()>before);
   s=session();var managed=(StoredRepository)s.query().entity(first.reference()).find();artifact(s,managed,"lib","1.0");s.commit();var notice=RepositoryCacheNotice.T.create();notice.setRepositoryName(first.getName());notice.setGroupId("test.fresh");notice.setArtifactId("lib");b.invalidateCaches(List.of(notice),false);
   assertEquals("An earlier exclusive delegate may win after publication",Set.of(first.getName()),b.routeCoordinates(scope,root.getName(),"test.fresh","lib",null,false,null).owners.keySet());
   var fresh= b.freshness().scopeFor(null,root.getName(),Set.of());var freshCalls=new AtomicInteger();fresh.membership=(r,a,sealed)->{freshCalls.incrementAndGet();return true;};b.routeCoordinates(fresh,root.getName(),"test.fresh","lib",null,false,null);assertTrue("Selections never leak into another request",freshCalls.get()>0);
   var request=ListRepositoryPath.T.create();request.setRepositoryName(root.getName());request.setFetch(true);request.setRefreshMetadata(true);var path=new MavenPath("test.fresh","lib",null,"",null,null,null,false);before=calls.get();b.route(scope,root.getName(),path,request);b.route(scope,root.getName(),path,request);assertTrue("Forced reads bypass memoization",calls.get()>=before+2);
  }finally{b.closeSync();}
 }
 @Test public void aPolicyNoticeRevalidatesExistingReadBatches(){
  var s=session();var repo=nativeRepo(s);artifact(s,repo,"lib","1.0");s.commit();var b=browser();
  try{
   var token=open(b,repo.getName(),true).getToken();var plain=b.readBatch(repo.getName(),null,Set.of());var scoped=b.readBatch(repo.getName(),token,Set.of());
   var request=DownloadRepositoryFile.T.create();request.setRepositoryName(repo.getName());request.setPath("test/fresh/lib/maven-metadata.xml");request.setFile(true);assertNotNull(plain.download(request));request.setResolutionScope(token);assertNotNull(scoped.download(request));
   s=session();var managed=(Repository)s.query().entity(repo.reference()).find();var deny=s.create(RepositoryRule.T);deny.setEveryone(true);deny.setEffect(RuleEffect.deny);deny.setActions(Set.of(RepositoryAction.download));managed.getRules().add(deny);s.commit();
   var notice=RepositoryCacheNotice.T.create();notice.setRepositoryName(repo.getName());notice.setWholeRepository(true);notice.setConfigurationOnly(true);b.invalidateCaches(List.of(notice),false);
   // Native generated metadata is hidden entirely when no downloadable versions remain.
   request.setResolutionScope(null);expect(com.braintribe.gm.model.reason.essential.NotFound.class,()->plain.download(request));
   request.setResolutionScope(token);expect(FreshnessScopeExpired.class,()->scoped.download(request));
  }finally{b.closeSync();}
 }

 @Test public void globalSecurityContainerChangesProducePolicyInvalidation(){
  var notices=new ArrayList<RepositoryCacheNotice>();
  try(var notifications=new RepositoryCacheNotifications(10000,notices::addAll,ignored->{})){
   var s=notifications.watch(session());var policy=s.create(RepositorySecurity.T);policy.setKey("notice-only-"+UUID.randomUUID());s.commit();
   assertTrue("Security-container edits must invalidate cached policy contexts",notices.stream().anyMatch(n->n.getWholeRepository()&&n.getConfigurationOnly()&&n.getRepositoryName()==null));
  }
 }

}

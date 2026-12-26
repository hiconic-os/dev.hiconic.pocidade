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
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.ReentrantLock;
import java.util.zip.GZIPOutputStream;
import com.sun.net.httpserver.HttpServer;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.reason.InvalidRepositoryView;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;

public class RepositorySyncTest extends AbstractRxTest {
 @Test public void emptyVersionIsADurableWarningAndOtherVersionsContinue()throws Exception{
  try(var upstream=new Upstream()){
   var repo=repo(upstream.url(),true);
   var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer p){return new Inventory(List.of("test.sync:empty#1.0","test.sync:lib#1.0"),"empty-test",true);}@Override Files files(Repository r,String c){return new Files(c.contains(":empty#")?List.of():List.of("test/sync/lib/1.0/LICENSE.txt"),true);}};
   try(var worker=new RepositorySyncService(this::session,lock,browser(),reflection)){
    var done=await(worker,worker.start(repo.getName(),Set.of()).getKey(),RepositorySyncStatus.completed);
    assertEquals(2,done.getCompletedArtifacts());assertEquals(Integer.valueOf(1),done.getWarningArtifacts());assertEquals(1,done.getCompletedFiles());assertFalse(done.getCompletePartReflection());
    var request=GetRepositorySyncPlan.T.create();request.setKey(done.getKey());request.setLimit(10);var plan=worker.plan(request,Set.of());assertTrue(plan.getItems().stream().anyMatch(e->e.getWarning()!=null&&e.getArtifact().getArtifactId().equals("empty")));
    assertNotNull(done.getTransferStatistics());assertTrue(done.getTransferStatistics().contains("upstream.part.headers.http.200"));
    worker.maintainWorkData();assertTrue(worker.plan(request,Set.of()).getItems().stream().anyMatch(e->e.getWarning()!=null));
   }
  }
 }
 @Test public void takeoverRetainsWarningsAndResumeRetriesOnlyUnresolvedVersion()throws Exception{
  try(var upstream=new Upstream()){
   var repo=repo(upstream.url(),true);var empty=new AtomicBoolean(true);var hits=new ConcurrentHashMap<String,AtomicInteger>();
   var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer p){return new Inventory(List.of("test.sync:empty#1.0","test.sync:lib#1.0"),"takeover-empty",true);}@Override Files files(Repository r,String c){hits.computeIfAbsent(c,k->new AtomicInteger()).incrementAndGet();return new Files(c.contains(":empty#")&&empty.get()?List.of():List.of(c.contains(":empty#")?"test/sync/empty/1.0/LICENSE.txt":"test/sync/lib/1.0/LICENSE.txt"),true);}};
   try(var worker=new RepositorySyncService(this::session,lock,browser(),reflection)){

    var failed=await(worker,worker.takeover(repo.getName(),Set.of(),true).getKey(),RepositorySyncStatus.failed);
    assertEquals(Integer.valueOf(1),failed.getWarningArtifacts());assertNotNull(RepositoryNatures.proxy(session().query().entity(Repository.T,repo.getId()).require()));assertEquals(1,upstream.count("test/sync/lib/1.0/LICENSE.txt"));
    empty.set(false);worker.resume(failed.getKey(),Set.of());await(worker,failed.getKey(),RepositorySyncStatus.completed);assertEquals(1,upstream.count("test/sync/lib/1.0/LICENSE.txt"));assertEquals(1,upstream.count("test/sync/empty/1.0/LICENSE.txt"));
   }
  }
 }
 @Test public void futureUpstreamRequestsCannotFallThroughToLocalDeletion(){
  var browser=browser();try(var sync=browser.sync()){var request=PlanRepositoryDeletion.T.create();request.setUpstream(true);assertThrows(IllegalArgumentException.class,()->sync.planDeletion(request,Set.of()));request.setUpstream(false);request.setIdempotencyKey(UUID.randomUUID().toString());assertThrows(IllegalArgumentException.class,()->sync.planDeletion(request,Set.of()));}
 }
 private final ReentrantLock lock=new ReentrantLock();
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private ArtifactBrowser browser(){var b=new ArtifactBrowser(this::session,()->true,lock,()->platformContract.serviceProcessing().systemEvaluator());b.setConfiguration(PocidadeConfiguration.T.create());return b;}
 private Repository repo(String url,boolean manage){var s=session();var r=s.create(Repository.T);r.setName("sync-"+UUID.randomUUID());r.setFormat(PackageFormat.maven);var n=s.create(ProxyNature.T);n.setUpstreamUrl(url);var source=s.create(ArtifactIndexChangeSource.T);source.setIndexPath("feed.gz");source.setCompleteInventory(true);n.setChangeSource(source);r.setNature(n);var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(manage?Set.of(RepositoryAction.manage,RepositoryAction.browse,RepositoryAction.download):Set.of(RepositoryAction.browse,RepositoryAction.download));r.getRules().add(rule);s.commit();return r;}
 private RepositorySyncJob await(RepositorySyncService sync,String key,RepositorySyncStatus status)throws Exception{long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(15);RepositorySyncJob job;do{job=sync.get(key);if(job.getStatus()==status)return job;if(job.getStatus()==RepositorySyncStatus.failed&&status!=RepositorySyncStatus.failed)fail(job.getFailure().stringify());Thread.sleep(25);}while(System.nanoTime()<deadline);throw new AssertionError("Expected "+status+", got "+job.getStatus());}
 private RepositorySyncJob db(String key){return session().query().entities(EntityQueryBuilder.from(RepositorySyncJob.T).where().property("key").eq(key).done()).first();}
 private void awaitPathCheckpoint(String key,String path)throws Exception{long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(System.nanoTime()<deadline){RepositorySyncItem row=session().query().entities(EntityQueryBuilder.from(RepositorySyncItem.T).where().property("jobKey").eq(key).done()).first();if(row!=null&&row.getCompletedPaths().contains(path))return;Thread.sleep(20);}throw new AssertionError("Expected checkpoint: "+path);}
 private final class Upstream implements AutoCloseable {
  final HttpServer server;final Map<String,AtomicInteger> hits=new ConcurrentHashMap<>();final AtomicBoolean failJar=new AtomicBoolean(),holdJar=new AtomicBoolean(),provideChecksumHeaders=new AtomicBoolean(true),badChecksum=new AtomicBoolean(),malformedMetadata=new AtomicBoolean();final CountDownLatch jarEntered=new CountDownLatch(1),releaseJar=new CountDownLatch(1);
  Upstream()throws Exception{server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());server.createContext("/",exchange->{String path=exchange.getRequestURI().getPath().substring(1);hits.computeIfAbsent(path,k->new AtomicInteger()).incrementAndGet();try{byte[] data;if(path.equals("feed.gz")){var bytes=new ByteArrayOutputStream();try(var gzip=new GZIPOutputStream(bytes)){gzip.write("1 test.sync:removed#1.0 D\n0 test.sync:lib#1.0 U\n".getBytes(StandardCharsets.UTF_8));}data=bytes.toByteArray();}else if(path.equals("test/sync/lib/1.0/")){data=("<html><a href=\"lib-1.0.pom\">pom</a><a href=\"lib-1.0.jar\">jar</a><a href=\"LICENSE.txt\">license</a><a href=\"https://evil.invalid/steal\">outside</a></html>").getBytes(StandardCharsets.UTF_8);}else if(path.endsWith(".jar")){jarEntered.countDown();if(holdJar.get())releaseJar.await(15,TimeUnit.SECONDS);if(failJar.get()){exchange.sendResponseHeaders(503,-1);return;}data="jar bytes".getBytes(StandardCharsets.UTF_8);}else if(path.endsWith(".md5")){String base=path.substring(0,path.length()-4);String digest=badChecksum.get()?"0".repeat(32):java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("MD5").digest(("content "+base).getBytes(StandardCharsets.UTF_8)));data=digest.getBytes(StandardCharsets.US_ASCII);}else if(path.endsWith("maven-metadata.xml")){if(malformedMetadata.get()&&path.startsWith("test/sync/lib/"))data="<metadata><groupId>other</groupId><artifactId>wrong</artifactId></metadata>".getBytes(StandardCharsets.UTF_8);else{exchange.sendResponseHeaders(404,-1);return;}}else data=("content "+path).getBytes(StandardCharsets.UTF_8);if(provideChecksumHeaders.get())dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,data);else exchange.sendResponseHeaders(200,data.length);exchange.getResponseBody().write(data);}catch(InterruptedException e){Thread.currentThread().interrupt();}catch(java.security.GeneralSecurityException e){throw new AssertionError(e);}finally{exchange.close();}});server.start();}
  String url(){return "http://127.0.0.1:"+server.getAddress().getPort()+"/";}
  int count(String path){return hits.getOrDefault(path,new AtomicInteger()).get();}
  public void close(){releaseJar.countDown();server.stop(0);}
 }
 @Test public void legacyOperationNullDeletionColumnsRemainReadable()throws Exception{try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var s=session();var job=s.create(RepositorySyncJob.T);job.setKey(UUID.randomUUID().toString());job.setRepositoryName(repo.getName());job.setKind(RepositoryOperationKind.sync);job.setStatus(RepositorySyncStatus.completed);job.setCreatedAt(new Date());job.setPlanned(true);job.setDeletedParts(null);job.setDeletedBytes(null);job.setTotalPayloads(null);job.setReleasedPayloads(null);job.setRetainedPayloads(null);job.setDeletionConfirmed(null);job.setDeletionLogicalStopped(null);var item=s.create(RepositorySyncItem.T);item.setJobKey(job.getKey());item.setCoordinate("test.sync:lib#1.0");item.setPlannedParts(null);item.setPlannedBytes(null);s.commit();try(var worker=browser().sync()){assertNull(worker.get(job.getKey()).getDeletedParts());var request=GetRepositorySyncPlan.T.create();request.setKey(job.getKey());request.setLimit(10);var plan=worker.plan(request,Set.of());assertEquals(0,plan.getItems().get(0).getPartCount());assertEquals(0,plan.getItems().get(0).getLogicalBytes());}}}
 @Test public void synchronizationUsesPersistedInventoryHashesForPayloadVerification()throws Exception{
  try(var upstream=new Upstream()){upstream.provideChecksumHeaders.set(false);var repo=repo(upstream.url(),true);String path="test/sync/lib/1.0/LICENSE.txt";String sha=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(("content "+path).getBytes(StandardCharsets.UTF_8)));
   var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer progress){return new Inventory(List.of("test.sync:lib#1.0"),"asserted",true);}@Override Files files(Repository r,String coordinate){return new Files(List.of(path),true,Map.of(path+".sha256",sha));}};
   try(var worker=new RepositorySyncService(this::session,lock,browser(),reflection)){var job=await(worker,worker.start(repo.getName(),Set.of()).getKey(),RepositorySyncStatus.completed);assertEquals(1,job.getCompletedFiles());assertFalse(upstream.hits.containsKey(path+".md5"));assertFalse(upstream.hits.containsKey(path+".sha256"));assertEquals("sha256",StoredParts.find(session(),repo,path,MavenPath.parse(path)).getVerifiedChecksumAlgorithm());var row=session().query().entities(EntityQueryBuilder.from(RepositorySyncItem.T).where().property("jobKey").eq(job.getKey()).done()).<RepositorySyncItem>first();assertEquals(sha,row.getChecksumAssertions().get(path+".sha256"));}
  }
 }
 @Test public void inventoryCheckpointPayloadSupportsLargeDocuments()throws Exception{var s=session();var page=s.create(RepositorySyncInventoryPage.T);page.setJobKey("clob-"+UUID.randomUUID());page.setPageKey("page");String payload="x".repeat(150000);page.setPayload(payload);s.commit();var read=session().query().entities(EntityQueryBuilder.from(RepositorySyncInventoryPage.T).where().property("jobKey").eq(page.getJobKey()).done()).<RepositorySyncInventoryPage>first();assertEquals(payload,read.getPayload());}
 @Test public void githubDiscoveryResumesPersistedPagesAndDoesNotRequireChangeSource()throws Exception{
  try(var unused=new Upstream()){
   var repo=repo(unused.url(),true);var tx=session();Repository configured=tx.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();var nature=RepositoryNatures.proxy(configured);nature.setUpstreamUrl("https://maven.pkg.github.com/owner/repo");nature.setChangeSource(null);tx.commit();
   var fixture=new GitHubSyncInventoryTest.Fixture(1);fixture.error=true;var reflection=new UpstreamSyncReflection(null){@Override GitHubSyncInventory.Transport githubTransport(Repository r){return fixture;}};String key;
   try(var worker=new RepositorySyncService(this::session,lock,browser(),reflection)){var request=StartRepositorySync.T.create();request.setRepositoryName(repo.getName());request.setPlanOnly(true);key=worker.start(request,Set.of()).getKey();await(worker,key,RepositorySyncStatus.failed);assertEquals(2,fixture.calls.get());assertEquals(1,session().query().entities(EntityQueryBuilder.from(RepositorySyncInventoryPage.T).where().property("jobKey").eq(key).done()).list().size());}
   fixture.error=false;
   try(var worker=new RepositorySyncService(this::session,lock,browser(),reflection)){worker.resume(key,Set.of());var plan=await(worker,key,RepositorySyncStatus.paused);assertEquals(1,plan.getTotalArtifacts());assertTrue(plan.getCompleteInventory());assertEquals(3,fixture.calls.get());assertEquals(2,session().query().entities(EntityQueryBuilder.from(RepositorySyncInventoryPage.T).where().property("jobKey").eq(key).done()).list().size());assertTrue(plan.getSteps().stream().anyMatch(step->step.getPhase()==RepositorySyncPhase.readingPartInventory));int lastQueued=0;for(int i=0;i<plan.getSteps().size();i++)if(plan.getSteps().get(i).getPhase()==RepositorySyncPhase.queued)lastQueued=i;assertEquals(1,plan.getSteps().subList(lastQueued,plan.getSteps().size()).stream().filter(step->step.getPhase()==RepositorySyncPhase.readingInventory).count());assertTrue(worker.delete(key,Set.of()));assertTrue(session().query().entities(EntityQueryBuilder.from(RepositorySyncInventoryPage.T).where().property("jobKey").eq(key).done()).list().isEmpty());}
  }
 }
 @Test public void unexpectedDiscoveryFailurePersistsItsCauseAndDoesNotRestart()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var calls=new AtomicInteger();String key;
   var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer progress)throws Exception{calls.incrementAndGet();throw new IOException("inventory transport failed",new IllegalStateException("original transport cause"));}};
   var b=browser();try(var sync=new RepositorySyncService(this::session,lock,b,reflection)){
    key=sync.start(repo.getName(),Set.of()).getKey();var failed=await(sync,key,RepositorySyncStatus.failed);assertNull(db(key).getLeaseOwner());assertNotNull(db(key).getFailurePayload());
    assertEquals("IOException: inventory transport failed",failed.getFailure().getReasons().get(0).getText());assertEquals("IllegalStateException: original transport cause",failed.getFailure().getReasons().get(0).getReasons().get(0).getText());
    assertEquals(RepositoryStepStatus.failed,failed.getSteps().get(failed.getSteps().size()-1).getStatus());assertNotNull(failed.getSteps().get(failed.getSteps().size()-1).getFinishedAt());for(int n=0;n<3;n++)sync.dispatch();assertEquals(1,calls.get());
   }
   try(var reloaded=browser().sync()){assertEquals("original transport cause",reloaded.get(key).getFailure().getReasons().get(0).getReasons().get(0).getText().substring("IllegalStateException: ".length()));}
  }
 }
 @Test public void largeTypedReasonCauseGraphSurvivesPersistenceAndReload()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);String large="diagnostic detail "+"x".repeat(100000);var inner=com.braintribe.gm.model.reason.essential.InvalidArgument.T.create();inner.setText(large);var original=InvalidRepositoryView.T.create();original.setRepositoryName(repo.getName());original.setDependency("test.views:release#1.0");original.setText("View dependency failed");original.getReasons().add(inner);
   var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer progress){throw new UnsatisfiedMaybeTunneling(com.braintribe.gm.model.reason.Reasons.build(InvalidRepositoryView.T).text(original.getText()).cause(original).toMaybe());}};
   var b=browser();String key;try(var sync=new RepositorySyncService(this::session,lock,b,reflection)){key=sync.start(repo.getName(),Set.of()).getKey();await(sync,key,RepositorySyncStatus.failed);assertTrue(db(key).getFailurePayload().length()>100000);}
   try(var sync=browser().sync()){var reason=sync.get(key).getFailure().getReasons().get(0);assertTrue(reason instanceof InvalidRepositoryView);var nested=(InvalidRepositoryView)reason.getReasons().get(0);assertEquals("test.views:release#1.0",nested.getDependency());assertEquals(large,nested.getReasons().get(0).getText());}
   var tx=session();var managed=tx.create(com.braintribe.gm.model.reason.essential.InvalidArgument.T);managed.setText(large);tx.commit();var stored=session().query().entities(EntityQueryBuilder.from(com.braintribe.gm.model.reason.essential.InvalidArgument.T).where().property("id").eq(managed.getId()).done()).<com.braintribe.gm.model.reason.essential.InvalidArgument>first();assertEquals(large,stored.getText());
  }
 }
 @Test public void discoveryPublishesInventoryAndKeepsCompletedStepsWhileReflecting()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var entered=new CountDownLatch(1);var release=new CountDownLatch(1);var b=browser();
   var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer progress){return new Inventory(List.of("test.sync:lib#1.0"),"progress-fixture",true);}@Override Files files(Repository r,String coordinate)throws Exception{entered.countDown();release.await(5,TimeUnit.SECONDS);return new Files(List.of("test/sync/lib/1.0/LICENSE.txt"),true);}};
   try(var sync=new RepositorySyncService(this::session,lock,b,reflection)){var key=sync.start(repo.getName(),Set.of()).getKey();assertTrue(entered.await(5,TimeUnit.SECONDS));var current=sync.get(key);assertEquals(1,current.getInventoryArtifacts());assertEquals("progress-fixture",current.getInventoryRevision());assertTrue(current.getPlanned());assertEquals(1,current.getTotalArtifacts());var steps=current.getSteps();assertEquals(RepositoryStepStatus.completed,steps.stream().filter(step->step.getPhase()==RepositorySyncPhase.readingInventory).findFirst().get().getStatus());assertEquals(RepositorySyncPhase.reflectingParts,steps.get(steps.size()-1).getActivity());assertEquals("test.sync:lib#1.0",steps.get(steps.size()-1).getCurrentArtifact());release.countDown();var done=await(sync,key,RepositorySyncStatus.completed);assertEquals(RepositoryStepStatus.completed,done.getSteps().get(done.getSteps().size()-1).getStatus());assertTrue(done.getSteps().stream().allMatch(step->step.getFinishedAt()!=null));assertTrue(done.getSteps().size()<10);
   }finally{release.countDown();}
  }
 }
 @Test public void deletingStoppedOperationsRemovesCheckpointsButPreservesContent()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);try(var sync=browser().sync()){
   var done=await(sync,sync.start(repo.getName(),Set.of()).getKey(),RepositorySyncStatus.completed);
   String path="test/sync/lib/1.0/LICENSE.txt";assertNotNull(StoredParts.find(session(),repo,path,MavenPath.parse(path)));
   assertFalse(session().query().entities(EntityQueryBuilder.from(RepositorySyncItem.T).where().property("jobKey").eq(done.getKey()).done()).list().isEmpty());
   assertTrue(sync.delete(done.getKey(),Set.of()));
   assertTrue(sync.list(repo.getName(),50).isEmpty());
   assertTrue(session().query().entities(EntityQueryBuilder.from(RepositorySyncItem.T).where().property("jobKey").eq(done.getKey()).done()).list().isEmpty());
   assertNotNull(StoredParts.find(session(),repo,path,MavenPath.parse(path)));
   assertThrows(UnsatisfiedMaybeTunneling.class,()->sync.get(done.getKey()));
  }}
 }
 @Test public void deletingPausedPlanRequiresManagementAndDeletesNoArtifacts()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);try(var sync=browser().sync()){
   var request=StartRepositorySync.T.create();request.setRepositoryName(repo.getName());request.setPlanOnly(true);
   var planned=await(sync,sync.start(request,Set.of("repo-admin")).getKey(),RepositorySyncStatus.paused);
   assertTrue(sync.delete(planned.getKey(),Set.of("repo-admin")));assertTrue(sync.list(repo.getName(),50).isEmpty());
  }}
 }
 @Test public void deletingOperationChecksRepositoryManagementPermission()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var b=browser();try(var sync=b.sync()){
   var request=StartRepositorySync.T.create();request.setRepositoryName(repo.getName());request.setPlanOnly(true);
   var planned=await(sync,sync.start(request,Set.of()).getKey(),RepositorySyncStatus.paused);
   var policy=session();Repository current=policy.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();for(var rule:current.getRules()){rule.setEveryone(false);rule.setRoles(Set.of("repo-admin"));}policy.commit();
   var restricted=new ArtifactBrowser(this::session,()->true,lock,()->platformContract.serviceProcessing().systemEvaluator());restricted.setConfiguration(PocidadeConfiguration.T.create());try(var guarded=restricted.sync()){
    var error=assertThrows(UnsatisfiedMaybeTunneling.class,()->guarded.delete(planned.getKey(),Set.of("viewer")));
    assertTrue(error.getMaybe().whyUnsatisfied() instanceof com.braintribe.gm.model.security.reason.Forbidden);assertEquals(planned.getKey(),guarded.get(planned.getKey()).getKey());
   }
   assertTrue(sync.delete(planned.getKey(),Set.of("repo-admin")));
  }}
 }
 @Test public void activeOperationCannotBeDeleted()throws Exception{
  try(var upstream=new Upstream()){upstream.holdJar.set(true);var repo=repo(upstream.url(),true);try(var sync=browser().sync()){
   var job=sync.start(repo.getName(),Set.of());assertTrue(upstream.jarEntered.await(5,TimeUnit.SECONDS));
   assertThrows(IllegalArgumentException.class,()->sync.delete(job.getKey(),Set.of()));
   sync.cancel(job.getKey());await(sync,job.getKey(),RepositorySyncStatus.cancelled);
   // Completion status may be visible just before the coordinator's final lease cleanup.
   long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);boolean deleted=false;while(!deleted&&System.nanoTime()<deadline){try{deleted=sync.delete(job.getKey(),Set.of());}catch(IllegalArgumentException stopping){Thread.sleep(20);}}assertTrue(deleted);
  }finally{upstream.releaseJar.countDown();}}
 }
 @Test public void rulePlanUsesUpstreamInventoryAndFrozenSelectionSurvivesRestart()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var b=browser();var reflected=new AtomicInteger();var inventory=new java.util.concurrent.CopyOnWriteArrayList<>(List.of("test.sync:lib#1.0.1","test.sync:lib#1.0.2","test.sync:lib#1.1.0","other.group:lib#1.0"));
   var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer progress){return new Inventory(List.copyOf(inventory),"fixture",true);}@Override Files files(Repository r,String coordinate){reflected.incrementAndGet();var id=com.braintribe.model.artifact.essential.VersionedArtifactIdentification.parse(coordinate);return new Files(List.of(id.getGroupId().replace('.','/')+"/"+id.getArtifactId()+"/"+id.getVersion()+"/"+id.getArtifactId()+"-"+id.getVersion()+".pom"),true);}};
   var save=SaveSelectionRule.T.create();save.setRepositoryName(repo.getName());save.setKey("gm-example");save.setSource("groupId is \"test.sync\" and latest(\"#.#~\")");var rule=b.rules().save(save,Set.of("repo-admin"));var administration=new RepositoryAdministration(this::session,lock);var configured=administration.get(repo.getName());RepositoryNatures.proxy(configured).setSyncRuleId(rule.getRule().getRuleId());administration.save(configured,false);assertEquals(rule.getRule().getRuleId(),RepositoryNatures.proxy(administration.get(repo.getName())).getSyncRuleId());String key;
   try(var worker=new RepositorySyncService(this::session,lock,b,reflection)){var request=StartRepositorySync.T.create();request.setRepositoryName(repo.getName());request.setPlanOnly(true);key=worker.start(request,Set.of("repo-admin")).getKey();var plan=await(worker,key,RepositorySyncStatus.paused);assertTrue(plan.getPlanOnly());assertEquals(rule.getRule().getRuleId(),plan.getSelectionRuleId());assertEquals(4,plan.getInventoryArtifacts());assertEquals(2,plan.getTotalArtifacts());assertEquals(2,plan.getExcludedArtifacts());assertEquals(0,reflected.get());assertNull(plan.getSelectionPayload());assertNotNull(db(key).getSelectionPayload());
    var query=GetRepositorySyncPlan.T.create();query.setKey(key);query.setLimit(1);var page=worker.plan(query,Set.of("repo-admin"));assertTrue(page.getHasMore());assertEquals("1.0.2",page.getItems().get(0).getArtifact().getVersion());assertTrue(page.getItems().get(0).getExplanation().contains("latest"));query.setOffset(1);assertFalse(worker.plan(query,Set.of("repo-admin")).getHasMore());query.setOffset(0);query.setQuery("1.1.0");assertEquals(1,worker.plan(query,Set.of("repo-admin")).getItems().size());
    var edit=SaveSelectionRule.T.create();edit.setRuleId(rule.getRule().getRuleId());edit.setRepositoryName(repo.getName());edit.setKey("gm-example");edit.setExpectedRevision(rule.getRule().getRevision());edit.setSource("groupId is \"other.group\"");b.rules().save(edit,Set.of("repo-admin"));inventory.add("test.sync:lib#1.0.3");worker.dispatch();assertEquals(0,reflected.get());
   }
   try(var worker=new RepositorySyncService(this::session,lock,b,reflection)){worker.dispatch();assertEquals(RepositorySyncStatus.paused,worker.get(key).getStatus());worker.resume(key,Set.of("repo-admin"));var done=await(worker,key,RepositorySyncStatus.completed);assertFalse(done.getPlanOnly());assertEquals(2,done.getCompletedArtifacts());assertEquals(2,reflected.get());assertEquals(0,upstream.count("test/sync/lib/1.0.3/lib-1.0.3.pom"));assertEquals(0,upstream.count("other/group/lib/1.0/lib-1.0.pom"));var next=await(worker,worker.start(repo.getName(),Set.of("repo-admin")).getKey(),RepositorySyncStatus.completed);assertEquals(1,next.getTotalArtifacts());assertEquals(rule.getRule().getRuleId(),next.getSelectionRuleId());assertEquals(1,upstream.count("other/group/lib/1.0/lib-1.0.pom"));}
  }
 }
 @Test public void inlinePlanCanBeCancelledWithoutReflectingParts()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var b=browser();try(var worker=b.sync()){var request=StartRepositorySync.T.create();request.setRepositoryName(repo.getName());request.setSelectionSource("groupId is \"test.sync\"");request.setPlanOnly(true);var planned=await(worker,worker.start(request,Set.of("repo-admin")).getKey(),RepositorySyncStatus.paused);assertEquals(0,upstream.count("test/sync/lib/1.0/"));worker.cancel(planned.getKey(),Set.of("repo-admin"));assertEquals(RepositorySyncStatus.cancelled,worker.get(planned.getKey()).getStatus());}}
 }
 @Test public void fullSnapshotCopiesLiteralFilesAndPersistsCheckpointAndCompleteness()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var b=browser();try(var sync=b.sync()){var started=sync.start(repo.getName(),Set.of());var result=await(sync,started.getKey(),RepositorySyncStatus.completed);assertEquals(1,result.getTotalArtifacts());assertEquals(1,result.getCompletedArtifacts());assertEquals(3,result.getCompletedFiles());assertEquals(2,result.getSkippedFiles());assertTrue(result.getCompleteInventory());assertTrue(result.getCompletePartReflection());assertNull(result.getLeaseOwner());assertTrue(result.getActorRoles().isEmpty());assertNotNull(db(started.getKey()).getInventoryRevision());var path="test/sync/lib/1.0/LICENSE.txt";var stored=StoredParts.find(session(),repo,path,MavenPath.parse(path));assertNotNull(stored);assertEquals(ContentOrigin.upstream,stored.getOrigin());assertFalse(upstream.hits.keySet().stream().anyMatch(p->p.contains("removed")));assertEquals(1,sync.list(repo.getName(),50).size());assertFalse(sync.page(repo.getName(),0,1).getHasMore());assertTrue(sync.page(repo.getName(),1,1).getJobs().isEmpty());var inventory=ListRepositoryPath.T.create();inventory.setRepositoryName(repo.getName());inventory.setPath("test/sync/lib/1.0/");inventory.setFetch(false);assertFalse(((RepositoryInventory)b.browse(inventory,Set.of())).getCompletePartInventory());}}
 }
 @Test public void failedFileResumesWithoutRepeatingCompletedPartsOrReflection()throws Exception{
  try(var upstream=new Upstream()){upstream.failJar.set(true);var repo=repo(upstream.url(),true);String key;var b=browser();try(var sync=b.sync()){key=sync.start(repo.getName(),Set.of()).getKey();var failure=await(sync,key,RepositorySyncStatus.completed);assertNull(failure.getFailure());assertEquals(Integer.valueOf(1),failure.getWarningArtifacts());assertEquals(1,upstream.count("test/sync/lib/1.0/LICENSE.txt"));}
   // Simulate a durable plan produced before guessed group metadata was removed.
   var legacy=session();RepositorySyncItem pending=legacy.query().entities(EntityQueryBuilder.from(RepositorySyncItem.T).where().property("jobKey").eq(key).done()).first();pending.getPaths().add("test/sync/maven-metadata.xml");pending.getOptionalPaths().add("test/sync/maven-metadata.xml");legacy.commit();
   upstream.failJar.set(false);var config=session();Repository current=config.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();current.setRevision(current.getRevision()+1);current.setDescription("Credentials/configuration maintenance must not discard valid file checkpoints");config.commit();var restarted=browser();try(var sync=restarted.sync()){sync.resume(key,Set.of());var done=await(sync,key,RepositorySyncStatus.completed);assertNull(done.getFailure());assertEquals(1,upstream.count("feed.gz"));assertEquals(1,upstream.count("test/sync/lib/1.0/"));assertEquals(1,upstream.count("test/sync/lib/1.0/LICENSE.txt"));assertEquals(2,upstream.count("test/sync/lib/1.0/lib-1.0.jar"));assertEquals(0,upstream.count("test/sync/maven-metadata.xml"));}
  }
 }
 @Test public void pauseInterruptsDownloadAndNewWorkerResumesItsPersistedJob()throws Exception{
  try(var upstream=new Upstream()){upstream.holdJar.set(true);var repo=repo(upstream.url(),true);String key;var b=browser();try(var sync=b.sync()){key=sync.start(repo.getName(),Set.of()).getKey();assertTrue(upstream.jarEntered.await(5,TimeUnit.SECONDS));assertThrows(IllegalArgumentException.class,()->sync.start(repo.getName(),Set.of()));awaitPathCheckpoint(key,"test/sync/lib/1.0/LICENSE.txt");sync.pause(key);await(sync,key,RepositorySyncStatus.paused);}
   upstream.holdJar.set(false);upstream.releaseJar.countDown();var restarted=browser();try(var sync=restarted.sync()){sync.resume(key,Set.of());assertEquals(1,await(sync,key,RepositorySyncStatus.completed).getCompletedArtifacts());assertEquals(1,upstream.count("test/sync/lib/1.0/LICENSE.txt"));}
  }
 }
 @Test public void expiredLeaseIsRecoveredAndConfigurationChangesBlockResume()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var s=session();var job=s.create(RepositorySyncJob.T);job.setKey(UUID.randomUUID().toString());job.setRepositoryName(repo.getName());job.setStatus(RepositorySyncStatus.syncing);job.setLeaseOwner("dead-process");job.setLeaseUntil(new Date(0));job.setConfigurationFingerprint("old-config");job.setCreatedAt(new Date());s.commit();var b=browser();try(var sync=b.sync()){assertEquals(RepositorySyncStatus.interrupted,sync.get(job.getKey()).getStatus());assertThrows(IllegalArgumentException.class,()->sync.resume(job.getKey(),Set.of()));}}
 }
 @Test public void missingManagementPermissionAndMissingDiscoveryAreRejectedBeforeNetwork()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),false);var b=browser();try(var sync=b.sync()){assertThrows(UnsatisfiedMaybeTunneling.class,()->sync.start(repo.getName(),Set.of()));assertEquals(0,upstream.count("feed.gz"));}var s=session();Repository changed=s.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();RepositoryNatures.proxy(changed).setChangeSource(null);changed.getRules().get(0).getActions().add(RepositoryAction.manage);s.commit();var other=browser();try(var sync=other.sync()){assertThrows(IllegalArgumentException.class,()->sync.start(repo.getName(),Set.of()));}}
 }
 @Test public void sharedMetadataIsFetchedOnceAndPartialReflectionRemainsExplicit()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var b=browser();var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer progress){return new Inventory(List.of("test.sync:lib#1.0","test.sync:lib#2.0"),"fixture",false);}@Override Files files(Repository r,String coordinate){String v=coordinate.endsWith("1.0")?"1.0":"2.0";return new Files(List.of("test/sync/lib/"+v+"/lib-"+v+".pom"),false);}};
   try(var sync=new RepositorySyncService(this::session,lock,b,reflection)){var job=sync.start(repo.getName(),Set.of());var done=await(sync,job.getKey(),RepositorySyncStatus.completed);assertEquals(2,done.getCompletedArtifacts());assertEquals(1,upstream.count("test/sync/lib/maven-metadata.xml"));assertEquals(0,upstream.count("test/sync/maven-metadata.xml"));assertFalse(done.getCompleteInventory());assertFalse(done.getCompletePartReflection());assertTrue(done.getCompletedMetadataPaths().isEmpty());}
  }
 }
 @Test public void repositoryConstraintsExcludeArtifactsBeforePartReflection()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var s=session();Repository current=s.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();var filter=s.create(CoordinateArtifactFilter.T);filter.setGroupIdPattern("allowed.only");RepositoryNatures.upstream(current).setArtifactFilter(filter);s.commit();var b=browser();try(var sync=b.sync()){var done=await(sync,sync.start(repo.getName(),Set.of()).getKey(),RepositorySyncStatus.completed);assertEquals(0,done.getTotalArtifacts());assertEquals(0,upstream.count("test/sync/lib/1.0/"));}}
 }

 @Test public void checksumPartsAreIgnoredWhenPayloadHeaderAlreadyVerifiesTheDownload()throws Exception {
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var b=browser();
   var reflection=new UpstreamSyncReflection(new ProxyCache(this::session,()->platformContract.serviceProcessing().systemEvaluator(),lock,PocidadeConfiguration.T.create(),b.freshness())){
    @Override Inventory artifacts(Repository r,java.util.function.IntConsumer progress){return new Inventory(List.of("test.sync:lib#1.0"),"fixture",true);}
    @Override Files files(Repository r,String c){return new Files(List.of("test/sync/lib/1.0/LICENSE.txt","test/sync/lib/1.0/LICENSE.txt.sha256"),true);}
   };
   // A listed sidecar is not an independent import payload. The valid payload header is sufficient.
   try(var sync=new RepositorySyncService(this::session,lock,b,reflection)){var done=await(sync,sync.start(repo.getName(),Set.of()).getKey(),RepositorySyncStatus.completed);assertEquals(1,done.getCompletedFiles());assertEquals(0,upstream.count("test/sync/lib/1.0/LICENSE.txt.sha256"));assertNull(StoredParts.find(session(),repo,"test/sync/lib/1.0/LICENSE.txt.sha256",MavenPath.parse("test/sync/lib/1.0/LICENSE.txt.sha256")));}
  }
 }
 @Test public void oneChecksumFallbackVerifiesContentAndGeneratedHashesNeedNoExtraDownloads()throws Exception{
  try(var upstream=new Upstream()){upstream.provideChecksumHeaders.set(false);var repo=repo(upstream.url(),true);var b=browser();String path="test/sync/lib/1.0/LICENSE.txt";
   var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer progress){return new Inventory(List.of("test.sync:lib#1.0"),"fixture",true);}@Override Files files(Repository r,String c){return new Files(List.of(path,path+".md5",path+".sha1",path+".sha256",path+".sha512"),true);}};
   try(var sync=new RepositorySyncService(this::session,lock,b,reflection)){var done=await(sync,sync.start(repo.getName(),Set.of()).getKey(),RepositorySyncStatus.completed);assertEquals(1,done.getCompletedFiles());assertEquals(1,upstream.count(path));assertEquals(1,upstream.count(path+".md5"));assertEquals(0,upstream.count(path+".sha1"));assertEquals(0,upstream.count(path+".sha256"));assertEquals(0,upstream.count(path+".sha512"));var checksum=DownloadRepositoryFile.T.create();checksum.setRepositoryName(repo.getName());checksum.setPath(path+".sha256");checksum.setFetch(false);checksum.setFile(true);try(var in=((com.braintribe.model.resource.Resource)b.browse(checksum,Set.of())).openStream()){String expected=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(("content "+path).getBytes(StandardCharsets.UTF_8)));assertEquals(expected,new String(in.readAllBytes(),StandardCharsets.US_ASCII).trim());}assertEquals(0,upstream.count(path+".sha256"));assertNull(StoredParts.find(session(),repo,path+".md5",MavenPath.parse(path+".md5")));}
  }
 }
 @Test public void incorrectNecessaryChecksumStillRejectsThePayload()throws Exception{
  try(var upstream=new Upstream()){upstream.provideChecksumHeaders.set(false);upstream.badChecksum.set(true);var repo=repo(upstream.url(),true);var b=browser();String path="test/sync/lib/1.0/LICENSE.txt";var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer progress){return new Inventory(List.of("test.sync:lib#1.0"),"fixture",true);}@Override Files files(Repository r,String c){return new Files(List.of(path,path+".md5"),true);}};
   try(var sync=new RepositorySyncService(this::session,lock,b,reflection)){var done=await(sync,sync.start(repo.getName(),Set.of()).getKey(),RepositorySyncStatus.completed);assertEquals(Integer.valueOf(1),done.getWarningArtifacts());assertNull(StoredParts.find(session(),repo,path,MavenPath.parse(path)));assertEquals(1,upstream.count(path+".md5"));}
  }
 }
 @Test public void listedInlineChecksumsDoNotCreateIndependentImportTasks()throws Exception {
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var b=browser();String path="test/sync/lib/1.0/LICENSE.txt";
   String digest=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(("content "+path).getBytes(StandardCharsets.UTF_8)));
   var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer progress){return new Inventory(List.of("test.sync:lib#1.0"),"fixture",true);}@Override Files files(Repository r,String c){return new Files(List.of(path,path+".sha256"),true,Map.of(path+".sha256",digest));}};
   try(var sync=new RepositorySyncService(this::session,lock,b,reflection)){var done=await(sync,sync.start(repo.getName(),Set.of()).getKey(),RepositorySyncStatus.completed);assertTrue(done.getCompletePartReflection());assertEquals(0,upstream.count(path+".sha256"));assertNull(StoredParts.find(session(),repo,path+".sha256",MavenPath.parse(path+".sha256")));}
  }
 }

 @Test public void resumesVerifiedVersionOneCheckpointWithoutRedownloadingPayloadOrHashTasks()throws Exception{
  try(var upstream=new Upstream()){upstream.holdJar.set(true);var repo=repo(upstream.url(),true);String key;var b=browser();try(var worker=b.sync()){key=worker.start(repo.getName(),Set.of()).getKey();assertTrue(upstream.jarEntered.await(5,TimeUnit.SECONDS));awaitPathCheckpoint(key,"test/sync/lib/1.0/LICENSE.txt");worker.pause(key);await(worker,key,RepositorySyncStatus.paused);}upstream.holdJar.set(false);upstream.releaseJar.countDown();String payload="test/sync/lib/1.0/LICENSE.txt",hash=payload+".sha256";
   var s=session();RepositorySyncJob old=s.query().entities(EntityQueryBuilder.from(RepositorySyncJob.T).where().property("key").eq(key).done()).first();old.setChecksumVerificationVersion(1);old.setCompletedFiles(old.getCompletedFiles()+1);RepositorySyncItem row=s.query().entities(EntityQueryBuilder.from(RepositorySyncItem.T).where().property("jobKey").eq(key).done()).first();assertTrue(row.getCompletedPaths().contains(payload));row.getPaths().add(hash);row.getReflectedPaths().add(hash);row.getCompletedPaths().add(hash);row.getChecksumAssertions().put(hash,"old-assertion");s.commit();
   var restarted=browser();try(var worker=restarted.sync()){worker.resume(key,Set.of());var done=await(worker,key,RepositorySyncStatus.completed);assertEquals(Integer.valueOf(2),done.getChecksumVerificationVersion());assertEquals(3,done.getCompletedFiles());assertEquals(1,upstream.count(payload));assertEquals(0,upstream.count(hash));var inspect=session();RepositorySyncItem normalized=inspect.query().entities(EntityQueryBuilder.from(RepositorySyncItem.T).where().property("jobKey").eq(key).done()).first();assertFalse(normalized.getPaths().contains(hash));assertFalse(normalized.getReflectedPaths().contains(hash));assertTrue(normalized.getChecksumAssertions().isEmpty());}
  }
 }
 @Test public void shutdownPreservesRunIntentAndAnotherWorkerAutomaticallyContinues()throws Exception {
  try(var upstream=new Upstream()){upstream.holdJar.set(true);var repo=repo(upstream.url(),true);String key;var b=browser();try(var worker=b.sync()){key=worker.start(repo.getName(),Set.of()).getKey();assertTrue(upstream.jarEntered.await(5,TimeUnit.SECONDS));}
   upstream.holdJar.set(false);upstream.releaseJar.countDown();var next=browser();try(var worker=next.sync()){assertEquals(RepositoryOperationIntent.running,worker.get(key).getIntent());assertTrue(Set.of(RepositorySyncStatus.interrupted,RepositorySyncStatus.discovering,RepositorySyncStatus.syncing,RepositorySyncStatus.completed).contains(worker.get(key).getStatus()));var stopped=worker.get(key);var checkpoint=stopped.getSteps().get(stopped.getSteps().size()-1);Object phaseId=checkpoint.getId();assertEquals(RepositoryStepStatus.interrupted,checkpoint.getStatus());int feedRequests=upstream.count("feed.gz"),partReflections=upstream.count("test/sync/lib/1.0/");worker.startDispatcher();var done=await(worker,key,RepositorySyncStatus.completed);assertEquals(feedRequests,upstream.count("feed.gz"));assertEquals(partReflections,upstream.count("test/sync/lib/1.0/"));assertEquals(1,done.getSteps().stream().filter(step->step.getPhase()==RepositorySyncPhase.synchronizing).count());var continued=done.getSteps().stream().filter(step->phaseId.equals(step.getId())).findFirst().orElseThrow();assertEquals(RepositoryStepStatus.completed,continued.getStatus());assertNotNull(continued.getLastResumedAt());assertEquals(Integer.valueOf(1),continued.getInterruptionCount());assertEquals(Integer.valueOf(done.getCompletedFiles()),continued.getCompletedFiles());}
  }
 }
 @Test public void manualPauseDoesNotAutoResumeAndCancellationIsTerminal()throws Exception {
  try(var upstream=new Upstream()){upstream.holdJar.set(true);var repo=repo(upstream.url(),true);String key;var b=browser();try(var worker=b.sync()){key=worker.start(repo.getName(),Set.of()).getKey();assertTrue(upstream.jarEntered.await(5,TimeUnit.SECONDS));worker.pause(key);await(worker,key,RepositorySyncStatus.paused);}
   upstream.holdJar.set(false);upstream.releaseJar.countDown();var next=browser();try(var worker=next.sync()){worker.dispatch();assertEquals(RepositorySyncStatus.paused,worker.get(key).getStatus());assertEquals(RepositoryOperationIntent.paused,worker.get(key).getIntent());worker.cancel(key);assertEquals(RepositorySyncStatus.cancelled,worker.get(key).getStatus());assertThrows(IllegalArgumentException.class,()->worker.resume(key,Set.of()));}
  }
 }
 @Test public void twoDatabaseCoordinatedReplicasCanStartOnlyOneOperationPerRepository()throws Exception {
  try(var upstream=new Upstream()){upstream.holdJar.set(true);var repo=repo(upstream.url(),true);
   var ds=resolveExportContract(hiconic.rx.db.module.api.DatabaseContract.class).dataSource("pocidade-db").get();
   var first=new com.braintribe.model.processing.locking.db.impl.DbLocking();first.setDataSource(ds);first.setNodeId("replica-a");first.postConstruct();
   var second=new com.braintribe.model.processing.locking.db.impl.DbLocking();second.setDataSource(ds);second.setNodeId("replica-b");second.postConstruct();
   var a=new ArtifactBrowser(this::session,()->true,first.forIdentifier("replica-test:"+repo.getName()).writeLock(),()->platformContract.serviceProcessing().systemEvaluator());a.setConfiguration(PocidadeConfiguration.T.create());
   var b=new ArtifactBrowser(this::session,()->true,second.forIdentifier("replica-test:"+repo.getName()).writeLock(),()->platformContract.serviceProcessing().systemEvaluator());b.setConfiguration(PocidadeConfiguration.T.create());
   var executor=Executors.newFixedThreadPool(2);var gate=new CountDownLatch(1);try(var wa=a.sync();var wb=b.sync()){
    var results=List.of(executor.submit(()->{gate.await();try{return wa.start(repo.getName(),Set.of()).getKey();}catch(IllegalArgumentException conflict){return null;}}),executor.submit(()->{gate.await();try{return wb.start(repo.getName(),Set.of()).getKey();}catch(IllegalArgumentException conflict){return null;}}));gate.countDown();var keys=new ArrayList<String>();for(var result:results){var key=result.get(10,TimeUnit.SECONDS);if(key!=null)keys.add(key);}assertEquals(1,keys.size());assertEquals(keys.get(0),wb.list(repo.getName(),50).get(0).getKey());assertTrue(upstream.jarEntered.await(5,TimeUnit.SECONDS));wb.pause(keys.get(0));upstream.holdJar.set(false);upstream.releaseJar.countDown();await(wa,keys.get(0),RepositorySyncStatus.paused);
   }finally{executor.shutdownNow();first.preDestroy();second.preDestroy();}
  }
 }
 @Test public void takeoverVerifiesAndAtomicallyKeepsRepositoryIdentity()throws Exception {
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);Object identity=repo.getId();var s=session();var credentials=s.create(ProxyAuthentication.T);credentials.setRepositoryName(repo.getName());credentials.setUsername("old-upstream-user");credentials.setPassword("fixture-only");s.commit();var b=browser();var permission=session();Repository writable=permission.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();writable.getRules().get(0).getActions().add(RepositoryAction.publish);permission.commit();var publication=PublishRepositoryPart.T.create();publication.setRepositoryName(repo.getName());publication.setPath("test/sync/lib/9.0/lib-9.0.pom");publication.setData(com.braintribe.model.resource.Resource.createTransient(()->new ByteArrayInputStream("<project/>".getBytes(StandardCharsets.UTF_8))));b.publish(publication,Set.of());try(var worker=b.sync()){
   assertThrows(IllegalArgumentException.class,()->worker.takeover(repo.getName(),Set.of(),false));
   var done=await(worker,worker.takeover(repo.getName(),Set.of(),true).getKey(),RepositorySyncStatus.completed);assertEquals(RepositoryOperationKind.takeover,done.getKind());assertTrue(done.getVerificationPass()>0);assertNotNull(done.getCompletedAt());
   Repository saved=session().query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();assertEquals(identity,saved.getId());assertTrue(RepositoryNatures.get(saved) instanceof NativeNature);assertEquals(1L,saved.getRevision());assertTrue(session().query().entities(EntityQueryBuilder.from(ProxyAuthentication.T).where().property("repositoryName").eq(repo.getName()).done()).list().isEmpty());
   var query=ListRepositoryPath.T.create();query.setRepositoryName(repo.getName());query.setPath("test/sync/lib/1.0/LICENSE.txt");query.setFetch(false);assertNotNull(((RepositoryInventory)b.browse(query,Set.of())).getFile());var metadata=DownloadRepositoryFile.T.create();metadata.setRepositoryName(repo.getName());metadata.setPath("test/sync/lib/maven-metadata.xml");metadata.setFetch(false);try(var input=((com.braintribe.model.resource.Resource)b.browse(metadata,Set.of())).openStream()){String xml=new String(input.readAllBytes(),StandardCharsets.UTF_8);assertTrue(xml.contains("<version>1.0</version>"));assertTrue(xml.contains("<version>9.0</version>"));}
  }}
 }
 @Test public void takeoverReconcilesNewArtifactsBeforeSwitchingToNative()throws Exception {
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var b=browser();var calls=new AtomicInteger();
   var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer progress){boolean first=calls.incrementAndGet()==1;return new Inventory(first?List.of("test.sync:lib#1.0"):List.of("test.sync:lib#1.0","test.sync:lib#2.0"),first?"v1":"v2",true);}@Override Files files(Repository r,String coordinate){String v=coordinate.endsWith("1.0")?"1.0":"2.0";return new Files(List.of("test/sync/lib/"+v+"/lib-"+v+".pom"),true);}};
   try(var worker=new RepositorySyncService(this::session,lock,b,reflection)){var done=await(worker,worker.takeover(repo.getName(),Set.of(),true).getKey(),RepositorySyncStatus.completed);assertEquals(2,done.getTotalArtifacts());assertEquals(2,done.getCompletedArtifacts());assertEquals(2,done.getVerificationPass().intValue());assertEquals(2,done.getCompletedFiles());assertEquals(3,done.getSkippedFiles());assertNotNull(StoredParts.find(session(),repo,"test/sync/lib/2.0/lib-2.0.pom",MavenPath.parse("test/sync/lib/2.0/lib-2.0.pom")));}
  }
 }
 @Test public void incompleteInventoryBlocksTakeoverAndLeavesProxyUsable()throws Exception {
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var b=browser();var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer progress){return new Inventory(List.of("test.sync:lib#1.0"),"partial",false);}};
   try(var worker=new RepositorySyncService(this::session,lock,b,reflection)){var failed=await(worker,worker.takeover(repo.getName(),Set.of(),true).getKey(),RepositorySyncStatus.failed);assertNotNull(failed.getFailure());Repository current=session().query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();assertNotNull(RepositoryNatures.proxy(current));assertEquals(0,upstream.count("test/sync/lib/1.0/"));}
  }
 }

 @Test public void partialFileReflectionAndUnstableInventoriesNeverRemoveTheUpstream()throws Exception {
  for(boolean unstable:List.of(false,true))try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var b=browser();var sequence=new AtomicInteger();
   var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer progress){return new Inventory(List.of("test.sync:lib#1.0"),unstable?"v"+sequence.incrementAndGet():"v1",true);}@Override Files files(Repository r,String coordinate){return new Files(List.of("test/sync/lib/1.0/lib-1.0.pom"),unstable);}};
   try(var worker=new RepositorySyncService(this::session,lock,b,reflection)){var failed=await(worker,worker.takeover(repo.getName(),Set.of(),true).getKey(),RepositorySyncStatus.failed);assertNotNull(failed.getFailure());assertTrue(failed.getVerificationPass()<=5);Repository current=session().query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();assertNotNull(RepositoryNatures.proxy(current));}
  }
 }
 @Test public void sealedProxyMetadataIsRevalidatedDuringTakeover()throws Exception {
  var version=new AtomicReference<>("1.0");var count=new AtomicInteger();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/",exchange->{try{String path=exchange.getRequestURI().getPath();byte[] bytes;if(path.endsWith("maven-metadata.xml")){count.incrementAndGet();bytes=("<metadata><groupId>test.sync</groupId><artifactId>lib</artifactId><versioning><versions><version>"+version.get()+"</version></versions></versioning></metadata>").getBytes(StandardCharsets.UTF_8);}else bytes="<project/>".getBytes(StandardCharsets.UTF_8);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);}finally{exchange.close();}});server.start();
  try{var repo=repo("http://127.0.0.1:"+server.getAddress().getPort()+"/",true);var setup=session();Repository configured=setup.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();RepositoryNatures.proxy(configured).setChangeSource(null);setup.commit();var b=browser();var query=ListRepositoryPath.T.create();query.setRepositoryName(repo.getName());query.setPath("test/sync/lib/maven-metadata.xml");b.browse(query,Set.of());var s=session();Repository current=s.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();RepositoryNatures.proxy(current).setSealed(true);s.commit();version.set("2.0");query.setRefreshMetadata(true);var inventory=(RepositoryInventory)b.browse(query,Set.of());assertEquals(2,count.get());var raw=StoredParts.find(session(),repo,"test/sync/lib/maven-metadata.xml",MavenPath.parse("test/sync/lib/maven-metadata.xml"));assertNotNull(raw);assertNotNull(inventory.getFile());}finally{server.stop(0);}
 }

 @Test public void replacedWorkerCannotFinishOrOverwriteTheNewOwnersTakeover()throws Exception {
  try(var upstream=new Upstream()){upstream.holdJar.set(true);var repo=repo(upstream.url(),true);var first=browser();var next=browser();
   try(var old=first.sync();var replacement=next.sync()){String key=old.takeover(repo.getName(),Set.of(),true).getKey();assertTrue(upstream.jarEntered.await(5,TimeUnit.SECONDS));
    var s=session();RepositorySyncJob row=s.query().entities(EntityQueryBuilder.from(RepositorySyncJob.T).where().property("key").eq(key).done()).first();row.setLeaseOwner("expired-owner");row.setLeaseUntil(new Date(0));row.setStatus(RepositorySyncStatus.interrupted);s.commit();replacement.dispatch();
    upstream.holdJar.set(false);upstream.releaseJar.countDown();var completed=await(replacement,key,RepositorySyncStatus.completed);assertEquals(RepositoryOperationKind.takeover,completed.getKind());assertNull(completed.getFailure());assertNull(completed.getLeaseOwner());assertEquals(RepositorySyncStatus.completed,old.get(key).getStatus());
    Repository nativeRepo=session().query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();assertTrue(RepositoryNatures.get(nativeRepo) instanceof NativeNature);
   }
  }
 }

 @Test public void platformStartsItsDefaultWorkerManagerAtApplicationReady()throws Exception {
  var started=new java.util.concurrent.atomic.AtomicBoolean();var worker=new com.braintribe.model.processing.worker.api.Worker(){@Override public void start(com.braintribe.model.processing.worker.api.WorkerContext context){started.set(true);}@Override public void stop(com.braintribe.model.processing.worker.api.WorkerContext context){}};
  var manager=platformContract.execution().workerManager();try{manager.deploy(worker);assertTrue("Default WorkerManager must start during application ready",started.get());}finally{manager.undeploy(worker);}
 }

 @Test public void legacyCompletedCheckpointsAreRecheckedBeforeResuming()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var b=browser();String key;try(var sync=b.sync()){key=sync.start(repo.getName(),Set.of()).getKey();await(sync,key,RepositorySyncStatus.completed);}
   var s=session();RepositorySyncJob old=s.query().entities(EntityQueryBuilder.from(RepositorySyncJob.T).where().property("key").eq(key).done()).first();old.setStatus(RepositorySyncStatus.paused);old.setChecksumVerificationVersion(null);
   for(String file:List.of("LICENSE.txt","lib-1.0.jar","lib-1.0.pom")){String path="test/sync/lib/1.0/"+file;var part=StoredParts.find(s,repo,path,MavenPath.parse(path));part.setVerifiedChecksumAlgorithm(null);part.setVerifiedChecksum(null);part.setChecksumVerifiedAt(null);}s.commit();
   var restarted=browser();try(var sync=restarted.sync()){sync.resume(key,Set.of());var done=await(sync,key,RepositorySyncStatus.completed);assertEquals(Integer.valueOf(2),done.getChecksumVerificationVersion());assertEquals(3,done.getCompletedFiles());assertEquals(2,upstream.count("test/sync/lib/1.0/LICENSE.txt"));assertEquals(2,upstream.count("test/sync/lib/1.0/lib-1.0.jar"));assertEquals(2,upstream.count("test/sync/lib/1.0/lib-1.0.pom"));}
  }
 }

 private static final class ParallelUpstream implements AutoCloseable{
  final HttpServer server;final Map<String,AtomicInteger> hits=new ConcurrentHashMap<>(),activeVersions=new ConcurrentHashMap<>(),deliveredVersions=new ConcurrentHashMap<>();final AtomicInteger active=new AtomicInteger(),peak=new AtomicInteger();final AtomicBoolean overlappingVersions=new AtomicBoolean(),earlyMetadata=new AtomicBoolean();final CountDownLatch firstFive=new CountDownLatch(5),release=new CountDownLatch(1);final int fileCount;volatile boolean hold=true,holdOnlyZero;volatile String failSuffix;
  final byte[] bytes=new byte[131089];
  ParallelUpstream(int fileCount)throws Exception{this.fileCount=fileCount;new java.util.Random(17).nextBytes(bytes);server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());server.createContext("/",exchange->{String path=exchange.getRequestURI().getPath().substring(1);hits.computeIfAbsent(path,k->new AtomicInteger()).incrementAndGet();boolean payload=path.endsWith(".bin"),delivered=false;String version=path.contains("/2.0/")?"2.0":"1.0";try{if(!payload){if(path.endsWith("maven-metadata.xml")&&deliveredVersions.getOrDefault(version,new AtomicInteger()).get()<fileCount)earlyMetadata.set(true);exchange.sendResponseHeaders(404,-1);return;}int running=active.incrementAndGet();peak.accumulateAndGet(running,Math::max);activeVersions.computeIfAbsent(version,k->new AtomicInteger()).incrementAndGet();if(activeVersions.entrySet().stream().anyMatch(e->!e.getKey().equals(version)&&e.getValue().get()>0))overlappingVersions.set(true);firstFive.countDown();if(hold&&(!holdOnlyZero||path.endsWith("file-0.bin")))release.await(10,TimeUnit.SECONDS);if(failSuffix!=null&&path.endsWith(failSuffix)){exchange.sendResponseHeaders(503,-1);return;}dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);delivered=true;}catch(InterruptedException interrupted){Thread.currentThread().interrupt();}catch(IOException cancelled){/* Client cancellation closes the response. */}finally{exchange.close();if(payload){if(delivered)deliveredVersions.computeIfAbsent(version,k->new AtomicInteger()).incrementAndGet();activeVersions.get(version).decrementAndGet();active.decrementAndGet();}}});server.start();}
  String url(){return "http://127.0.0.1:"+server.getAddress().getPort()+"/";}
  int count(String path){return hits.getOrDefault(path,new AtomicInteger()).get();}
  void awaitIdle()throws Exception{long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(active.get()!=0&&System.nanoTime()<deadline)Thread.sleep(20);assertEquals(0,active.get());}
  @Override public void close(){release.countDown();server.stop(0);}
 }
 private static String parallelPath(String version,int file){return "test/sync/lib/"+version+"/file-"+file+".bin";}
 private UpstreamSyncReflection parallelReflection(ParallelUpstream upstream,AtomicInteger secondVersion,int versions){return new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository repo,java.util.function.IntConsumer progress){return new Inventory(versions==1?List.of("test.sync:lib#1.0"):List.of("test.sync:lib#1.0","test.sync:lib#2.0"),"parallel",true);}@Override Files files(Repository repo,String coordinate){String version=coordinate.endsWith("#2.0")?"2.0":"1.0";if(version.equals("2.0"))secondVersion.incrementAndGet();var paths=new ArrayList<String>();for(int i=0;i<upstream.fileCount;i++)paths.add(parallelPath(version,i));return new Files(paths,true);}};}
 @Test public void downloadsFivePartsConcurrentlyWithoutOverlappingArtifactsOrMetadata()throws Exception{
  try(var upstream=new ParallelUpstream(8)){var repo=repo(upstream.url(),true);var b=browser();var second=new AtomicInteger();try(var worker=new RepositorySyncService(this::session,lock,b,parallelReflection(upstream,second,2))){String key=worker.start(repo.getName(),Set.of()).getKey();assertTrue("Five transfers must overlap",upstream.firstFive.await(5,TimeUnit.SECONDS));assertEquals(5,upstream.peak.get());assertEquals(0,second.get());assertEquals(0,upstream.count(parallelPath("2.0",0)));upstream.release.countDown();var done=await(worker,key,RepositorySyncStatus.completed);assertEquals(16,done.getCompletedFiles());assertEquals(2,done.getCompletedArtifacts());assertEquals(1,second.get());assertEquals(5,upstream.peak.get());assertFalse(upstream.overlappingVersions.get());assertFalse(upstream.earlyMetadata.get());for(String version:List.of("1.0","2.0"))for(int i=0;i<8;i++){String path=parallelPath(version,i);assertEquals(1,upstream.count(path));var content=StoredParts.find(session(),repo,path,MavenPath.parse(path));assertEquals(upstream.bytes.length,content.getSize().longValue());assertTrue(UpstreamChecksums.verified(content));}}
  }
 }
 @Test public void refillsSlotsWhileOneSlowPartRemainsInFlight()throws Exception{
  try(var upstream=new ParallelUpstream(7)){upstream.holdOnlyZero=true;var repo=repo(upstream.url(),true);var b=browser();try(var worker=new RepositorySyncService(this::session,lock,b,parallelReflection(upstream,new AtomicInteger(),1))){String key=worker.start(repo.getName(),Set.of()).getKey();long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(upstream.count(parallelPath("1.0",6))==0&&System.nanoTime()<deadline)Thread.sleep(20);assertEquals("A completed slot must be refilled before file zero finishes",1,upstream.count(parallelPath("1.0",6)));assertTrue(upstream.active.get()>0);upstream.release.countDown();assertEquals(7,await(worker,key,RepositorySyncStatus.completed).getCompletedFiles());assertTrue(upstream.peak.get()<=5);}
  }
 }
 @Test public void parallelPauseDrainsTasksAndResumePreservesExactProgress()throws Exception{
  try(var upstream=new ParallelUpstream(6)){var repo=repo(upstream.url(),true);var b=browser();String key;try(var worker=new RepositorySyncService(this::session,lock,b,parallelReflection(upstream,new AtomicInteger(),1))){key=worker.start(repo.getName(),Set.of()).getKey();assertTrue(upstream.firstFive.await(5,TimeUnit.SECONDS));worker.pause(key);var paused=await(worker,key,RepositorySyncStatus.paused);assertEquals(0,paused.getCompletedFiles());assertEquals(0,paused.getCompletedArtifacts());}upstream.release.countDown();upstream.awaitIdle();upstream.hold=false;
   try(var worker=new RepositorySyncService(this::session,lock,b,parallelReflection(upstream,new AtomicInteger(),1))){worker.resume(key,Set.of());var done=await(worker,key,RepositorySyncStatus.completed);assertEquals(6,done.getCompletedFiles());assertEquals(1,done.getCompletedArtifacts());}
  }
 }
 @Test public void failedParallelPartRetainsSuccessfulSiblingCheckpoints()throws Exception{
  try(var upstream=new ParallelUpstream(6)){upstream.hold=false;upstream.failSuffix="file-0.bin";var repo=repo(upstream.url(),true);var b=browser();String key;try(var worker=new RepositorySyncService(this::session,lock,b,parallelReflection(upstream,new AtomicInteger(),1))){key=worker.start(repo.getName(),Set.of()).getKey();var failed=await(worker,key,RepositorySyncStatus.completed);assertEquals(5,failed.getCompletedFiles());assertEquals(Integer.valueOf(1),failed.getWarningArtifacts());assertEquals(1,failed.getCompletedArtifacts());worker.maintainWorkData();assertFalse(Boolean.TRUE.equals(db(key).getWorkDataReleased()));var q=GetRepositorySyncPlan.T.create();q.setKey(key);q.setLimit(10);assertTrue(worker.plan(q,Set.of()).getItems().get(0).getTransferFailures().isEmpty());q.setDetailsCoordinate("test.sync:lib#1.0");var issues=worker.plan(q,Set.of()).getItems().get(0).getTransferFailures();assertEquals(1,issues.size());assertEquals(Integer.valueOf(503),((dev.hiconic.pocidade.model.reason.ProxyFetchFailed)issues.get(0).getReasons().get(0)).getUpstreamStatus());}upstream.failSuffix=null;try(var worker=new RepositorySyncService(this::session,lock,b,parallelReflection(upstream,new AtomicInteger(),1))){worker.resume(key,Set.of());var done=await(worker,key,RepositorySyncStatus.completed);assertEquals(6,done.getCompletedFiles());assertEquals(Integer.valueOf(0),done.getWarningArtifacts());for(int i=1;i<6;i++)assertEquals(1,upstream.count(parallelPath("1.0",i)));assertEquals(2,upstream.count(parallelPath("1.0",0)));}
  }
 }
 @Test public void repeatedNetworkFailuresStopAfterDurableWarningsAndResumeRetriesOnlyUnfinishedVersions()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var b=browser();var broken=new java.util.concurrent.atomic.AtomicBoolean(true);var checks=new AtomicInteger();
   var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer p){return new Inventory(java.util.stream.IntStream.range(0,20).mapToObj(i->"test.sync:lib#1.0."+i).toList(),"network-budget",true);}@Override Files files(Repository r,String coordinate){checks.incrementAndGet();if(broken.get()){var reason=dev.hiconic.pocidade.model.reason.ProxyFetchFailed.T.create();reason.setUpstreamStatus(503);reason.setText("Upstream returned HTTP 503");throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}var id=com.braintribe.model.artifact.essential.VersionedArtifactIdentification.parse(coordinate);return new Files(List.of("test/sync/lib/"+id.getVersion()+"/lib-"+id.getVersion()+".pom"),true);}};
   String key;try(var worker=new RepositorySyncService(this::session,lock,b,reflection)){key=worker.start(repo.getName(),Set.of()).getKey();var failed=await(worker,key,RepositorySyncStatus.failed);assertEquals(10,checks.get());assertEquals(Integer.valueOf(10),failed.getWarningArtifacts());assertEquals(9,failed.getCompletedArtifacts());assertTrue(failed.getFailure().stringify().contains("consecutive"));}
   broken.set(false);try(var worker=new RepositorySyncService(this::session,lock,b,reflection)){worker.resume(key,Set.of());var done=await(worker,key,RepositorySyncStatus.completed);assertEquals(20,done.getCompletedArtifacts());assertEquals(Integer.valueOf(0),done.getWarningArtifacts());assertEquals(20,done.getCompletedFiles());}
  }
 }
 @Test public void takeoverWithFailedPayloadCannotBecomeNativeAndRetriesOnlyMissingFile()throws Exception{
  try(var upstream=new Upstream()){upstream.failJar.set(true);var repo=repo(upstream.url(),true);var b=browser();var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer p){return new Inventory(List.of("test.sync:lib#1.0"),"fixed",true);}@Override Files files(Repository r,String c){return new Files(List.of("test/sync/lib/1.0/lib-1.0.pom","test/sync/lib/1.0/lib-1.0.jar"),true);}};
   String key;try(var worker=new RepositorySyncService(this::session,lock,b,reflection)){key=worker.takeover(repo.getName(),Set.of(),true).getKey();var failed=await(worker,key,RepositorySyncStatus.failed);assertEquals(Integer.valueOf(1),failed.getWarningArtifacts());assertEquals(1,failed.getCompletedFiles());assertNotNull(RepositoryNatures.proxy(new RepositoryAdministration(this::session,lock).get(repo.getName())));}
   upstream.failJar.set(false);try(var worker=new RepositorySyncService(this::session,lock,b,reflection)){worker.resume(key,Set.of());var done=await(worker,key,RepositorySyncStatus.completed);assertEquals(Integer.valueOf(0),done.getWarningArtifacts());assertEquals(1,upstream.count("test/sync/lib/1.0/lib-1.0.pom"));assertEquals(2,upstream.count("test/sync/lib/1.0/lib-1.0.jar"));assertTrue(RepositoryNatures.get(new RepositoryAdministration(this::session,lock).get(repo.getName())) instanceof NativeNature);}
  }
 }
 @Test public void metadataRejectionIsPartSpecificAndDoesNotStopTheNextArtifact()throws Exception{
  try(var upstream=new Upstream()){upstream.malformedMetadata.set(true);var repo=repo(upstream.url(),true);var b=browser();var reflection=new UpstreamSyncReflection(null){@Override Inventory artifacts(Repository r,java.util.function.IntConsumer p){return new Inventory(List.of("test.sync:lib#1.0","test.sync:other#1.0"),"metadata-errors",true);}@Override Files files(Repository r,String c){var id=com.braintribe.model.artifact.essential.VersionedArtifactIdentification.parse(c);return new Files(List.of("test/sync/"+id.getArtifactId()+"/1.0/"+id.getArtifactId()+"-1.0.pom"),true);}};
   try(var worker=new RepositorySyncService(this::session,lock,b,reflection)){var done=await(worker,worker.start(repo.getName(),Set.of()).getKey(),RepositorySyncStatus.completed);assertEquals(2,done.getCompletedArtifacts());assertEquals(2,done.getCompletedFiles());assertEquals(Integer.valueOf(1),done.getWarningArtifacts());var q=GetRepositorySyncPlan.T.create();q.setKey(done.getKey());q.setLimit(10);q.setWarningsOnly(true);var rows=worker.plan(q,Set.of()).getItems();assertEquals(1,rows.size());assertEquals("lib",rows.get(0).getArtifact().getArtifactId());assertEquals("1.0",rows.get(0).getArtifact().getVersion());assertEquals(Set.of("test/sync/lib/maven-metadata.xml","test/sync/lib/1.0/maven-metadata.xml"),Set.copyOf(rows.get(0).getFailedPaths()));assertTrue(rows.get(0).getTransferFailures().isEmpty());q.setDetailsCoordinate("test.sync:lib#1.0");assertEquals(2,worker.plan(q,Set.of()).getItems().get(0).getTransferFailures().size());assertNull(StoredParts.find(session(),repo,"test/sync/lib/maven-metadata.xml",MavenPath.parse("test/sync/lib/maven-metadata.xml")));}
  }
 }
 @Test public void retainedWarningJobsDoNotStarveCleanupOfLaterSuccessfulWorkspaces()throws Exception{
  try(var upstream=new Upstream()){var repo=repo(upstream.url(),true);var s=session();for(int i=0;i<12;i++){var old=s.create(RepositorySyncJob.T);old.setKey(UUID.randomUUID().toString());old.setRepositoryName(repo.getName());old.setKind(RepositoryOperationKind.sync);old.setStatus(RepositorySyncStatus.completed);old.setWarningArtifacts(1);old.setCompletedAt(new Date(0));}var clean=s.create(RepositorySyncJob.T);clean.setKey(UUID.randomUUID().toString());clean.setRepositoryName(repo.getName());clean.setKind(RepositoryOperationKind.sync);clean.setStatus(RepositorySyncStatus.completed);clean.setCompletedAt(new Date());var row=s.create(RepositorySyncItem.T);row.setJobKey(clean.getKey());row.setCoordinate("test.sync:lib#1.0");row.getPaths().add("test/sync/lib/1.0/lib-1.0.pom");s.commit();try(var worker=browser().sync()){worker.maintainWorkData();assertTrue(Boolean.TRUE.equals(db(clean.getKey()).getWorkDataReleased()));}}
 }
}

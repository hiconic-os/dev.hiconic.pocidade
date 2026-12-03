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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;
import com.sun.net.httpserver.HttpServer;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import hiconic.rx.resource.model.api.StoreResourcePayload;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import com.braintribe.model.resource.Resource;
import com.braintribe.model.resource.source.ResourceSource;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.reason.*;

public class RepositoryNaturesTest extends AbstractRxTest {
 private final ReentrantLock mutation=new ReentrantLock();
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private RepositoryAdministration admin(){return new RepositoryAdministration(this::session,mutation);}
 private void configure(Repository repository){repository.setName("nature-"+UUID.randomUUID());repository.setFormat(PackageFormat.maven);var rule=RepositoryRule.T.create();rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));repository.getRules().add(rule);}
 private void configure(PersistenceGmSession s,Repository r){configure(r);r.setRules(new ArrayList<>());var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));r.getRules().add(rule);}
 @Test public void upstreamCapabilitiesPersistAndLegacyUpgradeIsIdempotent(){
  var repository=Repository.T.create();configure(repository);var nature=ProxyNature.T.create();nature.setUpstreamUrl("https://maven.pkg.github.com/owner/repo");repository.setNature(nature);
  var saved=admin().save(repository,true);var access=(GitHubUpstreamAccess)((ProxyNature)saved.getNature()).getUpstreamAccess();assertEquals("owner",access.getOwner());assertEquals("repo",access.getRepository());
  ((ProxyNature)saved.getNature()).setUpstreamAccess(MavenUpstreamAccess.T.create());var updated=admin().save(saved,false);assertTrue(((ProxyNature)admin().get(updated.getName()).getNature()).getUpstreamAccess() instanceof MavenUpstreamAccess);long revision=updated.getRevision();admin().migrateLegacyNatures();assertEquals(revision,admin().get(updated.getName()).getRevision());
 }
 private Repository nativeRepo(){var r=Repository.T.create();configure(r);r.setNature(NativeNature.T.create());return admin().save(r,true);}
 private Repository composite(Repository member){var r=Repository.T.create();configure(r);var n=CompositeNature.T.create();var edge=RepositoryDelegate.T.create();edge.setRepository(member);edge.setExclusive(false);n.getDelegates().add(edge);r.setNature(n);return admin().save(r,true);}
 private ArtifactBrowser browser(){var b=new ArtifactBrowser(this::session,()->true,mutation,()->platformContract.serviceProcessing().systemEvaluator());var c=dev.hiconic.pocidade.model.configuration.PocidadeConfiguration.T.create();c.setStorageId("pocidade-parts");b.setConfiguration(c);return b;}
 private Artifact part(Repository owner){var s=session();Repository persistent=s.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(owner.getName()).done()).first();var a=s.create(Artifact.T);a.setRepository(persistent);a.setGroupId("test.nature");a.setArtifactId("local");a.setVersion("1.0");a.setState(PublicationState.published);var store=StoreResourcePayload.T.create();store.setDomainId("pocidade");store.setStorageId("pocidade-parts");store.setData(Resource.createTransient(()->new ByteArrayInputStream("local bytes".getBytes(StandardCharsets.UTF_8))));var payload=store.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned().get().getResourceSource();var source=(ResourceSource)s.create(payload.entityType());for(var property:source.entityType().getProperties())if(!Set.of("id","globalId","partition").contains(property.getName()))property.set(source,property.get(payload));var p=s.create(Part.T);p.setArtifact(a);p.setType("pom");p.setResolvedVersion("1.0");p.setSource(source);p.setSize(11L);s.commit();return a;}
 private String read(ArtifactBrowser browser,String name,String artifact){var q=DownloadRepositoryFile.T.create();q.setRepositoryName(name);q.setPath("test/nature/"+artifact+"/1.0/"+artifact+"-1.0.pom");q.setFile(true);try(var stream=((Resource)browser.browse(q,Set.of())).openStream()){return new String(stream.readAllBytes(),StandardCharsets.UTF_8);}catch(IOException e){throw new RuntimeException(e);}}
 private void expect(Class<?> type,Runnable work){try{work.run();fail();}catch(UnsatisfiedMaybeTunneling e){assertTrue(e.getMaybe().whyUnsatisfied().stringify(),type.isInstance(e.getMaybe().whyUnsatisfied()));}}
 @Test public void natureReplacementRetainsIdentityAndIncomingRelationships()throws Exception{
  var hits=new AtomicInteger();var upstream=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);upstream.createContext("/",exchange->{hits.incrementAndGet();byte[] bytes="upstream bytes".getBytes(StandardCharsets.UTF_8);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);exchange.close();});upstream.start();
  try{var root=nativeRepo();var composite=composite(root);var view=Repository.T.create();configure(view);var v=ViewNature.T.create();v.setBase(root);v.getViewDependencies().add("test:future#1.0");view.setNature(v);var savedView=admin().save(view,true);var b=browser();var open=OpenResolutionScope.T.create();open.setRepositoryName(root.getName());var scope=b.freshness().open(open,Set.of());
   var changed=admin().get(root.getName());var proxy=ProxyNature.T.create();proxy.setUpstreamUrl("http://127.0.0.1:"+upstream.getAddress().getPort()+"/");changed.setNature(proxy);var saved=admin().save(changed,false);var artifact=part(saved);var again=admin().get(saved.getName());((ProxyNature)again.getNature()).setSealed(true);var replaced=admin().save(again,false);assertNotEquals((Object)saved.getNature().getId(),(Object)replaced.getNature().getId());assertEquals((Object)saved.getId(),(Object)replaced.getId());assertEquals((Object)root.getId(),(Object)saved.getId());assertEquals(root.getRevision()+1,saved.getRevision());assertEquals(Repository.T,saved.entityType());assertEquals("local bytes",read(b,root.getName(),"local"));assertEquals(0,hits.get());assertEquals("upstream bytes",read(b,root.getName(),"remote"));assertEquals(1,hits.get());
   Artifact reloaded=session().query().entities(EntityQueryBuilder.from(Artifact.T).where().property("id").eq(artifact.getId()).done()).first();assertEquals((Object)root.getId(),(Object)reloaded.getRepository().getId());assertEquals(root.getName(),((CompositeNature)admin().get(composite.getName()).getNature()).getDelegates().get(0).getRepository().getName());assertEquals((Object)root.getId(),(Object)((ViewNature)admin().get(savedView.getName()).getNature()).getBase().getId());
   var q=ListRepositoryPath.T.create();q.setRepositoryName(root.getName());q.setPath("test/nature/local/1.0/local-1.0.pom");q.setFile(true);q.setResolutionScope(scope.getToken());expect(FreshnessScopeExpired.class,()->b.browse(q,Set.of()));
  }finally{upstream.stop(0);}
 }
 @Test public void ordinaryUpdatesCannotRemoveAnUnverifiedUpstreamOrAbandonStoredContent(){
  var root=nativeRepo();part(root);var populated=admin().get(root.getName());var proposed=ProxyNature.T.create();proposed.setUpstreamUrl("https://source.invalid/");populated.setNature(proposed);var converted=admin().save(populated,false);assertEquals((Object)root.getId(),(Object)converted.getId());var composite=admin().get(root.getName());composite.setNature(CompositeNature.T.create());assertThrows(IllegalArgumentException.class,()->admin().save(composite,false));
  var proxy=Repository.T.create();configure(proxy);var n=ProxyNature.T.create();n.setUpstreamUrl("https://upstream.invalid/");proxy.setNature(n);proxy=admin().save(proxy,true);var convert=admin().get(proxy.getName());convert.setNature(NativeNature.T.create());var failure=assertThrows(IllegalArgumentException.class,()->admin().save(convert,false));assertTrue(failure.getMessage().contains("verified Repository takeover"));assertTrue(admin().get(proxy.getName()).getNature() instanceof ProxyNature);
 }
 @Test public void legacyUpgradeRetainsIdsAndIsIdempotent(){
  var s=session();var nativeRepo=s.create(NativeRepository.T);configure(s,nativeRepo);var proxy=s.create(ProxyRepository.T);configure(s,proxy);proxy.setUpstreamUrl("https://source.invalid/");proxy.setCredentialReference("profile");var source=s.create(ArtifactIndexChangeSource.T);source.setCompleteInventory(true);proxy.setChangeSource(source);var composite=s.create(VirtualRepository.T);configure(s,composite);composite.getMembers().add(nativeRepo);var view=s.create(ViewRepository.T);configure(s,view);view.setBase(composite);view.getViewDependencies().add("test:view#1.0");var credentials=s.create(ProxyAuthentication.T);credentials.setRepositoryName(proxy.getName());credentials.setUsername("fixture");credentials.setPassword("not-exported");s.commit();var artifact=part(nativeRepo);
  Object nativeId=nativeRepo.getId(),proxyId=proxy.getId(),compositeId=composite.getId(),viewId=view.getId();assertTrue(admin().migrateLegacyNatures()>=4);assertEquals(0,admin().migrateLegacyNatures());var a=admin().get(nativeRepo.getName());var p=admin().get(proxy.getName());var c=admin().get(composite.getName());var v=admin().get(view.getName());assertEquals(nativeId,a.getId());assertEquals(proxyId,p.getId());assertEquals(compositeId,c.getId());assertEquals(viewId,v.getId());assertTrue(a.getNature() instanceof NativeNature);assertEquals("https://source.invalid/",((ProxyNature)p.getNature()).getUpstreamUrl());assertTrue(((ProxyNature)p.getNature()).getChangeSource().getCompleteInventory());assertEquals(nativeId,((CompositeNature)c.getNature()).getDelegates().get(0).getRepository().getId());assertEquals(compositeId,((ViewNature)v.getNature()).getBase().getId());assertEquals("local bytes",read(browser(),a.getName(),"local"));assertTrue(admin().authentication(p.getName()).getPasswordConfigured());assertFalse(p.stringify().contains("not-exported"));assertNull(((ProxyRepository)p).getUpstreamUrl());assertNull(((ViewRepository)v).getBase());assertTrue(((VirtualRepository)c).getMembers().isEmpty());
 }
 @Test public void changingProxyConfigurationRejectsAnInFlightOldFetch()throws Exception{
  var entered=new java.util.concurrent.CountDownLatch(1);var release=new java.util.concurrent.CountDownLatch(1);var upstream=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);upstream.createContext("/",exchange->{entered.countDown();try{release.await(10,java.util.concurrent.TimeUnit.SECONDS);byte[] bytes="old upstream".getBytes(StandardCharsets.UTF_8);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);}catch(InterruptedException e){Thread.currentThread().interrupt();}finally{exchange.close();}});upstream.start();var executor=java.util.concurrent.Executors.newSingleThreadExecutor();
  try{var root=Repository.T.create();configure(root);var proxy=ProxyNature.T.create();proxy.setUpstreamUrl("http://127.0.0.1:"+upstream.getAddress().getPort()+"/");root.setNature(proxy);var saved=admin().save(root,true);var future=executor.submit(()->read(browser(),saved.getName(),"late"));assertTrue(entered.await(5,java.util.concurrent.TimeUnit.SECONDS));var update=admin().get(saved.getName());((ProxyNature)update.getNature()).setUpstreamUrl("https://new-source.invalid/");admin().save(update,false);release.countDown();try{future.get(10,java.util.concurrent.TimeUnit.SECONDS);fail();}catch(java.util.concurrent.ExecutionException expected){assertTrue(expected.getCause() instanceof UnsatisfiedMaybeTunneling);assertTrue(((UnsatisfiedMaybeTunneling)expected.getCause()).getMaybe().whyUnsatisfied() instanceof ProxyFetchFailed);}assertNull(session().query().entities(EntityQueryBuilder.from(Artifact.T).where().conjunction().property("repository.name").eq(saved.getName()).property("artifactId").eq("late").close().done()).first());
  }finally{release.countDown();upstream.stop(0);executor.shutdownNow();}
 }
 @Test public void explicitNatureOverridesTheHistoricalIdentitySubtype(){
  var s=session();var old=s.create(ProxyRepository.T);configure(s,old);old.setUpstreamUrl("https://must-not-be-used.invalid/");old.setNature(s.create(NativeNature.T));s.commit();assertTrue(RepositoryNatures.get(old) instanceof NativeNature);var q=ListRepositoryPath.T.create();q.setRepositoryName(old.getName());q.setPath("test/nature/missing/1.0/missing-1.0.pom");q.setFile(true);expect(com.braintribe.gm.model.reason.essential.NotFound.class,()->browser().browse(q,Set.of()));
 }
}

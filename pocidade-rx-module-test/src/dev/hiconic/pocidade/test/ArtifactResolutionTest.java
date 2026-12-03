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
import java.util.*;import java.io.*;import java.nio.charset.StandardCharsets;import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;import hiconic.rx.access.module.api.AccessContract;import hiconic.rx.resource.model.api.StoreResourcePayload;
import com.braintribe.model.resource.*;import com.braintribe.model.resource.source.ResourceSource;import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;import dev.hiconic.pocidade.model.api.*;import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;import dev.hiconic.pocidade.processing.*;
public class ArtifactResolutionTest extends AbstractRxTest {
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private ArtifactBrowser browser(){var b=new ArtifactBrowser(this::session,()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());var c=PocidadeConfiguration.T.create();c.setStorageId("pocidade-parts");b.setConfiguration(c);return b;}
 private void allow(PersistenceGmSession s,Repository r){var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));r.getRules().add(rule);}
 private NativeRepository repo(PersistenceGmSession s){var r=s.create(NativeRepository.T);r.setName("resolver-"+UUID.randomUUID());r.setFormat(PackageFormat.maven);allow(s,r);return r;}
 private void pom(PersistenceGmSession s,StoredRepository r,String name,String version,String dependencies){
  String xml="<project><modelVersion>4.0.0</modelVersion><groupId>test.resolve</groupId><artifactId>"+name+"</artifactId><version>"+version+"</version>"+dependencies+"</project>";
  var store=StoreResourcePayload.T.create();store.setDomainId("pocidade");store.setStorageId("pocidade-parts");store.setData(Resource.createTransient(()->new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))));var stored=store.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned();if(stored.isUnsatisfied())throw new AssertionError(stored.whyUnsatisfied().stringify());
  var source=(ResourceSource)s.create(stored.get().getResourceSource().entityType());for(var p:source.entityType().getProperties())if(!Set.of("id","globalId","partition").contains(p.getName()))p.set(source,p.get(stored.get().getResourceSource()));
  var a=s.create(Artifact.T);a.setRepository(r);a.setGroupId("test.resolve");a.setArtifactId(name);a.setVersion(version);a.setState(PublicationState.published);var part=s.create(Part.T);part.setArtifact(a);part.setResolvedVersion(version);part.setType("pom");part.setSource(source);part.setSize((long)xml.length());
 }
 private static String dep(String name,String version,String scope){return "<dependency><groupId>test.resolve</groupId><artifactId>"+name+"</artifactId><version>"+version+"</version>"+(scope==null?"":"<scope>"+scope+"</scope>")+"</dependency>";}
 private ResolveArtifacts request(String repo,ResolutionMode mode,String terminal){var r=ResolveArtifacts.T.create();r.setRepositoryName(repo);r.setMode(mode);r.getTerminals().add("test.resolve:"+terminal);return r;}
 private ArtifactResolutionResult resolve(ResolveArtifacts r){var result=new ArtifactResolutionService(browser()).resolve(r,Set.of());if(result.isUnsatisfied())throw new AssertionError(result.whyUnsatisfied().stringify());return result.get();}
 private Set<String> names(ArtifactResolutionResult r){var names=new HashSet<String>();for(var a:r.getResolution().getSolutions())names.add(a.getArtifactId()+"#"+a.getVersion());return names;}
 @Test public void classpathScopeAndNoPayloads(){var s=session();var repo=repo(s);pom(s,repo,"app","1.0","<dependencies>"+dep("core","1.0",null)+dep("tests","1.0","runtime")+"</dependencies>");pom(s,repo,"core","1.0","");pom(s,repo,"tests","1.0","");s.commit();
  var r=request(repo.getName(),ResolutionMode.classpath,"app#1.0");var c=resolve(r);assertFalse(c.getResolution().hasFailed());assertTrue(names(c).contains("core#1.0"));assertFalse("compile solutions: "+names(c),names(c).contains("tests#1.0"));r.setScope(ResolutionScope.runtime);var t=resolve(r);assertTrue("runtime solutions: "+names(t),names(t).contains("tests#1.0"));for(var a:t.getResolution().getSolutions()){assertTrue(a.getParts().isEmpty());if(a.getOrigin()!=null&&a.getOrigin().getOrigin()!=null)assertNull(a.getOrigin().getOrigin().getResource());}assertNull(t.getRequest().getSessionId());
  var core=t.getResolution().getSolutions().stream().filter(a->a.getArtifactId().equals("core")).findFirst().orElseThrow();
  var via=core.getDependers().stream().filter(d->d.getDepender()!=null).findFirst().orElseThrow();
  assertEquals("app",via.getDepender().getArtifactId());assertSame(core,via.getSolution());}
 @Test public void transitiveKeepsConflictsClasspathSelectsOne(){var s=session();var repo=repo(s);pom(s,repo,"app","1.0","<dependencies>"+dep("left","1.0",null)+dep("right","1.0",null)+"</dependencies>");pom(s,repo,"left","1.0","<dependencies>"+dep("lib","1.0",null)+"</dependencies>");pom(s,repo,"right","1.0","<dependencies>"+dep("lib","2.0",null)+"</dependencies>");pom(s,repo,"lib","1.0","");pom(s,repo,"lib","2.0","");s.commit();assertTrue(names(resolve(request(repo.getName(),ResolutionMode.transitive,"app#1.0"))).containsAll(Set.of("lib#1.0","lib#2.0")));var c=resolve(request(repo.getName(),ResolutionMode.classpath,"app#1.0"));assertEquals(1,names(c).stream().filter(n->n.startsWith("lib#")).count());assertFalse(c.getResolution().getClashes().isEmpty());
  var selected=c.getResolution().getSolutions().stream().filter(a->a.getArtifactId().equals("lib")).findFirst().orElseThrow();
  assertEquals(Set.of("left","right"),selected.getDependers().stream().filter(d->d.getDepender()!=null).map(d->d.getDepender().getArtifactId()).collect(java.util.stream.Collectors.toSet()));}
 @Test public void resolvesRangesAcrossVirtualRepositories(){var s=session();var a=repo(s);var b=repo(s);pom(s,a,"lib","1.0","");pom(s,b,"lib","2.0","");var v=s.create(VirtualRepository.T);v.setName("resolve-virtual-"+UUID.randomUUID());v.setFormat(PackageFormat.maven);v.setDelegates(java.util.stream.Stream.of(a,b).map(member->{var edge=s.create(RepositoryDelegate.T);edge.setRepository(member);edge.setExclusive(false);return edge;}).toList());allow(s,v);s.commit();var r=resolve(request(v.getName(),ResolutionMode.transitive,"lib#[1,3)"));assertTrue(r.getResolution().getFailure()==null?names(r).toString():r.getResolution().getFailure().stringify(),names(r).contains("lib#2.0"));assertFalse(r.getResolution().hasFailed());}
 @Test public void forbiddenDependencyStaysAReason(){var s=session();var repo=repo(s);pom(s,repo,"app","1.0","<dependencies>"+dep("secret","1.0",null)+"</dependencies>");pom(s,repo,"secret","1.0","");var deny=s.create(RepositoryRule.T);deny.setEveryone(true);deny.setEffect(RuleEffect.deny);deny.setActions(Set.of(RepositoryAction.download));var selector=s.create(ContentSelector.T);selector.setArtifactIdPattern("secret");deny.setSelector(selector);repo.getRules().add(deny);s.commit();var r=resolve(request(repo.getName(),ResolutionMode.transitive,"app#1.0"));assertTrue(r.getResolution().hasFailed());assertFalse(names(r).contains("secret#1.0"));assertTrue(r.getResolution().getFailure().stringify().contains("Forbidden"));}
 @Test public void invalidTerminalIsReasoned(){assertTrue(new ArtifactResolutionService(browser()).resolve(request("unused",ResolutionMode.transitive,"not-coordinates"),Set.of()).isUnsatisfied());}
 @Test public void interactiveApiUsesTheSameResolverAndReleasesOnlyOnAcknowledgement()throws Exception{
  var s=session();var repo=repo(s);pom(s,repo,"interactive","1.0","");s.commit();
  var start=StartResolutionOperation.T.create();start.setRequest(request(repo.getName(),ResolutionMode.classpath,"interactive#1.0"));
  var status=start.eval(platformContract.serviceProcessing().systemEvaluator()).get();
  long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
  while(status.getState()!=ResolutionOperationState.completed&&status.getState()!=ResolutionOperationState.failed&&System.nanoTime()<deadline){
   Thread.sleep(20);var poll=GetResolutionOperation.T.create();poll.setToken(status.getToken());status=poll.eval(platformContract.serviceProcessing().systemEvaluator()).get();
  }
  assertEquals(status.getFailure()==null?"":status.getFailure().stringify(),ResolutionOperationState.completed,status.getState());
  assertFalse(status.getPhases().isEmpty());var get=GetResolutionOperationResult.T.create();get.setToken(status.getToken());
  assertTrue(names(get.eval(platformContract.serviceProcessing().systemEvaluator()).get()).contains("interactive#1.0"));
  assertTrue(get.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned().isSatisfied());
  var release=ReleaseResolutionOperation.T.create();release.setToken(status.getToken());assertTrue(release.eval(platformContract.serviceProcessing().systemEvaluator()).get());
  assertTrue(get.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned().isUnsatisfied());
 }

 @Test public void cancellationDuringAnActualProxyPomReadDoesNotPublishAResult()throws Exception{
  var entered=new java.util.concurrent.CountDownLatch(1);var release=new java.util.concurrent.CountDownLatch(1);
  var upstream=com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
  upstream.createContext("/",exchange->{try{
   if(!exchange.getRequestURI().getPath().endsWith(".pom")){exchange.sendResponseHeaders(404,-1);return;}
   entered.countDown();try{release.await(10,java.util.concurrent.TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
   byte[] bytes="<project><modelVersion>4.0.0</modelVersion><groupId>test.resolve</groupId><artifactId>slow</artifactId><version>1.0</version></project>".getBytes(java.nio.charset.StandardCharsets.UTF_8);
   UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);
  }finally{exchange.close();}});upstream.start();
  try{
   var s=session();var repo=s.create(ProxyRepository.T);repo.setName("cancel-proxy-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);repo.setUpstreamUrl("http://127.0.0.1:"+upstream.getAddress().getPort()+"/");allow(s,repo);s.commit();
   var start=StartResolutionOperation.T.create();start.setRequest(request(repo.getName(),ResolutionMode.transitive,"slow#1.0"));
   var status=start.eval(platformContract.serviceProcessing().systemEvaluator()).get();assertTrue(entered.await(5,java.util.concurrent.TimeUnit.SECONDS));
   var cancel=CancelResolutionOperation.T.create();cancel.setToken(status.getToken());assertEquals(ResolutionOperationState.cancelling,cancel.eval(platformContract.serviceProcessing().systemEvaluator()).get().getState());
   release.countDown();long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
   do{Thread.sleep(20);var poll=GetResolutionOperation.T.create();poll.setToken(status.getToken());status=poll.eval(platformContract.serviceProcessing().systemEvaluator()).get();}
   while(status.getState()==ResolutionOperationState.cancelling&&System.nanoTime()<deadline);
   assertEquals(ResolutionOperationState.cancelled,status.getState());var result=GetResolutionOperationResult.T.create();result.setToken(status.getToken());assertTrue(result.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned().isUnsatisfied());
  }finally{release.countDown();upstream.stop(0);}
 }

 @Test public void coordinateCompletionRespectsVisibilityAndIsAvailableThroughTheApi(){
  var s=session();var repo=repo(s);pom(s,repo,"visible","1.0","");pom(s,repo,"secret","1.0","");
  var deny=s.create(RepositoryRule.T);deny.setEveryone(true);deny.setEffect(RuleEffect.deny);deny.setActions(Set.of(RepositoryAction.browse));var selector=s.create(ContentSelector.T);selector.setArtifactIdPattern("secret");deny.setSelector(selector);repo.getRules().add(deny);s.commit();
  var request=CompleteArtifactCoordinates.T.create();request.setRepositoryName(repo.getName());request.setPrefix("test.resolve:");var result=browser().completeCoordinates(request,Set.of());assertEquals(List.of("test.resolve:visible#"),result.getSuggestions());assertTrue(result.getUnique());
  request.setPrefix("test.resolve:visible#");assertEquals(List.of("test.resolve:visible#1.0"),request.eval(platformContract.serviceProcessing().systemEvaluator()).get().getSuggestions());
 }

}

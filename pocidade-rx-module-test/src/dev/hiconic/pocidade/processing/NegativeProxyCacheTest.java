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

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import com.sun.net.httpserver.HttpServer;
import org.junit.Test;
import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;

public class NegativeProxyCacheTest extends AbstractRxTest {
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private ArtifactBrowser browser(){var browser=new ArtifactBrowser(this::session,()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());var configuration=PocidadeConfiguration.T.create();configuration.setStorageId("pocidade-parts");configuration.setProxyMutableTtlSeconds(60L);browser.setConfiguration(configuration);return browser;}
 private Repository proxy(PersistenceGmSession session,String url){var repository=session.create(Repository.T);repository.setName("negative-"+UUID.randomUUID());repository.setFormat(PackageFormat.maven);var nature=session.create(ProxyNature.T);nature.setUpstreamUrl(url);repository.setNature(nature);allow(session,repository);return repository;}
 private void allow(PersistenceGmSession session,Repository repository){var rule=session.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));repository.getRules().add(rule);}
 private ListRepositoryPath request(Repository repository,String path,String scope){var request=ListRepositoryPath.T.create();request.setRepositoryName(repository.getName());request.setPath(path);request.setFile(true);request.setResolutionScope(scope);return request;}
 private String scope(ArtifactBrowser browser,Repository repository){var request=OpenResolutionScope.T.create();request.setRepositoryName(repository.getName());return browser.freshness().open(request,Set.of()).getToken();}
 @Test public void negativePartsAndMetadataDoNotLeakIntoANewExplicitScope()throws Exception{
  var status=new AtomicInteger(404);var calls=new AtomicInteger();var upstream=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  upstream.createContext("/",exchange->{try{calls.incrementAndGet();if(status.get()!=200){exchange.sendResponseHeaders(status.get(),-1);return;}byte[] bytes=(exchange.getRequestURI().getPath().endsWith("maven-metadata.xml")?"<metadata><groupId>test.negative</groupId><artifactId>lib</artifactId><versioning><versions><version>1</version></versions></versioning></metadata>":"payload").getBytes(StandardCharsets.UTF_8);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);}finally{exchange.close();}});upstream.start();
  try{for(String path:List.of("test/negative/lib/1/lib-1.jar","test/negative/lib/maven-metadata.xml")){
   status.set(404);var session=session();var repository=proxy(session,"http://127.0.0.1:"+upstream.getAddress().getPort()+"/");session.commit();var browser=browser();int before=calls.get();
   assertTrue(browser.process(null,request(repository,path,null)).isUnsatisfied());assertEquals(before+1,calls.get());
   String scope=scope(browser,repository);assertTrue(browser.process(null,request(repository,path,scope)).isUnsatisfied());assertEquals(before+2,calls.get());
   assertTrue(browser.process(null,request(repository,path,scope)).isUnsatisfied());assertEquals(before+2,calls.get());
   status.set(200);var fresh=browser.process(null,request(repository,path,scope(browser,repository)));if(fresh.isUnsatisfied())fail(fresh.whyUnsatisfied().stringify());assertEquals(before+3,calls.get());
  }}finally{upstream.stop(0);}
 }
 @Test public void compositeTransportFailureIsNotAnAggregateNotFoundAndCanRecover()throws Exception{
  var firstCalls=new AtomicInteger();var secondCalls=new AtomicInteger();var status=new AtomicInteger(503);var upstream=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  upstream.createContext("/a/",exchange->{try{firstCalls.incrementAndGet();exchange.sendResponseHeaders(404,-1);}finally{exchange.close();}});
  upstream.createContext("/b/",exchange->{try{secondCalls.incrementAndGet();if(status.get()!=200){exchange.sendResponseHeaders(status.get(),-1);return;}byte[] bytes=(exchange.getRequestURI().getPath().endsWith("maven-metadata.xml")?"<metadata><groupId>test.negative</groupId><artifactId>lib</artifactId><versioning><versions><version>1</version></versions></versioning></metadata>":"recovered").getBytes(StandardCharsets.UTF_8);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);}finally{exchange.close();}});upstream.start();
  try{for(String path:List.of("test/negative/lib/1/lib-1.jar","test/negative/lib/maven-metadata.xml")){status.set(503);int aBefore=firstCalls.get(),bBefore=secondCalls.get();var session=session();String root="http://127.0.0.1:"+upstream.getAddress().getPort();var a=proxy(session,root+"/a/");var b=proxy(session,root+"/b/");var repository=session.create(Repository.T);repository.setName("mixed-"+UUID.randomUUID());repository.setFormat(PackageFormat.maven);var composite=session.create(CompositeNature.T);repository.setNature(composite);allow(session,repository);for(var member:List.of(a,b)){var edge=session.create(RepositoryDelegate.T);edge.setRepository(member);edge.setExclusive(false);composite.getDelegates().add(edge);}session.commit();var browser=browser();var request=request(repository,path,null);
   var failed=browser.process(null,request);assertTrue(failed.isUnsatisfied());assertTrue(failed.whyUnsatisfied().stringify(),failed.whyUnsatisfied() instanceof dev.hiconic.pocidade.model.reason.ProxyFetchFailed);
   status.set(200);var recovered=browser.process(null,request);if(recovered.isUnsatisfied())fail(recovered.whyUnsatisfied().stringify());assertEquals(aBefore+1,firstCalls.get());assertEquals(bBefore+2,secondCalls.get());
  }}finally{upstream.stop(0);}
 }
}

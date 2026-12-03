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
import java.net.*;import java.nio.charset.StandardCharsets;import java.util.*;import java.util.concurrent.atomic.AtomicReference;import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;import static org.junit.Assert.*;
import com.sun.net.httpserver.HttpServer;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import hiconic.rx.test.common.AbstractRxTest;import hiconic.rx.access.module.api.AccessContract;
import dev.hiconic.pocidade.model.*;import dev.hiconic.pocidade.model.api.*;import dev.hiconic.pocidade.model.configuration.*;import dev.hiconic.pocidade.processing.*;
public class ProxyAuthenticationTest extends AbstractRxTest {
 @Test public void credentialsPersistDriveUpstreamRequestsAndNeverEnterRepositoryResponses() throws Exception {
  var access=resolveExportContract(AccessContract.class);var lock=new ReentrantLock();
  var admin=new RepositoryAdministration(()->access.systemSessionFactory().newSession("pocidade"),lock);var processor=new RepositoryProcessor(admin);
  var observed=new AtomicReference<String>();var upstream=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  upstream.createContext("/repo/",exchange->{try{observed.set(exchange.getRequestHeaders().getFirst("Authorization"));var bytes="<project/>".getBytes(StandardCharsets.UTF_8);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);}finally{exchange.close();}});upstream.start();
  try {
   Repository repo=ProxyRepository.T.create();repo.setName("auth-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);((ProxyRepository)repo).setUpstreamUrl("http://127.0.0.1:"+upstream.getAddress().getPort()+"/repo/");((ProxyRepository)repo).setCredentialReference("legacy");
   var rule=RepositoryRule.T.create();rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));repo.setRules(List.of(rule));repo=admin.save(repo,true);
   assertEquals("legacy",admin.authentication(repo.getName()).getExternalProfile());
   var update=UpdateProxyAuthentication.T.create();update.setName(repo.getName());update.setExpectedRevision(repo.getRevision());update.setUsername("upstream-user");update.setPassword("private-secret");
   var status=admin.updateAuthentication(update);assertTrue(status.getPasswordConfigured());assertEquals("upstream-user",status.getUsername());assertNull(status.getExternalProfile());assertEquals(repo.getRevision()+1,status.getRepositoryRevision());
   var read=GetProxyAuthentication.T.create();read.setName(repo.getName());var evaluation=read.eval(platformContract.serviceProcessing().systemEvaluator());evaluation.setAttribute(com.braintribe.model.processing.service.api.aspect.DomainIdAspect.class,"pocidade");var response=evaluation.getReasoned();if(response.isUnsatisfied())fail(response.whyUnsatisfied().stringify());assertEquals("upstream-user",response.get().getUsername());
   assertFalse(status.stringify().contains("private-secret"));assertFalse(admin.get(repo.getName()).stringify().contains("private-secret"));assertFalse(admin.list(null,0,200).stringify().contains("private-secret"));assertNull(((ProxyNature)admin.get(repo.getName()).getNature()).getCredentialReference());
   assertTrue(processor.processReasoned(null,update).whyUnsatisfied() instanceof dev.hiconic.pocidade.model.reason.RepositoryRevisionConflict);
   var config=PocidadeConfiguration.T.create();config.setStorageId("pocidade-parts");var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true,lock,()->platformContract.serviceProcessing().systemEvaluator());browser.setConfiguration(config);
   fetch(browser,repo.getName(),"1");assertEquals(basic("upstream-user","private-secret"),observed.get());
   update.setExpectedRevision(status.getRepositoryRevision());update.setPassword(null);update.setUsername("renamed-user");status=admin.updateAuthentication(update);fetch(browser,repo.getName(),"2");assertEquals(basic("renamed-user","private-secret"),observed.get());
   update.setExpectedRevision(status.getRepositoryRevision());update.setPassword("replacement-secret"+"x".repeat(1024));status=admin.updateAuthentication(update);fetch(browser,repo.getName(),"3");assertEquals(basic("renamed-user","replacement-secret"+"x".repeat(1024)),observed.get());
   update.setExpectedRevision(status.getRepositoryRevision());update.setRemove(true);update.setPassword(null);update.setUsername(null);status=admin.updateAuthentication(update);assertFalse(status.getPasswordConfigured());assertNull(status.getUsername());fetch(browser,repo.getName(),"4");assertNull(observed.get());
   update.setExpectedRevision(status.getRepositoryRevision());update.setRemove(false);update.setUsername("new-user");assertTrue(processor.processReasoned(null,update).whyUnsatisfied() instanceof com.braintribe.gm.model.reason.essential.InvalidArgument);
   Repository disposable=ProxyRepository.T.create();disposable.setName("unused-"+UUID.randomUUID());disposable.setFormat(PackageFormat.maven);((ProxyRepository)disposable).setUpstreamUrl(RepositoryNatures.proxy(repo).getUpstreamUrl());disposable=admin.save(disposable,true);
   update.setName(disposable.getName());update.setExpectedRevision(disposable.getRevision());update.setPassword("delete-with-repository");status=admin.updateAuthentication(update);admin.delete(disposable.getName(),status.getRepositoryRevision());
   var session=access.systemSessionFactory().newSession("pocidade");assertTrue(session.query().entities(EntityQueryBuilder.from(ProxyAuthentication.T).where().property(ProxyAuthentication.repositoryName).eq(disposable.getName()).done()).list().isEmpty());
  } finally {upstream.stop(0);}
 }
 @Test public void unexpectedStorageErrorsDoNotEchoCredentials() {
  var admin=new RepositoryAdministration(()->{throw new IllegalStateException("storage failure with private-secret");},new ReentrantLock());
  var request=UpdateProxyAuthentication.T.create();request.setName("proxy");request.setUsername("user");request.setPassword("private-secret");
  var result=new RepositoryProcessor(admin).processReasoned(null,request);assertTrue(result.isUnsatisfied());assertFalse(result.whyUnsatisfied().stringify().contains("private-secret"));
 }
 private static String basic(String user,String password){return "Basic "+Base64.getEncoder().encodeToString((user+":"+password).getBytes(StandardCharsets.UTF_8));}
 private static void fetch(ArtifactBrowser browser,String repo,String version){var request=ListRepositoryPath.T.create();request.setRepositoryName(repo);request.setPath("example/auth/library/"+version+"/library-"+version+".pom");var result=browser.process(null,request);if(result.isUnsatisfied())fail(result.whyUnsatisfied().stringify());}
}

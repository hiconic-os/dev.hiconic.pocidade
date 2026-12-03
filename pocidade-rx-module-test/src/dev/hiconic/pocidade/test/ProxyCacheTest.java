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
import java.net.*;import java.nio.charset.StandardCharsets;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;import java.util.concurrent.locks.ReentrantLock;
import com.sun.net.httpserver.HttpServer;
import org.junit.Test;import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;import hiconic.rx.access.module.api.AccessContract;
import dev.hiconic.pocidade.model.*;import dev.hiconic.pocidade.model.api.*;import dev.hiconic.pocidade.model.configuration.*;import dev.hiconic.pocidade.processing.ArtifactBrowser;
public class ProxyCacheTest extends AbstractRxTest {
 @Test public void demandFetchPersistsAndDeduplicatesReleasesAndConditionallyRevalidatesMetadata()throws Exception {
  var access=resolveExportContract(AccessContract.class);var session=access.systemSessionFactory().newSession("pocidade");String group="proxy.t"+UUID.randomUUID().toString().replace("-","");String base=group.replace('.','/')+"/library/";
  var requests=new ConcurrentHashMap<String,AtomicInteger>();var version=new AtomicInteger(1);var authenticated=new AtomicBoolean(true);
  var upstream=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  upstream.createContext("/repo/",exchange->{try{
   String path=exchange.getRequestURI().getPath().substring(6);requests.computeIfAbsent(path,k->new AtomicInteger()).incrementAndGet();String auth=exchange.getRequestHeaders().getFirst("Authorization");
   if(!("Basic "+Base64.getEncoder().encodeToString("upstream-user:upstream-secret".getBytes(StandardCharsets.UTF_8))).equals(auth)){authenticated.set(false);exchange.sendResponseHeaders(401,-1);return;}
   if(path.endsWith("missing.jar")){exchange.sendResponseHeaders(404,-1);return;}
   String etag="\"v"+version.get()+"\"";exchange.getResponseHeaders().set("ETag",etag);if(etag.equals(exchange.getRequestHeaders().getFirst("If-None-Match"))){exchange.sendResponseHeaders(304,-1);return;}
   String value=path.endsWith("maven-metadata.xml")?"<metadata><groupId>"+group+"</groupId><artifactId>library</artifactId><versioning><versions><version>1.0</version><version>"+version.get()+".1</version></versions></versioning></metadata>":"<project>fixture "+path+"</project>";
   byte[] bytes=value.getBytes(StandardCharsets.UTF_8);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);
  }finally{exchange.close();}});upstream.start();
  try {
   var repo=session.create(ProxyRepository.T);repo.setName("proxy-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);repo.setUpstreamUrl("http://127.0.0.1:"+upstream.getAddress().getPort()+"/repo/");repo.setCredentialReference("local-test");
   var rule=session.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));repo.getRules().add(rule);session.commit();
   var config=PocidadeConfiguration.T.create();config.setStorageId("pocidade-parts");config.setProxyMutableTtlSeconds(0L);var credentials=ProxyCredentials.T.create();credentials.setUsername("upstream-user");credentials.setPassword("upstream-secret");config.getProxyCredentials().put("local-test",credentials);
   var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());browser.setConfiguration(config);
   var request=ListRepositoryPath.T.create();request.setRepositoryName(repo.getName());String pom=base+"1.0/library-1.0.pom";request.setPath(pom);
   var result=browser.process(null,request);if(result.isUnsatisfied())fail(result.whyUnsatisfied().stringify());var first=((RepositoryInventory)result.get()).getFile();assertTrue(first.getImmutable());assertEquals(1,requests.get(pom).get());assertEquals(4,first.getChecksums().size());
   assertTrue(browser.process(null,request).isSatisfied());assertEquals(1,requests.get(pom).get());
   request.setPath(base+"maven-metadata.xml");result=browser.process(null,request);if(result.isUnsatisfied())fail(result.whyUnsatisfied().stringify());String revision=((RepositoryInventory)result.get()).getFile().getRevision();assertFalse(((RepositoryInventory)result.get()).getFile().getImmutable());
   result=browser.process(null,request);assertTrue(result.isSatisfied());assertEquals(revision,((RepositoryInventory)result.get()).getFile().getRevision());assertEquals(2,requests.get(base+"maven-metadata.xml").get());
   version.set(2);result=browser.process(null,request);if(result.isUnsatisfied())fail(result.whyUnsatisfied().stringify());assertNotEquals(revision,((RepositoryInventory)result.get()).getFile().getRevision());
   var search=SearchArtifacts.T.create();search.setRepositoryName(repo.getName());var page=(ArtifactSearchPage)browser.browse(search,Set.of());assertEquals(List.of("1.0"),((ArtifactGroup)page.getRows().get(0)).getVersions());
   String next=base+"2.0/library-2.0.pom";
   try(var executor=Executors.newVirtualThreadPerTaskExecutor()){var futures=new ArrayList<Future<Boolean>>();for(int i=0;i<6;i++)futures.add(executor.submit(()->{var r=ListRepositoryPath.T.create();r.setRepositoryName(repo.getName());r.setPath(next);return browser.process(null,r).isSatisfied();}));for(var future:futures)assertTrue(future.get(30,TimeUnit.SECONDS));}assertEquals(1,requests.get(next).get());
   request.setPath(base+"1.0/missing.jar");assertTrue(browser.process(null,request).isUnsatisfied());
   request.setFetch(false);request.setPath(base+"3.0/library-3.0.pom");assertTrue(browser.process(null,request).isUnsatisfied());assertFalse(requests.containsKey(request.getPath()));
   assertTrue(authenticated.get());
   var constraint=session.create(CoordinateArtifactFilter.T);constraint.setGroupIdPattern(java.util.regex.Pattern.quote(group));constraint.setVersionRange("[1.0,2.0)");repo.setContentFilter(constraint);session.commit();
   request.setFetch(true);request.setPath(base+"4.0/library-4.0.pom");assertTrue(browser.process(null,request).isUnsatisfied());assertFalse(requests.containsKey(request.getPath()));
   request.setPath(next);assertTrue(browser.process(null,request).isUnsatisfied());assertEquals(1,requests.get(next).get());
   repo.setContentFilter(null);session.commit();request.setPath(base+"3.0/library-3.0.pom");
   credentials.setPassword("wrong");request.setFetch(true);result=browser.process(null,request);assertTrue(result.isUnsatisfied());assertTrue(result.whyUnsatisfied() instanceof dev.hiconic.pocidade.model.reason.ProxyFetchFailed);assertFalse(result.whyUnsatisfied().stringify().contains("upstream-secret"));
  }finally{upstream.stop(0);}
 }
 @Test public void rejectsIncorrectUpstreamChecksumBeforeStoringAndAcceptsCorrectRetry()throws Exception {
  var access=resolveExportContract(AccessContract.class);var session=access.systemSessionFactory().newSession("pocidade");var wrong=new AtomicBoolean(true);byte[] bytes="verified upstream payload".getBytes(StandardCharsets.UTF_8);String hash=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
  var upstream=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);upstream.createContext("/",exchange->{try{exchange.getResponseHeaders().set("X-Checksum-Sha256",wrong.get()?"0".repeat(64):hash);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);}finally{exchange.close();}});upstream.start();
  try{var repo=session.create(ProxyRepository.T);repo.setName("checksum-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);repo.setUpstreamUrl("http://127.0.0.1:"+upstream.getAddress().getPort()+"/");var rule=session.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));repo.getRules().add(rule);session.commit();
   var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());browser.setConfiguration(PocidadeConfiguration.T.create());var request=ListRepositoryPath.T.create();request.setRepositoryName(repo.getName());request.setPath("test/checksum/lib/1.0/lib-1.0.pom");var rejected=browser.process(null,request);assertTrue(rejected.isUnsatisfied());assertTrue(rejected.whyUnsatisfied() instanceof dev.hiconic.pocidade.model.reason.UpstreamChecksumMismatch);
   var lookup=access.systemSessionFactory().newSession("pocidade");assertTrue(lookup.query().entities(com.braintribe.model.processing.query.fluent.EntityQueryBuilder.from(Artifact.T).where().property("repository.name").eq(repo.getName()).done()).list().isEmpty());
   wrong.set(false);var accepted=browser.process(null,request);if(accepted.isUnsatisfied())fail(accepted.whyUnsatisfied().stringify());assertEquals(hash,((RepositoryInventory)accepted.get()).getFile().getChecksums().get("sha256"));
  }finally{upstream.stop(0);}
 }

}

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
import org.junit.Test;
import java.util.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.atomic.AtomicReference;
import com.sun.net.httpserver.HttpServer;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.reason.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;
public class UpstreamChecksumTest extends AbstractRxTest {
 private static final String PATH="test/verify/lib/1.0/lib-1.0.jar";
 private static final byte[] BYTES="independently checked upstream bytes".getBytes(StandardCharsets.UTF_8);
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private static String hash(String algorithm){try{return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(BYTES));}catch(Exception e){throw new AssertionError(e);}}
 private final class Fixture implements AutoCloseable{
  final HttpServer server;final AtomicReference<String> mode=new AtomicReference<>("md5");final Map<String,Integer> calls=new ConcurrentHashMap<>();final Repository repo;final ArtifactBrowser browser;final PocidadeConfiguration config=PocidadeConfiguration.T.create();
  Fixture()throws Exception{server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/",exchange->{String path=exchange.getRequestURI().getPath().substring(1);calls.merge(path,1,Integer::sum);try{String active=mode.get();byte[] body;
   if(path.equals(PATH)){body=BYTES;if(active.equals("header"))exchange.getResponseHeaders().set("X-Checksum-Sha256",hash("SHA-256"));}
   else if(active.equals("header")){exchange.sendResponseHeaders(403,-1);return;}
   else if(active.equals("none")||active.equals("sha1")&&path.endsWith(".md5")){exchange.sendResponseHeaders(404,-1);return;}
   else if(active.equals("auth")){exchange.sendResponseHeaders(401,-1);return;}
   else if(active.equals("wrong"))body="0".repeat(32).getBytes(StandardCharsets.US_ASCII);
   else if(active.equals("html"))body="<html>Not a checksum</html>".getBytes(StandardCharsets.US_ASCII);
   else if(active.equals("large"))body="x".repeat(10000).getBytes(StandardCharsets.US_ASCII);
   else if(path.endsWith(".sha1"))body=("lib-1.0.jar "+hash("SHA-1")+"\n").getBytes(StandardCharsets.US_ASCII);
   else if(path.endsWith(".md5"))body=(hash("MD5")+"  lib-1.0.jar\n").getBytes(StandardCharsets.US_ASCII);
   else{exchange.sendResponseHeaders(404,-1);return;}
   exchange.sendResponseHeaders(200,body.length);exchange.getResponseBody().write(body);
  }finally{exchange.close();}});server.start();var s=session();repo=s.create(Repository.T);repo.setName("verified-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);var nature=s.create(ProxyNature.T);nature.setUpstreamUrl("http://127.0.0.1:"+server.getAddress().getPort()+"/");repo.setNature(nature);var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.download,RepositoryAction.browse));repo.getRules().add(rule);s.commit();browser=new ArtifactBrowser(UpstreamChecksumTest.this::session,()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());browser.setConfiguration(config);}
  com.braintribe.gm.model.reason.Maybe<?> read(String path,boolean verify){var q=ListRepositoryPath.T.create();q.setRepositoryName(repo.getName());q.setPath(path);q.setFile(true);q.setVerifyChecksum(verify);return browser.process(null,q);}
  Part stored(){return StoredParts.find(session(),repo,PATH,MavenPath.parse(PATH));}
  int count(String path){return calls.getOrDefault(path,0);}
  public void close(){server.stop(0);browser.closeSync();}
 }
 private Object syncRead(Fixture f,Map<String,String> assertions){var q=ListRepositoryPath.T.create();q.setRepositoryName(f.repo.getName());q.setPath(PATH);q.setFile(true);q.setVerifyChecksum(true);return f.browser.browseSync(q,Set.of(),assertions);}
 @Test public void inventorySha256VerifiesDownloadWithoutAnySidecar()throws Exception{try(var f=new Fixture()){f.mode.set("none");syncRead(f,Map.of(PATH+".sha256",hash("SHA-256")));assertEquals(1,f.calls.size());assertEquals("sha256",f.stored().getVerifiedChecksumAlgorithm());assertTrue(UpstreamChecksums.verified(f.stored()));syncRead(f,Map.of(PATH+".sha256",hash("SHA-256")));assertEquals(1,f.count(PATH));}}
 @Test public void wrongInventoryHashStoresNothingAndDoesNotFallBack()throws Exception{try(var f=new Fixture()){var error=assertThrows(com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling.class,()->syncRead(f,Map.of(PATH+".sha256","0".repeat(64))));assertTrue(error.getMaybe().whyUnsatisfied() instanceof UpstreamChecksumMismatch);assertNull(f.stored());assertEquals(1,f.calls.size());}}
 @Test public void verifiedCacheMustStillMatchNewInventoryAssertion()throws Exception{try(var f=new Fixture()){assertTrue(f.read(PATH,true).isSatisfied());var error=assertThrows(com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling.class,()->syncRead(f,Map.of(PATH+".sha256","0".repeat(64))));assertTrue(error.getMaybe().whyUnsatisfied() instanceof UpstreamChecksumMismatch);assertEquals(1,f.count(PATH));}}
 @Test public void headerAvoidsEverySidecarAndVerifiedCacheAvoidsNetwork()throws Exception{try(var f=new Fixture()){f.mode.set("header");var r=f.read(PATH,true);if(r.isUnsatisfied())fail(r.whyUnsatisfied().stringify());assertEquals(1,f.calls.size());assertTrue(UpstreamChecksums.verified(f.stored()));assertEquals("sha256",f.stored().getVerifiedChecksumAlgorithm());assertTrue(f.read(PATH,true).isSatisfied());assertEquals(1,f.count(PATH));}}
 @Test public void firstAvailableChecksumStopsFurtherRequests()throws Exception{try(var f=new Fixture()){assertTrue(f.read(PATH,true).isSatisfied());assertEquals(1,f.count(PATH+".md5"));assertEquals(0,f.count(PATH+".sha1"));assertEquals("md5",f.stored().getVerifiedChecksumAlgorithm());}}
 @Test public void missingMd5FallsBackToSha1AndAcceptsMcFilenameDigestForm()throws Exception{try(var f=new Fixture()){f.mode.set("sha1");assertTrue(f.read(PATH,true).isSatisfied());assertEquals(1,f.count(PATH+".md5"));assertEquals(1,f.count(PATH+".sha1"));assertEquals(0,f.count(PATH+".sha256"));assertEquals("sha1",f.stored().getVerifiedChecksumAlgorithm());}}
 @Test public void wrongChecksumStoresNothingAndCorrectRetrySucceeds()throws Exception{try(var f=new Fixture()){f.mode.set("wrong");var failed=f.read(PATH,true);assertTrue(failed.whyUnsatisfied() instanceof UpstreamChecksumMismatch);assertNull(f.stored());assertEquals(0,f.count(PATH+".sha1"));f.mode.set("md5");assertTrue(f.read(PATH,true).isSatisfied());assertNotNull(f.stored().getChecksumVerifiedAt());}}
 @Test public void absentChecksumsNeverStoreUnverifiedContent()throws Exception{try(var f=new Fixture()){f.mode.set("none");assertTrue(f.read(PATH,true).whyUnsatisfied() instanceof UpstreamChecksumUnavailable);assertNull(f.stored());for(String a:UpstreamChecksums.ALGORITHMS)assertEquals(1,f.count(PATH+"."+a));}}
 @Test public void malformedAndOversizedAssertionsDoNotDowngradeToOtherAlgorithms()throws Exception{for(String mode:List.of("html","large"))try(var f=new Fixture()){f.mode.set(mode);assertTrue(f.read(PATH,true).whyUnsatisfied() instanceof UpstreamChecksumInvalid);assertNull(f.stored());assertEquals(0,f.count(PATH+".sha1"));}}
 @Test public void authorizationFailureIsNotMistakenForMissingChecksum()throws Exception{try(var f=new Fixture()){f.mode.set("auth");var failure=f.read(PATH,true).whyUnsatisfied();assertTrue(failure instanceof ProxyFetchFailed);assertEquals(Integer.valueOf(401),((ProxyFetchFailed)failure).getUpstreamStatus());assertNull(f.stored());assertEquals(0,f.count(PATH+".sha1"));}}
 @Test public void checksumAssertionsDoNotRecursivelyLoadMoreChecksums()throws Exception{try(var f=new Fixture()){assertTrue(f.read(PATH+".sha1",true).isSatisfied());assertEquals(1,f.count(PATH));assertEquals(1,f.count(PATH+".md5"));assertEquals(0,f.count(PATH+".sha1"));assertNull(StoredParts.find(session(),f.repo,PATH+".sha1",MavenPath.parse(PATH+".sha1")));}}
 @Test public void legacyCacheIsReverifiedWhenTheCallerRequiresIt()throws Exception{try(var f=new Fixture()){f.mode.set("header");assertTrue(f.read(PATH,true).isSatisfied());var s=session();var old=StoredParts.find(s,f.repo,PATH,MavenPath.parse(PATH));old.setVerifiedChecksumAlgorithm(null);old.setVerifiedChecksum(null);old.setChecksumVerifiedAt(null);s.commit();assertTrue(f.read(PATH,false).isSatisfied());assertEquals(1,f.count(PATH));assertTrue(f.read(PATH,true).isSatisfied());assertEquals(2,f.count(PATH));assertTrue(UpstreamChecksums.verified(f.stored()));}}
 @Test public void payloadAndChecksumRedirectsNeverForwardSourceCredentials()throws Exception{
  try(var f=new Fixture()){var leaked=new java.util.concurrent.atomic.AtomicBoolean();var target=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);target.createContext("/",exchange->{try{if(exchange.getRequestHeaders().getFirst("Authorization")!=null)leaked.set(true);byte[] body=exchange.getRequestURI().getPath().equals("/payload")?BYTES:hash("MD5").getBytes(StandardCharsets.US_ASCII);exchange.sendResponseHeaders(200,body.length);exchange.getResponseBody().write(body);}finally{exchange.close();}});target.start();
   try{var sourceAuth=new java.util.concurrent.atomic.AtomicInteger();f.server.removeContext("/");f.server.createContext("/",exchange->{try{if(exchange.getRequestHeaders().getFirst("Authorization")!=null)sourceAuth.incrementAndGet();String tail=exchange.getRequestURI().getPath().endsWith(".md5")?"checksum":"payload";exchange.getResponseHeaders().set("Location","http://127.0.0.1:"+target.getAddress().getPort()+"/"+tail);exchange.sendResponseHeaders(302,-1);}finally{exchange.close();}});
    var credentials=dev.hiconic.pocidade.model.configuration.ProxyCredentials.T.create();credentials.setUsername("fixture-user");credentials.setPassword("fixture-password");f.config.getProxyCredentials().put("fixture",credentials);var s=session();Repository repo=s.query().entities(com.braintribe.model.processing.query.fluent.EntityQueryBuilder.from(Repository.T).where().property("name").eq(f.repo.getName()).done()).first();RepositoryNatures.proxy(repo).setCredentialReference("fixture");s.commit();f.browser.setConfiguration(f.config);
    var result=f.read(PATH,true);if(result.isUnsatisfied())fail(result.whyUnsatisfied().stringify());assertEquals(2,sourceAuth.get());assertFalse(leaked.get());assertEquals("md5",f.stored().getVerifiedChecksumAlgorithm());
   }finally{target.stop(0);}
  }
 }
 @Test public void checksumHeaderOnRedirectAvoidsAllSidecarRequests()throws Exception{
  try(var f=new Fixture()){var target=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);target.createContext("/",exchange->{try{exchange.sendResponseHeaders(200,BYTES.length);exchange.getResponseBody().write(BYTES);}finally{exchange.close();}});target.start();var checksums=new java.util.concurrent.atomic.AtomicInteger();
   try{f.server.removeContext("/");f.server.createContext("/",exchange->{try{if(!exchange.getRequestURI().getPath().substring(1).equals(PATH))checksums.incrementAndGet();exchange.getResponseHeaders().set("X-Checksum-Sha256",hash("SHA-256"));exchange.getResponseHeaders().set("Location","http://127.0.0.1:"+target.getAddress().getPort()+"/payload");exchange.sendResponseHeaders(302,-1);}finally{exchange.close();}});assertTrue(f.read(PATH,true).isSatisfied());assertEquals(0,checksums.get());assertEquals("sha256",f.stored().getVerifiedChecksumAlgorithm());}finally{target.stop(0);}
  }
 }

}

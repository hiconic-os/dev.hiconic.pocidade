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
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;
import com.sun.net.httpserver.HttpServer;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.resource.Resource;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.reason.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;
public class RepositoryPublishingTest extends AbstractRxTest {
 private final ReentrantLock lock=new ReentrantLock();
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private ArtifactBrowser browser(PocidadeConfiguration config){var b=new ArtifactBrowser(this::session,()->true,lock,()->platformContract.serviceProcessing().systemEvaluator());b.setConfiguration(config);return b;}
 private ArtifactBrowser browser(){return browser(PocidadeConfiguration.T.create());}
 private Repository repo(String upstream,boolean publish){var s=session();var r=s.create(Repository.T);r.setName("publish-"+UUID.randomUUID());r.setFormat(PackageFormat.maven);if(upstream==null)r.setNature(s.create(NativeNature.T));else{var n=s.create(ProxyNature.T);n.setUpstreamUrl(upstream);r.setNature(n);}var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(publish?Set.of(RepositoryAction.browse,RepositoryAction.download,RepositoryAction.publish):Set.of(RepositoryAction.browse,RepositoryAction.download));r.getRules().add(rule);s.commit();return r;}
 private PublishRepositoryPart request(Repository repo,String path,String value){var q=PublishRepositoryPart.T.create();q.setRepositoryName(repo.getName());q.setPath(path);q.setData(Resource.createTransient(()->new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8))));return q;}
 private PublicationResult put(ArtifactBrowser b,Repository r,String path,String value)throws Exception{return b.publish(request(r,path,value),Set.of());}
 private String get(ArtifactBrowser b,Repository r,String path,boolean fetch)throws Exception{var q=DownloadRepositoryFile.T.create();q.setRepositoryName(r.getName());q.setPath(path);q.setFile(true);q.setFetch(fetch);try(var input=((Resource)b.browse(q,Set.of())).openStream()){return new String(input.readAllBytes(),StandardCharsets.UTF_8);}}
 private String refresh(ArtifactBrowser b,Repository r,String path)throws Exception{var q=ListRepositoryPath.T.create();q.setRepositoryName(r.getName());q.setPath(path);q.setFile(true);q.setRefreshMetadata(true);b.browse(q,Set.of());return get(b,r,path,false);}
 private String versions(String... values){var xml=new StringBuilder("<metadata><groupId>dev.publish</groupId><artifactId>lib</artifactId><versioning><versions>");for(var v:values)xml.append("<version>").append(v).append("</version>");return xml.append("</versions></versioning></metadata>").toString();}
 @Test public void structuredPublicationIsIdempotentAndImmutableAndSynthesizesMetadata()throws Exception{
  var r=repo(null,true);var b=browser();var q=request(r,"dev/publish/lib/1.0/lib-1.0.pom","<project/>");var address=ConventionalRepositoryPartAddress.T.create();var a=ArtifactCoordinates.T.create();a.setGroupId("dev.publish");a.setArtifactId("lib");a.setVersion("1.0");address.setArtifact(a);address.setType("pom");q.setPath(null);q.setPart(address);assertTrue(b.publish(q,Set.of()).getCreated());assertTrue(b.publish(q,Set.of()).getUnchanged());
  var conflict=assertThrows(UnsatisfiedMaybeTunneling.class,()->put(b,r,"dev/publish/lib/1.0/lib-1.0.pom","different"));assertTrue(conflict.getMaybe().whyUnsatisfied() instanceof PublicationConflict);assertEquals("<project/>",get(b,r,"dev/publish/lib/1.0/lib-1.0.pom",false));assertTrue(get(b,r,"dev/publish/lib/maven-metadata.xml",false).contains("<version>1.0</version>"));
  var stored=StoredParts.find(session(),r,"dev/publish/lib/1.0/lib-1.0.pom",MavenPath.parse("dev/publish/lib/1.0/lib-1.0.pom"));assertEquals(ContentOrigin.local,stored.getOrigin());assertTrue(stored.getArtifact().getLocallyPublished());
 }
 @Test public void missingPublishPermissionRejectsBeforeReadingPayload()throws Exception{
  var r=repo(null,false);var b=browser();var opened=new AtomicBoolean();var q=request(r,"dev/publish/lib/1.0/lib-1.0.pom","unused");q.setData(Resource.createTransient(()->{opened.set(true);throw new IOException("Must not read");}));var denied=assertThrows(UnsatisfiedMaybeTunneling.class,()->b.publish(q,Set.of()));assertTrue(denied.getMaybe().whyUnsatisfied() instanceof com.braintribe.gm.model.security.reason.Forbidden);assertFalse(opened.get());
 }
 @Test public void boundedUploadsAndChecksumsCannotLeaveContentBehind()throws Exception{
  var r=repo(null,true);var c=PocidadeConfiguration.T.create();c.setMaxPublishPartBytes(4L);var b=browser(c);var tooLarge=assertThrows(UnsatisfiedMaybeTunneling.class,()->put(b,r,"dev/publish/lib/1.0/lib-1.0.pom","too long"));assertTrue(tooLarge.getMaybe().whyUnsatisfied() instanceof PublicationTooLarge);
  var q=request(r,"dev/publish/lib/1.0/lib-1.0.pom","test");q.getExpectedChecksums().put("sha256","bad");assertThrows(IllegalArgumentException.class,()->b.publish(q,Set.of()));assertNull(StoredParts.find(session(),r,q.getPath(),MavenPath.parse(q.getPath())));
 }
 @Test public void proxyMetadataKeepsLocalVersionsAndRemovesStaleUpstreamVersions()throws Exception{
  var v=new AtomicReference<>(versions("1.0","2.0"));var missing=new AtomicBoolean();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/",exchange->{try{if(missing.get()){exchange.sendResponseHeaders(404,-1);return;}byte[] bytes=v.get().getBytes(StandardCharsets.UTF_8);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);}finally{exchange.close();}});server.start();
  try{var r=repo("http://127.0.0.1:"+server.getAddress().getPort()+"/",true);var b=browser();put(b,r,"dev/publish/lib/9.0/lib-9.0.pom","<project/>");put(b,r,"dev/publish/lib/maven-metadata.xml",versions("8.0"));String first=get(b,r,"dev/publish/lib/maven-metadata.xml",true);for(var version:List.of("1.0","2.0","8.0","9.0"))assertTrue(first.contains("<version>"+version+"</version>"));
   v.set(versions("3.0"));assertTrue("Ordinary reads keep the current upstream contribution within its window",get(b,r,"dev/publish/lib/maven-metadata.xml",true).contains("<version>1.0</version>"));String next=refresh(b,r,"dev/publish/lib/maven-metadata.xml");assertFalse(next.contains("<version>1.0</version>"));assertTrue(next.contains("<version>3.0</version>"));assertTrue(next.contains("<version>8.0</version>"));assertTrue(next.contains("<version>9.0</version>"));
   put(b,r,"dev/publish/lib/maven-metadata.xml",versions("10.0"));String changed=get(b,r,"dev/publish/lib/maven-metadata.xml",false);assertTrue(changed.contains("<version>3.0</version>"));assertTrue(changed.contains("<version>10.0</version>"));assertFalse(changed.contains("<version>8.0</version>"));
   missing.set(true);String local=refresh(b,r,"dev/publish/lib/maven-metadata.xml");assertTrue(local.contains("<version>10.0</version>"));assertFalse(local.contains("<version>3.0</version>"));
  }finally{server.stop(0);}
 }
 @Test public void validatesSidecarsAndKeepsMetadataSidecarsConsistentWithMergedBytes()throws Exception{
  var r=repo(null,true);var b=browser();String path="dev/publish/lib/1.0/lib-1.0.pom",body="<project/>";var result=put(b,r,path,body);put(b,r,path+".sha1",result.getChecksums().get("sha1"));assertThrows(IllegalArgumentException.class,()->put(b,r,path+".md5","0".repeat(32)));
  String xml=versions("1.0");put(b,r,"dev/publish/lib/maven-metadata.xml",xml);String raw=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(xml.getBytes(StandardCharsets.UTF_8)));put(b,r,"dev/publish/lib/maven-metadata.xml.sha1",raw);
  String merged=get(b,r,"dev/publish/lib/maven-metadata.xml",false);String hash=get(b,r,"dev/publish/lib/maven-metadata.xml.sha1",false);assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(merged.getBytes(StandardCharsets.UTF_8)))+"\n",hash);
 }
 @Test public void locallyPublishedSnapshotAndPluginMappingsWinAgainstUpstream()throws Exception{
  var bytes=new AtomicReference<>("");var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/",exchange->{try{byte[] data=bytes.get().getBytes(StandardCharsets.UTF_8);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,data);exchange.getResponseBody().write(data);}finally{exchange.close();}});server.start();
  try{var r=repo("http://127.0.0.1:"+server.getAddress().getPort()+"/",true);var b=browser();String plugins="<metadata><plugins><plugin><prefix>tool</prefix><artifactId>local</artifactId></plugin></plugins></metadata>";put(b,r,"dev/publish/maven-metadata.xml",plugins);bytes.set(plugins.replace("local","remote"));String merged=get(b,r,"dev/publish/maven-metadata.xml",true);assertTrue(merged.contains("<artifactId>local</artifactId>"));assertFalse(merged.contains("<artifactId>remote</artifactId>"));
   String snapshot="<metadata><groupId>dev.publish</groupId><artifactId>lib</artifactId><version>1.0-SNAPSHOT</version><versioning><snapshotVersions><snapshotVersion><extension>jar</extension><value>1.0-20261120.120000-1</value></snapshotVersion></snapshotVersions></versioning></metadata>";put(b,r,"dev/publish/lib/1.0-SNAPSHOT/maven-metadata.xml",snapshot);bytes.set(snapshot.replace("120000-1","130000-2"));merged=get(b,r,"dev/publish/lib/1.0-SNAPSHOT/maven-metadata.xml",true);assertTrue(merged.contains("120000-1"));assertFalse(merged.contains("130000-2"));
  }finally{server.stop(0);}
 }
 @Test public void nativeToProxyClaimsExistingArtifactsWithoutChangingIdentity()throws Exception{
  var r=repo(null,true);var b=browser();put(b,r,"dev/publish/lib/1.0/lib-1.0.pom","<project/>");var admin=new RepositoryAdministration(this::session,lock);var existing=admin.get(r.getName());var nature=ProxyNature.T.create();nature.setUpstreamUrl("https://unused.invalid/");existing.setNature(nature);var updated=admin.save(existing,false);assertEquals((Object)r.getId(),(Object)updated.getId());assertEquals("<project/>",get(b,r,"dev/publish/lib/1.0/lib-1.0.pom",false));assertTrue(get(b,r,"dev/publish/lib/maven-metadata.xml",false).contains("<version>1.0</version>"));
 }
 @Test public void publicationIsJournaledAndNamedFilesRetainTheirStructuredAddress()throws Exception{
  var r=repo(null,true);var b=browser();var head=GetRepositoryChanges.T.create();head.setRepositoryName(r.getName());head.setStartAtHead(true);head.setRefresh(false);String cursor=b.freshness().changes(head,Set.of()).getNextCursor();
  var q=request(r,"unused","license text");var address=NamedRepositoryPartAddress.T.create();var a=ArtifactCoordinates.T.create();a.setGroupId("dev.publish");a.setArtifactId("lib");a.setVersion("1.0");address.setArtifact(a);address.setFileName("LICENSE.txt");q.setPart(address);q.setPath(null);assertEquals("dev/publish/lib/1.0/LICENSE.txt",b.publish(q,Set.of()).getPath());assertEquals("license text",get(b,r,"dev/publish/lib/1.0/LICENSE.txt",false));
  var changes=GetRepositoryChanges.T.create();changes.setRepositoryName(r.getName());changes.setCursor(cursor);changes.setRefresh(false);assertTrue(b.freshness().changes(changes,Set.of()).getChanges().stream().anyMatch(c->"lib".equals(c.getArtifact().getArtifactId()) && "1.0".equals(c.getArtifact().getVersion())));
 }
 @Test public void missingUpstreamMetadataStillAllowsLocallyPublishedPomsWithoutManualMetadata()throws Exception{
  var missing=new AtomicBoolean();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/",exchange->{try{if(missing.get()){exchange.sendResponseHeaders(404,-1);return;}byte[] bytes=versions("1.0").getBytes(StandardCharsets.UTF_8);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);}finally{exchange.close();}});server.start();
  try{var r=repo("http://127.0.0.1:"+server.getAddress().getPort()+"/",true);var b=browser();assertTrue(get(b,r,"dev/publish/lib/maven-metadata.xml",true).contains("<version>1.0</version>"));put(b,r,"dev/publish/lib/9.0/lib-9.0.pom","<project/>");missing.set(true);String xml=refresh(b,r,"dev/publish/lib/maven-metadata.xml");assertTrue(xml.contains("<version>9.0</version>"));assertFalse(xml.contains("<version>1.0</version>"));}finally{server.stop(0);}
 }
 @Test public void lateUpstreamFetchCannotOverwriteConcurrentPublication()throws Exception{
  var entered=new java.util.concurrent.CountDownLatch(1);var release=new java.util.concurrent.CountDownLatch(1);var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/",exchange->{try{entered.countDown();release.await(10,java.util.concurrent.TimeUnit.SECONDS);byte[] bytes="remote".getBytes(StandardCharsets.UTF_8);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);}catch(InterruptedException e){Thread.currentThread().interrupt();}finally{exchange.close();}});server.start();var executor=java.util.concurrent.Executors.newSingleThreadExecutor();
  try{var r=repo("http://127.0.0.1:"+server.getAddress().getPort()+"/",true);var b=browser();String path="dev/publish/lib/1.0/lib-1.0.pom";var pending=executor.submit(()->get(b,r,path,true));assertTrue(entered.await(5,java.util.concurrent.TimeUnit.SECONDS));put(b,r,path,"local");release.countDown();assertEquals("local",pending.get(10,java.util.concurrent.TimeUnit.SECONDS));assertEquals("local",get(b,r,path,false));}finally{release.countDown();server.stop(0);executor.shutdownNow();}
 }

 @Test public void checksumFilesAreVirtualAndAssertionsBeforeContentSurviveNewBrowser()throws Exception {
  var r=repo(null,true);var b=browser();String path="dev/publish/lib/1.0/LICENSE.txt",body="license";
  String digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8)));
  put(b,r,path+".sha256",digest);
  assertNull(StoredParts.find(session(),r,path+".sha256",MavenPath.parse(path+".sha256")));
  var next=browser();assertThrows(UnsatisfiedMaybeTunneling.class,()->put(next,r,path,"wrong"));put(next,r,path,body);
  assertEquals(digest+"\n",get(next,r,path+".sha256",false));
  var query=ListRepositoryPath.T.create();query.setRepositoryName(r.getName());query.setFetch(false);query.setPath("dev/publish/lib/1.0/");
  var entries=((RepositoryInventory)next.browse(query,Set.of())).getEntries();
  assertTrue(entries.stream().noneMatch(e->e instanceof InventoryChecksum));query.setIncludeChecksums(true);entries=((RepositoryInventory)next.browse(query,Set.of())).getEntries();
  var hashes=entries.stream().filter(e->e instanceof InventoryChecksum).map(e->(InventoryChecksum)e).toList();assertEquals(4,hashes.size());
  assertTrue(hashes.stream().allMatch(e->e.getBasePath().equals(path)&&e.getGenerated()&&e.getValue()!=null));
  var exact=hashes.stream().filter(e->e.getAlgorithm().equals("sha256")).findFirst().orElseThrow();var download=DownloadArtifactPart.T.create();download.setPart(exact.getPart());download.setExpectedRevision(exact.getRevision());var resource=(Resource)next.partAction(download,Set.of()).get();try(var in=resource.openStream()){assertEquals(digest+"\n",new String(in.readAllBytes(),StandardCharsets.US_ASCII));}
  assertThrows(UnsatisfiedMaybeTunneling.class,()->get(next,r,path+".sha256.sha1",false));
  assertTrue(session().query().entities(EntityQueryBuilder.from(PendingChecksum.T).where().property("repository.id").eq(r.getId()).done()).list().isEmpty());
 }

 @Test public void malformedOrUnsafeMetadataCannotReplaceAValidPublication()throws Exception{
  var r=repo(null,true);var b=browser();String path="dev/publish/lib/maven-metadata.xml";put(b,r,path,versions("1.0"));
  for(String bad:List.of("<metadata>",versions("../escape"),"<!DOCTYPE metadata [<!ENTITY x SYSTEM 'file:///etc/hostname'>]><metadata>&x;</metadata>"))assertThrows(IllegalArgumentException.class,()->put(b,r,path,bad));
  assertTrue(get(b,r,path,false).contains("<version>1.0</version>"));
 }

 @Test public void rangesStreamPhysicalBlobsAndGeneratedMetadataAndChecksums()throws Exception{
  var repository=repo(null,true);var b=browser();String path="dev/publish/lib/1.0/lib-1.0.jar",body="0123456789";put(b,repository,path,body);
  var query=DownloadRepositoryFile.T.create();query.setRepositoryName(repository.getName());query.setPath(path);query.setFile(true);query.setFetch(false);query.setRangeStart(2L);query.setRangeEnd(5L);var physical=(Resource)b.browse(query,Set.of());assertEquals(Long.valueOf(4),physical.getFileSize());try(var in=physical.openStream()){assertEquals("2345",new String(in.readAllBytes(),StandardCharsets.UTF_8));}
  query.setRangeStart(null);query.setRangeEnd(2L);try(var in=((Resource)b.browse(query,Set.of())).openStream()){assertEquals("012",new String(in.readAllBytes(),StandardCharsets.UTF_8));}
  query.setPath(path+".sha256");query.setRangeStart(0L);query.setRangeEnd(7L);String checksum=java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8)));var hash=(Resource)b.browse(query,Set.of());assertEquals(Long.valueOf(8),hash.getFileSize());try(var in=hash.openStream()){assertEquals(checksum.substring(0,8),new String(in.readAllBytes(),StandardCharsets.US_ASCII));}
  String metadataPath="dev/publish/lib/maven-metadata.xml",metadata=get(b,repository,metadataPath,false);query.setPath(metadataPath);query.setRangeStart(3L);query.setRangeEnd(12L);try(var in=((Resource)b.browse(query,Set.of())).openStream()){assertEquals(metadata.substring(3,13),new String(in.readAllBytes(),StandardCharsets.UTF_8));}
  query.setPath(path);query.setRangeStart(20L);query.setRangeEnd(30L);var failure=assertThrows(UnsatisfiedMaybeTunneling.class,()->b.browse(query,Set.of()));assertTrue(failure.getMaybe().whyUnsatisfied() instanceof com.braintribe.gm.model.reason.essential.InvalidArgument);
 }
}

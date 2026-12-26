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
import java.util.*;import java.io.*;import java.nio.charset.StandardCharsets;import java.security.MessageDigest;import java.util.concurrent.locks.ReentrantLock;
import java.net.*;import java.util.concurrent.atomic.AtomicInteger;import com.sun.net.httpserver.HttpServer;
import org.junit.Test;import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;import hiconic.rx.access.module.api.AccessContract;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;import com.braintribe.model.resource.Resource;import com.braintribe.model.resource.source.ResourceSource;
import hiconic.rx.resource.model.api.StoreResourcePayload;
import dev.hiconic.pocidade.model.*;import dev.hiconic.pocidade.model.api.*;import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;import dev.hiconic.pocidade.processing.ArtifactBrowser;
public class MetadataProjectionTest extends AbstractRxTest {
 private static final String PATH="dev/merge/lib/maven-metadata.xml";
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private ArtifactBrowser browser(){var browser=new ArtifactBrowser(this::session,()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());var config=PocidadeConfiguration.T.create();config.setStorageId("pocidade-parts");browser.setConfiguration(config);return browser;}
 @Test public void importedGithubDottedArtifactMetadataIsProjectedCorrectlyWithoutChangingVerifiedBytes()throws Exception{
  var s=session();var owner=nativeRepo(s,"github-import");String path="dev/merge/lib.api/maven-metadata.xml",raw="<metadata><groupId>dev.merge.lib</groupId><artifactId>api</artifactId><versioning><versions><version>1.0</version></versions></versioning></metadata>";var part=metadata(s,owner,"dev.merge","lib.api",null,raw);part.setOrigin(ContentOrigin.upstream);part.setOriginUrl("https://maven.pkg.github.com/hiconic-os/maven-repo-dev/"+path);s.commit();var browser=browser();String xml=text(browser,owner.getName(),path,null);assertTrue(xml.contains("<groupId>dev.merge</groupId>"));assertTrue(xml.contains("<artifactId>lib.api</artifactId>"));assertTrue(xml.contains("<version>1.0</version>"));part.setOrigin(ContentOrigin.local);s.commit();assertTrue(failure(browser,owner.getName(),path,null) instanceof dev.hiconic.pocidade.model.reason.InvalidRepositoryMetadata);
 }
 @Test public void mergesVersionsFiltersContributionsAndGeneratesMatchingSidecarsAndRevisions()throws Exception {
  var s=session();var a=nativeRepo(s,"a");var b=nativeRepo(s,"b");var hidden=nativeRepo(s,"hidden");hidden.getRules().get(0).setEffect(RuleEffect.deny);
  metadata(s,a,"dev.merge","lib",null,versions("1.0","2.0"));metadata(s,b,"dev.merge","lib",null,versions("2.0","10.0"));metadata(s,hidden,"dev.merge","lib",null,versions("99.0"));
  var virtual=virtual(s,a,b,hidden);s.commit();var browser=browser();
  var inventory=inventory(browser,virtual.getName(),PATH);assertTrue(inventory.getFile().getGenerated());assertNull(inventory.getFile().getCreatedAt());assertFalse(inventory.getFile().getPubliclyDownloadable());
  String xml=text(browser,virtual.getName(),PATH,inventory.getFile().getRevision());assertTrue(xml.indexOf("<version>2.0</version>")<xml.indexOf("<version>10.0</version>"));assertTrue(xml.contains("<release>10.0</release>"));assertFalse(xml.contains("99.0"));assertEquals(1,xml.split("<version>2.0</version>",-1).length-1);
  assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(xml.getBytes(StandardCharsets.UTF_8))),inventory.getFile().getChecksums().get("sha256"));
  assertEquals(inventory.getFile().getChecksums().get("sha1")+"\n",text(browser,virtual.getName(),PATH+".sha1",null));
  assertTrue(failure(browser,virtual.getName(),PATH+".asc",null) instanceof com.braintribe.gm.model.reason.essential.NotFound);
  var filter=s.create(CoordinateArtifactFilter.T);filter.setVersionRange("[1.0,3.0)");virtual.getDelegates().get(1).setFilter(filter);s.commit();
  var narrowed=inventory(browser,virtual.getName(),PATH);assertNotEquals(inventory.getFile().getRevision(),narrowed.getFile().getRevision());assertFalse(text(browser,virtual.getName(),PATH,null).contains("10.0"));assertTrue(failure(browser,virtual.getName(),PATH,inventory.getFile().getRevision()) instanceof dev.hiconic.pocidade.model.reason.PartRevisionConflict);
  var directory=inventory(browser,virtual.getName(),"dev/merge/lib/");assertTrue(directory.getEntries().stream().anyMatch(e->e instanceof InventoryPart p && p.getGenerated()));
  // Direct part API cannot bypass a filtered virtual repository's metadata projection.
  var direct=DownloadArtifactPart.T.create();direct.setRepositoryName(virtual.getName());direct.setPart(narrowed.getFile().getPart());var result=browser.partAction(direct,Set.of());assertTrue(result.isSatisfied());try(var stream=((Resource)result.get()).openStream()){assertFalse(new String(stream.readAllBytes(),StandardCharsets.UTF_8).contains("10.0"));}
 }
 @Test public void generatesMetadataFromNativeRecordsWithoutUploadedMetadata()throws Exception {
  var s=session();var a=nativeRepo(s,"native");var artifact=s.create(Artifact.T);artifact.setRepository(a);artifact.setGroupId("dev.merge");artifact.setArtifactId("lib");artifact.setVersion("3.0");artifact.setState(PublicationState.published);var virtual=virtual(s,a);s.commit();
  String xml=text(browser(),virtual.getName(),PATH,null);assertTrue(xml.contains("<version>3.0</version>"));
 }
 @Test public void staleProxyArtifactRecordsCannotResurrectRemovedUpstreamVersions()throws Exception {
  var s=session();var proxy=s.create(ProxyRepository.T);configure(s,proxy,"stale-proxy");proxy.setUpstreamUrl("http://unused.invalid/");proxy.setSealed(true);
  var stale=s.create(Artifact.T);stale.setRepository(proxy);stale.setGroupId("dev.merge");stale.setArtifactId("lib");stale.setVersion("1.0");stale.setState(PublicationState.published);
  metadata(s,proxy,"dev.merge","lib",null,versions("2.0"));var root=virtual(s,proxy);s.commit();
  String xml=text(browser(),root.getName(),PATH,null);assertTrue(xml.contains("<version>2.0</version>"));assertFalse(xml.contains("<version>1.0</version>"));
 }
 @Test public void mergesPluginsAndSnapshotMappingsWithOrderedConflictResolution()throws Exception {
  var s=session();var a=nativeRepo(s,"a");var b=nativeRepo(s,"b");
  metadata(s,a,"dev.plugins",null,null,"<metadata><plugins><plugin><prefix>tool</prefix><artifactId>first</artifactId></plugin></plugins></metadata>");
  metadata(s,b,"dev.plugins",null,null,"<metadata><plugins><plugin><prefix>tool</prefix><artifactId>second</artifactId></plugin><plugin><prefix>other</prefix><artifactId>other</artifactId></plugin></plugins></metadata>");
  String snapshotA="<metadata><groupId>dev.merge</groupId><artifactId>lib</artifactId><version>1.0-SNAPSHOT</version><versioning><snapshot><timestamp>20261117.010000</timestamp><buildNumber>1</buildNumber></snapshot><snapshotVersions><snapshotVersion><extension>pom</extension><value>1.0-20261117.010000-1</value></snapshotVersion></snapshotVersions></versioning></metadata>";
  metadata(s,a,"dev.merge","lib","1.0-SNAPSHOT",snapshotA);metadata(s,b,"dev.merge","lib","1.0-SNAPSHOT",snapshotA.replace("<extension>pom</extension>","<extension>jar</extension>"));var v=virtual(s,a,b);s.commit();var browser=browser();
  String plugins=text(browser,v.getName(),"dev/plugins/maven-metadata.xml",null);assertTrue(plugins.contains("<artifactId>first</artifactId>"));assertFalse(plugins.contains("<artifactId>second</artifactId>"));assertTrue(plugins.contains("<prefix>other</prefix>"));
  String snapshots=text(browser,v.getName(),"dev/merge/lib/1.0-SNAPSHOT/maven-metadata.xml",null);assertTrue(snapshots.contains("<extension>pom</extension>"));assertTrue(snapshots.contains("<extension>jar</extension>"));assertEquals(1,snapshots.split("<snapshot>",-1).length-1);
 }
 @Test public void requestsEveryEligibleProxyEvenAfterNativeMetadataAndSkipsExcludedUpstreams()throws Exception {
  var hits=new AtomicInteger();var failSecond=new java.util.concurrent.atomic.AtomicBoolean();var upstream=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);upstream.createContext("/",exchange->{hits.incrementAndGet();if(exchange.getRequestURI().getPath().startsWith("/missing/")){exchange.sendResponseHeaders(404,-1);exchange.close();return;}if(failSecond.get() && exchange.getRequestURI().getPath().startsWith("/two/")){exchange.sendResponseHeaders(503,-1);exchange.close();return;}byte[] bytes=versions(exchange.getRequestURI().getPath().startsWith("/one/")?"2.0":"3.0").getBytes(StandardCharsets.UTF_8);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);exchange.close();});upstream.start();
  try{var s=session();var nativeRepo=nativeRepo(s,"native");metadata(s,nativeRepo,"dev.merge","lib",null,versions("1.0"));
   var one=s.create(ProxyRepository.T);configure(s,one,"one");one.setUpstreamUrl("http://127.0.0.1:"+upstream.getAddress().getPort()+"/one/");
   var two=s.create(ProxyRepository.T);configure(s,two,"two");two.setUpstreamUrl("http://127.0.0.1:"+upstream.getAddress().getPort()+"/two/");
   var excluded=s.create(ProxyRepository.T);configure(s,excluded,"excluded");excluded.setUpstreamUrl("http://127.0.0.1:"+upstream.getAddress().getPort()+"/excluded/");var f=s.create(CoordinateArtifactFilter.T);f.setGroupIdPattern("other");excluded.setContentFilter(f);
   var missing=s.create(ProxyRepository.T);configure(s,missing,"missing");missing.setUpstreamUrl("http://127.0.0.1:"+upstream.getAddress().getPort()+"/missing/");
   var v=virtual(s,nativeRepo,one,two,excluded,missing);s.commit();var browser=browser();String xml=text(browser,v.getName(),PATH,null);assertTrue(xml.contains("<version>1.0</version>"));assertTrue(xml.contains("<version>2.0</version>"));assertTrue(xml.contains("<version>3.0</version>"));assertEquals(3,hits.get());text(browser,v.getName(),PATH,null);assertEquals("The fixed window reuses both validated metadata and a confirmed missing delegate",3,hits.get());
   failSecond.set(true);var refresh=session();List<RepositoryMetadata> cached=refresh.query().entities(com.braintribe.model.processing.query.fluent.EntityQueryBuilder.from(RepositoryMetadata.T).where().property("repository.id").eq(two.getId()).done()).list();cached.get(0).setLastValidatedAt(new Date(0));refresh.commit();assertTrue(failure(browser,v.getName(),PATH,null) instanceof dev.hiconic.pocidade.model.reason.ProxyFetchFailed);
  }finally{upstream.stop(0);}
 }
 @Test public void malformedOrExternalEntityMetadataNeverProducesAPartialSuccessfulMerge() {
  var s=session();var a=nativeRepo(s,"a");var b=nativeRepo(s,"b");metadata(s,a,"dev.merge","lib",null,versions("1.0"));metadata(s,b,"dev.merge","lib",null,"<!DOCTYPE metadata [<!ENTITY x SYSTEM 'file:///etc/hostname'>]><metadata><groupId>dev.merge</groupId><artifactId>lib</artifactId><versioning><versions><version>&x;</version></versions></versioning></metadata>");var v=virtual(s,a,b);s.commit();assertTrue(failure(browser(),v.getName(),PATH,null) instanceof dev.hiconic.pocidade.model.reason.InvalidRepositoryMetadata);
 }
 @Test public void repeatedProjectionReusesBytesWithoutReopeningPayloadsButInvalidatesWhenFilterChanges()throws Exception {
  var s=session();var a=nativeRepo(s,"cache");a.setUseFileCache(false);metadata(s,a,"dev.merge","lib",null,versions("1.0","2.0"));var v=virtual(s,a);s.commit();
  var reads=new AtomicInteger();var disabled=new java.util.concurrent.atomic.AtomicBoolean();
  var browser=new ArtifactBrowser(this::session,()->true,new ReentrantLock(),()->{if(disabled.get())throw new AssertionError("Unexpected payload read on cache hit");reads.incrementAndGet();return platformContract.serviceProcessing().systemEvaluator();});
  String first=text(browser,v.getName(),PATH,null);int cold=reads.get();assertTrue(cold>0);disabled.set(true);assertEquals(first,text(browser,v.getName(),PATH,null));assertEquals(cold,reads.get());
  disabled.set(false);var filter=s.create(CoordinateArtifactFilter.T);filter.setVersionRange("1.0");v.getDelegates().get(0).setFilter(filter);s.commit();assertFalse(text(browser,v.getName(),PATH,null).contains("<version>2.0</version>"));assertTrue(reads.get()>cold);
 }
 @Test public void dominanceStopsFallbackOnlyForVisibleNonemptyVersionsAndPreservesNestedPaths()throws Exception {
  var s=session();var a=nativeRepo(s,"preferred");var b=nativeRepo(s,"fallback");metadata(s,a,"dev.merge","lib",null,versions("1.0"));metadata(s,b,"dev.merge","lib",null,versions("9.0"));
  var nested=virtual(s,a);var root=virtual(s,b,nested);var preference=s.create(CoordinateArtifactFilter.T);preference.setGroupIdPattern("dev\\.merge");root.getDelegates().get(1).setExclusive(true);s.commit();var browser=browser();
  String xml=text(browser,root.getName(),PATH,null);assertTrue(xml.contains("<version>1.0</version>"));assertFalse(xml.contains("<version>9.0</version>"));
  var exclude=s.create(CoordinateArtifactFilter.T);exclude.setVersionRange("[2.0,3.0)");nested.getDelegates().get(0).setFilter(exclude);s.commit();xml=text(browser,root.getName(),PATH,null);assertTrue(xml.contains("<version>9.0</version>"));assertFalse(xml.contains("<version>1.0</version>"));
  nested.getDelegates().get(0).setFilter(null);a.getRules().get(0).setEffect(RuleEffect.deny);s.commit();xml=text(browser,root.getName(),PATH,null);assertTrue(xml.contains("<version>9.0</version>"));assertFalse(xml.contains("<version>1.0</version>"));
 }
 @Test public void proxyDominanceAvoidsFallbackNetworkButDoesNotTurnAbsenceIntoExclusion()throws Exception {
  var hits=new AtomicInteger();var upstream=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);upstream.createContext("/",exchange->{hits.incrementAndGet();byte[] bytes=versions("9.0").getBytes(StandardCharsets.UTF_8);UpstreamFixture.respond(exchange,bytes);exchange.getResponseBody().write(bytes);exchange.close();});upstream.start();
  try{var s=session();var preferred=nativeRepo(s,"preferred");metadata(s,preferred,"dev.merge","lib",null,versions("1.0"));var proxy=s.create(ProxyRepository.T);configure(s,proxy,"fallback");proxy.setUpstreamUrl("http://127.0.0.1:"+upstream.getAddress().getPort()+"/");var root=virtual(s,proxy,preferred);root.getDelegates().get(1).setExclusive(true);s.commit();var browser=browser();
   assertTrue(text(browser,root.getName(),PATH,null).contains("<version>1.0</version>"));assertEquals(0,hits.get());
   var exclude=s.create(CoordinateArtifactFilter.T);exclude.setVersionRange("[2.0,3.0)");root.getDelegates().get(1).setFilter(exclude);s.commit();assertTrue(text(browser,root.getName(),PATH,null).contains("<version>9.0</version>"));assertEquals(1,hits.get());
  }finally{upstream.stop(0);}
 }
 @Test public void knownArtifactPreferenceIsExplicitAndCannotBeUsedToExcludeContent(){
  var known=KnownArtifactFilter.T.create();dev.hiconic.pocidade.processing.ArtifactFilters.validateDominance(known);
  try{dev.hiconic.pocidade.processing.ArtifactFilters.validate(known);fail("Positive knowledge must never implicitly exclude uncached artifacts");}catch(com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling expected){}
 }
 @Test public void exclusiveDelegationPinsVersionsAndMissingPartsButAnAbsentArtifactFallsBack()throws Exception{
  var s=session();var first=nativeRepo(s,"exclusive");var second=nativeRepo(s,"fallback");second.getRules().get(0).setActions(Set.of(RepositoryAction.browse,RepositoryAction.download,RepositoryAction.publish));metadata(s,first,"dev.merge","lib",null,versions("1.0"));metadata(s,second,"dev.merge","lib",null,versions("2.0"));var root=virtual(s,first,second);root.getDelegates().get(0).setExclusive(true);s.commit();var b=browser();
  String xml=text(b,root.getName(),PATH,null);assertTrue(xml.contains("<version>1.0</version>"));assertFalse(xml.contains("<version>2.0</version>"));
  var upload=PublishRepositoryPart.T.create();upload.setRepositoryName(second.getName());upload.setPath("dev/merge/lib/1.0/lib-1.0.jar");upload.setData(Resource.createTransient(()->new ByteArrayInputStream(new byte[]{1,2,3})));b.publish(upload,Set.of());
  assertTrue("A later cached part must not bypass exclusivity",failure(b,root.getName(),"dev/merge/lib/1.0/lib-1.0.jar",null) instanceof com.braintribe.gm.model.reason.essential.NotFound);
  metadata(s,second,"dev.merge","other",null,versions("3.0").replace("<artifactId>lib</artifactId>","<artifactId>other</artifactId>"));s.commit();assertTrue(text(b,root.getName(),"dev/merge/other/maven-metadata.xml",null).contains("<version>3.0</version>"));
  root.getDelegates().get(0).setExclusive(false);s.commit();assertTrue(text(b,root.getName(),PATH,null).contains("<version>2.0</version>"));assertNotNull(inventory(b,root.getName(),"dev/merge/lib/1.0/lib-1.0.jar").getFile());
 }
 @Test public void exclusiveCompositeRetainsItsInternalMergeAndDoesNotFetchLaterFallback()throws Exception{
  var hits=new AtomicInteger();var upstream=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);upstream.createContext("/",e->{hits.incrementAndGet();e.sendResponseHeaders(503,-1);e.close();});upstream.start();
  try{var s=session();var a=nativeRepo(s,"a");var b=nativeRepo(s,"b");metadata(s,a,"dev.merge","lib",null,versions("1.0"));metadata(s,b,"dev.merge","lib",null,versions("2.0"));var nested=virtual(s,a,b);var proxy=s.create(ProxyRepository.T);configure(s,proxy,"later");proxy.setUpstreamUrl("http://127.0.0.1:"+upstream.getAddress().getPort()+"/");var root=virtual(s,nested,proxy);root.getDelegates().get(0).setExclusive(true);s.commit();String xml=text(browser(),root.getName(),PATH,null);assertTrue(xml.contains("<version>1.0</version>"));assertTrue(xml.contains("<version>2.0</version>"));assertEquals(0,hits.get());}finally{upstream.stop(0);}
 }
 private NativeRepository nativeRepo(PersistenceGmSession s,String prefix){var r=s.create(NativeRepository.T);configure(s,r,prefix);return r;}
 private void configure(PersistenceGmSession s,Repository r,String prefix){r.setName(prefix+"-"+UUID.randomUUID());r.setFormat(PackageFormat.maven);var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));r.getRules().add(rule);}
 private VirtualRepository virtual(PersistenceGmSession s,Repository... members){var r=s.create(VirtualRepository.T);configure(s,r,"virtual");r.setDelegates(Arrays.stream(members).map(member->{var d=s.create(RepositoryDelegate.T);d.setRepository(member);d.setExclusive(false);return d;}).toList());return r;}
 private RepositoryMetadata metadata(PersistenceGmSession s,StoredRepository owner,String group,String artifact,String version,String xml) {
  var store=StoreResourcePayload.T.create();store.setDomainId("pocidade");store.setStorageId("pocidade-parts");store.setData(Resource.createTransient(()->new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))));var stored=store.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned();if(stored.isUnsatisfied())throw new AssertionError(stored.whyUnsatisfied().stringify());
  var source=(ResourceSource)s.create(stored.get().getResourceSource().entityType());for(var p:source.entityType().getProperties())if(!Set.of("id","globalId","partition").contains(p.getName()))p.set(source,p.get(stored.get().getResourceSource()));
  var part=s.create(RepositoryMetadata.T);part.setRepository(owner);part.setGroupId(group);part.setArtifactId(artifact);part.setVersion(version);part.setSource(source);part.setSize((long)xml.getBytes(StandardCharsets.UTF_8).length);return part;
 }
 private static String versions(String... values){return "<metadata><groupId>dev.merge</groupId><artifactId>lib</artifactId><versioning><versions>"+Arrays.stream(values).map(v->"<version>"+v+"</version>").collect(java.util.stream.Collectors.joining())+"</versions><lastUpdated>20261117010000</lastUpdated></versioning></metadata>";}
 private RepositoryInventory inventory(ArtifactBrowser b,String repo,String path){var r=ListRepositoryPath.T.create();r.setRepositoryName(repo);r.setPath(path);var result=b.process(null,r);if(result.isUnsatisfied())throw new AssertionError(result.whyUnsatisfied().stringify());return (RepositoryInventory)result.get();}
 private String text(ArtifactBrowser b,String repo,String path,String revision)throws Exception{var r=DownloadRepositoryFile.T.create();r.setRepositoryName(repo);r.setPath(path);r.setExpectedRevision(revision);var result=b.process(null,r);if(result.isUnsatisfied())throw new AssertionError(result.whyUnsatisfied().stringify());try(var stream=((Resource)result.get()).openStream()){return new String(stream.readAllBytes(),StandardCharsets.UTF_8);}}
 private com.braintribe.gm.model.reason.Reason failure(ArtifactBrowser b,String repo,String path,String revision){var r=DownloadRepositoryFile.T.create();r.setRepositoryName(repo);r.setPath(path);r.setExpectedRevision(revision);return b.process(null,r).whyUnsatisfied();}
}

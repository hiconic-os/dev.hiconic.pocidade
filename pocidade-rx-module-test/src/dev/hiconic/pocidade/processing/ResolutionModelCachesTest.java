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
import java.util.*;import java.io.*;import java.nio.charset.StandardCharsets;import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;import hiconic.rx.access.module.api.AccessContract;import hiconic.rx.resource.model.api.StoreResourcePayload;
import com.braintribe.model.resource.*;import com.braintribe.model.resource.source.ResourceSource;import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;import dev.hiconic.pocidade.model.api.*;import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;import dev.hiconic.pocidade.processing.*;
public class ResolutionModelCachesTest extends AbstractRxTest {
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private ArtifactBrowser browser(){var b=new ArtifactBrowser(this::session,()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());var c=PocidadeConfiguration.T.create();c.setStorageId("pocidade-parts");b.setConfiguration(c);return b;}
 private void allow(PersistenceGmSession s,Repository r){var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));r.getRules().add(rule);}
 private NativeRepository repo(PersistenceGmSession s){var r=s.create(NativeRepository.T);r.setName("resolver-"+UUID.randomUUID());r.setFormat(PackageFormat.maven);allow(s,r);return r;}
 private void pom(PersistenceGmSession s,StoredRepository r,String name,String version,String dependencies){
  String xml="<project><modelVersion>4.0.0</modelVersion><groupId>test.resolve</groupId><artifactId>"+name+"</artifactId><version>"+version+"</version>"+dependencies+"</project>";
  var store=StoreResourcePayload.T.create();store.setDomainId("pocidade");store.setStorageId("pocidade-parts");store.setData(Resource.createTransient(()->new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))));var stored=store.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned();if(stored.isUnsatisfied())throw new AssertionError(stored.whyUnsatisfied().stringify());
  var source=(ResourceSource)s.create(stored.get().getResourceSource().entityType());for(var p:source.entityType().getProperties())if(!Set.of("id","globalId","partition").contains(p.getName()))p.set(source,p.get(stored.get().getResourceSource()));
  var a=s.create(Artifact.T);a.setRepository(r);a.setGroupId("test.resolve");a.setArtifactId(name);a.setVersion(version);a.setState(PublicationState.published);var part=s.create(Part.T);part.setArtifact(a);part.setResolvedVersion(version);part.setType("pom");part.setSource(source);part.setSize((long)xml.length());
  try{part.getChecksums().put("sha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(xml.getBytes(StandardCharsets.UTF_8))));}catch(Exception e){throw new AssertionError(e);}
 }
 private static String dep(String name,String version,String scope){return "<dependency><groupId>test.resolve</groupId><artifactId>"+name+"</artifactId><version>"+version+"</version>"+(scope==null?"":"<scope>"+scope+"</scope>")+"</dependency>";}
 private ResolveArtifacts request(String repo,ResolutionMode mode,String terminal){var r=ResolveArtifacts.T.create();r.setRepositoryName(repo);r.setMode(mode);r.getTerminals().add("test.resolve:"+terminal);return r;}
 private ArtifactResolutionResult resolve(ResolveArtifacts r){var result=new ArtifactResolutionService(browser()).resolve(r,Set.of());if(result.isUnsatisfied())throw new AssertionError(result.whyUnsatisfied().stringify());return result.get();}
 private Set<String> names(ArtifactResolutionResult r){var names=new HashSet<String>();for(var a:r.getResolution().getSolutions())names.add(a.getArtifactId()+"#"+a.getVersion());return names;}

 @Test public void modelsAreSharedAtTheirProperLifetimeAndPreparationRetainsInputs(){
  var s=session();var repo=repo(s);pom(s,repo,"app","1.0","<dependencies>"+dep("lib","[1,2)",null)+"</dependencies>");pom(s,repo,"lib","1.0","");s.commit();
  var browser=browser();var service=new ArtifactResolutionService(browser);var r=request(repo.getName(),ResolutionMode.classpath,"app#1.0");
  var first=service.resolve(r,Set.of()).get();assertFalse(first.getResolution().hasFailed());assertTrue(names(first).contains("lib#1.0"));
  long parsed=browser.resolutionModels().parses.get();assertEquals(2,parsed);
  r.setResolutionScope(first.getRequest().getResolutionScope());
  // Returned graphs are caller-owned; mutating one must not poison either cache.
  first.getResolution().getSolutions().iterator().next().setArtifactId("poison");
  first.getResolution().getSolutions().iterator().next().getOrigin().getOrigin().setArtifactId("poison-declared");
  var second=new ArtifactResolutionService(browser).resolve(r,Set.of()).get();assertFalse(second.getResolution().hasFailed());assertTrue(names(second).contains("app#1.0"));assertEquals(parsed,browser.resolutionModels().parses.get());assertTrue(browser.resolutionModels().compiledHits.get()>0);
  var prepare=PrepareResolution.T.create();prepare.setRepositoryName(repo.getName());prepare.setResolutionScope(r.getResolutionScope());prepare.getTerminals().add("test.resolve:app#1.0");
  var prepared=new ResolutionPreparationService(browser).prepare(prepare,Set.of()).get();assertTrue(prepared.getFailure()==null?"":prepared.getFailure().stringify(),prepared.getComplete());
  assertTrue(prepared.getDescriptors().stream().anyMatch(f->f.getPart().getArtifact().getArtifactId().equals("app")));
  assertTrue(prepared.getDescriptors().stream().anyMatch(f->f.getPart().getArtifact().getArtifactId().equals("lib")&&f.getPart().getArtifact().getVersion()==null));
  // Another freshness scope reuses parsing, but not compiled/range interpretations.
  long hits=browser.resolutionModels().compiledHits.get();r.setResolutionScope(null);
  var third=service.resolve(r,Set.of()).get();assertFalse(third.getResolution().hasFailed());assertEquals(parsed,browser.resolutionModels().parses.get());assertEquals(hits,browser.resolutionModels().compiledHits.get());
  // Publishing inside an existing scope invalidates its interpretation generation.
  r.setResolutionScope(third.getRequest().getResolutionScope());s=session();var managed=(StoredRepository)s.query().entity(repo.reference()).find();pom(s,managed,"lib","1.1","");RepositoryJournal.changed(s,repo.getName(),"test.resolve","lib","1.1",false,false);s.commit();
  var changed=service.resolve(r,Set.of()).get();assertFalse(changed.getResolution().hasFailed());assertTrue(names(changed).toString(),names(changed).contains("lib#1.1"));
  // Policy changes are checked before serving any scope-cache hit, even without revision bumps.
  s=session();var secured=(Repository)s.query().entity(repo.reference()).find();var deny=s.create(RepositoryRule.T);deny.setEveryone(true);deny.setEffect(RuleEffect.deny);deny.setActions(Set.of(RepositoryAction.download));secured.getRules().add(deny);s.commit();
  assertTrue("Existing scope must reject changed policy",service.resolve(r,Set.of()).isUnsatisfied());
  r.setResolutionScope(null);var denied=service.resolve(r,Set.of()).get();assertTrue("Fresh scope must not expose denied artifacts: "+names(denied),denied.getResolution().getSolutions().isEmpty());
 }
 @Test public void repositoriesWithIdenticalCoordinatesRemainSeparateAndConcurrentHitsAreIsolated()throws Exception{
  var s=session();var a=repo(s);var b=repo(s);pom(s,a,"app","1.0","<dependencies>"+dep("alpha","1.0",null)+"</dependencies>");pom(s,a,"alpha","1.0","");pom(s,b,"app","1.0","<dependencies>"+dep("beta","1.0",null)+"</dependencies>");pom(s,b,"beta","1.0","");s.commit();
  var browser=browser();var service=new ArtifactResolutionService(browser);var ra=request(a.getName(),ResolutionMode.classpath,"app#1.0");var rb=request(b.getName(),ResolutionMode.classpath,"app#1.0");
  var first=service.resolve(ra,Set.of()).get();var second=service.resolve(rb,Set.of()).get();assertFalse(first.getResolution().hasFailed());assertFalse(second.getResolution().hasFailed());assertTrue(names(first).contains("alpha#1.0"));assertFalse(names(first).contains("beta#1.0"));assertTrue(names(second).contains("beta#1.0"));assertFalse(names(second).contains("alpha#1.0"));
  ra.setResolutionScope(first.getRequest().getResolutionScope());
  var futures=new ArrayList<java.util.concurrent.CompletableFuture<ArtifactResolutionResult>>();
  for(int i=0;i<4;i++)futures.add(java.util.concurrent.CompletableFuture.supplyAsync(()->service.resolve(ra,Set.of()).get()));
  for(var future:futures){var result=future.get(30,java.util.concurrent.TimeUnit.SECONDS);assertFalse(result.getResolution().hasFailed());assertEquals(Set.of("app#1.0","alpha#1.0"),names(result));}
  rb.setResolutionScope(ra.getResolutionScope());assertTrue(service.resolve(rb,Set.of()).isUnsatisfied());assertTrue(service.resolve(ra,Set.of("another-role")).isUnsatisfied());
 }
 @Test public void cachedPreparationOnlyReplaysItsOwnParentAndBomClosure(){
  var s=session();var repo=repo(s);pom(s,repo,"base","1.0","<packaging>pom</packaging>");pom(s,repo,"bom","1.0","<packaging>pom</packaging>");
  String context="<parent><groupId>test.resolve</groupId><artifactId>base</artifactId><version>[1,2)</version></parent><dependencyManagement><dependencies><dependency><groupId>test.resolve</groupId><artifactId>bom</artifactId><version>[1,2)</version><type>pom</type><scope>import</scope></dependency></dependencies></dependencyManagement>";
  pom(s,repo,"app","1.0",context);pom(s,repo,"other","1.0",context);s.commit();
  var browser=browser();var service=new ArtifactResolutionService(browser);var first=request(repo.getName(),ResolutionMode.classpath,"other#1.0");first.getTerminals().add("test.resolve:app#1.0");var graph=service.resolve(first,Set.of()).get();assertFalse(graph.getResolution().hasFailed());
  var prepare=PrepareResolution.T.create();prepare.setRepositoryName(repo.getName());prepare.setResolutionScope(graph.getRequest().getResolutionScope());prepare.getTerminals().add("test.resolve:app#1.0");
  var result=new ResolutionPreparationService(browser).prepare(prepare,Set.of()).get();assertTrue(result.getFailure()==null?"":result.getFailure().stringify(),result.getComplete());
  var paths=result.getDescriptors().stream().map(f->RepositoryPartAddresses.toPath(f.getPart())).collect(java.util.stream.Collectors.toSet());
  assertEquals(Set.of("test/resolve/app/1.0/app-1.0.pom","test/resolve/base/1.0/base-1.0.pom","test/resolve/base/maven-metadata.xml","test/resolve/bom/1.0/bom-1.0.pom","test/resolve/bom/maven-metadata.xml"),paths);
 }
 @Test public void declaredContentSharingNeverSharesResourceOrMutableModels()throws Exception{
  var cache=new ResolutionModelCaches();String xml="<project><modelVersion>4.0.0</modelVersion><groupId>test</groupId><artifactId>a</artifactId><version>1</version></project>";
  byte[] bytes=xml.getBytes(StandardCharsets.UTF_8);String hash=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
  var a=Resource.createTransient(()->new ByteArrayInputStream(bytes));var da=new com.braintribe.devrock.mc.core.resolver.BasicArtifactDataResolution(a);
  var first=cache.declared(da,hash).get();first.setArtifactId("changed");
  var b=Resource.createTransient(()->{throw new AssertionError("Cached parsed content should not reopen a payload");});var db=new com.braintribe.devrock.mc.core.resolver.BasicArtifactDataResolution(b);
  var second=cache.declared(db,hash).get();assertEquals("a",second.getArtifactId());assertSame(b,second.getResource());assertEquals(1,cache.parses.get());
  var mismatch=new ResolutionModelCaches().declared(da,"0".repeat(64));assertTrue(mismatch.isUnsatisfied());
 }
 @Test public void newScopesAndDifferentCompositesSharePhysicalDocumentsWithoutOpeningPayloads(){
  var s=session();var owner=repo(s);pom(s,owner,"app","1.0","<dependencies>"+dep("lib","[1,2)",null)+"</dependencies>");pom(s,owner,"lib","1.0","");
  var delegateSession=s;
  var a=s.create(VirtualRepository.T);a.setName("documents-a-"+UUID.randomUUID());a.setFormat(PackageFormat.maven);a.setDelegates(java.util.stream.Stream.of(owner).map(member->{var edge=delegateSession.create(RepositoryDelegate.T);edge.setRepository(member);edge.setExclusive(false);return edge;}).toList());allow(s,a);
  var b=s.create(VirtualRepository.T);b.setName("documents-b-"+UUID.randomUUID());b.setFormat(PackageFormat.maven);b.setDelegates(java.util.stream.Stream.of(owner).map(member->{var edge=delegateSession.create(RepositoryDelegate.T);edge.setRepository(member);edge.setExclusive(false);return edge;}).toList());allow(s,b);s.commit();
  var downloads=new java.util.concurrent.atomic.AtomicInteger();var lookups=new java.util.concurrent.atomic.AtomicInteger();
  var browser=new ArtifactBrowser(this::session,()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator()){
   @Override Object browse(ArtifactBrowseRequest request,Set<String> roles,boolean definition,Scope scope){if(request instanceof DownloadRepositoryFile)downloads.incrementAndGet();if(request instanceof ListRepositoryPath path&&path.getPath().endsWith(".pom"))lookups.incrementAndGet();return super.browse(request,roles,definition,scope);}
  };
  var config=PocidadeConfiguration.T.create();config.setStorageId("pocidade-parts");browser.setConfiguration(config);var service=new ArtifactResolutionService(browser);
  var first=service.resolve(request(a.getName(),ResolutionMode.classpath,"app#1.0"),Set.of()).get();assertFalse(first.getResolution().hasFailed());
  long parses=browser.resolutionModels().parses.get(),metadataParses=browser.resolutionModels().metadataParses.get();int opened=downloads.get();assertEquals(2,parses);assertEquals(1,metadataParses);assertEquals(3,opened);
  var second=service.resolve(request(b.getName(),ResolutionMode.classpath,"app#1.0"),Set.of()).get();assertFalse(second.getResolution().hasFailed());assertEquals(names(first),names(second));
  assertEquals("Physical POM address references must not multiply per composite",2,browser.resolutionModels().declaredAddressCount());
  assertEquals(parses,browser.resolutionModels().parses.get());assertEquals(metadataParses,browser.resolutionModels().metadataParses.get());assertEquals("No payload download for unchanged parsed documents in a new scope",opened,downloads.get());
  int inspected=lookups.get();long hits=browser.resolutionModels().selectionHits.get();
  var repeated=service.resolve(request(b.getName(),ResolutionMode.classpath,"app#1.0"),Set.of()).get();assertFalse(repeated.getResolution().hasFailed());assertEquals("Same-policy new scope reuses physical POM selection",inspected,lookups.get());assertTrue(browser.resolutionModels().selectionHits.get()>hits);
  s=session();var managed=(StoredRepository)s.query().entity(owner.reference()).find();pom(s,managed,"lib","1.1","");RepositoryJournal.changed(s,owner.getName(),"test.resolve","lib","1.1",false,false);s.commit();
  var updated=service.resolve(request(a.getName(),ResolutionMode.classpath,"app#1.0"),Set.of()).get();assertFalse(updated.getResolution().hasFailed());assertTrue(names(updated).contains("lib#1.1"));assertEquals(parses+1,browser.resolutionModels().parses.get());assertEquals(metadataParses+1,browser.resolutionModels().metadataParses.get());assertEquals(opened+2,downloads.get());
 }
 @Test public void parsedMetadataIsContentOwnedAndNeverExposesMutableCacheModels()throws Exception{
  var cache=new ResolutionModelCaches();byte[] bytes="<metadata><groupId>test</groupId><artifactId>a</artifactId><versioning><versions><version>1.0</version></versions></versioning></metadata>".getBytes(StandardCharsets.UTF_8);
  String hash=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
  var first=cache.metadata(new com.braintribe.devrock.mc.core.resolver.BasicArtifactDataResolution(Resource.createTransient(()->new ByteArrayInputStream(bytes))),hash).get();first.getVersioning().getVersions().clear();
  var second=cache.metadata(new com.braintribe.devrock.mc.core.resolver.BasicArtifactDataResolution(Resource.createTransient(()->{throw new AssertionError("Unchanged metadata must not reopen its payload");})),hash).get();
  assertEquals(List.of("1.0"),second.getVersioning().getVersions().stream().map(v->v.asString()).toList());assertEquals(1,cache.metadataParses.get());
 }
 @Test public void physicalAddressReuploadSelectsNewHashWithoutMultiplyingAddressEntries()throws Exception{
  var cache=new ResolutionModelCaches();var stamp=InventoryPart.T.create();var address=ArtifactPartAddress.T.create();var artifact=ArtifactAddress.T.create();artifact.setRepositoryName("physical");address.setArtifact(artifact);stamp.setPart(address);stamp.setPath("test/a/1/a-1.pom");
  for(int revision=1;revision<=2;revision++){
   byte[] bytes=("<project><modelVersion>4.0.0</modelVersion><groupId>test</groupId><artifactId>a</artifactId><version>1</version><description>revision"+revision+"</description></project>").getBytes(StandardCharsets.UTF_8);
   stamp.setRevision("revision"+revision);stamp.getChecksums().put("sha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)));
   var model=cache.declared(new com.braintribe.devrock.mc.core.resolver.BasicArtifactDataResolution(Resource.createTransient(()->new ByteArrayInputStream(bytes))),stamp).get();
   assertEquals("revision"+revision,model.getDescription());assertEquals(1,cache.declaredAddressCount());
  }
  assertEquals(2,cache.parses.get());
 }

 @Test public void lazyDescriptorOpenRechecksRightsAndPreservesTheSecurityReason(){
  var s=session();var repo=repo(s);pom(s,repo,"app","1.0","");s.commit();
  var backend=new PocidadeArtifactDataResolver(browser(),repo.getName(),Set.of());
  var id=com.braintribe.model.artifact.compiled.CompiledArtifactIdentification.parse("test.resolve:app#1.0");
  var selected=backend.resolvePart(id,com.braintribe.devrock.mc.api.commons.PartIdentifications.pom,null).get();
  s=session();var managed=(Repository)s.query().entity(repo.reference()).find();var deny=s.create(RepositoryRule.T);deny.setEveryone(true);deny.setEffect(RuleEffect.deny);deny.setActions(Set.of(RepositoryAction.download));managed.getRules().add(deny);s.commit();
  var stream=selected.openStream();assertTrue(stream.isUnsatisfied());assertTrue(stream.whyUnsatisfied().stringify(),stream.isUnsatisfiedBy(com.braintribe.gm.model.security.reason.Forbidden.T));
 }

 private String descriptorScope(ArtifactBrowser browser,String repository){var open=OpenResolutionScope.T.create();open.setRepositoryName(repository);return browser.freshness().open(open,Set.of()).getToken();}
 private EffectiveDescriptorService.Projection effective(ArtifactBrowser browser,String repository,String artifact,String token){
  var scope=browser.freshness().scopeFor(token,repository,Set.of());
  var result=browser.effectiveDescriptors().get(repository,"test.resolve",artifact,"1.0",token,scope);
  if(result.isUnsatisfied())throw new AssertionError(result.whyUnsatisfied().stringify());return result.get();
 }
 @Test public void modeledDescriptorsOutliveRenderingAndStableBindingsCrossScopes()throws Exception{
  var s=session();var repo=repo(s);pom(s,repo,"app","1.0","<dependencies>"+dep("lib","[1,2)",null)+"</dependencies>");s.commit();
  var browser=browser();try{
   var cache=browser.effectiveDescriptors();String firstScope=descriptorScope(browser,repo.getName());
   var first=effective(browser,repo.getName(),"app",firstScope);assertTrue("Dependency ranges do not destabilize compilation",first.immutable());
   assertEquals(1,cache.projections.get());assertEquals("Model-only access does not serialize",0,cache.serializations.get());
   var model=first.model();model.getArtifact().setArtifactId("poison");model.getDependencies().clear();
   var compiled=first.compiled();assertEquals("app",compiled.getArtifactId());assertEquals(1,compiled.getDependencies().size());
   byte[] bytes=first.bytes();assertEquals(1,cache.serializations.get());cache.discardRendered();
   long compiledHits=browser.resolutionModels().compiledHits.get();
   var next=effective(browser,repo.getName(),"app",descriptorScope(browser,repo.getName()));
   assertEquals(first.fingerprint(),next.fingerprint());assertArrayEquals(bytes,next.bytes());assertEquals(2,cache.serializations.get());
   assertEquals("No second projection",1,cache.projections.get());assertEquals("No second compilation lookup",compiledHits,browser.resolutionModels().compiledHits.get());
   assertEquals(first.fingerprint(),effective(browser,repo.getName(),"app",null).fingerprint());assertEquals(1,cache.projections.get());
  }finally{browser.closeSync();}
 }
 @Test public void preparePopulatesTheModelCacheUsedByTheSubsequentBulk()throws Exception{
  var s=session();var repo=repo(s);pom(s,repo,"app","1.0","<dependencies>"+dep("lib","1.0",null)+"</dependencies>");pom(s,repo,"lib","1.0","");s.commit();
  var browser=browser();try{
   var request=PrepareResolution.T.create();request.setRepositoryName(repo.getName());request.getTerminals().add("test.resolve:app#1.0");request.setMode(PreparationMode.classpath);request.setEffectiveDescriptors(true);
   var prepared=new ResolutionPreparationService(browser).prepare(request,Set.of()).get();assertTrue(prepared.getComplete());
   long projections=browser.effectiveDescriptors().projections.get(),compiledHits=browser.resolutionModels().compiledHits.get();
   assertEquals(2,projections);
   var download=DownloadRepositoryFile.T.create();download.setRepositoryName(repo.getName());download.setResolutionScope(prepared.getResolutionScope());download.setFile(true);download.setPath("test/resolve/lib/1.0/lib-1.0-artifact.yaml");
   try(var stream=((Resource)browser.browse(download,Set.of())).openStream()){assertTrue(stream.readAllBytes().length>0);}
   assertEquals(projections,browser.effectiveDescriptors().projections.get());assertEquals(compiledHits,browser.resolutionModels().compiledHits.get());
  }finally{browser.closeSync();}
 }
 @Test public void rangedCompilationIsScopeOwnedAndImplicitChecksSeeChangedMetadata(){
  var s=session();var repo=repo(s);pom(s,repo,"base","1.0","<packaging>pom</packaging><properties><v>1.0</v></properties>");
  pom(s,repo,"app","1.0","<parent><groupId>test.resolve</groupId><artifactId>base</artifactId><version>[1,2)</version></parent><dependencies>"+dep("lib","${v}",null)+"</dependencies>");s.commit();
  var browser=browser();try{
   String token=descriptorScope(browser,repo.getName());var first=effective(browser,repo.getName(),"app",token);assertFalse(first.immutable());long n=browser.effectiveDescriptors().projections.get();
   assertEquals(first.fingerprint(),effective(browser,repo.getName(),"app",token).fingerprint());assertEquals(n,browser.effectiveDescriptors().projections.get());
   effective(browser,repo.getName(),"app",descriptorScope(browser,repo.getName()));assertEquals("Fresh range selection with identical verified inputs reuses the model",n,browser.effectiveDescriptors().projections.get());
   var implicit=effective(browser,repo.getName(),"app",null);n=browser.effectiveDescriptors().projections.get();
   assertEquals(implicit.fingerprint(),effective(browser,repo.getName(),"app",null).fingerprint());assertEquals(n,browser.effectiveDescriptors().projections.get());
   s=session();var managed=(StoredRepository)s.query().entity(repo.reference()).find();pom(s,managed,"base","1.1","<packaging>pom</packaging><properties><v>2.0</v></properties>");RepositoryJournal.changed(s,repo.getName(),"test.resolve","base","1.1",false,false);s.commit();
   var updated=effective(browser,repo.getName(),"app",null);assertNotEquals(implicit.fingerprint(),updated.fingerprint());assertEquals("2.0",updated.model().getDependencies().get(0).getSelector().getVersion());
   assertNotEquals(first.fingerprint(),effective(browser,repo.getName(),"app",token).fingerprint());
  }finally{browser.closeSync();}
 }
 @Test public void modelAddressHitsRemainRepositoryPolicyAndPurgeBound()throws Exception{
  var s=session();var a=repo(s);var b=repo(s);pom(s,a,"app","1.0","<dependencies>"+dep("alpha","1.0",null)+"</dependencies>");pom(s,b,"app","1.0","<dependencies>"+dep("beta","1.0",null)+"</dependencies>");s.commit();
  var browser=browser();try{
   var first=effective(browser,a.getName(),"app",null);assertNotEquals(first.fingerprint(),effective(browser,b.getName(),"app",null).fingerprint());
   var pending=new ArrayList<java.util.concurrent.CompletableFuture<String>>();
   for(int i=0;i<4;i++)pending.add(java.util.concurrent.CompletableFuture.supplyAsync(()->effective(browser,a.getName(),"app",null).fingerprint()));
   for(var future:pending)assertEquals(first.fingerprint(),future.get(30,java.util.concurrent.TimeUnit.SECONDS));assertEquals(2,browser.effectiveDescriptors().projections.get());
   browser.invalidateCaches(List.of(),true);effective(browser,a.getName(),"app",null);assertEquals(3,browser.effectiveDescriptors().projections.get());
   s=session();var secured=(Repository)s.query().entity(a.reference()).find();var deny=s.create(RepositoryRule.T);deny.setEveryone(true);deny.setEffect(RuleEffect.deny);deny.setActions(Set.of(RepositoryAction.download));secured.getRules().add(deny);s.commit();
   var result=browser.effectiveDescriptors().get(a.getName(),"test.resolve","app","1.0",null,browser.freshness().scopeFor(null,a.getName(),Set.of()));assertTrue("A content hit cannot bypass new policy",result.isUnsatisfied());
  }finally{browser.closeSync();}
 }

 @Test public void compactPrepareRetainsWalkCandidatesEvenAfterVersionMediation(){
  var s=session();var repo=repo(s);
  pom(s,repo,"base","1.0","<packaging>pom</packaging>");
  pom(s,repo,"legacy","1.0","");pom(s,repo,"modern","1.0","");
  pom(s,repo,"lib","1.0","<dependencies>"+dep("legacy","[1,2)",null)+"</dependencies>");
  pom(s,repo,"lib","2.0","<dependencies>"+dep("modern","1.0",null)+"</dependencies>");
  pom(s,repo,"bridge","1.0","<dependencies>"+dep("lib","2.0",null)+"</dependencies>");
  pom(s,repo,"app","1.0","<parent><groupId>test.resolve</groupId><artifactId>base</artifactId><version>1.0</version></parent><dependencies>"+dep("lib","1.0",null)+dep("bridge","1.0",null)+"</dependencies>");s.commit();
  var browser=browser();try{
   PocidadeArtifactDataResolver[] captured={null};var query=request(repo.getName(),ResolutionMode.classpath,"app#1.0");
   var result=new ArtifactResolutionService(browser).resolve(query,Set.of(),backend->captured[0]=backend).get();assertFalse(result.getResolution().hasFailed());
   assertTrue("Fixture must compile the eventually discarded version",captured[0].walkCompilations().containsKey("test.resolve:lib#1.0"));
   assertFalse("Fixture must actually discard that version",names(result).contains("lib#1.0"));
   var prepare=PrepareResolution.T.create();prepare.setRepositoryName(repo.getName());prepare.setResolutionScope(result.getRequest().getResolutionScope());prepare.setMode(PreparationMode.classpath);prepare.setEffectiveDescriptors(true);prepare.getTerminals().add("test.resolve:app#1.0");
   var service=new ResolutionPreparationService(browser);var first=service.prepare(prepare,Set.of()).get();assertTrue(first.getComplete());
   var paths=first.getDescriptors().stream().map(f->RepositoryPartAddresses.toPath(f.getPart())).collect(java.util.stream.Collectors.toSet());
   assertTrue(paths.toString(),paths.contains("test/resolve/lib/1.0/lib-1.0-artifact.yaml"));
   assertTrue(paths.toString(),paths.contains("test/resolve/legacy/1.0/legacy-1.0-artifact.yaml"));
   assertTrue(paths.toString(),paths.contains("test/resolve/legacy/maven-metadata.xml"));
   assertFalse(paths.toString(),paths.stream().anyMatch(path->path.contains("/base/")));assertFalse(paths.toString(),paths.stream().anyMatch(path->path.endsWith(".pom")));
   var again=service.prepare(prepare,Set.of()).get();assertEquals(paths,again.getDescriptors().stream().map(f->RepositoryPartAddresses.toPath(f.getPart())).collect(java.util.stream.Collectors.toSet()));
   prepare.getTerminals().add("test.resolve:base#1.0");var withParentAsTerminal=service.prepare(prepare,Set.of()).get();
   assertTrue("A parent that is also a walk terminal must have its own descriptor",withParentAsTerminal.getDescriptors().stream().anyMatch(file->RepositoryPartAddresses.toPath(file.getPart()).equals("test/resolve/base/1.0/base-1.0-artifact.yaml")));
  }finally{browser.closeSync();}
 }

}

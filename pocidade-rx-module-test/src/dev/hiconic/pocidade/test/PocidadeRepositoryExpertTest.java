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
import java.io.*;import java.nio.file.*;import java.time.Duration;import java.util.*;import java.util.concurrent.atomic.*;import java.util.concurrent.locks.*;
import com.braintribe.devrock.mc.api.context.*;
import com.braintribe.devrock.mc.api.transitive.TransitiveResolutionContext;
import org.junit.Test;import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;import hiconic.rx.access.module.api.AccessContract;import hiconic.rx.resource.model.api.StoreResourcePayload;
import com.braintribe.model.resource.*;import com.braintribe.model.resource.source.ResourceSource;import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.artifact.compiled.*;import com.braintribe.model.artifact.essential.*;
import com.braintribe.devrock.mc.api.resolver.*;import com.braintribe.devrock.mc.core.resolver.*;import com.braintribe.devrock.mc.core.commons.ManagedFilesystemLockSupplier;import com.braintribe.devrock.mc.core.repository.local.BasicArtifactPartResolverPersistenceDelegate;import com.braintribe.devrock.mc.core.filters.AllMatchingArtifactFilterExpert;
import com.braintribe.model.service.api.ServiceRequest;import com.braintribe.model.processing.service.api.*;import com.braintribe.model.processing.service.api.aspect.DomainIdAspect;import com.braintribe.model.processing.service.common.eval.ConfigurableServiceRequestEvaluator;import com.braintribe.gm.model.reason.*;
import dev.hiconic.pocidade.model.*;import dev.hiconic.pocidade.model.api.*;import dev.hiconic.pocidade.client.PocidadeRepositoryClient;
public class PocidadeRepositoryExpertTest extends AbstractRxTest {
 private final Map<String,Artifact> fixtureArtifacts=new HashMap<>();
 private static <T>T value(Maybe<T> result){assertTrue(result.isUnsatisfied()?result.whyUnsatisfied().stringify():"",result.isSatisfied());return result.get();}
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private NativeRepository repo(PersistenceGmSession s){var r=s.create(NativeRepository.T);r.setName("expert-"+UUID.randomUUID());r.setFormat(PackageFormat.maven);var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));r.getRules().add(rule);return r;}
 private ResourceSource source(PersistenceGmSession s,byte[] bytes){var request=StoreResourcePayload.T.create();request.setDomainId("pocidade");request.setStorageId("pocidade-parts");request.setData(Resource.createTransient(()->new ByteArrayInputStream(bytes)));var source=request.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned().get().getResourceSource();var attached=(ResourceSource)s.create(source.entityType());for(var p:source.entityType().getProperties())if(!Set.of("id","globalId","partition").contains(p.getName()))p.set(attached,p.get(source));return attached;}
 private dev.hiconic.pocidade.model.Part part(PersistenceGmSession s,StoredRepository repo,String name,String type,byte[] bytes){var a=fixtureArtifacts.computeIfAbsent(repo.getName()+":"+name,key->{var created=s.create(Artifact.T);created.setRepository(repo);created.setGroupId("test.expert");created.setArtifactId(name);created.setVersion("1.0");created.setState(PublicationState.published);return created;});var p=s.create(dev.hiconic.pocidade.model.Part.T);p.setArtifact(a);p.setType(type);p.setResolvedVersion("1.0");p.setSource(source(s,bytes));p.setSize((long)bytes.length);return p;}
 private static byte[] pom(String name,String extra){return ("<project><modelVersion>4.0.0</modelVersion><groupId>test.expert</groupId><artifactId>"+name+"</artifactId><version>1.0</version>"+extra+"</project>").getBytes(java.nio.charset.StandardCharsets.UTF_8);}
 private static OperationContext walk(){return OperationContext.create().derive(a->a.set(TransitiveWalkAttribute.class,TransitiveResolutionContext.build().done()));}
 private static OperationContext independentWalk(){
  // These walks deliberately start new freshness lifetimes, even inside a CI pipeline.
  return walk().derive(a->a.set(com.braintribe.devrock.mc.api.context.ResolutionScopeAttribute.class,"test-walk-"+UUID.randomUUID()));
 }
 private static CompiledArtifactIdentification id(String name){return CompiledArtifactIdentification.parse("test.expert:"+name+"#1.0");}
 private static Path file(Path root,String name,String type){return root.resolve("test/expert/"+name+"/1.0/"+name+"-1.0."+type);}
 private static void erase(Path root)throws IOException{try(var paths=Files.walk(root)){for(var p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 @Test public void compactPreparedInventoriesKeepChecksumAvailabilityAndExplicitDownload()throws Exception{
  var s=session();var repo=repo(s);part(s,repo,"sidecars","pom",pom("sidecars",""));byte[] bytes="payload".getBytes(java.nio.charset.StandardCharsets.UTF_8);var jar=part(s,repo,"sidecars","jar",bytes);String hash=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));jar.getChecksums().put("sha256",hash);s.commit();
  var operation=walk();try(var expert=new Expert(repo.getName())){
   var sidecar=CompiledPartIdentification.from(id("sidecars"),PartIdentification.create("jar.sha256"));
   assertEquals(com.braintribe.devrock.mc.api.repository.local.PartAvailability.available,value(expert.resolver.availability(sidecar,operation)));
   assertEquals(com.braintribe.devrock.mc.api.repository.local.PartAvailability.unavailable,value(expert.resolver.availability(CompiledPartIdentification.from(id("sidecars"),PartIdentification.create("jar.sha512")),operation)));
   var target=Files.createTempDirectory("checksum-capture-");var locks=new ManagedFilesystemLockSupplier();try{
    var resolution=(DirectCacheArtifactDataResolution)value(expert.resolver.resolvePart(id("sidecars"),PartIdentification.create("jar.sha256"),null,operation));
    assertNull(resolution.downloadTo(target.resolve("sha256").toFile(),locks));assertEquals(hash+"\n",Files.readString(target.resolve("sha256")));
   }finally{locks.preDestroy();erase(target);}
   assertEquals(1,expert.prepares.get());
  }
 }
 @Test public void preparedRangeMetadataDoesNotStartAnotherOverlappingWalk()throws Exception {
  var s=session();var r=repo(s);
  part(s,r,"covered-root","pom",pom("covered-root","<dependencies><dependency><groupId>test.expert</groupId><artifactId>covered-child</artifactId><version>[1,2)</version></dependency></dependencies>"));
  part(s,r,"covered-child","pom",pom("covered-child",""));s.commit();
  var operation=walk();
  try(var expert=new Expert(r.getName())) {
   value(expert.resolver.resolvePart(id("covered-root"),PartIdentification.create("pom"),null,operation));
   assertEquals(1,expert.prepares.get());
   var dependency=CompiledDependencyIdentification.parse("test.expert:covered-child#[1,2)");
   var resolver=new com.braintribe.devrock.mc.core.resolver.BasicDependencyResolver(expert.resolver);
   assertEquals("1.0",value(resolver.resolveDependency(dependency,operation)).getVersion().asString());
   assertEquals("Metadata already covered by the first closure must not trigger another Prepare",1,expert.prepares.get());
  }
 }
 @Test public void classpathPreparationUsesTheExplicitWalkScope()throws Exception {
  var s=session();var r=repo(s);part(s,r,"classpath-intent","pom",pom("classpath-intent",""));s.commit();
  var settings=com.braintribe.devrock.mc.api.classpath.ClasspathResolutionContext.build().scope(com.braintribe.devrock.mc.api.classpath.ClasspathResolutionScope.runtime).done();
  var operation=walk().derive(a->a.set(ClasspathWalkAttribute.class,settings));
  try(var expert=new Expert(r.getName())) {
   value(expert.resolver.resolvePart(id("classpath-intent"),PartIdentification.create("pom"),null,operation));
   assertEquals(1,expert.preparations.size());
   assertEquals(PreparationMode.classpath,expert.preparations.get(0).getMode());
   assertEquals(ResolutionScope.runtime,expert.preparations.get(0).getScope());
  }
 }
 @Test public void classpathCompilerUsesCompactDescriptorsAndReusesTheirFilesystemCache()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"compact-base","pom",pom("compact-base","<packaging>pom</packaging><properties><library.version>1.0</library.version></properties>"));part(s,repository,"compact-lib","pom",pom("compact-lib",""));
  part(s,repository,"compact-app","pom",pom("compact-app","<parent><groupId>test.expert</groupId><artifactId>compact-base</artifactId><version>[1.0,1.1)</version></parent><dependencies><dependency><groupId>test.expert</groupId><artifactId>compact-lib</artifactId><version>${library.version}</version><scope>runtime</scope></dependency></dependencies>"));s.commit();
  Path root=Files.createTempDirectory("mc-compact-descriptor-");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(repository.getName())){var cache=cache(root,locks,delegate("pocidade-alias",expert.resolver));try{
   var compiler=new com.braintribe.devrock.mc.core.compiled.ArtifactCompiler();compiler.setDescriptorResolver(cache);compiler.setDeclaredArtifactResolver(identity->{throw new AssertionError("Original POM compiler was used");});
   var settings=com.braintribe.devrock.mc.api.classpath.ClasspathResolutionContext.build().scope(com.braintribe.devrock.mc.api.classpath.ClasspathResolutionScope.runtime).done();var operation=walk().derive(a->a.set(ClasspathWalkAttribute.class,settings));
   var artifact=value(compiler.resolve(id("compact-app"),operation));assertEquals("compact-lib",artifact.getDependencies().get(0).getArtifactId());assertEquals("runtime",artifact.getDependencies().get(0).getScope());assertEquals("1.0",artifact.getDependencies().get(0).getVersion().asString());value(compiler.resolve(id("compact-lib"),operation));
   Path descriptor=file(root,"compact-app","pom").resolveSibling("compact-app-1.0-artifact.yaml");assertTrue(Files.isRegularFile(descriptor));assertFalse(Files.exists(file(root,"compact-app","pom")));assertFalse(Files.exists(file(root,"compact-base","pom")));assertTrue(expert.preparations.get(0).getEffectiveDescriptors());assertFalse(expert.attempts.keySet().stream().anyMatch(key->key.contains("|pom|")));
   int before=expert.bulks.get();var next=walk().derive(a->a.set(ClasspathWalkAttribute.class,settings));value(compiler.resolve(id("compact-app"),next));assertEquals("Matching descriptor hashes reuse the warm cache without another descriptor bulk",before,expert.bulks.get());
  }finally{cache.preDestroy();}}finally{locks.preDestroy();erase(root);}
 }
 @Test public void sharedPipelineAndNewScopeReuseVerifiedWarmDescriptorsAcrossExperts()throws Exception {
  var s=session();var repository=repo(s);part(s,repository,"warm-child","pom",pom("warm-child",""));part(s,repository,"warm-root","pom",pom("warm-root","<dependencies><dependency><groupId>test.expert</groupId><artifactId>warm-child</artifactId><version>[1,2)</version></dependency></dependencies>"));s.commit();
  Path root=Files.createTempDirectory("mc-pipeline-warm-");var locks=new ManagedFilesystemLockSupplier();
  try {
   for(int attempt=0;attempt<3;attempt++)try(var expert=new Expert(repository.getName())){
    var cache=cache(root,locks,delegate("pocidade-alias",expert.resolver));try{
     String scope=attempt<2?"pipeline-one":"pipeline-two";var operation=walk().derive(a->a.set(com.braintribe.devrock.mc.api.context.ResolutionScopeAttribute.class,scope));
     value(cache.resolvePart(id("warm-root"),PartIdentification.create("pom"),null,operation));
     var dep=CompiledDependencyIdentification.parse("test.expert:warm-child#[1,2)");var resolver=new com.braintribe.devrock.mc.core.resolver.BasicDependencyResolver(cache);assertEquals("1.0",value(resolver.resolveDependency(dep,operation)).getVersion().asString());
     assertEquals(attempt==0?1:0,expert.prepares.get());assertEquals(attempt==0?1:0,expert.bulks.get());
    }finally{cache.preDestroy();}
   }
  }finally{locks.preDestroy();erase(root);}
 }
 @Test public void singleCompiledDescriptorDoesNotStartATransitivePrepareAndSupportsNoCache()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"compact-single","pom",pom("compact-single",""));s.commit();Path root=Files.createTempDirectory("mc-compact-single-");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(repository.getName())){var delegate=delegate("pocidade-alias",expert.resolver);delegate.setCachable(false);var cache=cache(root,locks,delegate);try{var artifact=value(cache.resolveCompiledDescriptor(id("compact-single"),OperationContext.create()));assertEquals("compact-single",artifact.getArtifactId());assertEquals(0,expert.prepares.get());assertEquals(1,expert.bulks.get());assertFalse(Files.exists(file(root,"compact-single","pom")));}finally{cache.preDestroy();}}finally{locks.preDestroy();erase(root);}
 }
 @Test public void ordinaryChildStillUsesFullParentPropertiesAfterACompactParentWasCached()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"mixed-base","pom",pom("mixed-base","<packaging>pom</packaging><properties><library.version>1.0</library.version></properties>"));s.commit();Path root=Files.createTempDirectory("mc-mixed-cache-"),plain=Files.createTempDirectory("mc-mixed-pom-");Files.createDirectories(file(plain,"mixed-child","pom").getParent());Files.write(file(plain,"mixed-child","pom"),pom("mixed-child","<parent><groupId>test.expert</groupId><artifactId>mixed-base</artifactId><version>1.0</version></parent><dependencies><dependency><groupId>test.expert</groupId><artifactId>library</artifactId><version>${library.version}</version></dependency></dependencies>"));var fs=new FilesystemRepositoryArtifactDataResolver();fs.setRoot(plain.toFile());fs.setRepositoryId("ordinary");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(repository.getName())){var cache=cache(root,locks,delegate("ordinary",fs),delegate("pocidade-alias",expert.resolver));try{
   var declared=new com.braintribe.devrock.mc.core.declared.DeclaredArtifactResolver();declared.setPartResolver(cache);declared.setMarshaller(new com.braintribe.artifact.declared.marshaller.DeclaredArtifactMarshaller());
   var compiler=new com.braintribe.devrock.mc.core.compiled.ArtifactCompiler();compiler.setDescriptorResolver(cache);compiler.setDeclaredArtifactResolver(declared);compiler.setDependencyResolver(new com.braintribe.devrock.mc.core.resolver.BasicDependencyResolver(cache));var compiled=new com.braintribe.devrock.mc.core.compiled.CachingCompiledArtifactResolver();compiled.setDelegate(compiler);compiler.setCompiledArtifactResolver(compiled);
   var settings=com.braintribe.devrock.mc.api.classpath.ClasspathResolutionContext.build().done();var operation=walk().derive(a->a.set(ClasspathWalkAttribute.class,settings));value(compiled.resolve(id("mixed-base"),operation));
   var child=value(compiled.resolve(id("mixed-child"),operation));assertFalse(child.getInvalid());assertEquals("1.0",child.getDependencies().get(0).getVersion().asString());assertEquals("1.0",child.getParentSolution().getSolution().getProperties().get("library.version"));assertTrue(Files.isRegularFile(file(root,"mixed-base","pom")));
  }finally{cache.preDestroy();}}finally{locks.preDestroy();erase(root);erase(plain);}
 }
 @Test public void compactRelocationsStillResolveTheTargetThroughTheNormalMixer()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"compact-old","pom",pom("compact-old","<packaging>pom</packaging><distributionManagement><relocation><artifactId>compact-new</artifactId></relocation></distributionManagement>"));part(s,repository,"compact-new","pom",pom("compact-new","<properties><chosen>remote</chosen></properties>"));s.commit();Path root=Files.createTempDirectory("mc-relocation-cache-"),plain=Files.createTempDirectory("mc-relocation-local-");Files.createDirectories(file(plain,"compact-new","pom").getParent());Files.write(file(plain,"compact-new","pom"),pom("compact-new","<properties><chosen>local</chosen></properties>"));var fs=new FilesystemRepositoryArtifactDataResolver();fs.setRoot(plain.toFile());fs.setRepositoryId("ordinary");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(repository.getName())){var local=delegate("ordinary",fs);var filter=com.braintribe.devrock.model.repository.filters.QualifiedArtifactFilter.T.create();filter.setArtifactId("compact-new");local.setArtifactFilter(com.braintribe.devrock.mc.core.filters.ArtifactFilters.forDenotation(filter));var cache=cache(root,locks,local,delegate("pocidade-alias",expert.resolver));try{
   var declared=new com.braintribe.devrock.mc.core.declared.DeclaredArtifactResolver();declared.setPartResolver(cache);declared.setMarshaller(new com.braintribe.artifact.declared.marshaller.DeclaredArtifactMarshaller());var compiler=new com.braintribe.devrock.mc.core.compiled.ArtifactCompiler();compiler.setDescriptorResolver(cache);compiler.setDeclaredArtifactResolver(declared);compiler.setDependencyResolver(new com.braintribe.devrock.mc.core.resolver.BasicDependencyResolver(cache));var redirect=new com.braintribe.devrock.mc.core.compiled.RedirectAwareCompilingArtifactResolver();redirect.setDelegate(compiler);compiler.setCompiledArtifactResolver(redirect);
   var settings=com.braintribe.devrock.mc.api.classpath.ClasspathResolutionContext.build().done();var operation=walk().derive(a->a.set(ClasspathWalkAttribute.class,settings));var target=value(redirect.resolve(id("compact-old"),operation));assertTrue(expert.attempts.containsKey("compact-old|yaml|artifact"));assertEquals("compact-new",target.getArtifactId());assertEquals("local",target.getProperties().get("chosen"));assertTrue(Files.isRegularFile(file(root,"compact-new","pom")));
  }finally{cache.preDestroy();}}finally{locks.preDestroy();erase(root);erase(plain);}
 }
 @Test public void transitiveAnalysisKeepsTheActualDescriptorInsteadOfRefetchingPoms()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"walk-leaf","pom",pom("walk-leaf",""));part(s,repository,"walk-root","pom",pom("walk-root","<dependencies><dependency><groupId>test.expert</groupId><artifactId>walk-leaf</artifactId><version>1.0</version></dependency></dependencies>"));s.commit();Path root=Files.createTempDirectory("mc-walk-descriptors-");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(repository.getName())){var cache=cache(root,locks,delegate("pocidade-alias",expert.resolver));var transitive=new com.braintribe.devrock.mc.core.resolver.transitive.BasicTransitiveDependencyResolver();try{
   var compiler=new com.braintribe.devrock.mc.core.compiled.ArtifactCompiler();compiler.setDescriptorResolver(cache);compiler.setDeclaredArtifactResolver(identity->{throw new AssertionError("Original POM compiler was used");});var compiled=new com.braintribe.devrock.mc.core.compiled.CachingCompiledArtifactResolver();compiled.setDelegate(compiler);var redirect=new com.braintribe.devrock.mc.core.compiled.RedirectAwareCompilingArtifactResolver();redirect.setDelegate(compiled);compiler.setCompiledArtifactResolver(redirect);var dependencies=new com.braintribe.devrock.mc.core.resolver.BasicDependencyResolver(cache);compiler.setDependencyResolver(dependencies);transitive.setDependencyResolver(dependencies);transitive.setArtifactDataResolver(cache);transitive.setDirectArtifactResolver(compiled);transitive.setRedirectAwareArtifactResolver(redirect);transitive.postConstruct();
   var settings=com.braintribe.devrock.mc.api.classpath.ClasspathResolutionContext.build().done();var operation=walk().derive(a->a.set(ClasspathWalkAttribute.class,settings));var terminal=CompiledDependency.from(CompiledDependencyIdentification.parse("test.expert:walk-root#1.0"));var result=transitive.resolve(TransitiveResolutionContext.build().done(),List.of(terminal),operation);assertFalse(result.hasFailed());var leaf=result.getSolutions().stream().filter(a->a.getArtifactId().equals("walk-leaf")).findFirst().orElseThrow();assertNotNull(leaf.getParts().get("artifact:yaml"));assertFalse(leaf.getParts().containsKey("pom"));assertFalse(expert.attempts.keySet().stream().anyMatch(key->key.contains("|pom|")));assertFalse(Files.exists(file(root,"walk-leaf","pom")));
  }finally{transitive.preDestroy();cache.preDestroy();}}finally{locks.preDestroy();erase(root);}
 }
 @Test public void compactDescriptorsDoNotOvertakeAnEarlierOrdinaryPom()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"compact-priority","pom",pom("compact-priority",""));s.commit();Path root=Files.createTempDirectory("mc-compact-cache-"),plain=Files.createTempDirectory("mc-compact-local-");Files.createDirectories(file(plain,"compact-priority","pom").getParent());Files.write(file(plain,"compact-priority","pom"),pom("compact-priority",""));var fs=new FilesystemRepositoryArtifactDataResolver();fs.setRoot(plain.toFile());fs.setRepositoryId("ordinary");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(repository.getName())){var cache=cache(root,locks,delegate("ordinary",fs),delegate("pocidade-alias",expert.resolver));try{var settings=com.braintribe.devrock.mc.api.classpath.ClasspathResolutionContext.build().done();var operation=walk().derive(a->a.set(ClasspathWalkAttribute.class,settings));assertTrue(cache.resolveCompiledDescriptor(id("compact-priority"),operation).isUnsatisfiedBy(com.braintribe.gm.model.reason.essential.UnsupportedOperation.T));assertEquals(0,expert.prepares.get());}finally{cache.preDestroy();}}finally{locks.preDestroy();erase(root);erase(plain);}
 }
 private final class Expert implements AutoCloseable {
  final java.util.List<String> observedScopes=new java.util.concurrent.CopyOnWriteArrayList<>();
  volatile Runnable afterBulk=()->{};
  volatile java.util.function.Consumer<BulkDownloadResult> alterBulk=ignored->{};
  volatile java.util.function.Consumer<ResolutionPreparation> alterPrepare=ignored->{};
  final AtomicInteger largestBulk=new AtomicInteger(),activeBulk=new AtomicInteger(),maxActiveBulk=new AtomicInteger();
  final java.util.concurrent.ConcurrentMap<String,AtomicInteger> attempts=new java.util.concurrent.ConcurrentHashMap<>();
  final java.util.List<PrepareResolution> preparations=new java.util.concurrent.CopyOnWriteArrayList<>();
  final AtomicInteger prepares=new AtomicInteger(),bulks=new AtomicInteger();final dev.hiconic.pocidade.client.PocidadeArtifactDataResolver resolver;
  Expert(String repository){var evaluator=new ConfigurableServiceRequestEvaluator();evaluator.setServiceProcessor(new ReasonedServiceProcessor<ServiceRequest,Object>(){public Maybe<?> processReasoned(ServiceRequestContext context,ServiceRequest request){if(request instanceof PrepareResolution || request instanceof ListRepositoryPath || request instanceof BulkDownload)observedScopes.add(((RepositoryContentRequest)request).getResolutionScope());if(request instanceof PrepareResolution preparation){prepares.incrementAndGet();preparations.add(preparation);}if(request instanceof BulkDownload bulk){bulks.incrementAndGet();largestBulk.accumulateAndGet(bulk.getEntries().size(),Math::max);maxActiveBulk.accumulateAndGet(activeBulk.incrementAndGet(),Math::max);for(var entry:bulk.getEntries())if(entry.getPart() instanceof ConventionalRepositoryPartAddress part)attempts.computeIfAbsent(part.getArtifact().getArtifactId()+"|"+part.getType()+"|"+Objects.toString(part.getClassifier(),""),ignored->new AtomicInteger()).incrementAndGet();}var evaluation=request.eval(platformContract.serviceProcessing().systemEvaluator());evaluation.setAttribute(DomainIdAspect.class,"pocidade");try{var result=evaluation.getReasoned();if(request instanceof PrepareResolution&&result.isSatisfied())alterPrepare.accept((ResolutionPreparation)result.get());if(request instanceof BulkDownload){if(result.isSatisfied())alterBulk.accept((BulkDownloadResult)result.get());afterBulk.run();}return result;}finally{if(request instanceof BulkDownload)activeBulk.decrementAndGet();}}});var client=new PocidadeRepositoryClient(repository,evaluator);
   var fallback=new EmptyRepositoryArtifactDataResolver(){@Override public Maybe<ArtifactDataResolution> resolvePart(CompiledArtifactIdentification a,PartIdentification p,com.braintribe.model.version.Version v){return Maybe.complete(new BasicArtifactDataResolution(Resource.createTransient(()->{throw new AssertionError("Maven fallback body must not be opened");})));}};
   resolver=new dev.hiconic.pocidade.client.PocidadeArtifactDataResolver(client,"pocidade-alias",fallback);
  }
  public void close(){resolver.preDestroy();}
 }
 private BasicArtifactPartResolverPersistenceDelegate delegate(String name,ArtifactDataResolver resolver){var d=new BasicArtifactPartResolverPersistenceDelegate();var r=com.braintribe.devrock.model.repository.MavenRepository.T.create();r.setName(name);r.setCachable(true);d.setRepository(r);d.setRestSupport(com.braintribe.devrock.model.repository.RepositoryRestSupport.none);d.setResolver(resolver);d.setArtifactFilter(AllMatchingArtifactFilterExpert.instance);d.setDuration(Duration.ofDays(1));return d;}
 private LocalRepositoryCachingArtifactResolver cache(Path root,ManagedFilesystemLockSupplier locks,BasicArtifactPartResolverPersistenceDelegate... delegates){var c=new LocalRepositoryCachingArtifactResolver();c.setLocalRepository(root.toFile());c.setLockProvider(locks);c.setDelegates(List.of(delegates));c.postConstruct();return c;}
 @Test public void normalCacheUsesPrefillThenStreamsPayloadWithoutOpeningMavenFallback()throws Exception{
  var s=session();var repo=repo(s);part(s,repo,"child","pom",pom("child",""));part(s,repo,"root","pom",pom("root","<dependencies><dependency><groupId>test.expert</groupId><artifactId>child</artifactId><version>1.0</version></dependency></dependencies>"));byte[] jar=new byte[200000];new Random(42).nextBytes(jar);part(s,repo,"root","jar",jar);s.commit();Path root=Files.createTempDirectory("mc-pocidade-expert-");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(repo.getName())){var walk=walk();var cache=cache(root,locks,delegate("pocidade-alias",expert.resolver));try{assertNotNull(value(cache.resolvePart(id("root"),PartIdentification.create("pom"),null,walk)));assertNotNull(value(cache.resolvePart(id("child"),PartIdentification.create("pom"),null,walk)));assertEquals("Prefill closure avoids another Prepare for child",1,expert.prepares.get());assertEquals(1,expert.bulks.get());assertNotNull(value(cache.resolvePart(id("root"),PartIdentification.create("jar"),null,walk)));assertEquals(2,expert.bulks.get());assertArrayEquals(jar,Files.readAllBytes(file(root,"root","jar")));assertTrue(Files.isRegularFile(file(root,"child","pom")));}finally{cache.preDestroy();}}finally{locks.preDestroy();erase(root);}
 }
 @Test public void earlierRepositoryWinsAndMissingPocidadePartFallsThrough()throws Exception{
  var s=session();var repo=repo(s);part(s,repo,"same","pom",pom("same","<description>remote</description>"));s.commit();Path root=Files.createTempDirectory("mc-pocidade-order-"),plain=Files.createTempDirectory("mc-plain-");Files.createDirectories(file(plain,"same","pom").getParent());Files.write(file(plain,"same","pom"),pom("same","<description>first</description>"));Files.createDirectories(file(plain,"fallback","pom").getParent());Files.write(file(plain,"fallback","pom"),pom("fallback",""));var fs=new FilesystemRepositoryArtifactDataResolver();fs.setRoot(plain.toFile());fs.setRepositoryId("ordinary");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(repo.getName())){var cache=cache(root,locks,delegate("ordinary",fs),delegate("pocidade-alias",expert.resolver));try{assertNotNull(value(cache.resolvePart(id("same"),PartIdentification.create("pom"),null,walk())));assertEquals(0,expert.prepares.get());assertTrue(Files.readString(file(root,"same","pom")).contains("first"));}finally{cache.preDestroy();}var second=cache(root,locks,delegate("pocidade-alias",expert.resolver),delegate("ordinary",fs));try{assertNotNull(value(second.resolvePart(id("fallback"),PartIdentification.create("pom"),null,walk())));assertEquals(1,expert.prepares.get());assertTrue(Files.isRegularFile(file(root,"fallback","pom")));}finally{second.preDestroy();}}finally{locks.preDestroy();erase(root);erase(plain);}
 }
 @Test public void newResolutionContextRefreshesChangedPomAlreadyInCache()throws Exception{
  var s=session();var repo=repo(s);var original=part(s,repo,"change","pom",pom("change","<description>old</description>"));s.commit();Path root=Files.createTempDirectory("mc-pocidade-refresh-");var locks=new ManagedFilesystemLockSupplier();try{for(String state:List.of("old","new")){if(state.equals("new")){byte[] updated=pom("change","<description>new</description>");original.setSource(source(s,updated));original.setSize((long)updated.length);dev.hiconic.pocidade.processing.RepositoryTestWrites.changed(s,original);s.commit();}try(var expert=new Expert(repo.getName())){var cache=cache(root,locks,delegate("pocidade-alias",expert.resolver));try{assertNotNull(value(cache.resolvePart(id("change"),PartIdentification.create("pom"))));assertTrue(Files.readString(file(root,"change","pom")).contains(state));}finally{cache.preDestroy();}}}}finally{locks.preDestroy();erase(root);}
 }
 @Test public void busyTargetIsDiscardedWithoutBlockingTheResponseDecoder()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"busy","pom",pom("busy",""));byte[] payload="concurrent producer bytes".getBytes(java.nio.charset.StandardCharsets.UTF_8);part(s,repository,"busy","jar",payload);s.commit();Path root=Files.createTempDirectory("mc-capture-contention-");var locks=new ManagedFilesystemLockSupplier();var pool=java.util.concurrent.Executors.newSingleThreadExecutor();
  try(var expert=new Expert(repository.getName())){
   var resolution=(DirectCacheArtifactDataResolution)value(expert.resolver.resolvePart(id("busy"),PartIdentification.create("jar")));Path target=file(root,"busy","jar");Files.createDirectories(target.getParent());var lock=locks.apply(target.toFile()).writeLock();var responseFinished=new java.util.concurrent.CountDownLatch(1);expert.afterBulk=responseFinished::countDown;lock.lock();java.util.concurrent.Future<Reason> download;
   try{download=pool.submit(()->resolution.downloadTo(target.toFile(),locks));assertTrue("Response decoder must finish while another producer owns the cache lock",responseFinished.await(10,java.util.concurrent.TimeUnit.SECONDS));Files.write(target,payload);}finally{lock.unlock();}
   assertNull(download.get(10,java.util.concurrent.TimeUnit.SECONDS));assertArrayEquals(payload,Files.readAllBytes(target));
  }finally{pool.shutdownNow();pool.awaitTermination(10,java.util.concurrent.TimeUnit.SECONDS);locks.preDestroy();erase(root);}
 }

 @Test public void singleQueriesDoNotPrefillAndIndependentWalksRefreshOnTheSameExpert()throws Exception{
  var s=session();var repository=repo(s);var original=part(s,repository,"isolation","pom",pom("isolation","<description>old</description>"));s.commit();Path root=Files.createTempDirectory("mc-operation-isolation-");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(repository.getName())){var cache=cache(root,locks,delegate("pocidade-alias",expert.resolver));try{
   value(cache.resolvePart(id("isolation"),PartIdentification.create("pom")));assertEquals("A single artifact request must never initiate a transitive Prepare",0,expert.prepares.get());assertFalse(expert.observedScopes.isEmpty());assertTrue("Single-request inventory and download must carry a scope",expert.observedScopes.stream().allMatch(Objects::nonNull));assertEquals(1,new HashSet<>(expert.observedScopes).size());
   value(cache.resolvePart(id("isolation"),PartIdentification.create("pom"),null,independentWalk()));assertEquals(1,expert.prepares.get());
   byte[] updated=pom("isolation","<description>new</description>");original.setSource(source(s,updated));original.setSize((long)updated.length);dev.hiconic.pocidade.processing.RepositoryTestWrites.changed(s,original);s.commit();
   value(cache.resolvePart(id("isolation"),PartIdentification.create("pom"),null,independentWalk()));assertEquals(2,expert.prepares.get());assertTrue(Files.readString(file(root,"isolation","pom")).contains("new"));
  }finally{cache.preDestroy();}}finally{locks.preDestroy();erase(root);}
 }
 @Test public void rangePreparationPrecedesVersionSelectionAndPlainMetadataStillRefreshes()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"range","pom",pom("range",""));var view=s.create(VirtualRepository.T);view.setName("expert-view-"+UUID.randomUUID());view.setFormat(PackageFormat.maven);var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));view.getRules().add(rule);var member=s.create(RepositoryDelegate.T);member.setRepository(repository);view.getDelegates().add(member);s.commit();Path root=Files.createTempDirectory("mc-operation-range-");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(view.getName())){var cache=cache(root,locks,delegate("pocidade-alias",expert.resolver));try{
   var resolver=new BasicDependencyResolver(cache);var dependency=CompiledDependencyIdentification.parse("test.expert:range#[1,2)");
   assertEquals("1.0",value(resolver.resolveDependency(dependency,walk())).getVersion().asString());assertEquals(1,expert.prepares.get());
   var added=s.create(Artifact.T);added.setRepository(repository);added.setGroupId("test.expert");added.setArtifactId("range");added.setVersion("1.5");added.setState(PublicationState.published);dev.hiconic.pocidade.processing.RepositoryTestWrites.changed(s,added);s.commit();
   int before=expert.bulks.get();assertEquals(2,value(cache.getVersionsReasoned(id("range"))).size());assertEquals("Plain metadata reads must not prepare a graph",1,expert.prepares.get());assertTrue("Plain metadata must still be revalidated without probing",expert.bulks.get()>before);
  }finally{cache.preDestroy();}}finally{locks.preDestroy();erase(root);}
 }
 @Test public void parallelBranchesShareOnePrefillState()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"parallel","pom",pom("parallel",""));s.commit();var operation=walk();var pool=java.util.concurrent.Executors.newFixedThreadPool(5);
  try(var expert=new Expert(repository.getName())){var jobs=new ArrayList<java.util.concurrent.Future<Maybe<ArtifactDataResolution>>>();for(int i=0;i<10;i++)jobs.add(pool.submit(()->expert.resolver.resolvePart(id("parallel"),PartIdentification.create("pom"),null,operation.derive(a->{}))));for(var job:jobs)value(job.get(10,java.util.concurrent.TimeUnit.SECONDS));assertEquals(1,expert.prepares.get());assertEquals(1,expert.bulks.get());}finally{pool.shutdownNow();}
 }

 @Test public void sameAliasDoesNotSharePreparationAcrossRepositoryBindings()throws Exception{
  var s=session();var first=repo(s);var second=repo(s);part(s,first,"binding","pom",pom("binding","<description>first</description>"));part(s,second,"binding","pom",pom("binding","<description>second</description>"));s.commit();var operation=walk();
  try(var a=new Expert(first.getName());var b=new Expert(second.getName())){value(a.resolver.resolvePart(id("binding"),PartIdentification.create("pom"),null,operation));value(b.resolver.resolvePart(id("binding"),PartIdentification.create("pom"),null,operation));assertEquals(1,a.prepares.get());assertEquals(1,b.prepares.get());}
 }

 private static com.braintribe.model.artifact.analysis.AnalysisArtifact analysis(String name){var a=com.braintribe.model.artifact.analysis.AnalysisArtifact.T.create();a.setGroupId("test.expert");a.setArtifactId(name);a.setVersion("1.0");return a;}
 private static com.braintribe.model.artifact.consumable.PartEnrichment enrich(String classifier,boolean mandatory,String key){var e=com.braintribe.model.artifact.consumable.PartEnrichment.T.create();e.setType("jar");e.setClassifier(classifier);e.setMandatory(mandatory);e.setKey(key);return e;}
 @Test public void enrichmentBatchesKnownPartsAndRetriesOnlyTheCorruptSubset()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"bundle","pom",pom("bundle",""));var expected=new HashMap<String,byte[]>();
  for(int i=0;i<12;i++){String classifier="c"+i;byte[] bytes=("payload-"+classifier+"-".repeat(1000)).getBytes(java.nio.charset.StandardCharsets.UTF_8);expected.put(classifier,bytes);part(s,repository,"bundle","jar",bytes).setClassifier(classifier);}s.commit();Path root=Files.createTempDirectory("mc-real-bulk-");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(repository.getName())){var cache=cache(root,locks,delegate("pocidade-alias",expert.resolver));var manager=new com.braintribe.devrock.mc.core.download.BasicPartDownloadManager();manager.setPartResolver(cache);
   try{var operation=walk();value(cache.resolvePart(id("bundle"),PartIdentification.create("pom"),null,operation));int before=expert.bulks.get();
    var corrupt=new java.util.concurrent.atomic.AtomicBoolean(true);expert.alterBulk=result->{for(var receipt:result.getEntries())if(receipt.getPart() instanceof ConventionalRepositoryPartAddress p&&"c1".equals(p.getClassifier())&&corrupt.compareAndSet(true,false))receipt.getChecksums().put("sha256","0".repeat(64));};
    var artifact=analysis("bundle");var enricher=new com.braintribe.devrock.mc.core.download.BasicPartEnricher();enricher.setPartDownloadManager(manager);
    var settings=com.braintribe.devrock.mc.api.download.PartEnrichingContext.build().enrichingExpert(a->{var entries=new ArrayList<com.braintribe.model.artifact.consumable.PartEnrichment>();for(int i=0;i<12;i++)entries.add(enrich("c"+i,true,"custom-"+i));entries.add(enrich("c0",false,"alias"));return entries;}).done();
    enricher.enrich(settings,List.of(artifact),operation);
    assertEquals(13,artifact.getParts().size());assertNull(artifact.getFailure());assertEquals(1,expert.prepares.get());assertTrue("Selected payloads must be grouped",expert.largestBulk.get()>1);assertTrue(expert.maxActiveBulk.get()<=5);assertEquals("Five initial calls plus one retry subset",6,expert.bulks.get()-before);
    for(int i=0;i<12;i++){String classifier="c"+i;assertEquals(i==1?2:1,expert.attempts.get("bundle|jar|"+classifier).get());try(var input=artifact.getParts().get("custom-"+i).getResource().openStream()){assertArrayEquals(expected.get(classifier),input.readAllBytes());}}
   }finally{manager.preDestroy();cache.preDestroy();}
  }finally{locks.preDestroy();erase(root);}
 }
 @Test public void bulkNotFoundFallsBackWithoutRetryingTheSameRepository()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"disappear","pom",pom("disappear",""));part(s,repository,"disappear","jar","remote".getBytes());s.commit();Path root=Files.createTempDirectory("mc-bulk-fallback-"),plain=Files.createTempDirectory("mc-bulk-ordinary-");Files.createDirectories(file(plain,"disappear","jar").getParent());Files.writeString(file(plain,"disappear","jar"),"fallback");var fs=new FilesystemRepositoryArtifactDataResolver();fs.setRoot(plain.toFile());fs.setRepositoryId("ordinary");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(repository.getName())){var cache=cache(root,locks,delegate("pocidade-alias",expert.resolver),delegate("ordinary",fs));var manager=new com.braintribe.devrock.mc.core.download.BasicPartDownloadManager();manager.setPartResolver(cache);
   try{var operation=walk();value(cache.resolvePart(id("disappear"),PartIdentification.create("pom"),null,operation));expert.alterBulk=result->{for(var receipt:result.getEntries())if(receipt.getPart() instanceof ConventionalRepositoryPartAddress p&&"jar".equals(p.getType())){receipt.setTransferred(false);receipt.setFailure(Reasons.build(com.braintribe.gm.model.reason.essential.NotFound.T).text("Upstream part disappeared").toReason());}};
    var a=analysis("disappear");var enricher=new com.braintribe.devrock.mc.core.download.BasicPartEnricher();enricher.setPartDownloadManager(manager);enricher.enrich(com.braintribe.devrock.mc.api.download.PartEnrichingContext.build().enrichingExpert(x->List.of(enrich(null,true,"payload"))).done(),List.of(a),operation);
    assertEquals(1,expert.attempts.get("disappear|jar|").get());assertEquals("ordinary",a.getParts().get("payload").getRepositoryOrigin());assertEquals("fallback",Files.readString(file(root,"disappear","jar")));assertNull(a.getFailure());
   }finally{manager.preDestroy();cache.preDestroy();}
  }finally{locks.preDestroy();erase(root);erase(plain);}
 }
 @Test public void bulkForbiddenIsNotRetriedAndMandatoryAndOptionalRemainDistinct()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"denied","pom",pom("denied",""));part(s,repository,"denied","jar","secret".getBytes());s.commit();Path root=Files.createTempDirectory("mc-bulk-forbidden-");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(repository.getName())){var cache=cache(root,locks,delegate("pocidade-alias",expert.resolver));var manager=new com.braintribe.devrock.mc.core.download.BasicPartDownloadManager();manager.setPartResolver(cache);
   try{var operation=walk();value(cache.resolvePart(id("denied"),PartIdentification.create("pom"),null,operation));expert.alterBulk=result->{for(var receipt:result.getEntries())if(receipt.getPart() instanceof ConventionalRepositoryPartAddress p&&"jar".equals(p.getType())){receipt.setTransferred(false);receipt.setFailure(Reasons.build(com.braintribe.gm.model.security.reason.Forbidden.T).toReason());}};
    var a=analysis("denied");var enricher=new com.braintribe.devrock.mc.core.download.BasicPartEnricher();enricher.setPartDownloadManager(manager);enricher.enrich(com.braintribe.devrock.mc.api.download.PartEnrichingContext.build().enrichingExpert(x->List.of(enrich(null,true,"required"),enrich(null,false,"optional"))).done(),List.of(a),operation);
    assertEquals(1,expert.attempts.get("denied|jar|").get());assertTrue(a.getParts().get("required").getFailure() instanceof com.braintribe.gm.model.security.reason.Forbidden);assertFalse(a.getParts().containsKey("optional"));assertNotNull(a.getFailure());assertFalse(Files.exists(file(root,"denied","jar")));
    var again=analysis("denied");enricher.enrich(com.braintribe.devrock.mc.api.download.PartEnrichingContext.build().enrichingExpert(x->List.of(enrich(null,true,"required"))).done(),List.of(again),operation);assertEquals(1,expert.attempts.get("denied|jar|").get());assertTrue(again.getParts().get("required").getFailure() instanceof com.braintribe.gm.model.security.reason.Forbidden);
   }finally{manager.preDestroy();cache.preDestroy();}
  }finally{locks.preDestroy();erase(root);}
 }

 @Test public void enrichmentDoesNotLetBulkOvertakeAnEarlierOrdinaryRepository()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"priority","pom",pom("priority",""));part(s,repository,"priority","jar","remote".getBytes());s.commit();Path root=Files.createTempDirectory("mc-bulk-priority-"),plain=Files.createTempDirectory("mc-bulk-first-");Files.createDirectories(file(plain,"priority","jar").getParent());Files.writeString(file(plain,"priority","jar"),"first");var fs=new FilesystemRepositoryArtifactDataResolver();fs.setRoot(plain.toFile());fs.setRepositoryId("ordinary");var locks=new ManagedFilesystemLockSupplier();
  try(var expert=new Expert(repository.getName())){var cache=cache(root,locks,delegate("ordinary",fs),delegate("pocidade-alias",expert.resolver));var manager=new com.braintribe.devrock.mc.core.download.BasicPartDownloadManager();manager.setPartResolver(cache);
   try{var operation=walk();value(cache.resolvePart(id("priority"),PartIdentification.create("pom"),null,operation));int before=expert.bulks.get();var a=analysis("priority");var enricher=new com.braintribe.devrock.mc.core.download.BasicPartEnricher();enricher.setPartDownloadManager(manager);enricher.enrich(com.braintribe.devrock.mc.api.download.PartEnrichingContext.build().enrichingExpert(x->List.of(enrich(null,true,"payload"))).done(),List.of(a),operation);
    assertEquals(before,expert.bulks.get());assertFalse(expert.attempts.containsKey("priority|jar|"));assertEquals("ordinary",a.getParts().get("payload").getRepositoryOrigin());assertEquals("first",Files.readString(file(root,"priority","jar")));
   }finally{manager.preDestroy();cache.preDestroy();}
  }finally{locks.preDestroy();erase(root);erase(plain);}
 }

 @Test public void bulkDrainsABusyCaptureBeforeWaitingForItsProducer()throws Exception{
  var s=session();var repository=repo(s);part(s,repository,"bulkbusy","pom",pom("bulkbusy",""));byte[] payload="another producer".getBytes(java.nio.charset.StandardCharsets.UTF_8);part(s,repository,"bulkbusy","jar",payload).setClassifier("busy");part(s,repository,"bulkbusy","jar","other".getBytes()).setClassifier("other");s.commit();Path root=Files.createTempDirectory("mc-bulk-busy-");var locks=new ManagedFilesystemLockSupplier();var pool=java.util.concurrent.Executors.newSingleThreadExecutor();
  try(var expert=new Expert(repository.getName())){var cache=cache(root,locks,delegate("pocidade-alias",expert.resolver));
   try{var operation=walk();value(cache.resolvePart(id("bulkbusy"),PartIdentification.create("pom"),null,operation));Path target=file(root,"bulkbusy","jar").resolveSibling("bulkbusy-1.0-busy.jar");Files.createDirectories(target.getParent());var lock=locks.apply(target.toFile()).writeLock();var drained=new java.util.concurrent.CountDownLatch(1);expert.alterBulk=result->{for(var receipt:result.getEntries())if(receipt.getPart() instanceof ConventionalRepositoryPartAddress p&&"busy".equals(p.getClassifier()))drained.countDown();};
    var requests=List.of(CompiledPartIdentification.from(id("bulkbusy"),PartIdentification.create("busy","jar")),CompiledPartIdentification.from(id("bulkbusy"),PartIdentification.create("other","jar")));
    lock.lock();java.util.concurrent.Future<Map<CompiledPartIdentification,Maybe<ArtifactDataResolution>>> job;
    try{job=pool.submit(()->cache.resolveBulkParts(requests,operation));assertTrue("Bulk response decoder must not wait for the file lock",drained.await(10,java.util.concurrent.TimeUnit.SECONDS));Files.write(target,payload);}finally{lock.unlock();}
    var result=job.get(10,java.util.concurrent.TimeUnit.SECONDS);assertEquals(2,result.size());for(var part:requests)value(result.get(part));assertArrayEquals(payload,Files.readAllBytes(target));
   }finally{cache.preDestroy();}
  }finally{pool.shutdownNow();pool.awaitTermination(10,java.util.concurrent.TimeUnit.SECONDS);locks.preDestroy();erase(root);}
 }

 @Test public void smallDescriptorsUseOneBulkAndOlderServersKeepTheLegacyBound()throws Exception{
  var s=session();var repo=repo(s);var dependencies=new StringBuilder("<dependencies>");
  for(int i=0;i<270;i++){String name="small-"+i;part(s,repo,name,"pom",pom(name,""));dependencies.append("<dependency><groupId>test.expert</groupId><artifactId>").append(name).append("</artifactId><version>1.0</version></dependency>");}
  dependencies.append("</dependencies>");part(s,repo,"small-root","pom",pom("small-root",dependencies.toString()));s.commit();
  try(var expert=new Expert(repo.getName())){
   value(expert.resolver.resolvePart(id("small-root"),PartIdentification.create("pom"),null,walk()));
   assertEquals("Small descriptors fit one byte-bounded request",1,expert.bulks.get());assertTrue(expert.largestBulk.get()>256);
   expert.alterPrepare=prepared->prepared.setMaxBulkEntries(0);
   int before=expert.bulks.get();value(expert.resolver.resolvePart(id("small-root"),PartIdentification.create("pom"),null,walk()));
   assertEquals("Absent capability preserves legacy entry bound",2,expert.bulks.get()-before);
  }
 }

}

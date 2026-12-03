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
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.locks.ReentrantLock;
import org.junit.Test;
import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import hiconic.rx.resource.model.api.StoreResourcePayload;
import com.braintribe.model.resource.*;
import com.braintribe.model.resource.source.ResourceSource;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;
import dev.hiconic.pocidade.processing.*;
public class EffectiveDescriptorTest extends AbstractRxTest {
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private ArtifactBrowser browser(){var b=new ArtifactBrowser(this::session,()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());var c=PocidadeConfiguration.T.create();c.setStorageId("pocidade-parts");b.setConfiguration(c);return b;}
 private void allow(PersistenceGmSession s,Repository r){var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));r.getRules().add(rule);}
 private NativeRepository repo(PersistenceGmSession s){var r=s.create(NativeRepository.T);r.setName("prepare-"+UUID.randomUUID());r.setFormat(PackageFormat.maven);allow(s,r);return r;}
 private void pom(PersistenceGmSession s,StoredRepository r,String name,String version,String body){String xml="<project><modelVersion>4.0.0</modelVersion><groupId>test.prepare</groupId><artifactId>"+name+"</artifactId><version>"+version+"</version>"+body+"</project>";var bytes=xml.getBytes(StandardCharsets.UTF_8);var store=StoreResourcePayload.T.create();store.setDomainId("pocidade");store.setStorageId("pocidade-parts");store.setData(Resource.createTransient(()->new ByteArrayInputStream(bytes)));var source=store.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned().get().getResourceSource();var attached=(ResourceSource)s.create(source.entityType());for(var p:source.entityType().getProperties())if(!Set.of("id","globalId","partition").contains(p.getName()))p.set(attached,p.get(source));var a=s.create(Artifact.T);a.setRepository(r);a.setGroupId("test.prepare");a.setArtifactId(name);a.setVersion(version);a.setState(PublicationState.published);var p=s.create(Part.T);p.setArtifact(a);p.setResolvedVersion(version);p.setType("pom");p.setSource(attached);p.setSize((long)bytes.length);}
 private void metadata(PersistenceGmSession s,StoredRepository repo,String name,List<String> versions){String xml="<metadata><groupId>test.prepare</groupId><artifactId>"+name+"</artifactId><versioning><versions>"+versions.stream().map(v->"<version>"+v+"</version>").collect(java.util.stream.Collectors.joining())+"</versions></versioning></metadata>";byte[] bytes=xml.getBytes(StandardCharsets.UTF_8);var store=StoreResourcePayload.T.create();store.setDomainId("pocidade");store.setStorageId("pocidade-parts");store.setData(Resource.createTransient(()->new ByteArrayInputStream(bytes)));var source=store.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned().get().getResourceSource();var attached=(ResourceSource)s.create(source.entityType());for(var property:source.entityType().getProperties())if(!Set.of("id","globalId","partition").contains(property.getName()))property.set(attached,property.get(source));var m=s.create(RepositoryMetadata.T);m.setRepository(repo);m.setGroupId("test.prepare");m.setArtifactId(name);m.setSource(attached);m.setSize((long)bytes.length);}

 private ArtifactAddress address(String repo,String name,String version){var a=ArtifactAddress.T.create();a.setRepositoryName(repo);a.setGroupId("test.prepare");a.setArtifactId(name);a.setVersion(version);return a;}
 private ArtifactPartPage parts(ArtifactBrowser b,String repo,String name){var r=ListArtifactParts.T.create();r.setArtifact(address(repo,name,"1.0"));return (ArtifactPartPage)b.browse(r,Set.of());}
 private InventoryPart stamp(ArtifactBrowser b,String repository,String name){var r=ListRepositoryPath.T.create();r.setRepositoryName(repository);r.setPath("test/prepare/"+name+"/1.0/"+name+"-1.0-artifact.yaml");r.setFile(true);return ((RepositoryInventory)b.browse(r,Set.of())).getFile();}
 private byte[] descriptor(ArtifactBrowser b,String repo,String name,String scope)throws Exception{var r=DownloadRepositoryFile.T.create();r.setRepositoryName(repo);r.setPath("test/prepare/"+name+"/1.0/"+name+"-1.0-artifact.yaml");r.setFile(true);r.setResolutionScope(scope);try(var in=((Resource)b.browse(r,Set.of())).openStream()){return in.readAllBytes();}}
 @Test public void listsPreviewsAndDownloadsTheSameEffectiveYamlWithoutWalkingChildren()throws Exception{
  var s=session();var repo=repo(s);pom(s,repo,"base","1.0","<packaging>pom</packaging><properties><library.version>[1,3)</library.version></properties>");
  pom(s,repo,"bom","1.0","<packaging>pom</packaging><dependencyManagement><dependencies><dependency><groupId>test.prepare</groupId><artifactId>managed</artifactId><version>2.0</version></dependency></dependencies></dependencyManagement>");
  pom(s,repo,"app","1.0","<parent><groupId>test.prepare</groupId><artifactId>base</artifactId><version>[1,2)</version></parent><dependencyManagement><dependencies><dependency><groupId>test.prepare</groupId><artifactId>bom</artifactId><version>1.0</version><type>pom</type><scope>import</scope></dependency></dependencies></dependencyManagement><dependencies><dependency><groupId>test.prepare</groupId><artifactId>missing-child</artifactId><version>\u0024{library.version}</version><scope>runtime</scope><optional>true</optional><exclusions><exclusion><groupId>legacy</groupId><artifactId>bridge</artifactId></exclusion></exclusions><?custom keep-me?></dependency><dependency><groupId>test.prepare</groupId><artifactId>managed</artifactId></dependency></dependencies>");s.commit();var b=browser();
  var file=parts(b,repo.getName(),"app").getParts().stream().filter(p->p.getFileName().equals("app-1.0-artifact.yaml")).findFirst().orElseThrow();assertEquals("artifact",file.getClassifier());assertEquals("yaml",file.getType());assertFalse(file.getLiteral());assertTrue(file.getCanPreview());assertFalse(file.getCanDelete());assertTrue(file.getPotential());assertNull(file.getSize());assertNull(file.getRevision());assertTrue(file.getChecksums().isEmpty());
  byte[] bytes=descriptor(b,repo.getName(),"app",null);assertEquals(stamp(b,repo.getName(),"app").getChecksums().get("sha256"),HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)));
  var model=com.braintribe.devrock.effective.EffectiveArtifactYaml.read(bytes);assertEquals(2,model.getDependencies().size());assertEquals("[1,3)",model.getDependencies().get(0).getSelector().getVersion());assertTrue(model.getDependencies().get(0).getOptional());assertEquals("2.0",model.getDependencies().get(1).getSelector().getVersion());assertFalse(new String(bytes,StandardCharsets.UTF_8).contains("parentSolution"));
  var selector=ArtifactPartAddress.T.create();selector.setArtifact(address(repo.getName(),"app","1.0"));selector.setClassifier("artifact");selector.setType("yaml");var preview=PreviewArtifactPart.T.create();preview.setPart(selector);var result=(PartPreview)b.partAction(preview,Set.of()).get();assertEquals("yaml",result.getLanguage());assertEquals(new String(bytes,StandardCharsets.UTF_8),result.getText());
  var listing=ListRepositoryPath.T.create();listing.setRepositoryName(repo.getName());listing.setPath("test/prepare/app/1.0/");var generated=(InventoryPart)((RepositoryInventory)b.browse(listing,Set.of())).getEntries().stream().filter(e->e.getName().equals("app-1.0-artifact.yaml")).findFirst().orElseThrow();assertTrue(generated.getPotential());assertFalse(generated.getLiteral());assertEquals("artifact",generated.getPart().getClassifier());assertFalse(stamp(b,repo.getName(),"app").getImmutable());
 }
 @Test public void unscopedDescriptorReadsDoNotConsumeFreshTransitiveScopes()throws Exception{
  var s=session();var repo=repo(s);pom(s,repo,"plain","1.0","");s.commit();
  var config=dev.hiconic.pocidade.model.configuration.PocidadeConfiguration.T.create();config.setStorageId("pocidade-parts");config.setMaxFreshnessScopes(1);
  var b=new ArtifactBrowser(this::session,()->true,new java.util.concurrent.locks.ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());b.setConfiguration(config);
  var open=OpenResolutionScope.T.create();open.setRepositoryName(repo.getName());String token=b.freshness().open(open,Set.of()).getToken();
  byte[] first=descriptor(b,repo.getName(),"plain",null);assertArrayEquals(first,descriptor(b,repo.getName(),"plain",null));assertArrayEquals(first,descriptor(b,repo.getName(),"plain",token));b.closeSync();
 }
 @Test public void listingsAdvertisePotentialGeneratorsWithoutReadingPayloads()throws Exception{
  var s=session();var repo=repo(s);pom(s,repo,"lazy","1.0","");s.commit();var calls=new java.util.concurrent.atomic.AtomicInteger();
  var evaluator=new com.braintribe.model.processing.service.common.eval.ConfigurableServiceRequestEvaluator();evaluator.setServiceProcessor((context,request)->{calls.incrementAndGet();var result=request.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned();if(result.isUnsatisfied())throw new com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling(result);return result.get();});
  var config=dev.hiconic.pocidade.model.configuration.PocidadeConfiguration.T.create();config.setStorageId("pocidade-parts");var b=new ArtifactBrowser(this::session,()->true,new java.util.concurrent.locks.ReentrantLock(),()->evaluator);b.setConfiguration(config);
  try{
   var part=parts(b,repo.getName(),"lazy").getParts().stream().filter(p->p.getFileName().equals("lazy-1.0-artifact.yaml")).findFirst().orElseThrow();assertTrue(part.getPotential());assertNull(part.getRevision());
   var listing=ListRepositoryPath.T.create();listing.setRepositoryName(repo.getName());listing.setPath("test/prepare/lazy/1.0/");listing.setIncludeChecksums(true);var page=(RepositoryInventory)b.browse(listing,Set.of());assertTrue(page.getEntries().stream().anyMatch(e->e instanceof InventoryChecksum c&&c.getPotential()&&c.getName().equals("lazy-1.0-artifact.yaml.sha256")));
   listing.setPath("test/prepare/lazy/");var metadata=(InventoryPart)((RepositoryInventory)b.browse(listing,Set.of())).getEntries().stream().filter(e->e.getName().equals("maven-metadata.xml")).findFirst().orElseThrow();assertTrue(metadata.getPotential());assertNull(metadata.getSize());assertTrue(metadata.getChecksums().isEmpty());assertEquals("Listing must not read or generate any payload",0,calls.get());
   assertTrue(descriptor(b,repo.getName(),"lazy",null).length>0);assertTrue("Actual retrieval must use resource delivery",calls.get()>0);
  }finally{b.closeSync();}
 }
 @Test public void aNewParentWithinTheRangeChangesTheSemanticRevision()throws Exception{
  var s=session();var repo=repo(s);pom(s,repo,"parent","1.0","<packaging>pom</packaging><properties><library.version>1.0</library.version></properties>");pom(s,repo,"child","1.0","<parent><groupId>test.prepare</groupId><artifactId>parent</artifactId><version>[1,2)</version></parent><dependencies><dependency><groupId>test.prepare</groupId><artifactId>library</artifactId><version>\u0024{library.version}</version></dependency></dependencies>");s.commit();var before=com.braintribe.devrock.effective.EffectiveArtifactYaml.read(descriptor(browser(),repo.getName(),"child",null));
  var next=session();var owner=(StoredRepository)next.query().entities(com.braintribe.model.processing.query.fluent.EntityQueryBuilder.from(StoredRepository.T).where().property("name").eq(repo.getName()).done()).first();pom(next,owner,"parent","1.1","<packaging>pom</packaging><properties><library.version>2.0</library.version></properties>");next.commit();var after=com.braintribe.devrock.effective.EffectiveArtifactYaml.read(descriptor(browser(),repo.getName(),"child",null));assertNotEquals(com.braintribe.devrock.effective.EffectiveArtifactFingerprint.of(before),com.braintribe.devrock.effective.EffectiveArtifactFingerprint.of(after));assertEquals("2.0",after.getDependencies().get(0).getSelector().getVersion());
 }

 @Test public void syntheticPartPermissionsAndPagingAreApplied()throws Exception{
  var s=session();var repo=repo(s);pom(s,repo,"plain","1.0","");s.commit();var b=browser();
  var names=new ArrayList<String>();for(int offset=0;offset<10;offset++){var r=ListArtifactParts.T.create();r.setArtifact(address(repo.getName(),"plain","1.0"));r.setPageLimit(1);r.setPageOffset(offset);var page=(ArtifactPartPage)b.browse(r,Set.of());page.getParts().forEach(p->names.add(p.getFileName()));if(!page.getHasMore())break;}assertEquals(2,names.size());assertEquals("plain-1.0-artifact.yaml",names.get(0));assertEquals(1,names.stream().filter("plain-1.0-artifact.yaml"::equals).count());
  var listing=ListRepositoryPath.T.create();listing.setRepositoryName(repo.getName());listing.setPath("test/prepare/plain/1.0/");var generated=(InventoryPart)((RepositoryInventory)b.browse(listing,Set.of())).getEntries().stream().filter(e->e.getName().equals("plain-1.0-artifact.yaml")).findFirst().orElseThrow();assertTrue(generated.getPotential());assertTrue(stamp(b,repo.getName(),"plain").getImmutable());
  var edit=session();var managed=(Repository)edit.query().entities(com.braintribe.model.processing.query.fluent.EntityQueryBuilder.from(Repository.T).where().property("name").eq(repo.getName()).done()).first();var deny=edit.create(RepositoryRule.T);deny.setEveryone(true);deny.setEffect(RuleEffect.deny);deny.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));var selector=edit.create(ContentSelector.T);selector.setClassifierPattern("artifact");deny.setSelector(selector);managed.getRules().add(deny);edit.commit();
  assertFalse(parts(browser(),repo.getName(),"plain").getParts().stream().anyMatch(p->p.getFileName().equals("plain-1.0-artifact.yaml")));try{descriptor(browser(),repo.getName(),"plain",null);fail("Forbidden descriptor leaked");}catch(com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling expected){assertTrue(expected.getMaybe().isUnsatisfiedBy(com.braintribe.gm.model.security.reason.Forbidden.T));}
 }
}

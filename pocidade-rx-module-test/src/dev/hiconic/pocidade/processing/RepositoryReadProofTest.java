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
public class RepositoryReadProofTest extends AbstractRxTest {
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


 @Test public void onePublicReadUsesOneValidatedPolicySessionAndNextReadStillDetectsRevocation(){
  var s=session();var repo=repo(s);pom(s,repo,"app","1.0","");s.commit();
  var created=new java.util.concurrent.atomic.AtomicInteger();
  var browser=new ArtifactBrowser(()->{created.incrementAndGet();return session();},()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());
  var config=PocidadeConfiguration.T.create();config.setStorageId("pocidade-parts");browser.setConfiguration(config);
  var open=OpenResolutionScope.T.create();open.setRepositoryName(repo.getName());String token=browser.freshness().open(open,Set.of()).getToken();
  var read=ListRepositoryPath.T.create();read.setRepositoryName(repo.getName());read.setPath("test/resolve/app/maven-metadata.xml");read.setResolutionScope(token);read.setFile(true);created.set(0);
  var result=(RepositoryInventory)browser.browse(read,Set.of());assertNotNull(result.getFile());assertEquals("Repeated policy validation/build must not open redundant sessions",1,created.get());
  s=session();var current=(Repository)s.query().entity(repo.reference()).find();var deny=s.create(RepositoryRule.T);deny.setEveryone(true);deny.setEffect(RuleEffect.deny);deny.setActions(Set.of(RepositoryAction.download));current.getRules().add(deny);s.commit();
  try{browser.browse(read,Set.of());fail("The next public call must revalidate its policy");}catch(com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling expected){assertTrue(expected.getMaybe().isUnsatisfiedBy(dev.hiconic.pocidade.model.reason.FreshnessScopeExpired.T));}
 }
}

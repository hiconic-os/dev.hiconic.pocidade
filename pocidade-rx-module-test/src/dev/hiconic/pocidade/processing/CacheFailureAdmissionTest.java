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

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;
import com.braintribe.devrock.mc.api.commons.PartIdentifications;
import com.braintribe.devrock.mc.api.resolver.ArtifactDataResolution;
import com.braintribe.devrock.mc.core.resolver.BasicArtifactDataResolution;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.*;
import com.braintribe.gm.model.reason.essential.InternalError;
import com.braintribe.model.artifact.compiled.CompiledArtifactIdentification;
import com.braintribe.model.resource.Resource;
import dev.hiconic.pocidade.model.api.*;

public class CacheFailureAdmissionTest {
 private static final String PATH="test/cache/lib/1/lib-1.pom";
 private static final CompiledArtifactIdentification ID=CompiledArtifactIdentification.parse("test.cache:lib#1");
 private static final byte[] XML="<project><modelVersion>4.0.0</modelVersion><groupId>test.cache</groupId><artifactId>lib</artifactId><version>1</version></project>".getBytes(StandardCharsets.UTF_8);
 private static String hash(byte[] bytes)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
 private static class Browser extends ArtifactBrowser {
  final AtomicInteger calls=new AtomicInteger();Reason failure;
  Browser(){super(()->{throw new AssertionError("No persistence needed");},()->true);}
  @Override java.util.function.Function<ArtifactBrowseRequest,Object> scopedReader(String repository,String token,Set<String> roles){return request->browse(request,roles);}
  @Override public Object browse(ArtifactBrowseRequest request,Set<String> roles){calls.incrementAndGet();if(failure!=null)throw new UnsatisfiedMaybeTunneling(failure.asMaybe());var inventory=RepositoryInventory.T.create();var part=InventoryPart.T.create();part.setPath(((ListRepositoryPath)request).getPath());part.setRevision("one");part.setCanDownload(true);part.setSize(1L);inventory.setFile(part);return inventory;}
 }
 private static Maybe<ArtifactDataResolution> read(PocidadeArtifactDataResolver backend){return backend.resolvePart(ID,PartIdentifications.pom,null);}
 private static PocidadeArtifactDataResolver backend(Browser browser,String scope,String binding,long generation){var backend=new PocidadeArtifactDataResolver(browser,"repository",Set.of(),scope);backend.reuseSelections(binding,generation);return backend;}
 @Test public void transientAndSecurityFailuresCanRecoverInTheSameBackendAndRemainObservable(){
  for(Reason failure:List.of(InternalError.T.create(),InvalidArgument.T.create(),com.braintribe.gm.model.security.reason.Forbidden.T.create(),dev.hiconic.pocidade.model.reason.UpstreamChecksumMismatch.T.create(),dev.hiconic.pocidade.model.reason.RepositoryNotFound.T.create())){
   var browser=new Browser();browser.failure=failure;var backend=backend(browser,"scope","policy",1);
   assertTrue(read(backend).isUnsatisfied());assertTrue(backend.accessedFiles().get(PATH).isUnsatisfied());
   browser.failure=null;assertTrue(failure.entityType().getTypeSignature(),read(backend).isSatisfied());assertEquals(2,browser.calls.get());assertTrue(backend.accessedFiles().get(PATH).isSatisfied());
  }
 }
 @Test public void exactAbsenceIsScopedPolicyBoundGenerationBoundAndCallerOwned(){
  var browser=new Browser();browser.failure=NotFound.T.create();browser.failure.setText("missing");var first=backend(browser,"scope","policy",1);
  read(first).whyUnsatisfied().setText("poison");assertEquals("missing",read(first).whyUnsatisfied().getText());assertEquals(1,browser.calls.get());
  assertEquals("missing",read(backend(browser,"scope","policy",1)).whyUnsatisfied().getText());assertEquals(1,browser.calls.get());
  read(backend(browser,"different-scope","policy",1));assertEquals(2,browser.calls.get());
  read(backend(browser,"scope","different-policy",1));assertEquals(3,browser.calls.get());
  read(backend(browser,"scope","policy",2));assertEquals(4,browser.calls.get());
  browser.resolutionModels().invalidate(false);browser.failure=null;assertTrue(read(backend(browser,"scope","policy",1)).isSatisfied());assertEquals(5,browser.calls.get());
 }
 @Test public void notFoundWithTechnicalCauseIsNotProofOfAbsence(){
  var browser=new Browser();browser.failure=Reasons.build(NotFound.T).text("incomplete lookup").cause(InternalError.T.create()).toReason();var backend=backend(browser,"scope","policy",1);
  assertTrue(read(backend).isUnsatisfied());browser.failure=null;assertTrue(read(backend).isSatisfied());assertEquals(2,browser.calls.get());
 }
 @Test public void absenceWithoutValidatedPolicyIsNotSharedBetweenBackends(){
  var browser=new Browser();browser.failure=NotFound.T.create();read(backend(browser,"scope",null,1));read(backend(browser,"scope",null,1));assertEquals(2,browser.calls.get());
 }
 @Test public void digestMismatchCannotPoisonTheDocumentCache()throws Exception{
  var cache=new ResolutionModelCaches();String expected=hash(XML);byte[] different=new String(XML,StandardCharsets.UTF_8).replace("<version>1</version>","<version>2</version>").getBytes(StandardCharsets.UTF_8);
  assertTrue(cache.declared(data(different),expected).isUnsatisfied());assertEquals("1",cache.declared(data(XML),expected).get().getVersion());assertEquals(2,cache.parses.get());
 }
 @Test public void failedStreamClosureDoesNotPublishAnOtherwiseValidDocument()throws Exception{
  var cache=new ResolutionModelCaches();var data=new BasicArtifactDataResolution(Resource.createTransient(()->new ByteArrayInputStream(XML){@Override public void close()throws IOException{throw new IOException("fixture close failure");}}));
  assertTrue(cache.declared(data,hash(XML)).isUnsatisfied());assertTrue(cache.declared(data(XML),hash(XML)).isSatisfied());assertEquals(2,cache.parses.get());
 }
 @Test public void parserFailuresAreRetriedAndDoNotBecomeSuccessfulModels()throws Exception{
  var cache=new ResolutionModelCaches();byte[] invalid="not XML".getBytes(StandardCharsets.UTF_8);assertTrue(cache.declared(data(invalid),hash(invalid)).isUnsatisfied());assertTrue(cache.declared(data(invalid),hash(invalid)).isUnsatisfied());assertEquals(2,cache.parses.get());
 }
 private static BasicArtifactDataResolution data(byte[] bytes){return new BasicArtifactDataResolution(Resource.createTransient(()->new ByteArrayInputStream(bytes)));}
}

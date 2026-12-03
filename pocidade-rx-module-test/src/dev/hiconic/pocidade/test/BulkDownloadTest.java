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
import java.io.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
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

public class BulkDownloadTest extends AbstractRxTest {
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private ArtifactBrowser browser(){var b=new ArtifactBrowser(this::session,()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());var c=PocidadeConfiguration.T.create();c.setStorageId("pocidade-parts");b.setConfiguration(c);return b;}
 private void allow(PersistenceGmSession s,Repository repo){var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));repo.getRules().add(rule);}
 private NativeRepository repo(PersistenceGmSession s){var repo=s.create(NativeRepository.T);repo.setName("bulk-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);allow(s,repo);return repo;}
 private String part(PersistenceGmSession s,StoredRepository repo,String name,byte[] data){
  var store=StoreResourcePayload.T.create();store.setDomainId("pocidade");store.setStorageId("pocidade-parts");store.setData(Resource.createTransient(()->new ByteArrayInputStream(data)));
  var source=store.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned().get().getResourceSource();
  var stored=(ResourceSource)s.create(source.entityType());for(var property:source.entityType().getProperties())if(!Set.of("id","globalId","partition").contains(property.getName()))property.set(stored,property.get(source));
  var a=s.create(Artifact.T);a.setRepository(repo);a.setGroupId("test.bulk");a.setArtifactId(name);a.setVersion("1.0");a.setState(PublicationState.published);
  var p=s.create(Part.T);p.setArtifact(a);p.setResolvedVersion("1.0");p.setType("jar");p.setSource(stored);p.setSize((long)data.length);return "test/bulk/"+name+"/1.0/"+name+"-1.0.jar";
 }
 private BulkDownload request(String repository){var r=BulkDownload.T.create();r.setRepositoryName(repository);return r;}
 private BulkDownloadEntry add(BulkDownload r,String path,OutputStream out){var e=BulkDownloadEntry.T.create();var segments=path.split("/");var artifact=ArtifactCoordinates.T.create();artifact.setGroupId(String.join(".",Arrays.copyOf(segments,segments.length-3)));artifact.setArtifactId(segments[segments.length-3]);artifact.setVersion(segments[segments.length-2]);var address=ConventionalRepositoryPartAddress.T.create();address.setArtifact(artifact);address.setType("jar");e.setPart(address);var c=CallStreamCapture.T.create();c.setGlobalId(UUID.randomUUID().toString());c.setOutputStreamProvider(()->out);e.setCapture(c);r.getEntries().add(e);return e;}
 private BulkDownloadResult transfer(BulkDownload r){return new BulkDownloadService(browser()).transfer(null,r).get();}
 private static String sha(byte[] data)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));}

 @Test public void streamsVirtualPartsToLockedTemporaryFileAndCommitsOnlyAfterVerification()throws Exception {
  var s=session();var a=repo(s);var b=repo(s);byte[] bytes=new byte[200000];new Random(42).nextBytes(bytes);
  String first=part(s,a,"first",bytes),second=part(s,b,"second",new byte[]{1,2,3});var v=s.create(VirtualRepository.T);v.setName("bulk-virtual-"+UUID.randomUUID());v.setFormat(PackageFormat.maven);v.setDelegates(java.util.stream.Stream.of(a,b).map(member->{var edge=s.create(RepositoryDelegate.T);edge.setRepository(member);edge.setExclusive(false);return edge;}).toList());allow(s,v);s.commit();
  Path folder=Files.createTempDirectory("pocidade-bulk-test-"),target=folder.resolve("first.jar"),temporary=folder.resolve("first.jar.part"),lockPath=folder.resolve("first.jar.lock");
  try(var lockChannel=FileChannel.open(lockPath,StandardOpenOption.CREATE,StandardOpenOption.WRITE);var lock=lockChannel.lock()){
   var hash=MessageDigest.getInstance("SHA-256");var output=new DigestOutputStream(Files.newOutputStream(temporary),hash);var r=request(v.getName());var entry=add(r,first,output);entry.setExpectedSha256(sha(bytes));var other=new ByteArrayOutputStream();add(r,second,other);
   // Invoke the real service domain in-process. Web-RPC binding itself is a separate integration check.
   var evaluation=r.eval(platformContract.serviceProcessing().systemEvaluator());evaluation.setAttribute(com.braintribe.model.processing.service.api.aspect.DomainIdAspect.class,"pocidade");var result=evaluation.getReasoned().get();
   assertTrue(result.getComplete());assertEquals(2,result.getEntries().size());var received=result.getEntries().get(0);
   assertFalse("Closing the capture must never publish a file",Files.exists(target));assertEquals(bytes.length,received.getSize());assertEquals(Files.size(temporary),received.getSize());assertEquals(HexFormat.of().formatHex(hash.digest()),received.getChecksums().get("sha256"));assertEquals(entry.getCapture().getGlobalId(),received.getCaptureId());assertNotNull(received.getRevision());assertArrayEquals(new byte[]{1,2,3},other.toByteArray());
   Files.move(temporary,target,StandardCopyOption.ATOMIC_MOVE);assertArrayEquals(bytes,Files.readAllBytes(target));assertTrue(lock.isValid());
  }finally{Files.deleteIfExists(temporary);Files.deleteIfExists(target);Files.deleteIfExists(lockPath);Files.deleteIfExists(folder);}
 }
 @Test public void missingForbiddenAndChangedEntriesDoNotPreventOtherTransfers(){
  var s=session();var repo=repo(s);String good=part(s,repo,"good",new byte[]{4,5}),secret=part(s,repo,"secret",new byte[]{9});var deny=s.create(RepositoryRule.T);deny.setEveryone(true);deny.setEffect(RuleEffect.deny);deny.setActions(Set.of(RepositoryAction.download));var selector=s.create(ContentSelector.T);selector.setArtifactIdPattern("secret");deny.setSelector(selector);repo.getRules().add(deny);s.commit();
  var r=request(repo.getName());var missingOut=new ByteArrayOutputStream();add(r,"test/bulk/missing/1.0/missing-1.0.jar",missingOut);var deniedOut=new ByteArrayOutputStream();add(r,secret,deniedOut);add(r,good,new ByteArrayOutputStream()).setExpectedRevision("stale");var goodOut=new ByteArrayOutputStream();add(r,good,goodOut);
  var result=transfer(r);assertFalse(result.getComplete());for(int i=0;i<3;i++){assertFalse(result.getEntries().get(i).getTransferred());assertNotNull(result.getEntries().get(i).getFailure());}assertTrue(result.getEntries().get(1).getFailure().stringify(),result.getEntries().get(1).getFailure() instanceof com.braintribe.gm.model.security.reason.MissingCredentials);assertTrue(result.getEntries().get(2).getFailure() instanceof dev.hiconic.pocidade.model.reason.PartRevisionConflict);assertTrue(result.getEntries().get(3).getTransferred());assertArrayEquals(new byte[]{4,5},goodOut.toByteArray());assertEquals(0,deniedOut.size());assertEquals(0,missingOut.size());
 }
 @Test public void closedButHashMismatchingStreamIsNotSuccessful(){var s=session();var repo=repo(s);String path=part(s,repo,"hash",new byte[]{1,2,3});s.commit();var r=request(repo.getName());var out=new ByteArrayOutputStream();add(r,path,out).setExpectedSha256("0".repeat(64));var result=transfer(r);assertFalse(result.getComplete());assertFalse(result.getEntries().get(0).getTransferred());assertNotNull(result.getEntries().get(0).getFailure());assertEquals(3,out.size());assertNotNull(result.getEntries().get(0).getChecksums().get("sha256"));}
 @Test public void rejectsDuplicateCapturesBeforeWritingAndHonorsByteBudget(){var s=session();var repo=repo(s);String path=part(s,repo,"budget",new byte[100]);s.commit();var r=request(repo.getName());var out=new ByteArrayOutputStream();var first=add(r,path,out);var second=add(r,path,out);second.getCapture().setGlobalId(first.getCapture().getGlobalId());assertTrue(new BulkDownloadService(browser()).transfer(null,r).isUnsatisfied());assertEquals(0,out.size());r.getEntries().remove(second);r.setMaxBytes(50);var result=transfer(r);assertFalse(result.getComplete());assertEquals(0,out.size());assertEquals(0,result.getEntries().get(0).getSize());}
 @Test public void streamsMoreThanTheLegacyEntryBoundAndRejectsOversizedEnvelopes(){
  var s=session();var repo=repo(s);String path=part(s,repo,"tiny",new byte[]{42});s.commit();var request=request(repo.getName());
  var output=new ByteArrayOutputStream();for(int i=0;i<300;i++)add(request,path,output);
  var result=transfer(request);assertTrue(result.getComplete());assertEquals(300,result.getEntries().size());assertEquals(300,output.size());
  var oversized=request(repo.getName());for(int i=0;i<=BulkDownload.MAX_ENTRIES;i++)add(oversized,path,new ByteArrayOutputStream());
  assertTrue(new BulkDownloadService(browser()).transfer(null,oversized).isUnsatisfied());
 }

}

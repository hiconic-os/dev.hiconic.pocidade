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
import org.junit.Test;import static org.junit.Assert.*;import java.util.*;import java.util.concurrent.atomic.*;
import com.braintribe.gm.model.reason.*;import com.braintribe.model.service.api.ServiceRequest;import com.braintribe.model.processing.service.api.*;import com.braintribe.model.processing.service.common.eval.ConfigurableServiceRequestEvaluator;
import dev.hiconic.pocidade.client.PocidadeRepositoryClient;import dev.hiconic.pocidade.model.*;import dev.hiconic.pocidade.model.api.*;
public class PocidadeUpstreamCleanupTest {
 private static final String COORDINATE="test.remote:library#1.0",KEY=UUID.randomUUID().toString();
 private final class Fixture implements AutoCloseable {
  final RepositorySyncJob job=RepositorySyncJob.T.create();final AtomicInteger plans=new AtomicInteger(),confirmations=new AtomicInteger(),resumes=new AtomicInteger();final AtomicBoolean routeSaved=new AtomicBoolean();boolean mismatch,fail,lostReply,cancel;final PocidadeUpstreamCleanup backend;
  Fixture(){job.setKey(KEY);job.setStatus(RepositorySyncStatus.paused);job.setPlanned(true);job.setPlanOnly(true);job.setTotalArtifacts(1);job.setDeletionPlanRevision("frozen");var evaluator=new ConfigurableServiceRequestEvaluator();evaluator.setServiceProcessor(new ReasonedServiceProcessor<ServiceRequest,Object>(){public Maybe<?> processReasoned(ServiceRequestContext context,ServiceRequest request){
   if(request instanceof PlanRepositoryDeletion p){assertTrue("Routing is durable before remote submission",routeSaved.get());assertEquals(KEY,p.getIdempotencyKey());assertFalse(p.getUpstream());assertTrue(p.getSelectionSource().contains("test.remote"));plans.incrementAndGet();if(lostReply){lostReply=false;throw new IllegalStateException("Lost reply after remote acceptance");}}
   else if(request instanceof GetRepositorySyncPlan){var page=RepositorySyncPlan.T.create();var entry=RepositorySyncPlanEntry.T.create();var a=ArtifactCoordinates.T.create();a.setGroupId("test.remote");a.setArtifactId(mismatch?"wrong":"library");a.setVersion("1.0");entry.setArtifact(a);entry.setCompleted(true);page.getItems().add(entry);return Maybe.complete(page);}
   else if(request instanceof ConfirmRepositoryDeletion c){assertEquals("frozen",c.getExpectedPlanRevision());confirmations.incrementAndGet();job.setPlanOnly(false);job.setStatus(fail?RepositorySyncStatus.failed:RepositorySyncStatus.completed);}
   else if(request instanceof ResumeRepositorySync){resumes.incrementAndGet();job.setStatus(RepositorySyncStatus.failed);}
   else if(request instanceof CancelRepositorySync){job.setStatus(RepositorySyncStatus.cancelled);}
   return Maybe.complete(job);
  }});backend=new PocidadeUpstreamCleanup("remote",new PocidadeRepositoryClient("remote",evaluator));}
  Set<String> execute()throws Exception{return backend.delete(List.of(new UpstreamCleanupBackend.Version(COORDINATE,"id","r",0,0)),KEY,null,key->{assertEquals(KEY,key);routeSaved.set(true);},new UpstreamCleanupBackend.Control(){public boolean stopping(){return cancel;}public void check(){}public void progress(RepositorySyncPhase p,int c,int t,String a){}});}
  public void close(){backend.close();}
 }
 @Test public void exactPreviewMustMatchCoordinatesBeforeConfirmation()throws Exception{try(var f=new Fixture()){assertEquals(Set.of(COORDINATE),f.execute());assertEquals(1,f.confirmations.get());}}
 @Test public void sameCountWithDifferentCoordinatesCannotBeConfirmed(){try(var f=new Fixture()){f.mismatch=true;assertThrows(Exception.class,f::execute);assertEquals(0,f.confirmations.get());}}
 @Test public void lostReplyCanReuseItsDurableIdempotencyKey()throws Exception{try(var f=new Fixture()){f.lostReply=true;assertThrows(Exception.class,f::execute);assertEquals(Set.of(COORDINATE),f.execute());assertEquals(2,f.plans.get());assertEquals(1,f.confirmations.get());}}
 @Test public void permanentRemoteFailureIsNotResumedInAnEndlessLoop(){try(var f=new Fixture()){f.fail=true;assertThrows(Exception.class,f::execute);assertEquals(1,f.resumes.get());}}
 @Test public void cancellationReturnsOnlyExplicitlyCompletedSelection()throws Exception{try(var f=new Fixture()){f.cancel=true;assertEquals(Set.of(COORDINATE),f.execute());assertEquals(0,f.confirmations.get());assertEquals(RepositorySyncStatus.cancelled,f.job.getStatus());}}
}

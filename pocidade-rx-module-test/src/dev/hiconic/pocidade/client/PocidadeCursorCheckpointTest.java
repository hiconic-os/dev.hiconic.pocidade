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
package dev.hiconic.pocidade.client;

import static org.junit.Assert.*;
import java.nio.file.*;
import java.util.*;
import org.junit.Test;
import com.braintribe.devrock.mc.core.commons.FileCommons;
import com.braintribe.devrock.mc.core.commons.ManagedFilesystemLockSupplier;
import com.braintribe.gm.model.reason.Maybe;
import com.braintribe.model.processing.service.api.*;
import com.braintribe.model.processing.service.common.eval.ConfigurableServiceRequestEvaluator;
import com.braintribe.model.service.api.ServiceRequest;
import dev.hiconic.pocidade.model.api.*;

public class PocidadeCursorCheckpointTest {
 @Test public void committedDeltasInvalidateOnlyMetadataAndCheckpointSurvivesNewClient()throws Exception {
  Path root=Files.createTempDirectory("pocidade-checkpoint-");var locks=new ManagedFilesystemLockSupplier();
  var evaluator=new ConfigurableServiceRequestEvaluator();var cursors=new ArrayList<String>();var heads=new ArrayList<Boolean>();
  evaluator.setServiceProcessor(new ReasonedServiceProcessor<ServiceRequest,Object>(){
   public Maybe<?> processReasoned(ServiceRequestContext context,ServiceRequest request){
    var query=(GetRepositoryChanges)request;assertFalse(query.getRefresh());cursors.add(query.getCursor());heads.add(query.getStartAtHead());
    var page=RepositoryChanges.T.create();page.setNextCursor("cursor-"+cursors.size());
    if(!query.getStartAtHead()){var change=RepositoryChange.T.create();var a=ArtifactCoordinates.T.create();a.setGroupId("test.cursor");a.setArtifactId("library");a.setVersion("1.0");change.setArtifact(a);page.getChanges().add(change);}return Maybe.complete(page);
   }
  });
  try(var client=new PocidadeRepositoryClient("repo",evaluator)){
   var checkpoint=new PocidadeCursorCheckpoint(client,"alias",root,locks);checkpoint.bootstrap();assertEquals(List.of(true),heads);
   Path metadata=root.resolve("test/cursor/library/maven-metadata-alias.xml");Files.createDirectories(metadata.getParent());Files.writeString(metadata,"metadata");
   Path pom=metadata.getParent().resolve("1.0/library-1.0.pom");Files.createDirectories(pom.getParent());Files.writeString(pom,"pom");Path jar=pom.resolveSibling("library-1.0.jar");Files.writeString(jar,"jar");
   new PocidadeCursorCheckpoint(client,"alias",root,locks).bootstrap();assertEquals("cursor-1",cursors.get(1));assertFalse(heads.get(1));
   assertTrue(Files.exists(FileCommons.markerFile(metadata.toFile()).toPath()));assertEquals("metadata",Files.readString(metadata));assertEquals("pom",Files.readString(pom));assertEquals("jar",Files.readString(jar));
   Files.delete(FileCommons.markerFile(metadata.toFile()).toPath());
   try(var paths=Files.walk(root.resolve(".pocidade"))){Path cursor=paths.filter(p->p.getFileName().toString().equals("cursor")).findFirst().orElseThrow();Files.delete(cursor);}
   new PocidadeCursorCheckpoint(client,"alias",root,locks).bootstrap();assertTrue(heads.get(2));assertTrue(Files.exists(FileCommons.markerFile(metadata.toFile()).toPath()));
  }finally{locks.preDestroy();try(var paths=Files.walk(root)){for(Path path:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(path);}}
 }
 @Test public void bootstrapCombinesDeltasAndScopeAndHandsItOffOnlyOnce()throws Exception{
  Path root=Files.createTempDirectory("pocidade-bootstrap-scope-");var locks=new ManagedFilesystemLockSupplier();var evaluator=new ConfigurableServiceRequestEvaluator();
  var modes=new ArrayList<Boolean>();
  evaluator.setServiceProcessor(new ReasonedServiceProcessor<ServiceRequest,Object>(){public Maybe<?> processReasoned(ServiceRequestContext context,ServiceRequest request){
   assertTrue("Bootstrap must not make a separate changes request",request instanceof OpenResolutionScope);var open=(OpenResolutionScope)request;modes.add(open.getTransitive());
   var changes=RepositoryChanges.T.create();changes.setNextCursor("cursor-"+modes.size());var scope=RepositoryFreshnessScope.T.create();scope.setToken("scope-"+modes.size());scope.setExpiresAt(new Date(System.currentTimeMillis()+60000));scope.setChanges(changes);return Maybe.complete(scope);
  }});
  var handoff=new PocidadeBootstrapScope();try(var client=new PocidadeRepositoryClient("repo",evaluator)){
   var bootstrap=new PocidadeRepositoryBootstrap(client,"alias",locks,handoff);assertNull(bootstrap.synchronize(root.toFile()));
   assertEquals(List.of(true),modes);String callerScope=com.braintribe.devrock.mc.api.context.ResolutionScopeAttribute.current();
   assertEquals("scope-1",handoff.claimEntry(root,callerScope).scope().getToken());
   assertNull("Bootstrap handoff is single-use, including within a pipeline scope",handoff.claimEntry(root,callerScope));
   assertEquals("scope-2",new PocidadeCursorCheckpoint(client,"alias",root,locks).open(false,null).getToken());assertEquals(List.of(true,false),modes);
   var expired=RepositoryFreshnessScope.T.create();expired.setExpiresAt(new Date(0));handoff.publish(root,expired);assertNull(handoff.claim(root));
   var valid=RepositoryFreshnessScope.T.create();valid.setExpiresAt(new Date(System.currentTimeMillis()+60000));handoff.publish(root,valid);assertNull(handoff.claim(root.resolve("other")));
  }finally{locks.preDestroy();try(var paths=Files.walk(root)){for(Path path:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(path);}}
 }

 @Test public void sharedPipelineScopeAndWarmProofSurviveIndependentClientsButNotChanges()throws Exception {
  Path root=Files.createTempDirectory("pocidade-pipeline-");var locks=new ManagedFilesystemLockSupplier();
  var evaluator=new ConfigurableServiceRequestEvaluator();var opens=new ArrayList<OpenResolutionScope>();
  evaluator.setServiceProcessor(new ReasonedServiceProcessor<ServiceRequest,Object>(){public Maybe<?> processReasoned(ServiceRequestContext context,ServiceRequest request){
   var open=(OpenResolutionScope)request;opens.add(open);
   var page=RepositoryChanges.T.create();page.setNextCursor("cursor-"+opens.size());
   if(opens.size()==3){var change=RepositoryChange.T.create();var a=ArtifactCoordinates.T.create();a.setGroupId("test.parent");a.setArtifactId("bom");a.setVersion("2");change.setArtifact(a);page.getChanges().add(change);}
   var scope=RepositoryFreshnessScope.T.create();scope.setToken("scope-"+opens.size());scope.setExpiresAt(new Date(System.currentTimeMillis()+3600000));scope.setKnownMetadataUnchanged(true);scope.setChanges(page);return Maybe.complete(scope);
  }});
  try(var client=new PocidadeRepositoryClient("repo",evaluator)){
   var first=new PocidadeCursorCheckpoint(client,"alias",root,locks);assertEquals("scope-1",first.open(true,"pipeline-1").getToken());
   var preparation=ResolutionPreparation.T.create();preparation.setComplete(true);first.remember("compile/yaml",preparation);
   var same=new PocidadeCursorCheckpoint(client,"alias",root,locks);assertEquals("scope-1",same.open(true,"pipeline-1").getToken());assertNotNull(same.warm("compile/yaml"));assertEquals(1,opens.size());
   var next=new PocidadeCursorCheckpoint(client,"alias",root,locks);next.open(true,"pipeline-2");assertNotNull(next.warm("compile/yaml"));assertFalse("Even with no XML files the cursor must be followed",opens.get(1).getStartAtHead());assertEquals("cursor-1",opens.get(1).getCursor());
   var changed=new PocidadeCursorCheckpoint(client,"alias",root,locks);changed.open(true,"pipeline-3");assertNull(changed.warm("compile/yaml"));
   first.remember("compile/yaml",preparation);assertNull("An old scope cannot resurrect invalidated proofs",changed.warm("compile/yaml"));
   assertEquals(3600,opens.get(0).getLeaseSeconds());
  }finally{locks.preDestroy();try(var paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }
 @Test public void missingMetadataProofInvalidatesWarmStateAndExpiredLeaseFailsClosed()throws Exception {
  Path root=Files.createTempDirectory("pocidade-proof-");var locks=new ManagedFilesystemLockSupplier();var evaluator=new ConfigurableServiceRequestEvaluator();
  evaluator.setServiceProcessor(new ReasonedServiceProcessor<ServiceRequest,Object>(){public Maybe<?> processReasoned(ServiceRequestContext context,ServiceRequest request){
   var page=RepositoryChanges.T.create();page.setNextCursor(UUID.randomUUID().toString());var scope=RepositoryFreshnessScope.T.create();scope.setChanges(page);scope.setToken("token");scope.setExpiresAt(new Date(System.currentTimeMillis()+3600000));return Maybe.complete(scope);
  }});
  try(var client=new PocidadeRepositoryClient("repo",evaluator)){
   var first=new PocidadeCursorCheckpoint(client,"alias",root,locks);first.open(true,"first");var p=ResolutionPreparation.T.create();p.setComplete(true);first.remember("mode",p);assertNotNull(first.warm("mode"));
   var second=new PocidadeCursorCheckpoint(client,"alias",root,locks);second.open(true,"second");assertNull(second.warm("mode"));
   Path lease;try(var paths=Files.walk(root)){lease=paths.filter(f->f.getFileName().toString().equals("scope-"+PocidadeWarmState.hash("second")+".yaml")).findFirst().orElseThrow();}
   var expired=RepositoryFreshnessScope.T.create();expired.setToken("token");expired.setExpiresAt(new Date(0));PocidadeWarmState.write(lease,expired);
   try{new PocidadeCursorCheckpoint(client,"alias",root,locks).open(true,"second");fail("Expired pipeline scope must not silently roll forward");}catch(com.braintribe.gm.model.reason.ReasonException expected){assertTrue(expected.getReason() instanceof dev.hiconic.pocidade.model.reason.FreshnessScopeExpired);}
  }finally{locks.preDestroy();try(var paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }

 @Test public void activePipelineRenewsWithoutAnotherOpenOrLosingWarmProofs()throws Exception {
  Path root=Files.createTempDirectory("pocidade-renew-");var locks=new ManagedFilesystemLockSupplier();var evaluator=new ConfigurableServiceRequestEvaluator();var calls=new ArrayList<ServiceRequest>();
  evaluator.setServiceProcessor(new ReasonedServiceProcessor<ServiceRequest,Object>(){public Maybe<?> processReasoned(ServiceRequestContext context,ServiceRequest request){calls.add(request);var scope=RepositoryFreshnessScope.T.create();scope.setToken("token-"+calls.size());scope.setExpiresAt(new Date(System.currentTimeMillis()+(request instanceof RenewResolutionScope?3600000:60000)));if(request instanceof OpenResolutionScope){var page=RepositoryChanges.T.create();page.setNextCursor("cursor");scope.setChanges(page);scope.setKnownMetadataUnchanged(true);}else{var renew=(RenewResolutionScope)request;assertEquals("token-1",renew.getResolutionScope());assertEquals(3600,renew.getLeaseSeconds());}return Maybe.complete(scope);}});
  try(var client=new PocidadeRepositoryClient("repo",evaluator)){
   var first=new PocidadeCursorCheckpoint(client,"alias",root,locks);first.open(true,"pipeline");var value=ResolutionPreparation.T.create();value.setComplete(true);first.remember("mode",value);
   var second=new PocidadeCursorCheckpoint(client,"alias",root,locks);assertEquals("token-2",second.open(true,"pipeline").getToken());assertNotNull(second.warm("mode"));assertEquals(2,calls.size());assertTrue(calls.get(1) instanceof RenewResolutionScope);
  }finally{locks.preDestroy();try(var paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }

}

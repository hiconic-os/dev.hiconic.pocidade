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
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import com.braintribe.gm.model.reason.Maybe;
import com.braintribe.model.service.api.*;
import com.braintribe.model.user.User;
import com.braintribe.model.usersession.UserSession;
import com.braintribe.model.processing.service.api.*;
import com.braintribe.model.processing.service.api.aspect.IsTrustedAspect;
import com.braintribe.model.processing.service.common.context.UserSessionAspect;
import com.braintribe.model.processing.service.commons.StandardServiceRequestContextBuilder;
import com.braintribe.model.processing.service.common.eval.ConfigurableServiceRequestEvaluator;
import com.braintribe.utils.collection.impl.AttributeContexts;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.configuration.ResolutionOperationConfiguration;

public class ResolutionOperationsTest {
 private ResolutionOperationConfiguration config(){var c=ResolutionOperationConfiguration.T.create();c.setParallelism(1);c.setMaxOperations(4);c.setMaxOperationsPerUser(2);c.getTokenKeys().put("current",Base64.getEncoder().encodeToString(new byte[32]));return c;}
 private ServiceRequestContext context(String user,Set<String> roles){var builder=new StandardServiceRequestContextBuilder(new ConfigurableServiceRequestEvaluator());
  if(user!=null){var session=UserSession.T.create();var u=User.T.create();u.setId(user);u.setName(user);session.setUser(u);session.setEffectiveRoles(roles);builder.set(UserSessionAspect.class,session);}return builder.build();}
 private final Set<String> roles=Set.of("read");
 private ResolutionOperations service(ResolutionOperationConfiguration c,String node,String boot,ResolutionOperations.Resolver resolver,ResolutionOperations.Forwarder forwarder){return new ResolutionOperations(c,InstanceId.of(node,"app"),boot,"app:access",resolver,forwarder);}
 private ResolveArtifacts request(){var r=ResolveArtifacts.T.create();r.setRepositoryName("repo");r.getTerminals().add("g:a#1.0");return r;}
 private ResolutionOperationStatus start(ResolutionOperations service){return service.start(new ResolutionOperations.Caller("u",roles),request(),AttributeContexts.empty()).get();}
 private ResolutionOperationStatus status(ResolutionOperations service,String token){return (ResolutionOperationStatus)service.access(context("u",roles),token,ResolutionOperationAction.status,-1).get();}
 private void await(BooleanSupplier condition)throws Exception{long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(!condition.getAsBoolean()&&System.nanoTime()<deadline)Thread.sleep(10);assertTrue(condition.getAsBoolean());}
 private Maybe<ArtifactResolutionResult> result(){var r=ArtifactResolutionResult.T.create();r.setRepositoryName("repo");return Maybe.complete(r);}
 @Test public void completionOwnershipCompactPollAndExplicitRelease()throws Exception{
  try(var service=service(config(),"a","boot",(r,roles,control)->{control.phase("walk");control.completed("g:a#1");return result();},(t,r)->{throw new AssertionError();})){
   String token=start(service).getToken();await(()->status(service,token).getState()==ResolutionOperationState.completed);
   var state=status(service,token);assertEquals(1,state.getPhases().get(0).getCompleted());
   var unchanged=(ResolutionOperationStatus)service.access(context("u",roles),token,ResolutionOperationAction.status,state.getRevision()).get();assertTrue(unchanged.getUnchanged());assertTrue(unchanged.getPhases().isEmpty());
   assertTrue(service.access(context("other",roles),token,ResolutionOperationAction.result,0).isUnsatisfied());
   assertTrue(service.access(context("u",Set.of()),token,ResolutionOperationAction.result,0).isUnsatisfied());
   assertTrue(service.access(context(null,Set.of()),token,ResolutionOperationAction.result,0).isUnsatisfied());
   assertTrue(service.access(context("u",roles),token,ResolutionOperationAction.result,0).isSatisfied());
   assertTrue("Reading must remain repeatable",service.access(context("u",roles),token,ResolutionOperationAction.result,0).isSatisfied());
   assertEquals(true,service.access(context("u",roles),token,ResolutionOperationAction.release,0).get());
   assertEquals(true,service.access(context("u",roles),token,ResolutionOperationAction.release,0).get());
   assertTrue(service.access(context("u",roles),token,ResolutionOperationAction.result,0).isUnsatisfied());
  }
 }
 @Test public void cancellationIsAcknowledgedOnlyAfterTheWorkerReturns()throws Exception{
  var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
  try(var service=service(config(),"a","boot",(r,roles,c)->{entered.countDown();try{release.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}c.check();return result();},(t,r)->{throw new AssertionError();})){
   String token=start(service).getToken();assertTrue(entered.await(2,TimeUnit.SECONDS));
   var cancelled=(ResolutionOperationStatus)service.access(context("u",roles),token,ResolutionOperationAction.cancel,0).get();assertEquals(ResolutionOperationState.cancelling,cancelled.getState());
   assertTrue(service.access(context("u",roles),token,ResolutionOperationAction.release,0).isUnsatisfied());
   release.countDown();await(()->status(service,token).getState()==ResolutionOperationState.cancelled);
  }finally{release.countDown();}
 }
 @Test public void anotherReplicaRoutesUsingTheTokenAndChecksTheOriginalPrincipal()throws Exception{
  var trusted=new StandardServiceRequestContextBuilder(new ConfigurableServiceRequestEvaluator()).set(IsTrustedAspect.class,true).build();
  try(var owner=service(config(),"b","boot-b",(r,roles,c)->result(),(t,r)->{throw new AssertionError();});
      var gateway=service(config(),"a","boot-a",(r,roles,c)->result(),(target,peer)->{assertEquals("b",target.getNodeId());return owner.peer(trusted,peer);})){
   String token=start(owner).getToken();await(()->status(owner,token).getState()==ResolutionOperationState.completed);
   assertTrue(gateway.access(context("u",roles),token,ResolutionOperationAction.result,0).isSatisfied());
   assertTrue(gateway.access(context("intruder",roles),token,ResolutionOperationAction.result,0).isUnsatisfiedBy(com.braintribe.gm.model.security.reason.Forbidden.T));
   var forged=ResolutionPeerRequest.T.create();forged.setToken(token);forged.setPrincipal("u");forged.getRoles().addAll(roles);forged.setAction(ResolutionOperationAction.result);
   assertTrue(owner.peer(context("u",roles),forged).isUnsatisfied());
   try(var restarted=service(config(),"b","new-boot",(r,roles,c)->result(),(t,r)->{throw new AssertionError();})){
    assertTrue(restarted.access(context("u",roles),token,ResolutionOperationAction.status,0).isUnsatisfied());
   }
  }
 }
 @Test public void completedInterestRenewsIdleExpiryButTimerActuallyRemovesAbandonedResults()throws Exception{
  var config=config();config.setRetentionSeconds(1);
  try(var service=service(config,"a","boot",(r,roles,c)->result(),(t,r)->{throw new AssertionError();})){
   String token=start(service).getToken();await(()->status(service,token).getState()==ResolutionOperationState.completed);
   for(int i=0;i<3;i++){Thread.sleep(500);assertTrue(service.access(context("u",roles),token,ResolutionOperationAction.status,0).isSatisfied());}
   Thread.sleep(2200);assertEquals(0,service.retainedOperationCount());assertTrue(service.access(context("u",roles),token,ResolutionOperationAction.result,0).isUnsatisfied());
  }
 }
}

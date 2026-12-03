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

import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import com.braintribe.devrock.mc.api.context.OperationControl;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.*;
import com.braintribe.gm.model.reason.essential.InternalError;
import com.braintribe.gm.model.security.reason.*;
import com.braintribe.model.generic.reflection.StandardCloningContext;
import com.braintribe.model.processing.service.api.ServiceRequestContext;
import com.braintribe.model.processing.service.common.context.UserSessionAspect;
import com.braintribe.model.service.api.InstanceId;
import com.braintribe.utils.collection.impl.AttributeContexts;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.configuration.ResolutionOperationConfiguration;
import dev.hiconic.pocidade.model.reason.*;

/** Bounded owner-local operations. Every access is authenticated; tokens only choose an owner. */
public final class ResolutionOperations implements AutoCloseable {
 public record Caller(String principal,Set<String> roles) { public Caller { roles=Set.copyOf(roles); } }
 @FunctionalInterface public interface Resolver { Maybe<ArtifactResolutionResult> resolve(ResolveArtifacts request,Set<String> roles,OperationControl control); }
 @FunctionalInterface public interface Forwarder { Maybe<?> call(InstanceId target,ResolutionPeerRequest request); }
 private final ResolutionOperationConfiguration configuration;
 private final ResolutionOperationTokens tokens;
 private final InstanceId owner;
 private final String incarnation;
 private final Resolver resolver;
 private final Forwarder forwarder;
 private final ThreadPoolExecutor workers;
 private final ScheduledExecutorService maintenance;
 private final Map<String,Entry> entries=new LinkedHashMap<>();
 private volatile boolean closed;

 public ResolutionOperations(ResolutionOperationConfiguration configuration,InstanceId owner,String incarnation,String audience,Resolver resolver,Forwarder forwarder){
  this.configuration=configuration;this.owner=owner;this.incarnation=Objects.requireNonNull(incarnation);this.resolver=resolver;this.forwarder=forwarder;
  if(configuration.getParallelism()<1||configuration.getMaxOperations()<configuration.getParallelism()||configuration.getMaxOperationsPerUser()<1
    ||configuration.getRetentionSeconds()<1||configuration.getTimeoutSeconds()<1||configuration.getRetentionSeconds()>86400||configuration.getTimeoutSeconds()>86400
    ||configuration.getMaxLifetimeSeconds()<configuration.getTimeoutSeconds()||configuration.getMaxLifetimeSeconds()>86400)
   throw new IllegalArgumentException("Resolution operation limits must be positive and lifetimes at most one day");
  tokens=new ResolutionOperationTokens(configuration.getTokenKeys(),configuration.getActiveKeyId(),audience);
  workers=new ThreadPoolExecutor(configuration.getParallelism(),configuration.getParallelism(),0,TimeUnit.MILLISECONDS,
    new ArrayBlockingQueue<>(configuration.getMaxOperations()),r->{var t=new Thread(r,"pocidade-resolution");t.setDaemon(true);return t;});
  maintenance=Executors.newSingleThreadScheduledExecutor(r->{var t=new Thread(r,"pocidade-resolution-expiry");t.setDaemon(true);return t;});
  maintenance.scheduleWithFixedDelay(this::maintain,1,1,TimeUnit.SECONDS);
 }
 int retainedOperationCount(){synchronized(entries){return entries.size();}}
 public boolean usesEphemeralKey(){return tokens.ephemeral();}
 public static Maybe<Caller> caller(ServiceRequestContext context){
  var session=context==null?null:context.findOrNull(UserSessionAspect.class);
  if(session==null||session.getUser()==null||session.getUser().getId()==null)
   return Reasons.build(MissingCredentials.T).text("Sign in to run an interactive resolution").toMaybe();
  return Maybe.complete(new Caller(String.valueOf((Object)session.getUser().getId()),session.getEffectiveRoles()==null?Set.of():session.getEffectiveRoles()));
 }
 public Maybe<ResolutionOperationStatus> start(ServiceRequestContext context,ResolveArtifacts request){
  var caller=caller(context);if(caller.isUnsatisfied())return caller.emptyCast();
  if(request==null)return Reasons.build(InvalidArgument.T).text("Resolution settings are required").toMaybe();
  return start(caller.get(),request,AttributeContexts.peek());
 }
 Maybe<ResolutionOperationStatus> start(Caller caller,ResolveArtifacts input,com.braintribe.common.attribute.AttributeContext attributes){
  if(input==null||input.getRepositoryName()==null||input.getRepositoryName().isBlank()||input.getRepositoryName().length()>2048
    ||input.getTerminals()==null||input.getTerminals().isEmpty()||input.getTerminals().size()>100||input.getMode()==null||input.getScope()==null
    ||input.getTerminals().stream().anyMatch(value->value==null||value.isBlank()||value.length()>2048))
   return Reasons.build(InvalidArgument.T).text("A repository, mode, scope and 1–100 terminal dependencies are required").toMaybe();
  // Only supported settings belong to a background operation, never arbitrary caller metadata or sessions.
  var request=ResolveArtifacts.T.create();request.setRepositoryName(input.getRepositoryName());request.setTerminals(new ArrayList<>(input.getTerminals()));
  request.setMode(input.getMode());request.setScope(input.getScope());request.setIncludeParents(input.getIncludeParents());request.setIncludeImports(input.getIncludeImports());
  request.setRespectExclusions(input.getRespectExclusions());request.setResolutionScope(input.getResolutionScope());
  long now=System.currentTimeMillis();Entry entry;
  synchronized(entries){
   maintainLocked(now);
   if(closed)return unavailable("Resolution service is stopping");
   long active=entries.values().stream().filter(e->e.caller.principal().equals(caller.principal())&&!e.terminal()).count();
   if(active>=configuration.getMaxOperationsPerUser())return capacity();
   while(entries.size()>=configuration.getMaxOperations()){
    var victim=entries.values().stream().filter(Entry::terminal).min(Comparator.comparingLong(e->Math.max(e.finished,e.lastAccess))).orElse(null);
    if(victim==null)return capacity();entries.remove(victim.id);
   }
   entry=new Entry(UUID.randomUUID().toString(),caller,request,now);
   entries.put(entry.id,entry);
   try{workers.execute(()->run(entry,attributes));}catch(RejectedExecutionException e){entries.remove(entry.id);return capacity();}
   return Maybe.complete(snapshot(entry,-1));
  }
 }
 private void run(Entry entry,com.braintribe.common.attribute.AttributeContext attributes){
  AttributeContexts.push(attributes);
  try{
   synchronized(entry){if(!entry.control.isCancelled())entry.state=ResolutionOperationState.running;entry.revision++;}
   entry.control.check();
   var result=resolver.resolve(entry.request,entry.caller.roles(),entry.control);
   synchronized(entry){
    entry.control.check();
    if(result.isSatisfied()){entry.result=result.get();entry.state=ResolutionOperationState.completed;}
    else{entry.failure=result.whyUnsatisfied();entry.state=ResolutionOperationState.failed;}
   }
  }catch(CancellationException e){synchronized(entry){entry.state=entry.timedOut?ResolutionOperationState.failed:ResolutionOperationState.cancelled;
    if(entry.timedOut)entry.failure=Reasons.build(Timeout.T).text("Resolution exceeded its configured time limit").toReason();}}
  catch(Throwable e){synchronized(entry){
   if(entry.control.isCancelled()){entry.state=entry.timedOut?ResolutionOperationState.failed:ResolutionOperationState.cancelled;if(entry.timedOut)entry.failure=Reasons.build(Timeout.T).text("Resolution exceeded its configured time limit").toReason();}
   else{String trace=UUID.randomUUID().toString();var reason=InternalError.from(e,"Resolution could not finish");reason.setTracebackId(trace);entry.failure=reason;entry.state=ResolutionOperationState.failed;
    com.braintribe.logging.Logger.getLogger(ResolutionOperations.class).error("Interactive resolution failed (tracebackId="+trace+")",e);}
  }}finally{
   synchronized(entry){entry.finished=System.currentTimeMillis();if(!entry.phases.isEmpty())entry.phases.get(entry.phases.size()-1).finished=entry.finished;entry.revision++;}
   AttributeContexts.pop();
  }
 }
 public Maybe<?> access(ServiceRequestContext context,String token,ResolutionOperationAction action,long revision){
  var caller=caller(context);if(caller.isUnsatisfied())return caller;
  var decoded=tokens.decode(token);if(decoded.isUnsatisfied())return decoded;
  var target=decoded.get();
  if(target.application().equals(owner.getApplicationId())&&target.node().equals(owner.getNodeId()))return local(caller.get(),target,token,action,revision);
  if(!target.application().equals(owner.getApplicationId()))return unavailable("Resolution belongs to another application");
  var peer=ResolutionPeerRequest.T.create();peer.setDomainId("internal");peer.setToken(token);peer.setPrincipal(caller.get().principal());peer.setRoles(new HashSet<>(caller.get().roles()));peer.setAction(action);peer.setKnownRevision(revision);
  var response=forwarder.call(InstanceId.of(target.node(),target.application()),peer);
  if(response.isUnsatisfiedBy(CommunicationError.T))return Reasons.build(ResolutionOperationUnavailable.T).text("The resolution owner is currently unavailable").cause(response.whyUnsatisfied()).toMaybe();
  return response;
 }
 public Maybe<?> peer(ServiceRequestContext context,ResolutionPeerRequest request){
  if(!context.isTrusted())return Reasons.build(Forbidden.T).text("Trusted peer delegation is required").toMaybe();
  if(request.getPrincipal()==null||request.getRoles()==null||request.getAction()==null)return Reasons.build(InvalidArgument.T).text("Peer operation identity and action are required").toMaybe();
  var decoded=tokens.decode(request.getToken());if(decoded.isUnsatisfied())return decoded;
  return local(new Caller(request.getPrincipal(),request.getRoles()),decoded.get(),request.getToken(),request.getAction(),request.getKnownRevision());
 }
 private Maybe<?> local(Caller caller,ResolutionOperationTokens.Owner target,String token,ResolutionOperationAction action,long revision){
  if(!target.application().equals(owner.getApplicationId())||!target.node().equals(owner.getNodeId())||!target.incarnation().equals(incarnation))
   return unavailable("The resolution owner has restarted. Start a new resolution.");
  Entry entry;synchronized(entries){maintainLocked(System.currentTimeMillis());entry=entries.get(target.operation());}
  if(entry==null&&action==ResolutionOperationAction.release)return Maybe.complete(true);
  if(entry==null)return unavailable("This resolution result is no longer retained. Start a new resolution.");
  synchronized(entry){
   if(!entry.caller.equals(caller))return Reasons.build(Forbidden.T).text("This resolution belongs to another user or an earlier permission context").toMaybe();
   entry.lastAccess=System.currentTimeMillis();
   if(action==null)return Reasons.build(InvalidArgument.T).text("Resolution operation action is required").toMaybe();
   if(action==ResolutionOperationAction.cancel&&!entry.terminal()){entry.control.cancel();entry.state=ResolutionOperationState.cancelling;entry.revision++;}
   if(action==ResolutionOperationAction.release){
    if(!entry.terminal())return Reasons.build(ResolutionOperationNotReady.T).text("Running resolutions cannot be released").toMaybe();
    // No entry lock may be held while acquiring the registry lock.
   }
   if(action==ResolutionOperationAction.result){
    if(entry.state==ResolutionOperationState.completed)return Maybe.complete(entry.result);
    if(entry.failure!=null)return entry.failure.asMaybe();
    return Reasons.build(ResolutionOperationNotReady.T).text("The resolution has not completed").toMaybe();
   }
   if(action!=ResolutionOperationAction.release)return Maybe.complete(snapshot(entry,revision));
  }
  synchronized(entries){entries.remove(target.operation(),entry);}
  return Maybe.complete(true);
 }
 private ResolutionOperationStatus snapshot(Entry entry,long known){synchronized(entry){
  var status=ResolutionOperationStatus.T.create();status.setToken(entry.token);status.setState(entry.finished==0&&entry.terminal()?(entry.control.isCancelled()?ResolutionOperationState.cancelling:ResolutionOperationState.running):entry.state);status.setRevision(entry.revision);status.setStartedAt(entry.created);
  status.setExpiresAt(entry.finished==0?entry.tokenExpires:Math.min(entry.tokenExpires,Math.max(entry.finished,entry.lastAccess)+configuration.getRetentionSeconds()*1000));
  status.setUnchanged(known==entry.revision);
  if(status.getUnchanged())return status;
  status.setRequest(entry.request.clone(new StandardCloningContext()));status.setFailure(entry.failure);
  for(var phase:entry.phases){var item=ResolutionOperationPhase.T.create();item.setName(phase.name);item.setStartedAt(phase.started);item.setFinishedAt(phase.finished);item.setCompleted(phase.completed);item.setActivity(phase.activity);status.getPhases().add(item);}
  return status;
 }}
 private void maintain(){try{synchronized(entries){maintainLocked(System.currentTimeMillis());}}catch(Exception e){com.braintribe.logging.Logger.getLogger(ResolutionOperations.class).warn("Resolution operation maintenance failed",e);}}
 private void maintainLocked(long now){entries.values().removeIf(entry->{synchronized(entry){
  if(!entry.terminal()&&now>=entry.created+configuration.getTimeoutSeconds()*1000){entry.timedOut=true;entry.control.cancel();entry.state=ResolutionOperationState.cancelling;entry.revision++;}
  return entry.finished>0&&now>=Math.min(entry.tokenExpires,Math.max(entry.finished,entry.lastAccess)+configuration.getRetentionSeconds()*1000);
 }});}
 private static <T> Maybe<T> unavailable(String message){return Reasons.build(ResolutionOperationUnavailable.T).text(message).toMaybe();}
 private static <T> Maybe<T> capacity(){return Reasons.build(ResolutionOperationCapacityExceeded.T).text("Too many active resolutions. Wait for a running resolution to finish.").toMaybe();}
 private final class Entry {
  final String id,token;final Caller caller;final ResolveArtifacts request;final long created,tokenExpires;final OperationControl control;
  final List<Phase> phases=new ArrayList<>();long revision=1,finished,lastAccess;boolean timedOut;ResolutionOperationState state=ResolutionOperationState.queued;ArtifactResolutionResult result;Reason failure;
  Entry(String id,Caller caller,ResolveArtifacts request,long now){this.id=id;this.caller=caller;this.request=request;created=now;lastAccess=now;tokenExpires=now+configuration.getMaxLifetimeSeconds()*1000;
   token=tokens.encode(new ResolutionOperationTokens.Owner(id,owner.getApplicationId(),owner.getNodeId(),incarnation,tokenExpires));control=new OperationControl(progress->{synchronized(this){
    long time=System.currentTimeMillis();Phase phase=phases.isEmpty()?null:phases.get(phases.size()-1);
    if(phase==null||!phase.name.equals(progress.phase())){if(phase!=null)phase.finished=time;phase=new Phase(progress.phase(),time);phases.add(phase);}
    phase.activity=progress.activity();phase.completed=Math.max(phase.completed,progress.completed());revision++;
   }});
  }
  synchronized boolean terminal(){return state==ResolutionOperationState.completed||state==ResolutionOperationState.failed||state==ResolutionOperationState.cancelled;}
 }
 private static final class Phase{final String name;final long started;long finished,completed;String activity="";Phase(String name,long time){this.name=name;started=time;}}
 @Override public void close(){
  synchronized(entries){if(closed)return;closed=true;entries.values().forEach(e->{synchronized(e){if(!e.terminal()){e.control.cancel();e.state=ResolutionOperationState.cancelling;e.revision++;}}});}
  maintenance.shutdownNow();workers.shutdown();try{if(!workers.awaitTermination(5,TimeUnit.SECONDS))workers.shutdownNow();}catch(InterruptedException e){workers.shutdownNow();Thread.currentThread().interrupt();}
  finally{synchronized(entries){entries.clear();}}
 }
}

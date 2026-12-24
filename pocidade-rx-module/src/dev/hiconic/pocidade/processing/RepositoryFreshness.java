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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.Lock;
import java.util.function.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import com.braintribe.gm.model.reason.*;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.reason.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;

/** Durable change journal plus bounded, principal/policy-bound freshness scopes. No content authorization bypass. */
public final class RepositoryFreshness {
 private final Supplier<PersistenceGmSession> sessions;
 private RepositoryGraphLoader graphLoader;
 private RepositoryMemory memory;
 void setMemory(RepositoryMemory value){memory=value;}
 void clearScopes(){synchronized(walks){walks.clear();}}
 void setGraphLoader(RepositoryGraphLoader value){graphLoader=value;}
 private final BooleanSupplier security;
 interface ViewPreparation {Map<String,CompiledRepositoryView> prepare(String repository,Set<String> roles,boolean force);}
 private ViewPreparation viewPreparation=(repository,roles,force)->Map.of();
 private java.util.function.BiPredicate<Map<String,CompiledRepositoryView>,Set<String>> compatible=(views,roles)->true;
 void setViewCompatibility(java.util.function.BiPredicate<Map<String,CompiledRepositoryView>,Set<String>> value){compatible=value;}
 private final Object[] walkLocks=new Object[64];
 {Arrays.setAll(walkLocks,index->new Object());}
 void setViewPreparation(ViewPreparation value){viewPreparation=value;}

 private final Lock mutation;
 private final PocidadeConfiguration configuration;
 private volatile boolean ready;
 private final Map<String,Walk> walks=new LinkedHashMap<>();
 private final ConcurrentMap<String,Object> sourceLocks=new ConcurrentHashMap<>();
 private RepositoryChangeSources sources;
 static final class AccessProof {
  final RepositoryFreshness authority;final String token,repository;final Set<String> roles;final Walk walk;
  AccessProof(RepositoryFreshness authority,String token,String repository,Set<String> roles,Walk walk){this.authority=authority;this.token=token;this.repository=repository;this.roles=Set.copyOf(roles);this.walk=walk;}
 }
 private record Validated(Walk walk,ArtifactBrowser.Scope scope){}
 private static final class Walk {
  final String id,binding;final long expires;final java.util.concurrent.atomic.AtomicLong lease;final boolean transitive;final int depth;
  final Map<String,CompiledRepositoryView> views;
  final ConcurrentMap<String,CompletableFuture<Boolean>> files;
  final ConcurrentMap<String,java.util.function.Predicate<RepositoryPolicies.Address>> memberships;
  Walk(String id,String binding,long expires,boolean transitive,int depth,Map<String,CompiledRepositoryView> views){this(id,binding,expires,transitive,depth,views,new ConcurrentHashMap<>(),new java.util.concurrent.atomic.AtomicLong(expires),new ConcurrentHashMap<>());}
  Walk(String id,String binding,long expires,boolean transitive,int depth,Map<String,CompiledRepositoryView> views,ConcurrentMap<String,CompletableFuture<Boolean>> files,java.util.concurrent.atomic.AtomicLong lease,ConcurrentMap<String,java.util.function.Predicate<RepositoryPolicies.Address>> memberships){this.memberships=memberships;this.lease=lease;this.id=id;this.binding=binding;this.expires=expires;this.transitive=transitive;this.depth=depth;this.views=Map.copyOf(views);this.files=files;}
 }
 RepositoryFreshness(Supplier<PersistenceGmSession> sessions,BooleanSupplier security,Lock mutation,PocidadeConfiguration configuration){this.sessions=sessions;this.security=security;this.mutation=mutation;this.configuration=configuration;}
 void setSources(RepositoryChangeSources sources){this.sources=sources;}
 void forgetRepository(String name){if(sources!=null)sources.forget(name);}
 void ensureJournal(){if(ready)return;mutation.lock();try{if(!ready){var session=sessions.get();RepositoryJournal.seed(session);session.commit();ready=true;}}finally{mutation.unlock();}}
 private ArtifactBrowser.Scope scope(String repository,Set<String> roles){
  return scope(repository,roles,viewPreparation.prepare(repository,roles,false));
 }
 private ArtifactBrowser.Scope scope(String repository,Set<String> roles,Map<String,CompiledRepositoryView> views){
  if(repository==null||repository.isBlank())throw new IllegalArgumentException("Repository required");
  var session=sessions.get();Repository root=session.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(repository).done()).first();
  if(root==null){var reason=RepositoryNotFound.T.create();reason.setRepositoryName(repository);reason.setText("Repository does not exist");throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}
  if(root.getFormat()!=PackageFormat.maven)throw new IllegalArgumentException("Maven repository required");
  return attach(new ArtifactBrowser.Scope(session,repository,roles,!security.getAsBoolean(),false,views,graphLoader));
 }
 ArtifactBrowser.Scope attach(ArtifactBrowser.Scope scope){if(sources!=null){
  var catalogs=new java.util.concurrent.ConcurrentHashMap<String,List<RepositoryIndexSnapshots.Coordinate>>();
  var refreshed=java.util.concurrent.ConcurrentHashMap.<String>newKeySet();
  scope.catalog=(repository,refresh)->{
   if(refresh&&refreshed.add(repository.getName())){var value=sources.catalog(repository,true);catalogs.put(repository.getName(),value);return value;}
   return catalogs.computeIfAbsent(repository.getName(),ignored->sources.catalog(repository,false));
  };scope.membership=(repository,address,sealed)->{
  var proof=scope.freshnessProof;if(proof!=null)return proof.walk.memberships.computeIfAbsent(repository.getName(),ignored->sources.membership(repository)).test(address);
  return sources.permits(repository,address,sealed);
 };}return scope;}
 void checkReadLease(ArtifactBrowser.Scope scope,String token,String repository){if(token!=null)provenWalk(token,scope,repository);}
 private String policyBinding(String repository,Set<String> roles){return repository+":"+MetadataFingerprint.of("$scope-policy",new ArtifactBrowser.Scope(sessions.get(),repository,roles,!security.getAsBoolean(),true,Map.of(),graphLoader),List.of(),List.of());}
 private String binding(String repository,ArtifactBrowser.Scope scope){return repository+":"+MetadataFingerprint.of("$freshness",scope,List.of(),List.of());}
 public RepositoryFreshnessScope open(OpenResolutionScope request,Set<String> roles){
        try(var resolutionTrace=ResolutionTrace.phase("scope.open",request.getRepositoryName(),"")){
  ensureJournal();if(request.getDepth()<0||request.getDepth()>8)throw new IllegalArgumentException("Maximum upstream freshness depth exceeded");
  var views=viewPreparation.prepare(request.getRepositoryName(),roles,true);var initial=scope(request.getRepositoryName(),roles,views);
  refreshSources(initial,request.getTransitive(),request.getDepth());
  var current=scope(request.getRepositoryName(),roles,views);String binding=binding(request.getRepositoryName(),current);
  var walk=new Walk(UUID.randomUUID().toString(),binding,System.currentTimeMillis()+scopeLifetimeMillis(request.getLeaseSeconds()),request.getTransitive(),request.getDepth(),views);
  var clock=RepositoryJournal.clock(sessions.get());
  String token="scope1."+encrypt(clock.getEpoch()+"|"+hash(binding)+"|"+hash(policyBinding(request.getRepositoryName(),roles))+"|"+walk.expires+"|"+walk.transitive+"|"+walk.depth+"|"+walk.id,clock.getSecret());
  // Validate the cursor before publishing a token; a rejected cursor consumes no scope capacity.
  var changes=page(request.getRepositoryName(),request.getCursor(),request.getLimit(),current,request.getStartAtHead());
  synchronized(walks){walks.values().removeIf(w->w.expires<=System.currentTimeMillis());if(walks.size()>=Objects.requireNonNullElse(configuration.getMaxFreshnessScopes(),10000))throw new IllegalStateException("Freshness scope capacity exhausted");walks.put(token,walk);}
  var result=RepositoryFreshnessScope.T.create();result.setToken(token);result.setExpiresAt(new Date(walk.expires));result.setChanges(changes);return result;

        }
}
 public RepositoryChanges changes(GetRepositoryChanges request,Set<String> roles){
  ensureJournal();var current=scopeFor(request.getResolutionScope(),request.getRepositoryName(),roles);
  if(request.getResolutionScope()==null&&request.getRefresh()){refreshSources(current,false,0);current=scopeFor(null,request.getRepositoryName(),roles);}
  return page(request.getRepositoryName(),request.getCursor(),request.getLimit(),current,request.getStartAtHead());
 }
 private long scopeLifetimeMillis(int requested){if(requested<0||requested>3600)throw new IllegalArgumentException("Scope lifetime must be 0..3600 seconds");long seconds=requested==0?Objects.requireNonNullElse(configuration.getFreshnessScopeSeconds(),300L):requested;if(seconds<1||seconds>3600)throw new IllegalArgumentException("Scope lifetime must be 1..3600 seconds");return seconds*1000;}
 private Walk knownIdentity(String id){synchronized(walks){return walks.values().stream().filter(w->w.id.equals(id)&&w.expires>System.currentTimeMillis()).max(Comparator.comparingLong(w->w.expires)).orElse(null);}}
 /** Renew the lease, retaining the same logical scope, metadata-once state and compiled cache identity. */
 public RepositoryFreshnessScope renew(RenewResolutionScope request,Set<String> roles){
  var previous=validate(request.getResolutionScope(),request.getRepositoryName(),roles);
  var walk=new Walk(previous.id,previous.binding,System.currentTimeMillis()+scopeLifetimeMillis(request.getLeaseSeconds()),previous.transitive,previous.depth,previous.views,previous.files,previous.lease,previous.memberships);
  previous.lease.accumulateAndGet(walk.expires,Math::max);
  var clock=RepositoryJournal.clock(sessions.get());
  String token="scope1."+encrypt(clock.getEpoch()+"|"+hash(walk.binding)+"|"+hash(policyBinding(request.getRepositoryName(),roles))+"|"+walk.expires+"|"+walk.transitive+"|"+walk.depth+"|"+walk.id,clock.getSecret());
  synchronized(walks){walks.values().removeIf(w->w.expires<=System.currentTimeMillis());if(walks.size()>=Objects.requireNonNullElse(configuration.getMaxFreshnessScopes(),10000))throw new IllegalStateException("Freshness scope capacity exhausted");walks.put(token,walk);}
  var result=RepositoryFreshnessScope.T.create();result.setToken(token);result.setExpiresAt(new Date(walk.expires));return result;
 }
 /** Call only after normal scope validation; token rotation does not create a new compilation universe. */
 String modelScope(String token,String repository){var walk=known(token);if(walk==null)expired(repository);return "logical-scope:"+walk.id;}
 private Walk known(String token){synchronized(walks){var walk=walks.get(token);if(walk!=null&&walk.expires<=System.currentTimeMillis()){walks.remove(token);return null;}return walk;}}
 private static void expired(String repository){var reason=FreshnessScopeExpired.T.create();reason.setRepositoryName(repository);reason.setText("Freshness scope expired or no longer matches repository policy, caller roles or compiled views");throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}
 private Validated validateAccess(String token,String repository,Set<String> roles){
        try(var resolutionTrace=ResolutionTrace.phase("scope.validate",repository,"")){
  Walk walk=known(token);
  if(walk==null){
   // No affinity requirement: authenticate claims before doing an expensive refresh on this replica.
   String expected,policy,id;long expires;boolean transitive;int depth;
   try{ensureJournal();if(token==null||!token.startsWith("scope1.")||token.length()>4096)throw new IllegalArgumentException();var clock=RepositoryJournal.clock(sessions.get());String[] p=decrypt(token.substring(7),clock.getSecret()).split("\\|",-1);
    if(p.length!=7||!p[0].equals(clock.getEpoch())||!Set.of("true","false").contains(p[4]))throw new IllegalArgumentException();expected=p[1];policy=p[2];expires=Long.parseLong(p[3]);transitive=Boolean.parseBoolean(p[4]);depth=Integer.parseInt(p[5]);id=UUID.fromString(p[6]).toString();
    if(expires<=System.currentTimeMillis()||expires>System.currentTimeMillis()+3600000L||depth<0||depth>8)throw new IllegalArgumentException();
   }catch(Exception e){expired(repository);throw new AssertionError();}
   synchronized(walkLocks[Math.floorMod(id.hashCode(),walkLocks.length)]){
    walk=known(token);
    if(walk==null){
     // Check binding before refresh too; a valid token for another policy is not a refresh permit.
     if(!policy.equals(hash(policyBinding(repository,roles))))expired(repository);
     Walk previous=knownIdentity(id);
     if(previous!=null){
      if(!expected.equals(hash(previous.binding))||previous.transitive!=transitive||previous.depth!=depth)expired(repository);
      walk=new Walk(id,previous.binding,expires,transitive,depth,previous.views,previous.files,previous.lease,previous.memberships);
     }else{
      var views=viewPreparation.prepare(repository,roles,true);var current=scope(repository,roles,views);
      refreshSources(current,transitive,depth);
      current=scope(repository,roles,views);String binding=binding(repository,current);
      if(!expected.equals(hash(binding))||expires<=System.currentTimeMillis())expired(repository);
      walk=new Walk(id,binding,expires,transitive,depth,views);
     }
     synchronized(walks){walks.values().removeIf(w->w.expires<=System.currentTimeMillis());if(walks.size()>=Objects.requireNonNullElse(configuration.getMaxFreshnessScopes(),10000))throw new IllegalStateException("Freshness scope capacity exhausted");walks.put(token,walk);}
    }
   }
  }
  if(!compatible.test(walk.views,roles)){synchronized(walks){walks.remove(token);}expired(repository);}
  var checked=scope(repository,roles,walk.views);
  if(!walk.binding.equals(binding(repository,checked))){synchronized(walks){walks.remove(token);}expired(repository);}
  walk.lease.accumulateAndGet(walk.expires,Math::max);
  checked.freshnessProof=new AccessProof(this,token,repository,roles,walk);
  return new Validated(walk,checked);

        }
}
 private Walk validate(String token,String repository,Set<String> roles){return validateAccess(token,repository,roles).walk();}
 private Walk provenWalk(String token,ArtifactBrowser.Scope scope,String repository){
  var proof=scope.freshnessProof;
  if(proof!=null&&proof.authority==this&&Objects.equals(proof.token,token)&&proof.repository.equals(repository)&&proof.roles.equals(scope.roles)&&proof.walk.lease.get()>System.currentTimeMillis())return proof.walk;
  return validate(token,repository,scope.roles);
 }
 void inheritProof(ArtifactBrowser.Scope parent,ArtifactBrowser.Scope current,String token,String repository){
  current.membership=parent.membership;current.catalog=parent.catalog;
  if(token==null||parent.freshnessProof==null)return;
  var walk=provenWalk(token,parent,repository);
  if(!walk.binding.equals(binding(repository,current))){synchronized(walks){walks.remove(token);}expired(repository);}
  current.freshnessProof=parent.freshnessProof;
 }
 /** Scoped requests reuse compiled views on this replica; an unknown authenticated token is reconstructed. */
 ArtifactBrowser.Scope scopeFor(String token,String repository,Set<String> roles){
  if(token==null){var views=viewPreparation.prepare(repository,roles,false);var checked=new ArtifactBrowser.Scope(sessions.get(),repository,roles,!security.getAsBoolean(),false,views,graphLoader);if(memory!=null&&memory.enabled()){ensureJournal();memory.synchronize();checked.memory=memory;}return attach(checked);}
  var checked=validateAccess(token,repository,roles).scope();if(memory!=null&&memory.enabled()){ensureJournal();memory.synchronize();checked.memory=memory;}return checked;
 }
 void validateScope(String token,String repository,Set<String> roles){if(token!=null)validate(token,repository,roles);}
 /** Same-policy new scopes may reuse immutable physical selections, not compilation decisions. */
 String modelBinding(String token,String repository,Set<String> roles){return validate(token,repository,roles).binding;}
 /** Content-address bindings must include the current policy/view selection, also without a token. */
 String descriptorBinding(ArtifactBrowser.Scope scope,String token,String repository){
  return token==null?binding(repository,scope):provenWalk(token,scope,repository).binding;
 }
 boolean once(String token,ArtifactBrowser.Scope scope,String repository,String owner,String path,Supplier<Boolean> work){
  if(token==null)return work.get();var walk=provenWalk(token,scope,repository);String key=owner+"/"+path;
  var mine=new CompletableFuture<Boolean>();var existing=walk.files.putIfAbsent(key,mine);
  if(existing!=null)try{return existing.join();}catch(CompletionException e){if(e.getCause() instanceof RuntimeException cause)throw cause;throw e;}
  try{boolean changed=work.get();mine.complete(changed);return changed;}catch(RuntimeException|Error e){mine.completeExceptionally(e);walk.files.remove(key,mine);throw e;}
 }
 boolean fresh(Part part,ArtifactBrowser.Scope scope,String repository,String token){
  if(!(part instanceof RepositoryMetadata metadata))return true; // All fetched non-metadata addresses are immutable.
  String owner=metadata.getRepository().getName();var address=new RepositoryPolicies.Address(metadata.getGroupId(),metadata.getArtifactId(),metadata.getVersion(),null,null);
  if(scope.sealed(owner,address))return true;
  if(token==null){
   // Definition walks cannot open ordinary scopes while those very views are being prepared.
   // Their resolver already coalesces metadata per walk; preserve fresh evaluation without recursion.
   if(scope.definition)return false;
   long seconds=Math.max(0,Objects.requireNonNullElse(configuration.getProxyMutableTtlSeconds(),60L));
   Date validated=metadata.getLastValidatedAt();
   if(seconds==0||validated==null)return false;
   long age=System.currentTimeMillis()-validated.getTime();
   if(age<0||age>=TimeUnit.SECONDS.toMillis(seconds))return false;
   // Access does not slide the window. Known upstream changes invalidate it immediately.
   return (RepositoryNatures.upstream(scope.owners.get(owner))==null?null:RepositoryNatures.upstream(scope.owners.get(owner)).getChangeSource())==null
       ||externalSequence(owner,metadata.getGroupId(),metadata.getArtifactId(),metadata.getVersion())<=validatedThrough(metadata);
  }
  var walk=provenWalk(token,scope,repository);
  if(!walk.transitive||(RepositoryNatures.upstream(scope.owners.get(owner))==null?null:RepositoryNatures.upstream(scope.owners.get(owner)).getChangeSource())==null)return false;
  return externalSequence(owner,metadata.getGroupId(),metadata.getArtifactId(),metadata.getVersion())<=validatedThrough(metadata);
 }
 long watermark(){ensureJournal();return RepositoryJournal.clock(sessions.get()).getSequence();}
 long externalSequence(String owner,String group,String artifact,String version){
  if(memory!=null&&memory.enabled())return memory.externalSequence(owner,group,artifact,version,()->loadExternalSequence(owner,group,artifact,version));
  return loadExternalSequence(owner,group,artifact,version);
 }
 private long loadExternalSequence(String owner,String group,String artifact,String version){
        try(var resolutionTrace=ResolutionTrace.phase("freshness.external-sequence",owner,group+":"+artifact+"#"+version)){
  ensureJournal();var query=EntityQueryBuilder.from(RepositoryChangeRecord.T).where().conjunction().property("owner").eq(owner).property("externalInvalidation").eq(true).property("groupId").eq(group);
  if(artifact!=null)query.disjunction().property("artifactId").eq(artifact).property("artifactId").eq(null).close();
  if(version!=null)query.disjunction().property("version").eq(version).property("version").eq(null).close();
  RepositoryChangeRecord record=sessions.get().query().entities(query.close().orderBy("sequence",com.braintribe.model.query.OrderingDirection.descending).paging(1,0).done()).first();return record==null?0:record.getSequence();

        }
}
 // Existing database rows can contain null in columns added by this model version.
 static boolean sealed(com.braintribe.model.generic.GenericEntity entity){return Boolean.TRUE.equals(entity.entityType().getProperty("sealed").get(entity));}
 private static long validatedThrough(RepositoryMetadata metadata){Long value=metadata.getValidatedThroughSequence();return value==null?-1:value.longValue();}

 private void refreshSources(ArtifactBrowser.Scope scope,boolean force,int depth){
  if(sources==null)return;
  for(var owner:scope.owners.values())if(RepositoryNatures.proxy(owner)!=null && RepositoryNatures.proxy(owner).getChangeSource()!=null){
   Repository proxy=owner;
   var address=new RepositoryPolicies.Address(null,null,null,null,null);
   // A wholly sealed source needs no change discovery. Coordinate-filtered sources remain candidates.
   if(scope.paths.getOrDefault(owner.getName(),List.of()).stream().allMatch(ArtifactBrowser.Scope.Branch::sealed))continue;
   synchronized(sourceLocks.computeIfAbsent(owner.getName(),ignored->new Object())){sources.refresh(proxy,force,depth);}
  }
 }
 private RepositoryChanges page(String repository,String encoded,int limit,ArtifactBrowser.Scope scope,boolean head){
  if(limit<1||limit>1000)throw new IllegalArgumentException("Change page limit must be 1..1000");
  var clock=RepositoryJournal.clock(scope.session);String binding=binding(repository,scope);long after=0,through=clock.getSequence();
  if(encoded!=null){try{if(encoded.length()>2048)throw new IllegalArgumentException();String raw=decrypt(encoded,clock.getSecret());String[] p=raw.split("\\|",-1);if(p.length!=4||!p[0].equals(clock.getEpoch())||!p[1].equals(hash(binding)))throw new IllegalArgumentException();after=Long.parseLong(p[2]);long previousThrough=Long.parseLong(p[3]);if(after<0||previousThrough<after||previousThrough>clock.getSequence())throw new IllegalArgumentException();if(after<previousThrough)through=previousThrough;}catch(Exception e){var reason=RepositoryCursorInvalid.T.create();reason.setRepositoryName(repository);reason.setText("Cursor is invalid or belongs to a different journal, repository or policy");throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}}
  if(head){if(encoded!=null)throw new IllegalArgumentException("Head acquisition cannot use a cursor");after=through;}
  var result=RepositoryChanges.T.create();result.setCompleteInventory(scope.owners.values().stream().noneMatch(r->RepositoryNatures.proxy(r)!=null));
  // Scope owners are an indexed SQL preselection. Policy-hidden rows still advance the cursor.
  List<RepositoryChangeRecord> records=scope.session.query().entities(EntityQueryBuilder.from(RepositoryChangeRecord.T).where().conjunction().property("owner").in(scope.owners.keySet()).property("sequence").gt(after).property("sequence").le(through).close().orderBy("sequence").paging(limit,0).done()).list();
  long scanned=after;for(var record:records){scanned=record.getSequence();if(!scope.owners.containsKey(record.getOwner())||!scope.metadataAllowed(record.getOwner(),record.getGroupId(),record.getArtifactId(),record.getVersion(),null,null,scope.roles))continue;
   var change=RepositoryChange.T.create();var artifact=ArtifactCoordinates.T.create();artifact.setGroupId(record.getGroupId());artifact.setArtifactId(record.getArtifactId());artifact.setVersion(record.getVersion());change.setArtifact(artifact);change.setDeleted(record.getDeleted()&&!scope.virtual);result.getChanges().add(change);
  }
  if(records.size()<limit)scanned=through;
  result.setHasMore(scanned<through);String payload=clock.getEpoch()+"|"+hash(binding)+"|"+scanned+"|"+through;result.setNextCursor(encrypt(payload,clock.getSecret()));return result;
 }
 private static String hash(String text){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}

 private static String encrypt(String payload,String secret){try{byte[] nonce=new byte[12];new java.security.SecureRandom().nextBytes(nonce);var cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,new SecretKeySpec(HexFormat.of().parseHex(secret),"AES"),new javax.crypto.spec.GCMParameterSpec(128,nonce));byte[] data=cipher.doFinal(payload.getBytes(StandardCharsets.UTF_8));byte[] result=new byte[nonce.length+data.length];System.arraycopy(nonce,0,result,0,nonce.length);System.arraycopy(data,0,result,nonce.length,data.length);return Base64.getUrlEncoder().withoutPadding().encodeToString(result);}catch(Exception e){throw new IllegalStateException(e);}}
 private static String decrypt(String encoded,String secret)throws Exception{byte[] bytes=Base64.getUrlDecoder().decode(encoded);if(bytes.length<28)throw new IllegalArgumentException();var cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");cipher.init(javax.crypto.Cipher.DECRYPT_MODE,new SecretKeySpec(HexFormat.of().parseHex(secret),"AES"),new javax.crypto.spec.GCMParameterSpec(128,Arrays.copyOf(bytes,12)));return new String(cipher.doFinal(bytes,12,bytes.length-12),StandardCharsets.UTF_8);}
}

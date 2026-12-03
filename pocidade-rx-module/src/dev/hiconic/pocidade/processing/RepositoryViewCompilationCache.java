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
import java.util.concurrent.locks.Lock;
import java.util.function.Supplier;
import com.braintribe.codec.marshaller.yaml.YamlMarshaller;
import com.braintribe.logging.Logger;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.ViewCompilationCacheEntry;
import dev.hiconic.pocidade.model.api.CompiledRepositoryView;

/** Shared best-effort compiler cache. Lookups follow fresh dependency analysis and input authorization. */
final class RepositoryViewCompilationCache {
 // Bump when compiler semantics or the serialized result format changes.
 static final String FORMAT="pocidade-view-compiler-v2";
 static final int MAX_PAYLOAD=16*1024*1024;
 private static final Logger log=Logger.getLogger(RepositoryViewCompilationCache.class);
 private final Supplier<PersistenceGmSession> sessions;
 private final Lock mutation;
 RepositoryViewCompilationCache(Supplier<PersistenceGmSession> sessions,Lock mutation){this.sessions=sessions;this.mutation=mutation;}
 private static ViewCompilationCacheEntry find(PersistenceGmSession session,String key){return session.query().entities(EntityQueryBuilder.from(ViewCompilationCacheEntry.T).where().property("key").eq(key).done()).first();}
 CompiledRepositoryView load(String key,String repository){
  try{
   var entry=find(sessions.get(),key);
   if(entry==null||!FORMAT.equals(entry.getCompilerFormat())||!Objects.equals(repository,entry.getRepositoryName()))return null;
   String payload=entry.getPayload();if(payload==null||payload.length()>MAX_PAYLOAD)return null;
   String header=FORMAT+"\n"+key+"\n";
   byte[] bytes=payload.getBytes(StandardCharsets.UTF_8);if(bytes.length>MAX_PAYLOAD||!payload.startsWith(header)||!digest(bytes).equals(entry.getPayloadSha256()))return null;
   int offset=header.getBytes(StandardCharsets.UTF_8).length;Object decoded=new YamlMarshaller().unmarshall(new ByteArrayInputStream(bytes,offset,bytes.length-offset));
   if(!(decoded instanceof CompiledRepositoryView value)||!repository.equals(value.getRepositoryName())||value.getId()!=null||value.getEvaluatedAt()==null||value.getFingerprint()==null||!value.getFingerprint().matches("[0-9a-f]{64}")||value.getConstraints().isEmpty()||value.getViewArtifacts().isEmpty()||value.getReferences().isEmpty())return null;
   for(var constraint:value.getConstraints()){
    if(constraint==null||constraint.getId()!=null||constraint.getTargetRepository()==null||constraint.getFilter()==null||constraint.getFilter().getId()!=null||!value.getFingerprint().equals(constraint.getFilter().getGeneration()))return null;
    // Deserialize and validate the entire typed predicate before accepting a cached compilation.
    ArtifactFilters.compile(constraint.getFilter());
   }
   if(value.getReferences().stream().anyMatch(reference->reference==null||reference.getId()!=null||reference.getOwnerRepository()==null||reference.getGroupId()==null||reference.getArtifactId()==null||reference.getVersion()==null||!Set.of("definition","descriptor","lock","viewDependency").contains(reference.getKind())))return null;
   return value;
  }catch(Exception error){log.warn("View compiler cache lookup failed; compilation will be rebuilt",error);return null;}
 }
 void store(String key,CompiledRepositoryView value){
  try{
   var buffer=new ByteArrayOutputStream();
   var bounded=new OutputStream(){int count;private void check(int size)throws IOException{if(size>MAX_PAYLOAD-count)throw new IOException("Compiled view exceeds cache payload limit");count+=size;}
    @Override public void write(int b)throws IOException{check(1);buffer.write(b);}
    @Override public void write(byte[] bytes,int offset,int length)throws IOException{check(length);buffer.write(bytes,offset,length);}};
   // Serialization and all compilation work happen outside the shared cluster mutation lock.
   bounded.write((FORMAT+"\n"+key+"\n").getBytes(StandardCharsets.UTF_8));new YamlMarshaller().marshall(bounded,value);byte[] bytes=buffer.toByteArray();String payload=new String(bytes,StandardCharsets.UTF_8),sha=digest(bytes);
   mutation.lock();try{
    var session=sessions.get();var entry=find(session,key);if(entry==null){entry=session.create(ViewCompilationCacheEntry.T);entry.setKey(key);}
    entry.setCompilerFormat(FORMAT);entry.setRepositoryName(value.getRepositoryName());entry.setPayload(payload);entry.setPayloadSha256(sha);entry.setCreatedAt(new Date());session.commit();
   }finally{mutation.unlock();}
  }catch(Exception error){log.warn("View compiler cache write failed; the in-memory compilation remains usable",error);}
 }
 static String digest(byte[] bytes){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}catch(Exception error){throw new IllegalStateException(error);}}
}

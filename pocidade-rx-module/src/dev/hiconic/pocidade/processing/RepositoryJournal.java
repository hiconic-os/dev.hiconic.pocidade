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
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;

/** Call under the shared repository mutation lock, in the same transaction as the content change. */
final class RepositoryJournal {
 static RepositoryChangeClock clock(PersistenceGmSession session){
  RepositoryChangeClock clock=session.query().entities(EntityQueryBuilder.from(RepositoryChangeClock.T).where().property("key").eq("repository-changes").done()).first();
  if(clock==null){clock=session.create(RepositoryChangeClock.T);clock.setKey("repository-changes");clock.setEpoch(UUID.randomUUID().toString());byte[] secret=new byte[32];new java.security.SecureRandom().nextBytes(secret);clock.setSecret(HexFormat.of().formatHex(secret));}
  return clock;
 }
 static void changed(PersistenceGmSession session,String owner,String group,String artifact,String version,boolean deleted,boolean external){
  changed(session,clock(session),owner,group,artifact,version,deleted,external);
 }
 static void changed(PersistenceGmSession session,RepositoryChangeClock clock,String owner,String group,String artifact,String version,boolean deleted,boolean external){
  if(group==null)return;long sequence=Math.addExact(clock.getSequence(),1);clock.setSequence(sequence);
  var event=session.create(RepositoryChangeRecord.T);event.setSequence(sequence);event.setOwner(owner);event.setGroupId(group);event.setArtifactId(artifact);event.setVersion(version);event.setDeleted(deleted);event.setExternalInvalidation(external);
 }
 static void changed(PersistenceGmSession session,Part part,boolean deleted){
  if(part instanceof NamedPart named)changed(session,named.getRepository().getName(),named.getGroupId(),named.getArtifactId(),named.getVersion(),deleted,false);
  else{var a=part.getArtifact();changed(session,a.getRepository().getName(),a.getGroupId(),a.getArtifactId(),a.getVersion(),deleted,false);}
 }
 static void seed(PersistenceGmSession session){
  var clock=clock(session);if(clock.getSeeded())return;
  Set<String> seen=new HashSet<>();List<Artifact> artifacts=session.query().entities(EntityQueryBuilder.from(Artifact.T).done()).list();
  for(var a:artifacts)if(a.getState()==PublicationState.published){String key=a.getRepository().getName()+"|"+a.getGroupId()+"|"+a.getArtifactId()+"|"+a.getVersion();if(seen.add(key))changed(session,clock,a.getRepository().getName(),a.getGroupId(),a.getArtifactId(),a.getVersion(),false,false);}
  List<RepositoryMetadata> metadata=session.query().entities(EntityQueryBuilder.from(RepositoryMetadata.T).done()).list();
  for(var m:metadata)changed(session,clock,m.getRepository().getName(),m.getGroupId(),m.getArtifactId(),m.getVersion(),false,false);
  clock.setSeeded(true);
 }
}

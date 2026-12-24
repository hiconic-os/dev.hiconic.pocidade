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
import com.github.benmanes.caffeine.cache.*;
import java.util.concurrent.atomic.AtomicLong;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
/** Bounded, role-independent compiled definitions. Never holds persistence sessions or payloads. */
final class AccessPolicyCache {
 private record Key(Object repositoryId,String repository,long repositoryRevision,long globalRevision,long epoch){}
 private final AtomicLong epoch=new AtomicLong();
 private final Cache<Key,AccessPolicySnapshot> values=Caffeine.newBuilder().maximumSize(2048).build();
 AccessPolicySnapshot get(PersistenceGmSession session,Repository repository,long globalRevision,AccessPolicyNode global,AccessPolicyNode local){
  var key=new Key(repository.getId(),repository.getName(),repository.getRevision(),globalRevision,epoch.get());
  return values.get(key,ignored->new AccessPolicySnapshot(session,List.of(global,local)));
 }
 void invalidate(){epoch.incrementAndGet();values.invalidateAll();}
 int size(){return (int)values.estimatedSize();}
}

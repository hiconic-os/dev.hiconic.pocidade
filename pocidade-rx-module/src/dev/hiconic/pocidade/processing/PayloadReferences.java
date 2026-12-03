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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.resource.source.ResourceSource;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;

/** Explicit ownership ledger. All calls share the repository DB mutation lock and caller transaction. */
final class PayloadReferences {
 static StoragePayload find(PersistenceGmSession s,String key){var query=EntityQueryBuilder.from(StoragePayload.T).where().property("key").eq(key).done();StoragePayload local=s.queryCache().entities(query).first();return local!=null?local:s.query().entities(query).first();}
 static String key(ResourceSource source){return SelectionRuleService.digest(canonical(source,0));}
 private static String canonical(Object value,int depth){
  if(depth>16)throw new IllegalArgumentException("Resource source nesting exceeds limit");if(value==null)return "null";
  if(value instanceof GenericEntity entity){var out=new StringBuilder(entity.entityType().getTypeSignature()).append('{');int fields=0;for(var p:entity.entityType().getProperties().stream().sorted(Comparator.comparing(com.braintribe.model.generic.reflection.Property::getName)).toList())if(!Set.of("id","globalId","partition").contains(p.getName())){out.append(p.getName()).append('=').append(canonical(p.get(entity),depth+1)).append(';');fields++;}if(fields==0)out.append("id=").append((Object)entity.getId());return out.append('}').toString();}
  if(value instanceof Collection<?> c){var items=c.stream().map(v->canonical(v,depth+1)).toList();if(value instanceof Set<?>)items=items.stream().sorted().toList();return items.toString();}
  if(value instanceof Map<?,?> m)return m.entrySet().stream().map(e->canonical(e.getKey(),depth+1)+"="+canonical(e.getValue(),depth+1)).sorted().toList().toString();
  String text=value.toString();return text.length()+":"+text;
 }
 private static void addSource(StoragePayload row,ResourceSource source){if(row.getSources().stream().noneMatch(other->other.entityType()==source.entityType()&&Objects.equals((Object)other.getId(),(Object)source.getId())))row.getSources().add(source);}
 static void ensure(PersistenceGmSession s,StoredContent content){if(content.getPayloadKey()!=null||content.getSource()==null)return;String key=key(content.getSource());var row=find(s,key);if(row==null){row=s.create(StoragePayload.T);row.setKey(key);row.setSource(content.getSource());}if(row.getDeleting())throw new IllegalArgumentException("Payload is being reclaimed; retry publication");addSource(row,content.getSource());row.setReferences(Math.addExact(row.getReferences(),1));content.setPayloadKey(key);}
 static void attach(PersistenceGmSession s,StoredContent content,ResourceSource source){ensure(s,content);String key=key(source);if(!key.equals(content.getPayloadKey())){detach(s,content);var row=find(s,key);if(row==null){row=s.create(StoragePayload.T);row.setKey(key);row.setSource(source);}if(row.getDeleting())throw new IllegalArgumentException("Payload is being reclaimed; retry publication");row.setReferences(Math.addExact(row.getReferences(),1));addSource(row,source);content.setPayloadKey(key);}else{var row=find(s,key);if(row.getDeleting())throw new IllegalArgumentException("Payload is being reclaimed; retry publication");addSource(row,source);}content.setSource(source);}
 static String detach(PersistenceGmSession s,StoredContent content){ensure(s,content);String key=content.getPayloadKey();if(key==null)return null;var row=find(s,key);if(row==null||row.getReferences()<1)throw new IllegalStateException("Payload reference ledger is inconsistent");row.setReferences(row.getReferences()-1);content.setPayloadKey(null);return key;}
}

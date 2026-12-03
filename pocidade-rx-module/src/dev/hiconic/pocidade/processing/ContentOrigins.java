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
import dev.hiconic.pocidade.model.*;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
/** Separates publication ownership from transport validators and mutable metadata representations. */
final class ContentOrigins {
 static boolean local(StoredContent content,Repository repository){return content.getOrigin()==ContentOrigin.local || content.getOrigin()==null && RepositoryNatures.get(repository) instanceof NativeNature;}
 static void copy(StoredContent from,StoredContent to){to.setSource(from.getSource());to.setSize(from.getSize());to.setChecksums(new java.util.HashMap<>(from.getChecksums()));to.setCreatedAt(from.getCreatedAt());to.setOrigin(ContentOrigin.local);}
 static void preserveLocal(PersistenceGmSession session,RepositoryMetadata metadata){
  if(metadata.getLocalContribution()==null && local(metadata,metadata.getRepository())){var contribution=session.create(MetadataContribution.T);copy(metadata,contribution);PayloadReferences.ensure(session,contribution);metadata.setLocalContribution(contribution);}
 }
 static RepositoryMetadata localMetadata(RepositoryMetadata metadata){
  var local=metadata.getLocalContribution();if(local==null)return null;
  var result=RepositoryMetadata.T.create();result.setRepository(metadata.getRepository());result.setGroupId(metadata.getGroupId());result.setArtifactId(metadata.getArtifactId());result.setVersion(metadata.getVersion());result.setFileName(metadata.getFileName());copy(local,result);return result;
 }
}

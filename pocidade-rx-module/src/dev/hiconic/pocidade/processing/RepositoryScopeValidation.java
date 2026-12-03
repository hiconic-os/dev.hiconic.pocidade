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
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import dev.hiconic.pocidade.model.api.*;
/** Batched metadata proof in the admitted scope. Never trusts a cursor alone for unindexed upstreams. */
final class RepositoryScopeValidation {
 static void validate(OpenResolutionScope request){
  if(request.getKnownMetadata().size()>4096)throw new IllegalArgumentException("At most 4096 metadata inputs may be validated");
  for(var input:request.getKnownMetadata()){
   if(input==null||!(input.getPart() instanceof NamedRepositoryPartAddress part)||!"maven-metadata.xml".equals(part.getFileName())||input.getChecksums().get("sha256")==null||!input.getChecksums().get("sha256").matches("[a-fA-F0-9]{64}"))throw new IllegalArgumentException("Known metadata requires a structured metadata address and SHA-256");
   RepositoryPartAddresses.toPath(part);
  }
 }
 static RepositoryFreshnessScope prove(ArtifactBrowser browser,OpenResolutionScope request,RepositoryFreshnessScope scope,Set<String> roles){
  scope.setKnownMetadataUnchanged(true);
  if(request.getKnownMetadata().isEmpty())return scope;
  var reads=browser.readBatch(request.getRepositoryName(),scope.getToken(),roles);
  for(var input:request.getKnownMetadata()){
   var query=ListRepositoryPath.T.create();query.setRepositoryName(request.getRepositoryName());query.setResolutionScope(scope.getToken());query.setPath(RepositoryPartAddresses.toPath(input.getPart()));query.setFile(true);query.setFetch(true);
   try{
    var inventory=(RepositoryInventory)reads.browse(query);var file=inventory.getFile();
    if(file==null||!file.getCanDownload()||!input.getChecksums().get("sha256").equalsIgnoreCase(file.getChecksums().get("sha256"))){scope.setKnownMetadataUnchanged(false);break;}
   }catch(UnsatisfiedMaybeTunneling failure){scope.setKnownMetadataUnchanged(false);break;}
  }
  return scope;
 }
}

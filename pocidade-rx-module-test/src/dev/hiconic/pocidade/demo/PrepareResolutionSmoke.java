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
package dev.hiconic.pocidade.demo;
import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.util.*;
import com.braintribe.devrock.model.repository.*;
import com.braintribe.model.resource.CallStreamCapture;
import dev.hiconic.pocidade.client.PocidadeRepositoryClient;
import dev.hiconic.pocidade.model.api.*;
/** Live protocol-level mc adapter check. Does not modify the mc cache. */
public final class PrepareResolutionSmoke {
 public static void main(String[] args)throws Exception{
  String endpoint=args.length>0?args[0]:"http://127.0.0.1:8097/rpc";
  var repository=ResolvingMavenHttpRepository.T.create();repository.setName("public-alias");repository.setRepositoryName("demo-open");repository.setApiUrl(endpoint);repository.setUrl(endpoint.substring(0,endpoint.lastIndexOf('/'))+"/maven/demo-open");
  if(PocidadeRepositoryClient.openIfSupported(MavenHttpRepository.T.create()).isPresent())throw new AssertionError("Plain Maven must not probe API");
  try(var client=PocidadeRepositoryClient.openIfSupported(repository).orElseThrow()){
   var preparation=client.prepare(List.of("dev.hiconic.public:public-library#[1,2)"),PreparationMode.dependencyGraph,ResolutionScope.compile).get();
   if(!preparation.getComplete()||preparation.getDescriptors().size()<2||preparation.getArtifacts().isEmpty())throw new AssertionError("Incomplete preparation");
   if(preparation.getArtifacts().stream().anyMatch(a->!a.getInventoryComplete()))throw new AssertionError("Native inventory must be complete");
   var entries=new ArrayList<BulkDownloadEntry>();var expected=new LinkedHashMap<String,PreparedFile>();var payloads=new LinkedHashMap<String,ByteArrayOutputStream>();
   for(var file:preparation.getDescriptors()){
    var entry=BulkDownloadEntry.T.create();entry.setPart(file.getPart());entry.setExpectedRevision(file.getRevision());entry.setExpectedSha256(file.getChecksums().get("sha256"));var capture=CallStreamCapture.T.create();capture.setGlobalId(UUID.randomUUID().toString());var bytes=new ByteArrayOutputStream();capture.setOutputStreamProvider(()->bytes);entry.setCapture(capture);entries.add(entry);expected.put(capture.getGlobalId(),file);payloads.put(capture.getGlobalId(),bytes);
   }
   var downloaded=client.download(entries,16777216).get();if(!downloaded.getComplete())throw new AssertionError("Descriptor bulk failed");
   for(var file:downloaded.getEntries()){var descriptor=expected.get(file.getCaptureId());byte[] bytes=payloads.get(file.getCaptureId()).toByteArray();String actual=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));if(!file.getTransferred()||bytes.length!=descriptor.getSize()||!actual.equals(descriptor.getChecksums().get("sha256")))throw new AssertionError("Descriptor mismatch");}
   System.out.println("Verified typed mc repository -> graph-free Prepare -> revision/hash-pinned descriptor Bulk over Web-RPC; native part inventory is complete.");
  }
 }
}

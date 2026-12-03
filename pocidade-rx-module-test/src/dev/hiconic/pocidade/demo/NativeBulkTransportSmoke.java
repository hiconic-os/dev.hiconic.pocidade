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

import java.io.ByteArrayInputStream;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import com.braintribe.devrock.mc.api.context.OperationContext;
import com.braintribe.devrock.mc.api.resolver.*;
import com.braintribe.devrock.mc.core.commons.ManagedFilesystemLockSupplier;
import com.braintribe.devrock.mc.core.resolver.*;
import com.braintribe.devrock.model.repository.ResolvingMavenHttpRepository;
import com.braintribe.gm.model.reason.Maybe;
import com.braintribe.model.artifact.compiled.*;
import com.braintribe.model.artifact.essential.PartIdentification;
import com.braintribe.model.resource.Resource;

/** Read-only live transport proof: copies the public fixture to distinct temporary destinations. */
public class NativeBulkTransportSmoke {
 public static void main(String[] args)throws Exception{
  String endpoint=args.length>0?args[0]:"http://127.0.0.1:8097/rpc";
  var repository=ResolvingMavenHttpRepository.T.create();repository.setName("native-bulk-live");repository.setRepositoryName("demo-open");repository.setApiUrl(endpoint);repository.setUrl("http://127.0.0.1:1/maven-must-not-be-used");
  var fallback=new EmptyRepositoryArtifactDataResolver(){@Override public Maybe<ArtifactDataResolution> resolvePart(CompiledArtifactIdentification id,PartIdentification part,com.braintribe.model.version.Version version){return Maybe.complete(new BasicArtifactDataResolution(Resource.createTransient(()->{throw new AssertionError("Maven body fallback was used");})));}};
  var expert=new dev.hiconic.pocidade.client.PocidadeArtifactDataResolver(repository,fallback);var locks=new ManagedFilesystemLockSupplier();Path directory=Files.createTempDirectory("native-bulk-http-");
  try{
   var operation=OperationContext.create();var artifact=CompiledArtifactIdentification.parse("dev.hiconic.public:public-library#1.0.0");var part=PartIdentification.create("jar");
   var resolved=expert.resolvePart(artifact,part,null,operation);if(resolved.isUnsatisfied())throw new AssertionError(resolved.whyUnsatisfied().stringify());
   var transfers=new ArrayList<CachePartTransfer>();for(int i=0;i<12;i++)transfers.add(new CachePartTransfer(CompiledPartIdentification.from(artifact,part),resolved.get(),directory.resolve("copy-"+i+".jar").toFile()));
   var outcomes=expert.downloadParts(transfers,locks,operation);if(outcomes.size()!=12)throw new AssertionError("Missing outcomes");byte[] expected=null;
   for(var transfer:transfers){if(outcomes.get(transfer)!=null)throw new AssertionError(outcomes.get(transfer).stringify());byte[] data=Files.readAllBytes(transfer.target().toPath());if(data.length==0)throw new AssertionError("Empty payload");byte[] hash=MessageDigest.getInstance("SHA-256").digest(data);if(expected==null)expected=hash;else if(!Arrays.equals(expected,hash))throw new AssertionError("Copies differ");}
   System.out.println("Verified native parallel Bulk over HTTP/Web-RPC: 12 direct cache captures, all receipts and files validated, Maven fallback unused.");
  }finally{expert.preDestroy();locks.preDestroy();try(var files=Files.walk(directory)){for(var file:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(file);}}
 }
}

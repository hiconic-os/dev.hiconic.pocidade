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
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;
import com.braintribe.model.resource.Resource;
import com.braintribe.model.resourceapi.stream.range.StreamRange;

public class ResourceSourceAccessTest extends AbstractRxTest {
 @Test public void jdbcReadWriteCopyAndRangesUseOneSharedBudgetWithoutNestedDeadlock()throws Exception{
  Path root=Files.createTempDirectory("source-access-");var config=PocidadeConfiguration.T.create();config.setPayloadCacheDirectory(root.toString());config.setMaxConcurrentPayloadAccesses(1);config.setPayloadReadWaitSeconds(2);config.setPayloadCacheMinimumAccesses(2);
  byte[] data="one shared budget".getBytes(java.nio.charset.StandardCharsets.UTF_8);
  try(var sources=new ResourceSourceAccess(config,()->platformContract.serviceProcessing().systemEvaluator())){
   var source=sources.store(Resource.createTransient(()->new ByteArrayInputStream(data)),config.getStorageId());var owner=Repository.T.create();owner.setUseFileCache(false);var artifact=Artifact.T.create();artifact.setRepository(owner);var part=Part.T.create();part.setArtifact(artifact);part.setSource(source);part.setSize((long)data.length);part.getChecksums().put("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)));
   // This store consumes another source while holding its own storage connection: explicitly dependent use case.
   var copied=sources.store(sources.resource(part),config.getStorageId());
   try(var input=sources.resource(part,StreamRange.create(4L,9L)).openStream()){assertArrayEquals(Arrays.copyOfRange(data,4,10),input.readAllBytes());}
   owner.setUseFileCache(true);for(int i=0;i<3;i++)try(var input=sources.resource(part).openStream()){assertArrayEquals(data,input.readAllBytes());}
   sources.delete(source);try(var input=sources.resource(part).openStream()){assertArrayEquals(data,input.readAllBytes());} // A valid local cache hit does not query the deleted backend locator.
   sources.delete(copied);
  }finally{try(var paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }
 @Test public void partStoresPassCanonicalDirectoriesAndSeparateNamesWithoutChangingCallers()throws Exception{
  var captures=new ArrayList<hiconic.rx.resource.model.api.StoreResourcePayload>();var actual=platformContract.serviceProcessing().systemEvaluator();
  var evaluator=new com.braintribe.model.generic.eval.Evaluator<com.braintribe.model.service.api.ServiceRequest>(){
   @Override public <T> com.braintribe.model.generic.eval.EvalContext<T> eval(com.braintribe.model.service.api.ServiceRequest request){if(request instanceof hiconic.rx.resource.model.api.StoreResourcePayload store)captures.add(store);return actual.eval(request);}
  };
  var config=PocidadeConfiguration.T.create();Path directory=Files.createTempDirectory("part-path-");config.setPayloadCacheDirectory(directory.toString());
  try(var sources=new ResourceSourceAccess(config,()->evaluator)){
   Resource data=Resource.createTransient(()->new ByteArrayInputStream("bytes".getBytes(java.nio.charset.StandardCharsets.UTF_8)));data.setName("original");
   var first=sources.storePart(data,config.getStorageId(),"my-repo","org/example/library/1.0/library-1.0-sources.jar");
   assertEquals("my-repo/org/example/library/1.0",captures.get(0).getStoragePath());assertEquals("library-1.0-sources.jar",captures.get(0).getData().getName());assertEquals("original",data.getName());
   var second=sources.storePart(data,config.getStorageId(),"my-repo","org/example/library/1.0/LICENSE.txt");assertEquals("LICENSE.txt",captures.get(1).getData().getName());
   var third=sources.store(data,config.getStorageId());assertNull(captures.get(2).getStoragePath());assertEquals("original",captures.get(2).getData().getName());
   try(var input=sources.open(first)){assertEquals("bytes",new String(input.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));}
   sources.delete(first);sources.delete(second);sources.delete(third);
  }finally{try(var files=Files.walk(directory)){for(var path:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(path);}}
 }

}

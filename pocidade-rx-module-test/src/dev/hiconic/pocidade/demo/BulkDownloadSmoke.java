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
import java.io.*;
import java.lang.reflect.Proxy;
import java.nio.channels.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import com.braintribe.model.processing.service.common.eval.ConfigurableServiceRequestEvaluator;
import com.braintribe.model.processing.service.api.aspect.DomainIdAspect;
import com.braintribe.model.processing.webrpc.client.GmWebRpcRemoteServiceProcessor;
import com.braintribe.model.resource.CallStreamCapture;
import com.braintribe.utils.stream.api.StreamPipeFactory;
import dev.hiconic.pocidade.model.api.*;

/** Live local Web-RPC proof. Uses public demo files; never writes to an mc cache. */
public class BulkDownloadSmoke {
 public static void main(String[] args)throws Exception{
  String endpoint=args.length>0?args[0]:"http://127.0.0.1:8097/rpc";
  var processor=new GmWebRpcRemoteServiceProcessor();processor.setUrl(endpoint);
  // A capture-only response must never allocate a client StreamPipe.
  processor.setStreamPipeFactory((StreamPipeFactory)Proxy.newProxyInstance(StreamPipeFactory.class.getClassLoader(),new Class<?>[]{StreamPipeFactory.class},(object,method,arguments)->{throw new AssertionError("Unexpected StreamPipe allocation: "+method.getName());}));
  var evaluator=new ConfigurableServiceRequestEvaluator();evaluator.setServiceProcessor(processor);
  Path directory=Files.createTempDirectory("pocidade-bulk-live-");var sinks=new LinkedHashMap<String,Sink>();
  try{
   var request=BulkDownload.T.create();request.setRepositoryName("demo-open");
   var artifact=ArtifactCoordinates.T.create();artifact.setGroupId("dev.hiconic.public");artifact.setArtifactId("public-library");artifact.setVersion("1.0.0");
   for(String type:List.of("jar","pom")){
    var entry=BulkDownloadEntry.T.create();var address=ConventionalRepositoryPartAddress.T.create();address.setArtifact(artifact);address.setType(type);entry.setPart(address);
    var capture=CallStreamCapture.T.create();capture.setGlobalId(UUID.randomUUID().toString());var sink=new Sink(directory.resolve("public-library."+type));sinks.put(capture.getGlobalId(),sink);capture.setOutputStreamProvider(sink::open);entry.setCapture(capture);request.getEntries().add(entry);
   }
   var metadataScope=ArtifactCoordinates.T.create();metadataScope.setGroupId(artifact.getGroupId());metadataScope.setArtifactId(artifact.getArtifactId());
   var metadata=NamedRepositoryPartAddress.T.create();metadata.setArtifact(metadataScope);metadata.setFileName("maven-metadata.xml");
   var metadataEntry=BulkDownloadEntry.T.create();metadataEntry.setPart(metadata);var metadataCapture=CallStreamCapture.T.create();metadataCapture.setGlobalId(UUID.randomUUID().toString());var metadataSink=new Sink(directory.resolve("maven-metadata.xml"));sinks.put(metadataCapture.getGlobalId(),metadataSink);metadataCapture.setOutputStreamProvider(metadataSink::open);metadataEntry.setCapture(metadataCapture);request.getEntries().add(metadataEntry);
   var evaluation=request.eval(evaluator);evaluation.setAttribute(DomainIdAspect.class,"pocidade");var response=evaluation.getReasoned();
   if(response.isUnsatisfied())throw new AssertionError(response.whyUnsatisfied().stringify());
   var result=response.get();if(!result.getComplete()||result.getEntries().size()!=sinks.size())throw new AssertionError("Bulk did not complete");
   for(var item:result.getEntries()){
    var sink=sinks.get(item.getCaptureId());if(sink==null||!item.getTransferred()||item.getFailure()!=null)throw new AssertionError("Unexpected or failed bulk entry");
    sink.verifyAndCommit(item);
   }
   System.out.println("Verified live Web-RPC bulk: three structured captures (including unversioned metadata), no client StreamPipes, locked temporary files, SHA-256/size validation and atomic commit.");
  }finally{
   processor.close();for(var sink:sinks.values())sink.close();Files.deleteIfExists(directory);
  }
 }
 private static class Sink implements AutoCloseable {
  final Path target,temporary,lockPath;final FileChannel lockChannel;final FileLock lock;final MessageDigest digest=MessageDigest.getInstance("SHA-256");OutputStream stream;
  Sink(Path target)throws Exception{this.target=target;temporary=target.resolveSibling(target.getFileName()+".part");lockPath=target.resolveSibling(target.getFileName()+".lock");lockChannel=FileChannel.open(lockPath,StandardOpenOption.CREATE,StandardOpenOption.WRITE);lock=lockChannel.lock();}
  OutputStream open()throws IOException{if(stream!=null)throw new IOException("Capture reopened");return stream=new DigestOutputStream(Files.newOutputStream(temporary,StandardOpenOption.CREATE_NEW),digest);}
  void verifyAndCommit(BulkDownloadEntryResult result)throws Exception{
   if(Files.exists(target)||stream==null||Files.size(temporary)!=result.getSize()||!HexFormat.of().formatHex(digest.digest()).equals(result.getChecksums().get("sha256")))throw new AssertionError("Invalid or prematurely committed payload");
   Files.move(temporary,target,StandardCopyOption.ATOMIC_MOVE);
  }
  public void close()throws Exception{try{if(stream!=null)stream.close();}finally{try{lock.release();}finally{lockChannel.close();Files.deleteIfExists(temporary);Files.deleteIfExists(target);Files.deleteIfExists(lockPath);}}}
 }
}

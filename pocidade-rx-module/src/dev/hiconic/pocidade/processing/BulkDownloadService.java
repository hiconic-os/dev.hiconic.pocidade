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
import java.security.MessageDigest;
import java.util.*;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.InvalidArgument;
import com.braintribe.gm.model.reason.essential.InternalError;
import com.braintribe.model.processing.service.api.ServiceRequestContext;
import com.braintribe.model.resource.Resource;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.reason.BulkTransferFailed;
/** Ordered streaming with bounded memory, using the caller's normal download policy. */
public class BulkDownloadService {
 private final ArtifactBrowser browser;
 private final int readAheadBytes;
 public BulkDownloadService(ArtifactBrowser browser){this(browser,Integer.getInteger("pocidade.bulk.readAheadBytes",-1));}
 BulkDownloadService(ArtifactBrowser browser,int bytes){this.browser=browser;this.readAheadBytes=bytes;}
 private record Prepared(InventoryPart file,Resource resource) {}
 private BulkReadAhead.Source<Prepared> prepare(ArtifactBrowser.ReadBatch batch,BulkDownload request,BulkDownloadEntry entry){
  String path=RepositoryPartAddresses.toPath(entry.getPart());
  var download=DownloadRepositoryFile.T.create();download.setRepositoryName(request.getRepositoryName());download.setPath(path);download.setFile(true);download.setFetch(true);download.setResolutionScope(request.getResolutionScope());download.setExpectedRevision(entry.getExpectedRevision());
  ArtifactBrowser.SelectedDownload selected;
  try(var trace=ResolutionTrace.phase("bulk.select",request.getRepositoryName(),path)){selected=batch.download(download);}
  var prepared=new Prepared(selected.file(),selected.resource());
  return new BulkReadAhead.Source<>(prepared,()->{
   try(var trace=ResolutionTrace.phase("bulk.open",request.getRepositoryName(),path)){return prepared.resource().openStream();}
  });
 }
 public Maybe<BulkDownloadResult> transfer(ServiceRequestContext context,BulkDownload request){
  try{validate(request);}catch(IllegalArgumentException e){return Reasons.build(InvalidArgument.T).text(e.getMessage()).toMaybe();}
  var result=BulkDownloadResult.T.create();result.setRepositoryName(request.getRepositoryName());result.setComplete(true);
  long total=0;ArtifactBrowser.ReadBatch batch=null;
  // Producer-owned batch; neither its Hibernate session nor its mutable routing memo crosses threads.
  ArtifactBrowser.ReadBatch[] producerBatch={null};
  try(var ahead=BulkReadAhead.create(request.getEntries().size(),readAheadBytes,index->{
   if(producerBatch[0]==null)producerBatch[0]=browser.readBatch(context,request.getRepositoryName(),request.getResolutionScope());
   return prepare(producerBatch[0],request,request.getEntries().get(index));
  })){
  for(var entry:request.getEntries()){
   String path=RepositoryPartAddresses.toPath(entry.getPart());
   var item=BulkDownloadEntryResult.T.create();item.setPart(entry.getPart());item.setPath(path);item.setCaptureId(entry.getCapture().getGlobalId());result.getEntries().add(item);
   try{
    BulkReadAhead.Ready<Prepared> ready;
    try(var trace=ResolutionTrace.phase("bulk.wait",request.getRepositoryName(),path)){
     if(ahead!=null)ready=ahead.take();
     else{
      if(batch==null)batch=browser.readBatch(context,request.getRepositoryName(),request.getResolutionScope());
      var source=prepare(batch,request,entry);
      Long size=source.value().resource().getFileSize();
      if(size!=null&&size>request.getMaxBytes()-total)throw new IOException("Bulk byte budget exceeded");
      ready=new BulkReadAhead.Ready<>(source.value(),source.opener().open());
     }
    }
    var digest=MessageDigest.getInstance("SHA-256");
    Long expectedSize;
    try(var preparedInput=ready){
     var file=ready.value().file();item.setRevision(file.getRevision());
     long remaining=request.getMaxBytes()-total;expectedSize=ready.value().resource().getFileSize();
     if(expectedSize!=null&&expectedSize>remaining)throw new IOException("Bulk byte budget exceeded");
     try(var trace=ResolutionTrace.phase("bulk.copy",request.getRepositoryName(),path);var output=entry.getCapture().openStream()){
      byte[] buffer=new byte[65536];int count;
      while((count=ready.input().read(buffer))!=-1){
       if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Bulk transfer interrupted");
       if(count>remaining-item.getSize())throw new IOException("Bulk byte budget exceeded");
       output.write(buffer,0,count);digest.update(buffer,0,count);item.setSize(item.getSize()+count);
      }
     }
    }
    String actual=HexFormat.of().formatHex(digest.digest());item.getChecksums().put("sha256",actual);
    if(expectedSize!=null&&item.getSize()!=expectedSize)throw new IOException("Payload size differs from its descriptor");
    String stored=ready.value().file().getChecksums().get("sha256");
    if(stored!=null&&!actual.equalsIgnoreCase(stored))throw new IOException("Payload SHA-256 differs from stored checksum");
    if(entry.getExpectedSha256()!=null&&!actual.equalsIgnoreCase(entry.getExpectedSha256()))throw new IOException("Payload SHA-256 differs from requested checksum");
    item.setTransferred(true);
   }catch(UnsatisfiedMaybeTunneling e){item.setFailure(e.getMaybe().whyUnsatisfied());}
   catch(Exception e){var reason=BulkTransferFailed.T.create();reason.setRepositoryName(request.getRepositoryName());reason.setPath(path);reason.setText("Bulk entry transfer or validation failed");reason.getReasons().add(InternalError.from(e));item.setFailure(reason);}
   total+=item.getSize();if(!item.getTransferred())result.setComplete(false);
  }
  }
  return Maybe.complete(result);
 }
 private static void validate(BulkDownload request){
  require(request.getRepositoryName()!=null&&!request.getRepositoryName().isBlank(),"Repository required");
  require(!request.getEntries().isEmpty()&&request.getEntries().size()<=BulkDownload.MAX_ENTRIES,"Bulk requests require 1 to "+BulkDownload.MAX_ENTRIES+" entries");
  require(request.getMaxBytes()>0&&request.getMaxBytes()<=8589934592L,"Bulk byte budget must be between 1 byte and 8 GiB");
  var ids=new HashSet<String>();
  for(var entry:request.getEntries()){
   require(entry!=null,"Bulk entry required");
   RepositoryPartAddresses.toPath(entry.getPart());
   require(entry.getCapture()!=null&&entry.getCapture().getGlobalId()!=null&&!entry.getCapture().getGlobalId().isBlank(),"Every entry requires a capture with globalId");
   require(ids.add(entry.getCapture().getGlobalId()),"Capture globalIds must be unique within a bulk request");
   require(entry.getExpectedSha256()==null||entry.getExpectedSha256().matches("[a-fA-F0-9]{64}"),"Expected SHA-256 must be 64 hexadecimal digits");
  }
 }
 private static void require(boolean value,String text){if(!value)throw new IllegalArgumentException(text);}
}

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
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.Test;
import static org.junit.Assert.*;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.reason.UpstreamReflectionFailed;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;

public class GitHubSyncInventoryTest {
 static Map<String,Object> obj(Object... entries){var map=new LinkedHashMap<String,Object>();for(int i=0;i<entries.length;i+=2)map.put((String)entries[i],entries[i+1]);return map;}
 static Map<String,Object> connection(int total,List<?> nodes,String cursor){return obj("totalCount",total,"nodes",nodes,"pageInfo",obj("hasNextPage",cursor!=null,"endCursor",cursor));}
 static Map<String,Object> file(String name){return obj("name",name,"size",12,"sha256","a".repeat(64),"sha1","b".repeat(40),"md5","c".repeat(32));}
 static class Fixture implements GitHubSyncInventory.Transport {
  final int versions;final AtomicInteger calls=new AtomicInteger(),active=new AtomicInteger(),maximum=new AtomicInteger();final List<String> queries=new CopyOnWriteArrayList<>();boolean manyFiles,invalidCount,error,malicious;CountDownLatch overlap;
  Fixture(int versions){this.versions=versions;}
  Map<String,Object> version(int n){return obj("id","v"+n,"version","1."+n);}
  public GitHubSyncInventory.Response post(String body)throws Exception{
   calls.incrementAndGet();var request=GitHubSyncInventory.map(GitHubInventoryJson.read(body));String query=(String)request.get("query");queries.add(query);var variables=GitHubSyncInventory.map(request.get("variables"));Object data;
   if(variables.containsKey("owner")){var nodes=new ArrayList<Object>();for(int n=0;n<Math.min(100,versions);n++)nodes.add(version(n));data=obj("repository",obj("nameWithOwner","owner/repo","packages",connection(1,List.of(obj("id","p","name","example.lib.with.dot","versions",connection(versions,nodes,versions>100?"next-versions":null))),null)));}
   else if(variables.containsKey("id")){var nodes=new ArrayList<Object>();for(int n=100;n<versions;n++)nodes.add(version(n));data=obj("node",obj("id","p","name","example.lib.with.dot","versions",connection(versions,nodes,null)));}
   else {
    int current=active.incrementAndGet();maximum.accumulateAndGet(current,Math::max);
    try{if(overlap!=null){overlap.countDown();if(!overlap.await(5,TimeUnit.SECONDS))throw new AssertionError("Independent batches did not overlap");}
     if(error)return new GitHubSyncInventory.Response(200,GitHubInventoryJson.write(obj("data",obj("nodes",List.of()),"errors",List.of(obj("type","FORBIDDEN","message","sensitive upstream body")))),Map.of());
     var nodes=new ArrayList<Object>();for(var raw:GitHubSyncInventory.list(variables,"ids")){String id=(String)raw;int n=Integer.parseInt(id.substring(1));var files=new ArrayList<Object>();files.add(file("lib.with.dot-1."+n+".pom"));files.add(file("lib.with.dot-1."+n+"-license.glf"));files.add(file(malicious?"../outside":"LICENSE.txt"));files.add(file("lib.with.dot-1."+n+".pom.sha256"));if(manyFiles)for(int k=4;k<105;k++)files.add(file("extra-"+k+".txt"));boolean second=variables.get("after")!=null;var page=manyFiles?(second?files.subList(100,105):files.subList(0,100)):files;nodes.add(obj("id",id,"version","1."+n,"files",connection(files.size()+(invalidCount?1:0),page,manyFiles&&!second?"next-files":null)));}
     data=obj("nodes",nodes);
    }finally{active.decrementAndGet();}
   }
   return new GitHubSyncInventory.Response(200,GitHubInventoryJson.write(obj("data",data)),Map.of());
  }
 }
 static GitHubSyncInventory inventory(Fixture f,GitHubSyncInventory.Pages pages,List<GitHubSyncInventory.Progress> progress){return new GitHubSyncInventory("example",new GitHubSyncInventory.Location("owner","repo"),f,pages,progress::add);}
 @Test public void emptyVersionGetsOneFreshTargetedRecheck()throws Exception{
  var fixture=new Fixture(2);var fileCalls=new AtomicInteger();GitHubSyncInventory.Transport transport=body->{var response=fixture.post(body);var req=GitHubSyncInventory.map(GitHubInventoryJson.read(body));var vars=GitHubSyncInventory.map(req.get("variables"));if(!vars.containsKey("ids"))return response;fileCalls.incrementAndGet();var root=GitHubSyncInventory.map(GitHubInventoryJson.read(response.body()));var data=GitHubSyncInventory.map(root.get("data"));for(var raw:GitHubSyncInventory.list(data,"nodes")){var node=GitHubSyncInventory.map(raw);if("v1".equals(node.get("id")))node.put("files",connection(0,List.of(),null));}return new GitHubSyncInventory.Response(200,GitHubInventoryJson.write(root),Map.of());};
  var inventory=new GitHubSyncInventory("example",new GitHubSyncInventory.Location("owner","repo"),transport,GitHubSyncInventory.memoryPages(),p->{});assertEquals(2,inventory.artifacts().coordinates().size());assertTrue(inventory.files("example:lib.with.dot#1.1").paths().isEmpty());assertEquals(2,fileCalls.get());
 }
 @Test public void detectsOnlyExplicitGithubRepositoryUrls(){assertEquals(new GitHubSyncInventory.Location("Owner","repo"),GitHubSyncInventory.location("https://maven.pkg.github.com/Owner/repo/"));assertNull(GitHubSyncInventory.location("https://repo.example/maven"));for(String url:List.of("http://maven.pkg.github.com/o/r","https://maven.pkg.github.com/o/*","https://maven.pkg.github.com/o/r?token=x","https://user:pwd@maven.pkg.github.com/o/r"))assertThrows(IllegalArgumentException.class,()->GitHubSyncInventory.location(url));}
 @Test public void preservesDottedArtifactIdentityLicenseAndNonconformingFilesAndCachesPages()throws Exception{
  var f=new Fixture(1);var pages=GitHubSyncInventory.memoryPages();var progress=new ArrayList<GitHubSyncInventory.Progress>();var inventory=inventory(f,pages,progress);var result=inventory.artifacts();assertTrue(result.complete());assertEquals(List.of("example:lib.with.dot#1.0"),result.coordinates());var files=inventory.files(result.coordinates().get(0));assertEquals(3,files.paths().size());assertTrue(files.paths().contains("example/lib.with.dot/1.0/LICENSE.txt"));assertEquals("a".repeat(64),files.checksums().get("example/lib.with.dot/1.0/lib.with.dot-1.0-license.glf.sha256"));assertFalse(files.paths().stream().anyMatch(p->p.endsWith(".sha256")));assertEquals(9,files.checksums().size());assertEquals(2,f.calls.get());
  var restarted=inventory(f,pages,new ArrayList<>());assertEquals(result.revision(),restarted.artifacts().revision());assertEquals(2,f.calls.get());assertEquals(RepositorySyncPhase.readingPartInventory,progress.get(progress.size()-1).phase());assertEquals(1,progress.get(progress.size()-1).completed());
 }
 @Test public void drainsVersionAndFilePagination()throws Exception{var f=new Fixture(101);f.manyFiles=true;var result=inventory(f,GitHubSyncInventory.memoryPages(),new ArrayList<>()).artifacts();assertEquals(101,result.coordinates().size());assertTrue(result.complete());assertTrue(f.queries.stream().anyMatch(q->q.contains("versions(first:100,after:$after)")));assertEquals(106,f.calls.get());}
 @Test public void independentBatchesOverlapWithinThreeSlots()throws Exception{var f=new Fixture(151);f.overlap=new CountDownLatch(3);var result=inventory(f,GitHubSyncInventory.memoryPages(),new ArrayList<>()).artifacts();assertEquals(151,result.coordinates().size());assertEquals(3,f.maximum.get());assertEquals(6,f.calls.get());}
 @Test public void rejectsPartialGraphqlErrorsAndResumeRetriesFailedPage()throws Exception{var f=new Fixture(1);f.error=true;var pages=GitHubSyncInventory.memoryPages();var failure=assertThrows(UnsatisfiedMaybeTunneling.class,()->inventory(f,pages,new ArrayList<>()).artifacts());var reason=(UpstreamReflectionFailed)failure.getMaybe().whyUnsatisfied();assertEquals("parts",reason.getStage());assertFalse(reason.getRetryable());assertFalse(reason.stringify().contains("sensitive upstream body"));assertEquals(1,reason.getReasons().size());f.error=false;assertTrue(inventory(f,pages,new ArrayList<>()).artifacts().complete());assertEquals(3,f.calls.get());}
 @Test public void rejectsTruncatedAndUnsafeFileInventories(){for(boolean malicious:List.of(false,true)){var f=new Fixture(1);f.malicious=malicious;f.invalidCount=!malicious;assertThrows(UnsatisfiedMaybeTunneling.class,()->inventory(f,GitHubSyncInventory.memoryPages(),new ArrayList<>()).artifacts());}}
 @Test public void interruptionDrainsParallelRequestsBeforeReturning()throws Exception{
  var f=new Fixture(151);f.overlap=new CountDownLatch(4);var failure=new AtomicReference<Throwable>();var runner=new Thread(()->{try{inventory(f,GitHubSyncInventory.memoryPages(),new ArrayList<>()).artifacts();}catch(Throwable e){failure.set(e);}});runner.start();long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(f.active.get()<3&&System.nanoTime()<until)Thread.sleep(10);assertEquals(3,f.active.get());runner.interrupt();runner.join(5000);assertFalse(runner.isAlive());assertEquals(0,f.active.get());assertTrue(failure.get() instanceof InterruptedException);
 }
 @Test public void inventoryRevisionIncludesPartChecksums()throws Exception{var f=new Fixture(1);var original=inventory(f,GitHubSyncInventory.memoryPages(),new ArrayList<>()).artifacts();GitHubSyncInventory.Transport changed=body->{var r=f.post(body);return new GitHubSyncInventory.Response(r.status(),r.body().replace("a".repeat(64),"d".repeat(64)),r.headers());};var other=new GitHubSyncInventory("example",new GitHubSyncInventory.Location("owner","repo"),changed,GitHubSyncInventory.memoryPages(),p->{}).artifacts();assertNotEquals(original.revision(),other.revision());}
}

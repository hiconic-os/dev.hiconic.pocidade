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
import java.util.concurrent.atomic.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class PayloadFileCacheTest {
 private static String sha(byte[] data)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));}
 private static PayloadFileCache cache(Path root,long bytes,AtomicLong clock){return new PayloadFileCache(root,bytes,50,100,2,100,25,clock::get);}
 private static void clean(Path root)throws Exception{try(var paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 private static void read(PayloadFileCache cache,String key,byte[] data,AtomicInteger reads)throws Exception{try(var input=cache.open(key,sha(data),data.length,true,()->{reads.incrementAndGet();return new ByteArrayInputStream(data);})){assertArrayEquals(data,input.readAllBytes());}}
 @Test public void firstAccessDoesNotWriteSecondAccessStreamsAndRestartReusesFile()throws Exception{
  Path root=Files.createTempDirectory("cache-test-");var clock=new AtomicLong();var reads=new AtomicInteger();byte[] data={1,2,3,4};
  try{
   try(var cache=cache(root,100,clock)){
    read(cache,"a",data,reads);assertEquals(0,cache.allocatedBytes());
    var consumed=new AtomicInteger();try(var input=cache.open("a",sha(data),data.length,true,()->new ByteArrayInputStream(data){public synchronized int read(byte[] b,int o,int l){int n=super.read(b,o,l);if(n>0)consumed.addAndGet(n);return n;}})){
     assertEquals(0,consumed.get());assertEquals(data.length,cache.allocatedBytes());assertEquals(1,input.read());assertEquals(1,consumed.get());assertArrayEquals(new byte[]{2,3,4},input.readAllBytes());
    }
    read(cache,"a",data,reads);assertEquals(1,reads.get());
   }
   try(var restarted=cache(root,100,clock)){read(restarted,"a",data,reads);assertEquals(1,reads.get());}
  }finally{clean(root);}
 }
 @Test public void similarOverlappingWorkloadDoesNotChurnAndStatisticsAge()throws Exception{
  Path root=Files.createTempDirectory("cache-test-");var clock=new AtomicLong();var reads=new AtomicInteger();byte[] a={1,1,1,1},b={2,2,2,2},c={3,3,3,3};
  try(var cache=cache(root,8,clock)){
   for(int i=0;i<2;i++){read(cache,"a",a,reads);read(cache,"b",b,reads);}assertEquals(4,reads.get());
   for(int i=0;i<8;i++){read(cache,"a",a,reads);read(cache,"b",b,reads);read(cache,"c",c,reads);}assertEquals(12,reads.get());assertEquals(8,cache.allocatedBytes());
   clock.set(1000);read(cache,"c",c,reads);read(cache,"c",c,reads);int after=reads.get();read(cache,"c",c,reads);assertEquals(after,reads.get());
  }finally{clean(root);}
 }
 @Test public void inFlightWritesAndPinnedFilesCountTowardHardBudgetAndDoNotBlockOthers()throws Exception{
  Path root=Files.createTempDirectory("cache-test-");var clock=new AtomicLong();var reads=new AtomicInteger();byte[] a={1,1,1,1},b={2,2,2,2};
  try(var cache=cache(root,4,clock)){
   read(cache,"a",a,reads);try(var filling=cache.open("a",sha(a),4,true,()->new ByteArrayInputStream(a))){assertEquals(4,cache.allocatedBytes());read(cache,"b",b,reads);read(cache,"b",b,reads);assertEquals(4,cache.allocatedBytes());assertArrayEquals(a,filling.readAllBytes());}
   try(var pinned=cache.open("a",sha(a),4,true,()->{throw new AssertionError("Expected hit");})){
    for(int i=0;i<10;i++)read(cache,"b",b,reads);assertEquals(4,cache.allocatedBytes());assertArrayEquals(a,pinned.readAllBytes());
   }
   read(cache,"b",b,reads);int count=reads.get();read(cache,"b",b,reads);assertEquals(count,reads.get());
  }finally{clean(root);}
 }
 @Test public void abortedAndMismatchedFillsNeverPublishButPreserveDownload()throws Exception{
  Path root=Files.createTempDirectory("cache-test-");var clock=new AtomicLong();byte[] data={1,2,3,4};var reads=new AtomicInteger();
  try(var cache=cache(root,100,clock)){
   read(cache,"a",data,reads);try(var partial=cache.open("a",sha(data),4,true,()->new ByteArrayInputStream(data))){assertEquals(1,partial.read());}assertEquals(0,cache.allocatedBytes());
   byte[] corrupt={4,3,2,1};try(var input=cache.open("a",sha(data),4,true,()->new ByteArrayInputStream(corrupt))){assertArrayEquals(corrupt,input.readAllBytes());}assertEquals(0,cache.allocatedBytes());
   read(cache,"a",data,reads);assertEquals(4,cache.allocatedBytes());
  }finally{clean(root);}
 }
 @Test public void rangeMissDoesNotReadFullPayloadAndWarmRangeUsesCache()throws Exception{
  Path root=Files.createTempDirectory("cache-test-");var clock=new AtomicLong();var reads=new AtomicInteger();byte[] data={1,2,3,4};
  try(var cache=cache(root,100,clock)){
   for(int i=0;i<4;i++)try(var range=cache.open("a",sha(data),4,true,1L,2L,()->new ByteArrayInputStream(new byte[]{2,3}))){assertArrayEquals(new byte[]{2,3},range.readAllBytes());}assertEquals(0,cache.allocatedBytes());
   read(cache,"a",data,reads);try(var range=cache.open("a",sha(data),4,true,1L,2L,()->{throw new AssertionError("No backend on warm range");})){assertArrayEquals(new byte[]{2,3},range.readAllBytes());}
  }finally{clean(root);}
 }
 @Test public void oversizedDisabledAndConcurrentSameKeyMissesStreamWithoutCacheWait()throws Exception{
  Path root=Files.createTempDirectory("cache-test-");var clock=new AtomicLong();var reads=new AtomicInteger();byte[] data={1,2,3,4};
  try(var cache=cache(root,4,clock)){
   read(cache,"a",data,reads);try(var filling=cache.open("a",sha(data),4,true,()->new ByteArrayInputStream(data))){read(cache,"a",data,reads);assertArrayEquals(data,filling.readAllBytes());}
   try(var input=cache.open("a",sha(data),4,false,()->{reads.incrementAndGet();return new ByteArrayInputStream(data);})){assertArrayEquals(data,input.readAllBytes());}
   read(cache,"large",new byte[8],reads);read(cache,"large",new byte[8],reads);assertEquals(4,cache.allocatedBytes());
   for(int i=0;i<150;i++)try(var ignored=cache.open("history"+i,null,0,false,InputStream::nullInputStream)){}assertEquals(100,cache.historySize());
  }finally{clean(root);}
 }
 @Test public void unavailableCacheDirectoryDoesNotFailDownloads()throws Exception{
  Path root=Files.createTempDirectory("cache-test-");Path file=root.resolve("file");Files.writeString(file,"not a directory");var reads=new AtomicInteger();
  try(var cache=cache(file,100,new AtomicLong())){read(cache,"a",new byte[]{1},reads);read(cache,"a",new byte[]{1},reads);assertEquals(2,reads.get());}finally{clean(root);}
 }
}

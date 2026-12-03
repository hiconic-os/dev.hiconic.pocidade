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
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class PayloadAccessBudgetTest {
 @Test public void dependentStreamsShareLeaseUntilAllChildrenClose()throws Exception{
  var budget=new PayloadAccessBudget(1,2);var child=new AtomicReference<InputStream>();
  var parent=budget.open(()->{child.set(budget.dependentAccess(()->budget.open(()->new ByteArrayInputStream(new byte[]{1}))));return new ByteArrayInputStream(new byte[]{2});});
  var pool=Executors.newSingleThreadExecutor();try{
   var attempting=new CountDownLatch(1);var entered=new CountDownLatch(1);
   var independent=pool.submit(()->{attempting.countDown();try{return budget.access(()->{entered.countDown();return true;});}catch(IOException e){throw new UncheckedIOException(e);}});
   attempting.await();assertFalse(entered.await(80,TimeUnit.MILLISECONDS));parent.close();assertFalse(entered.await(80,TimeUnit.MILLISECONDS));child.get().close();assertTrue(independent.get(2,TimeUnit.SECONDS));
  }finally{parent.close();child.get().close();pool.shutdownNow();}
 }
 @Test public void threadHandoffRestoresScopeOnlyDuringActualBackendCallbacks()throws Exception{
  var budget=new PayloadAccessBudget(1,2);var pool=Executors.newSingleThreadExecutor();
  try(var outer=budget.open(()->new InputStream(){boolean eof;public int read()throws IOException{if(eof)return -1;eof=true;return budget.dependentAccess(()->{try(var child=budget.open(()->new ByteArrayInputStream(new byte[]{7}))){return child.read();}});}})){
   assertEquals(7,pool.submit(()->outer.read()).get(2,TimeUnit.SECONDS).intValue());assertEquals(-1,outer.read());assertTrue(pool.submit(()->budget.access(()->true)).get(2,TimeUnit.SECONDS));
  }finally{pool.shutdownNow();}
 }
 @Test public void unmarkedNestedAccessFailsFastAndErrorsDoNotLeakPermits()throws Exception{
  var budget=new PayloadAccessBudget(1,2);
  try{budget.open(()->{budget.access(()->true);return InputStream.nullInputStream();});fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("explicit dependent"));}
  try{budget.access(()->{throw new IllegalStateException("failed store");});fail();}catch(IllegalStateException expected){}
  try(var input=budget.open(()->new InputStream(){public int read()throws IOException{throw new IOException("read failed");}public void close()throws IOException{throw new IOException("close failed");}})){input.read();fail();}catch(IOException expected){}
  assertTrue(budget.access(()->true));
 }
 @Test public void sameThreadCannotWaitOnItsOwnOpenStreamWithoutExplicitComposition()throws Exception{
  var budget=new PayloadAccessBudget(1,2);try(var parent=budget.open(InputStream::nullInputStream)){
   try{budget.access(()->true);fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("still owns"));}
   try(var child=budget.dependentAccess(()->budget.open(InputStream::nullInputStream))){assertEquals(-1,child.read());}
  }assertTrue(budget.access(()->true));
 }
 @Test public void boundsIndependentStreamsAndAllowsInterruptibleWait()throws Exception{
  var budget=new PayloadAccessBudget(1,2);var held=budget.open(()->InputStream.nullInputStream());var failure=new AtomicReference<Throwable>();var started=new CountDownLatch(1);
  var waiting=new Thread(()->{started.countDown();try{budget.access(()->true);failure.set(new AssertionError("Wait should be interrupted"));}catch(InterruptedIOException expected){if(!Thread.currentThread().isInterrupted())failure.set(new AssertionError("Interrupt lost"));}catch(Throwable e){failure.set(e);}});
  try{waiting.start();started.await();waiting.interrupt();waiting.join(2000);assertFalse(waiting.isAlive());assertNull(failure.get());}finally{held.close();}assertTrue(budget.access(()->true));
 }
}

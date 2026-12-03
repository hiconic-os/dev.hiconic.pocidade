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
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class BulkReadAheadTest {
    private static void await(CountDownLatch latch)throws Exception{assertTrue("Timed out",latch.await(5,TimeUnit.SECONDS));}
    private static void eventually(java.util.function.BooleanSupplier condition)throws Exception{
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
        while(!condition.getAsBoolean()&&System.nanoTime()<deadline)Thread.sleep(5);
        assertTrue(condition.getAsBoolean());
    }
    @Test public void overlapsTheNextLazyReadButNeverOpensAThirdEntry()throws Exception{
        var selected=new ConcurrentHashMap<Integer,Long>();var owners=ConcurrentHashMap.<Long>newKeySet();
        var secondReady=new CountDownLatch(1);var opens=new AtomicInteger();var active=new AtomicInteger();var peak=new AtomicInteger();var reads=new AtomicInteger();
        try(var ahead=BulkReadAhead.create(3,64,index->{
            selected.put(index,Thread.currentThread().threadId());
            return new BulkReadAhead.Source<>(index,()->{
                owners.add(Thread.currentThread().threadId());opens.incrementAndGet();peak.accumulateAndGet(active.incrementAndGet(),Math::max);
                return new ByteArrayInputStream(new byte[1024]){
                    boolean closed;
                    @Override public synchronized int read(byte[] b,int off,int len){int n=super.read(b,off,len);if(n>0){reads.addAndGet(n);if(index==1)secondReady.countDown();}return n;}
                    @Override public void close(){if(!closed){closed=true;active.decrementAndGet();}}
                };
            });
        })){
            assertNotNull(ahead);
            try(var first=ahead.take()){
                await(secondReady);assertEquals(2,opens.get());assertTrue("Only prefixes may be read ahead",reads.get()<=128);
                assertEquals(1024,first.input().readAllBytes().length);
            }
            try(var second=ahead.take()){assertEquals(1,(int)second.value());assertEquals(1024,second.input().readAllBytes().length);}
            try(var third=ahead.take()){assertEquals(2,(int)third.value());assertEquals(1024,third.input().readAllBytes().length);}
        }
        eventually(()->active.get()==0);assertEquals(2,peak.get());assertEquals(1,new HashSet<>(selected.values()).size());assertEquals(3,owners.size());
    }
    @Test public void aFailedEntryDoesNotSuppressFollowingEntries()throws Exception{
        try(var ahead=BulkReadAhead.create(3,32,index->{
            if(index==1)throw new IOException("selection failed");
            return new BulkReadAhead.Source<>(index,()->new ByteArrayInputStream(new byte[]{(byte)index}));
        })){
            try(var first=ahead.take()){assertEquals(0,first.input().read());}
            try{ahead.take();fail();}catch(IOException expected){assertEquals("selection failed",expected.getMessage());}
            try(var third=ahead.take()){assertEquals(2,third.input().read());}
        }
    }
    @Test public void prefixFailureClosesItsStreamAndKeepsTheNextEntryAvailable()throws Exception{
        var closed=new AtomicInteger();
        try(var ahead=BulkReadAhead.create(2,32,index->new BulkReadAhead.Source<>(index,()->index==0?new InputStream(){
            @Override public int read()throws IOException{throw new IOException("broken first read");}
            @Override public void close(){closed.incrementAndGet();}
        }:new ByteArrayInputStream(new byte[]{42})))){
            try{ahead.take();fail();}catch(IOException expected){assertEquals("broken first read",expected.getMessage());}
            assertEquals(1,closed.get());try(var last=ahead.take()){assertEquals(42,last.input().read());}
        }
    }
    @Test public void oneStoragePermitDoesNotDeadlockTheActiveSender()throws Exception{
        var budget=new PayloadAccessBudget(1,5);var entered=new CountDownLatch(1);var calls=new AtomicInteger();
        try(var ahead=BulkReadAhead.create(2,32,index->new BulkReadAhead.Source<>(index,()->{
            if(index==1)entered.countDown();
            return budget.open(()->{calls.incrementAndGet();return new ByteArrayInputStream(new byte[4096]);});
        }))){
            try(var first=ahead.take()){await(entered);assertEquals(1,calls.get());assertEquals(4096,first.input().readAllBytes().length);}
            try(var second=ahead.take()){assertEquals(4096,second.input().readAllBytes().length);}
        }
        assertEquals(2,calls.get());try(var after=budget.open(()->new ByteArrayInputStream(new byte[0]))){assertEquals(-1,after.read());}
    }
    @Test public void cancellationClosesEvenAnUninterruptibleLateOpener()throws Exception{
        var entered=new CountDownLatch(1);var release=new CountDownLatch(1);var closed=new CountDownLatch(1);
        var ahead=BulkReadAhead.create(2,64,index->new BulkReadAhead.Source<>(index,()->{
            entered.countDown();boolean interrupted=false;
            for(;;)try{release.await();break;}catch(InterruptedException ignored){interrupted=true;}
            if(interrupted)Thread.currentThread().interrupt();
            return new ByteArrayInputStream(new byte[128]){@Override public void close(){closed.countDown();}};
        }));
        try{await(entered);ahead.close();}finally{release.countDown();}
        await(closed);
    }
    @Test public void abandoningAReadyNextStreamClosesIt()throws Exception{
        var opened=new AtomicInteger();var closed=new AtomicInteger();var ready=new CountDownLatch(1);
        try(var ahead=BulkReadAhead.create(3,1,index->new BulkReadAhead.Source<>(index,()->{
            opened.incrementAndGet();return new ByteArrayInputStream(new byte[4096]){
                @Override public synchronized int read(byte[] b,int off,int len){int n=super.read(b,off,len);if(index==1)ready.countDown();return n;}
                @Override public void close(){closed.incrementAndGet();}
            };
        }))){try(var first=ahead.take()){await(ready);}}
        eventually(()->opened.get()==closed.get());assertEquals(2,opened.get());
    }
    @Test public void disabledOrExcessiveBuffersAndSingleEntryUseTheSerialPath(){
        assertNull(BulkReadAhead.create(2,-1,index->{throw new AssertionError();}));
        assertNull(BulkReadAhead.create(2,262145,index->{throw new AssertionError();}));
        assertNull(BulkReadAhead.create(1,64,index->{throw new AssertionError();}));
    }
    public interface TestValue extends com.braintribe.common.attribute.TypeSafeAttribute<String> {}
    @Test public void callerAttributesReachBothPreparationAndStorageWithoutLeaking()throws Exception{
        var context=com.braintribe.utils.collection.impl.AttributeContexts.derivePeek().set(TestValue.class,"caller").build();
        com.braintribe.utils.collection.impl.AttributeContexts.push(context);
        try(var ahead=BulkReadAhead.create(2,1,index->{
            assertEquals("caller",com.braintribe.utils.collection.impl.AttributeContexts.peek().findOrNull(TestValue.class));
            return new BulkReadAhead.Source<>(index,()->{
                assertEquals("caller",com.braintribe.utils.collection.impl.AttributeContexts.peek().findOrNull(TestValue.class));
                return new ByteArrayInputStream(new byte[]{42});
            });
        })){
            try(var first=ahead.take()){assertEquals(42,first.input().read());}
            try(var second=ahead.take()){assertEquals(42,second.input().read());}
        }finally{com.braintribe.utils.collection.impl.AttributeContexts.pop();}
        assertNull(com.braintribe.utils.collection.impl.AttributeContexts.peek().findOrNull(TestValue.class));
    }
    @Test public void replicaWidePipelineCapacityFallsBackInsteadOfWaiting()throws Exception{
        eventually(()->BulkReadAhead.availableSlots()==8);
        var release=new CountDownLatch(1);var pipelines=new ArrayList<BulkReadAhead<Integer>>();
        try{
            for(int i=0;i<8;i++){
                var pipeline=BulkReadAhead.create(2,65536,index->{release.await();return new BulkReadAhead.Source<>(index,()->new ByteArrayInputStream(new byte[]{1}));});
                assertNotNull(pipeline);pipelines.add(pipeline);
            }
            assertNull(BulkReadAhead.create(2,65536,index->{throw new AssertionError();}));
        }finally{release.countDown();for(var pipeline:pipelines)pipeline.close();}
        eventually(()->BulkReadAhead.availableSlots()==8);
    }

    @Test public void anInterruptedConsumerKeepsItsInterruptAndReclaimsThePipeline()throws Exception{
        var entered=new CountDownLatch(1);var done=new CountDownLatch(1);var kept=new AtomicBoolean();
        var ahead=BulkReadAhead.create(2,64,index->{entered.countDown();new CountDownLatch(1).await();throw new AssertionError();});
        Thread consumer=Thread.startVirtualThread(()->{
            try{ahead.take();}catch(InterruptedException expected){kept.set(Thread.currentThread().isInterrupted());}
            catch(Exception e){throw new AssertionError(e);}finally{done.countDown();}
        });
        await(entered);consumer.interrupt();await(done);assertTrue(kept.get());ahead.close();
        eventually(()->BulkReadAhead.availableSlots()==8);
    }

}

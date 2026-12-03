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
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import com.braintribe.utils.collection.impl.AttributeContexts;

/** Experimental one-entry lookahead. Selection stays on one producer thread; each opened stream
 * has its own virtual-thread owner so PayloadAccessBudget never mistakes independent streams for
 * recursive access. There is no unbounded payload queue. Disabled unless explicitly requested.
 */
final class BulkReadAhead<T> implements AutoCloseable {
    interface Loader<T> { Source<T> load(int index) throws Exception; }
    interface Opener { InputStream open() throws Exception; }
    record Source<T>(T value, Opener opener) {}
    record Ready<T>(T value, InputStream input) implements AutoCloseable {
        @Override public void close() throws IOException { input.close(); }
    }
    // At most 8 pipelines, each holding current + next prefixes of at most 256 KiB: <= 4 MiB.
    private static final Semaphore SLOTS = new Semaphore(8);
    private final Loader<T> loader;
    private final int count, prefixBytes;
    private final ExecutorService producer = Executors.newSingleThreadExecutor(Thread.ofVirtual().name("bulk-prepare-",0).factory());
    private final ExecutorService openers = Executors.newVirtualThreadPerTaskExecutor();
    private final Set<InputStream> owned = ConcurrentHashMap.newKeySet();
    private final Set<Thread> running = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicInteger tasks = new AtomicInteger(1); // owner + outstanding task references
    private final com.braintribe.common.attribute.AttributeContext ambient = AttributeContexts.peek();
    private Future<Ready<T>> next;
    private int index;

    static <T> BulkReadAhead<T> create(int count,int bytes,Loader<T> loader) {
        if (count < 2 || bytes < 0 || bytes > 262144 || !SLOTS.tryAcquire()) return null;
        try { return new BulkReadAhead<>(count,bytes,loader); }
        catch (RuntimeException | Error e) { SLOTS.release(); throw e; }
    }
    private BulkReadAhead(int count,int bytes,Loader<T> loader) {
        this.count=count;this.prefixBytes=bytes;this.loader=loader;
        next=submit(0);
    }
    static int availableSlots(){return SLOTS.availablePermits();}
    private void releaseTask() { if(tasks.decrementAndGet()==0)SLOTS.release(); }
    private Future<Ready<T>> submit(int position) {
        tasks.incrementAndGet();
        // Use execute with our own future: cancellation cannot skip the task's reference cleanup.
        var future=new CompletableFuture<Ready<T>>();
        try{producer.execute(()->{
            running.add(Thread.currentThread());
            AttributeContexts.push(ambient);
            try {
                if(closed.get())throw new InterruptedIOException("Bulk preparation cancelled");
                var source=loader.load(position);
                tasks.incrementAndGet();
                var opening=new CompletableFuture<Ready<T>>();
                try{openers.execute(()->{
                    running.add(Thread.currentThread());
                    AttributeContexts.push(ambient);
                    try {
                        if(closed.get())throw new InterruptedIOException("Bulk preparation cancelled");
                        InputStream raw=source.opener().open();
                        InputStream input=new FilterInputStream(raw){
                            final AtomicBoolean ended=new AtomicBoolean();
                            @Override public void close() throws IOException{if(ended.compareAndSet(false,true))try{super.close();}finally{owned.remove(this);}}
                        };
                        owned.add(input);
                        if(closed.get()){input.close();owned.remove(input);throw new InterruptedIOException("Bulk preparation cancelled");}
                        try {
                            byte[] prefix=input.readNBytes(prefixBytes);
                            if(closed.get())throw new InterruptedIOException("Bulk preparation cancelled");
                            InputStream prepared=new FilterInputStream(new SequenceInputStream(new ByteArrayInputStream(prefix),input)) {
                                private final AtomicBoolean ended=new AtomicBoolean();
                                @Override public void close() throws IOException {
                                    if(ended.compareAndSet(false,true))try{super.close();}finally{owned.remove(input);}
                                }
                            };
                            var ready=new Ready<>(source.value(),prepared);
                            if(closed.get() || !opening.complete(ready))ready.close();
                        }catch(Exception | Error e){try{input.close();}catch(IOException close){e.addSuppressed(close);}owned.remove(input);throw e;}
                    }catch(Throwable e){opening.completeExceptionally(e);}
                    finally{AttributeContexts.pop();running.remove(Thread.currentThread());releaseTask();}
                });}catch(RejectedExecutionException e){releaseTask();throw e;}
                Ready<T> ready;
                try{ready=opening.get();}
                catch(InterruptedException e){opening.cancel(true);Thread.currentThread().interrupt();throw e;}
                catch(ExecutionException e){throw e.getCause();}
                if(closed.get() || !future.complete(ready))ready.close();
            }catch(Throwable e){future.completeExceptionally(e);}
            finally{AttributeContexts.pop();running.remove(Thread.currentThread());releaseTask();}
        });}catch(RejectedExecutionException e){releaseTask();future.completeExceptionally(e);}
        return future;
    }
    Ready<T> take() throws Exception {
        if(closed.get() || index>=count)throw new IllegalStateException("No next bulk entry");
        Future<Ready<T>> pending=next;
        // Advance even if this entry failed; per-entry Reasons must not suppress the rest.
        index++;
        try{return pending.get();}
        catch(InterruptedException e){Thread.currentThread().interrupt();close();throw e;}
        catch(ExecutionException e){if(e.getCause() instanceof Exception cause)throw cause;if(e.getCause() instanceof Error cause)throw cause;throw e;}
        finally{if(index<count && !closed.get())next=submit(index);}
    }
    @Override public void close() {
        if(!closed.compareAndSet(false,true))return;
        // Do not shutdownNow the producer: queued tasks must run their reference cleanup.
        producer.shutdown();openers.shutdown();
        for(var thread:running)thread.interrupt();
        for(var input:owned)try{input.close();}catch(IOException | RuntimeException ignored){}
        // An uninterruptible late opener observes closed and closes its result itself.
        releaseTask();
    }
}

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
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/** Limits independent backend operations. Truly nested calls share their parent's lease.
 * A lease survives thread handoff through its stream, and stays held until every child closes.
 * No repository or cache lock may be acquired by this class while waiting for a permit.
 */
final class PayloadAccessBudget {
    @FunctionalInterface interface Loader { InputStream open() throws IOException; }
    @FunctionalInterface interface IoCall<T> { T run() throws IOException; }

    private final Semaphore permits;
    private final long waitSeconds;
    private final java.util.concurrent.ConcurrentHashMap<Thread,Lease> owned = new java.util.concurrent.ConcurrentHashMap<>();
    private final ThreadLocal<Lease> current = new ThreadLocal<>();
    private final ThreadLocal<Boolean> dependent = ThreadLocal.withInitial(() -> false);

    private final class Lease {
        final AtomicInteger references = new AtomicInteger(1);
        final Thread owner=Thread.currentThread();
        boolean retain() {
            int count;do{count=references.get();if(count==0)return false;}while(!references.compareAndSet(count,count+1));return true;
        }
        void release() { if (references.decrementAndGet() == 0) {owned.remove(owner,this);permits.release();} }
    }

    PayloadAccessBudget(int concurrency, long waitSeconds) {
        if (concurrency <= 0 || waitSeconds <= 0) throw new IllegalArgumentException("Payload concurrency and wait timeout must be positive");
        permits = new Semaphore(concurrency, true);
        this.waitSeconds = waitSeconds;
    }

    private Lease acquire() throws IOException {
        Lease inherited = current.get();
        if (inherited != null) {
            if (!dependent.get()) throw new IOException("Nested resource access requires an explicit dependent access scope");
            if(!inherited.retain())throw new IOException("Dependent resource scope has already closed");return inherited;
        }
        Lease held=owned.get(Thread.currentThread());
        if(held!=null && held.references.get()>0) {
            if(!dependent.get())throw new IOException("This thread still owns a resource stream; close it or explicitly mark dependent source composition");
            if(held.retain())return held;
        }
        try {
            if (!permits.tryAcquire(waitSeconds, TimeUnit.SECONDS))
                throw new IOException("Timed out waiting for independent resource operation capacity");
            Lease lease=new Lease();owned.put(lease.owner,lease);return lease;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Interrupted while waiting for resource operation capacity");
        }
    }

    private <T> T in(Lease lease, IoCall<T> call) throws IOException {
        Lease previous = current.get();
        current.set(lease);
        try { return call.run(); }
        finally { if (previous == null) current.remove(); else current.set(previous); }
    }

    /** Only source-composition use cases may mark nested access as dependent. Views do not need this. */
    <T> T dependentAccess(IoCall<T> operation) throws IOException {
        boolean previous = dependent.get();
        dependent.set(true);
        try { return operation.run(); }
        finally { if (previous) dependent.set(true); else dependent.remove(); }
    }

    <T> T access(Supplier<T> operation) throws IOException {
        Lease lease = acquire();
        try { return in(lease, operation::get); }
        finally { lease.release(); }
    }

    InputStream open(Loader loader) throws IOException {
        Lease lease = acquire();
        boolean returned = false;
        try {
            InputStream source = in(lease, loader::open);
            if (source == null) throw new IOException("Resource backend returned no stream");
            InputStream result = new FilterInputStream(source) {
                final AtomicBoolean closed = new AtomicBoolean();
                boolean ended;
                private <T> T readCall(IoCall<T> call) throws IOException {
                    if (closed.get()) throw new IOException("Resource stream is closed");
                    try { return in(lease, call); }
                    catch (IOException | RuntimeException | Error e) {
                        try { close(); } catch (IOException close) { e.addSuppressed(close); }
                        throw e;
                    }
                }
                @Override public int read() throws IOException {
                    if(ended)return -1;
                    int n = readCall(source::read);
                    if (n < 0) {ended=true;close();}
                    return n;
                }
                @Override public int read(byte[] b, int off, int len) throws IOException {
                    java.util.Objects.checkFromIndexSize(off, len, b.length);
                    if (len == 0) return 0;
                    if(ended)return -1;
                    int n = readCall(() -> source.read(b, off, len));
                    if (n < 0) {ended=true;close();}
                    return n;
                }
                @Override public long skip(long count) throws IOException { return readCall(() -> source.skip(count)); }
                @Override public void close() throws IOException {
                    if (!closed.compareAndSet(false, true)) return;
                    try { in(lease, () -> { source.close(); return null; }); }
                    finally { lease.release(); }
                }
            };
            returned = true;
            return result;
        } finally { if (!returned) lease.release(); }
    }
}

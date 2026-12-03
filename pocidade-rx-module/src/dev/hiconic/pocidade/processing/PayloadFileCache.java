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
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;
import com.braintribe.logging.Logger;

/** Replica-local, disposable payload files. Admission is driven by bounded, ageing statistics,
 * including misses. No probation writes, eager payload copies, background eviction or waiters
 * for another download's cache fill. Cache failures never fail a healthy backend download.
 */
final class PayloadFileCache implements AutoCloseable {
    @FunctionalInterface interface Loader { InputStream open() throws IOException; }
    private static final Logger log = Logger.getLogger(PayloadFileCache.class);
    private static final Pattern FILE = Pattern.compile("([0-9a-f]{64})-([0-9]+)-([0-9a-f]{64})\\.cache");
    private static final class Entry {
        final String key, digest;
        final Path path;
        final long size;
        int readers;
        boolean invalid;
        Entry(String key, String digest, Path path, long size) { this.key=key; this.digest=digest; this.path=path; this.size=size; }
    }
    private static final class Usage {
        int count;
        long epoch;
        Usage(int count,long epoch) { this.count=count; this.epoch=epoch; }
    }
    private final class Fill {
        final String key, digest;
        final Path path, target;
        final long size;
        final OutputStream output;
        final MessageDigest checksum = digest();
        long written;
        boolean done;
        Fill(String key,String digest,long size,Path path,Path target,OutputStream output) {
            this.key=key; this.digest=digest; this.size=size; this.path=path; this.target=target; this.output=output;
        }
        void write(byte[] data,int offset,int length) {
            synchronized (PayloadFileCache.this) {
                if (done) return;
                if (closed || length > size-written) { abort(); return; }
                try { output.write(data,offset,length); checksum.update(data,offset,length); written+=length; }
                catch (IOException e) { log.warn("Discarding incomplete payload cache write",e); abort(); }
            }
        }
        void finish() {
            synchronized (PayloadFileCache.this) {
                if (done) return;
                if (closed || written!=size || !digest.equals(HexFormat.of().formatHex(checksum.digest()))) { abort(); return; }
                try {
                    output.close();
                    Files.move(path,target,StandardCopyOption.ATOMIC_MOVE);
                    entries.put(key,new Entry(key,digest,target,size));
                    cachedBytes+=size;
                    done=true; reservedBytes-=size; fills.remove(key);
                    releaseOwnerIfClosed();
                } catch (IOException e) { log.warn("Could not publish verified payload cache entry",e); abort(); }
            }
        }
        void abort() {
            synchronized (PayloadFileCache.this) {
                if (done) return;
                done=true;
                try { output.close(); } catch (IOException ignored) { }
                // Failed deletion still occupies disk: retain a tracked entry so reservations cannot overcommit it.
                try { Files.deleteIfExists(path); }
                catch (IOException e) {
                    Entry orphan=new Entry(key,digest,path,size); orphan.invalid=true; entries.put(key,orphan); cachedBytes+=size;
                    log.warn("Could not remove incomplete payload cache file",e);
                }
                reservedBytes-=size; fills.remove(key); releaseOwnerIfClosed();
            }
        }
    }

    private final Path directory;
    private final long maxBytes,halfLifeNanos;
    private final int maxEntries,historyEntries,minimumAccesses,marginPercent;
    private final LongSupplier clock;
    private final LinkedHashMap<String,Usage> history = new LinkedHashMap<>(16,.75f,true);
    private final LinkedHashMap<String,Entry> entries = new LinkedHashMap<>(16,.75f,true);
    private final Map<String,Fill> fills = new HashMap<>();
    private long cachedBytes,reservedBytes,nextInitialization=Long.MIN_VALUE;
    private boolean initialized,closed;
    private FileChannel ownerChannel;
    private FileLock ownerLock;

    PayloadFileCache(Path directory,long maxBytes,int maxEntries,int historyEntries,int minimumAccesses,
                     long halfLifeNanos,int marginPercent,LongSupplier clock) {
        if(maxBytes<=0 || maxEntries<=0 || historyEntries<maxEntries || minimumAccesses<2 || halfLifeNanos<=0 || marginPercent<0)
            throw new IllegalArgumentException("Invalid payload cache capacity, statistics or admission configuration");
        this.directory=directory.toAbsolutePath().normalize();this.maxBytes=maxBytes;this.maxEntries=maxEntries;
        this.historyEntries=historyEntries;this.minimumAccesses=minimumAccesses;this.halfLifeNanos=halfLifeNanos;
        this.marginPercent=marginPercent;this.clock=clock;
    }

    InputStream open(String identity,String sha256,long size,boolean enabled,Loader loader) throws IOException {
        return open(identity,sha256,size,enabled,null,null,loader);
    }

    /** Range misses stream the requested slice from the backend; they never force a full cache fill. */
    InputStream open(String identity,String sha256,long size,boolean enabled,Long start,Long end,Loader loader) throws IOException {
        if(size<0)throw new IOException("Negative resource size");
        String checksum=sha256==null?null:sha256.toLowerCase(Locale.ROOT);
        String key=key(identity,checksum,size);
        InputStream hit=null;
        Fill fill=null;
        synchronized(this) {
            int frequency=observe(key);
            if(enabled && !closed && initialize()) {
                Entry entry=entries.get(key);
                if(entry!=null && !entry.invalid) {
                    try {
                        if(Files.size(entry.path)!=size) { entry.invalid=true; remove(entry); }
                        else {
                            InputStream file=Files.newInputStream(entry.path);
                            entry.readers++;
                            hit=leased(entry,file,start,end);
                        }
                    } catch(IOException e) { entry.invalid=true; remove(entry); }
                }
                if(hit==null && start==null && checksum!=null && checksum.matches("[0-9a-f]{64}")
                    && frequency>=minimumAccesses && !fills.containsKey(key) && !entries.containsKey(key))
                    fill=reserve(key,checksum,size,frequency);
            }
        }
        if(hit!=null)return hit;
        InputStream input;
        try { input=loader.open(); }
        catch(IOException | RuntimeException | Error e) { if(fill!=null)fill.abort();throw e; }
        if(fill==null)return input;
        Fill target=fill;
        // Only bytes consumed by the caller are read. No eager spool, async queue or read-ahead.
        return new FilterInputStream(input) {
            boolean finished,ended;
            @Override public int read() throws IOException {
                byte[] one=new byte[1];int n=read(one,0,1);return n<0?-1:one[0]&255;
            }
            @Override public int read(byte[] data,int offset,int length) throws IOException {
                Objects.checkFromIndexSize(offset,length,data.length);
                if(length==0)return 0;
                if(ended)return -1;
                if(finished)throw new IOException("Resource stream is closed");
                try {
                    int n=in.read(data,offset,length);
                    if(n<0) { ended=true;target.finish();close(); }
                    else if(n>0)target.write(data,offset,n);
                    return n;
                } catch(IOException | RuntimeException | Error e) {
                    try { close(); } catch(IOException close) { e.addSuppressed(close); }
                    throw e;
                }
            }
            @Override public long skip(long count) throws IOException {
                // Skipping must not create a cache file with missing bytes. Abandon admission instead.
                target.abort();return in.skip(count);
            }
            @Override public boolean markSupported() { return false; }
            @Override public synchronized void mark(int limit) { }
            @Override public synchronized void reset() throws IOException { throw new IOException("Payload download does not support reset"); }
            @Override public void close() throws IOException {
                if(finished)return;finished=true;
                try { in.close(); target.finish(); } finally { target.abort(); }
            }
        };
    }

    private InputStream leased(Entry entry,InputStream source,Long start,Long end) throws IOException {
        long wanted=start==null?entry.size:end-start+1;
        try { if(start!=null)source.skipNBytes(start); }
        catch(IOException e) { source.close();entry.readers--;throw e; }
        return new FilterInputStream(source) {
            long remaining=wanted;
            final MessageDigest checksum=start==null?digest():null;
            boolean done;
            private void finish() throws IOException {
                boolean invalid=checksum!=null&&!entry.digest.equals(HexFormat.of().formatHex(checksum.digest()));
                if(invalid)synchronized(PayloadFileCache.this){entry.invalid=true;}
                close();
                if(invalid)throw new IOException("Cached resource SHA-256 mismatch; cache entry discarded");
            }
            @Override public int read() throws IOException { byte[] one=new byte[1];int n=read(one,0,1);return n<0?-1:one[0]&255; }
            @Override public int read(byte[] data,int offset,int length) throws IOException {
                Objects.checkFromIndexSize(offset,length,data.length);
                if(length==0)return 0;
                if(done)return -1;
                if(remaining==0){finish();return -1;}
                try {
                    int n=in.read(data,offset,(int)Math.min(length,remaining));
                    if(n<0)throw new EOFException("Cached resource ended unexpectedly");
                    if(n>0){remaining-=n;if(checksum!=null)checksum.update(data,offset,n);}
                    return n;
                }catch(IOException | RuntimeException | Error e){synchronized(PayloadFileCache.this){entry.invalid=true;}try{close();}catch(IOException close){e.addSuppressed(close);}throw e;}
            }
            @Override public long skip(long count) throws IOException {
                byte[] buffer=new byte[8192];long skipped=0;
                while(skipped<count){int n=read(buffer,0,(int)Math.min(buffer.length,count-skipped));if(n<0)break;skipped+=n;}
                return skipped;
            }
            @Override public boolean markSupported(){return false;}
            @Override public synchronized void reset()throws IOException{throw new IOException("Cached resource does not support reset");}
            @Override public void close() throws IOException {
                if(done)return;done=true;
                try{in.close();}finally{synchronized(PayloadFileCache.this){entry.readers--;if(entry.invalid)remove(entry);releaseOwnerIfClosed();}}
            }
        };
    }

    private Fill reserve(String key,String checksum,long size,int frequency) {
        if(size>maxBytes)return null;
        long available=maxBytes-cachedBytes-reservedBytes;
        int neededEntries=entries.size()+fills.size()+1-maxEntries;
        var victims=new ArrayList<Entry>();
        long reclaimed=0,displacedFrequency=0;
        if(size>available || neededEntries>0) {
            // Bounded work on a miss: consider at most 256 least-recently-used entries.
            // If no convincing replacement exists in that sample, stream without admission.
            var candidates=new ArrayList<Entry>();int examined=0;
            for(Entry entry:entries.values()){if(examined++>=256)break;if(entry.readers==0)candidates.add(entry);}
            candidates.sort(Comparator.<Entry>comparingDouble(e->e.invalid?-1:score(e.key)/(double)Math.max(1,e.size)));
            for(Entry candidate:candidates) {
                victims.add(candidate);reclaimed+=candidate.size;
                if(!candidate.invalid)displacedFrequency+=score(candidate.key);
                if(size<=available+reclaimed && victims.size()>=neededEntries)break;
            }
            if(size>available+reclaimed || victims.size()<neededEntries)return null;
            // Stable ties: benefit must exceed the SUM of displaced entries by the configured margin.
            if((long)frequency*100<=displacedFrequency*(100L+marginPercent))return null;
        }
        for(Entry victim:victims)if(!remove(victim))return null;
        try {
            Path temporary=Files.createTempFile(directory,"fill-",".tmp");
            OutputStream output;
            try{output=Files.newOutputStream(temporary);}catch(IOException e){Files.deleteIfExists(temporary);throw e;}
            Fill fill=new Fill(key,checksum,size,temporary,directory.resolve(key+"-"+size+"-"+checksum+".cache"),output);
            reservedBytes+=size;fills.put(key,fill);return fill;
        }catch(IOException e){log.warn("Skipping payload cache admission",e);return null;}
    }

    private int observe(String key) {
        long epoch=Math.floorDiv(clock.getAsLong(),halfLifeNanos);
        Usage usage=history.get(key);
        if(usage==null){usage=new Usage(0,epoch);history.put(key,usage);}
        age(usage,epoch);if(usage.count<65535)usage.count++;
        while(history.size()>historyEntries)history.remove(history.keySet().iterator().next());
        return usage.count;
    }
    private int score(String key) {
        Usage usage=history.get(key);if(usage==null)return 0;
        age(usage,Math.floorDiv(clock.getAsLong(),halfLifeNanos));return usage.count;
    }
    private static void age(Usage usage,long epoch) {
        if(epoch>usage.epoch){usage.count>>=(int)Math.min(31,epoch-usage.epoch);usage.epoch=epoch;}
    }

    private boolean initialize() {
        if(initialized)return true;
        long now=clock.getAsLong();if(now<nextInitialization)return false;
        try {
            Files.createDirectories(directory);
            ownerChannel=FileChannel.open(directory.resolve(".owner"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
            ownerLock=ownerChannel.tryLock();
            if(ownerLock==null)throw new IOException("Payload cache directory is already used by another process");
            try(var paths=Files.newDirectoryStream(directory)) {
                for(Path path:paths) {
                    String name=path.getFileName().toString();var match=FILE.matcher(name);
                    if(name.startsWith("fill-")&&name.endsWith(".tmp") || name.matches("[0-9a-f]{64}\\.cache")){Files.deleteIfExists(path);continue;}
                    if(!match.matches() || !Files.isRegularFile(path))continue;
                    long expected;try{expected=Long.parseLong(match.group(2));}catch(NumberFormatException e){Files.deleteIfExists(path);continue;}
                    long size=Files.size(path);
                    if(size!=expected || size>maxBytes-cachedBytes || entries.size()>=maxEntries){Files.deleteIfExists(path);continue;}
                    Entry entry=new Entry(match.group(1),match.group(3),path,size);entries.put(entry.key,entry);cachedBytes+=size;
                    history.putIfAbsent(entry.key,new Usage(minimumAccesses,Math.floorDiv(now,halfLifeNanos)));
                }
            }
            while(history.size()>historyEntries)history.remove(history.keySet().iterator().next());
            initialized=true;return true;
        }catch(IOException | java.nio.channels.OverlappingFileLockException e) {
            log.warn("Payload cache unavailable; reading directly from storage",e);
            entries.clear();cachedBytes=0;closeOwner();nextInitialization=now+60_000_000_000L;return false;
        }
    }

    private boolean remove(Entry entry) {
        if(entry.readers>0)return false;
        try{Files.deleteIfExists(entry.path);}catch(IOException e){log.warn("Could not reclaim payload cache file",e);return false;}
        if(entries.remove(entry.key,entry))cachedBytes-=entry.size;
        return true;
    }
    private void closeOwner(){try{if(ownerLock!=null)ownerLock.release();}catch(IOException ignored){}try{if(ownerChannel!=null)ownerChannel.close();}catch(IOException ignored){}ownerLock=null;ownerChannel=null;}
    private void releaseOwnerIfClosed(){if(closed&&fills.isEmpty()&&entries.values().stream().noneMatch(e->e.readers>0))closeOwner();}
    @Override public synchronized void close(){closed=true;releaseOwnerIfClosed();}
    synchronized long allocatedBytes(){return cachedBytes+reservedBytes;}
    synchronized int historySize(){return history.size();}
    private static String key(String identity,String checksum,long size){return HexFormat.of().formatHex(digest().digest((identity+":"+size+":"+Objects.toString(checksum,"")).getBytes(java.nio.charset.StandardCharsets.UTF_8)));}
    private static MessageDigest digest(){try{return MessageDigest.getInstance("SHA-256");}catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
}

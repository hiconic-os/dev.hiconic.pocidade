// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.processing;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/** Fixed-key aggregate work timings. Parallel/nested timings overlap; they are not wall-clock durations. */
final class OperationMetrics {
 private static final ThreadLocal<OperationMetrics> current=new ThreadLocal<>();
 private final Map<String,LongAdder> values=new ConcurrentHashMap<>();
 OperationMetrics(String saved){if(saved!=null)try{var map=(Map<?,?>)GitHubInventoryJson.read(saved);map.forEach((k,v)->{if(k instanceof String name&&v instanceof Number n)add(name,n.longValue());});}catch(Exception ignored){/* Legacy diagnostics do not block recovery. */}}
 void add(String key,long amount){if(values.size()>128&&!values.containsKey(key))return;values.computeIfAbsent(key,k->new LongAdder()).add(amount);}
 long successfulResponses(){long total=0;for(var e:values.entrySet())if(e.getKey().matches(".*\\.http\\.(200|201|204|206|304|404)"))total+=e.getValue().sum();return total;}
 static OperationMetrics current(){return current.get();}
 Binding bind(){return new Binding(this);}
 static final class Binding implements AutoCloseable{private final OperationMetrics previous;Binding(OperationMetrics value){previous=current.get();current.set(value);}public void close(){if(previous==null)current.remove();else current.set(previous);}}
 static void count(String key,long amount){var m=current.get();if(m!=null)m.add(key,amount);}
 String snapshot(){var snapshot=new TreeMap<String,Long>();values.forEach((k,v)->snapshot.put(k,v.sum()));try{return GitHubInventoryJson.write(snapshot);}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}}
}

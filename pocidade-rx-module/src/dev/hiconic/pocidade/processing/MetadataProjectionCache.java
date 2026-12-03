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
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import com.github.benmanes.caffeine.cache.*;

/** Content/policy-keyed materializations. Byte budget and admission replace scan-thrashing tiny LRU. */
final class MetadataProjectionCache {
 private static final long MAX_BYTES=64L*1024*1024;
 private final Cache<String,MetadataProjection.Projection> values=Caffeine.newBuilder().maximumWeight(MAX_BYTES)
     .weigher((String key,MetadataProjection.Projection value)->Math.max(1,value.bytes().length+1024)).build();
 private final ReentrantLock[] flights=new ReentrantLock[64];
 private final AtomicLong epoch=new AtomicLong();
 MetadataProjectionCache(){Arrays.setAll(flights,i->new ReentrantLock());}
 MetadataProjection.Projection materialize(String key,Supplier<MetadataProjection.Projection> build) {
  var cached=values.getIfPresent(key);if(cached!=null)return cached;
  var lock=flights[Math.floorMod(key.hashCode(),flights.length)];lock.lock();
  try {
   var existing=values.getIfPresent(key);if(existing!=null)return existing;
   long before=epoch.get();var value=build.get();if(value==null||value.bytes().length+1024>MAX_BYTES)return value;
   values.put(key,value);if(epoch.get()!=before)values.asMap().remove(key,value);return value;
  }finally{lock.unlock();}
 }
 void clear(){epoch.incrementAndGet();values.invalidateAll();}
}

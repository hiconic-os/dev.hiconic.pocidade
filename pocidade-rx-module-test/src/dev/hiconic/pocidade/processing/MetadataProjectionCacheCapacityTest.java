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
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.concurrent.atomic.AtomicInteger;
import dev.hiconic.pocidade.model.api.InventoryPart;
public class MetadataProjectionCacheCapacityTest {
 @Test public void hundredsOfSmallDocumentsSurviveRepeatedTraversal(){
  var cache=new MetadataProjectionCache();var builds=new AtomicInteger();
  for(int run=0;run<3;run++)for(int i=0;i<400;i++){String key="metadata-"+i;cache.materialize(key,()->{builds.incrementAndGet();return new MetadataProjection.Projection(new byte[2048],InventoryPart.T.create(),true);});}
  assertEquals("An ordinary dependency walk must not thrash a tiny entry limit",400,builds.get());cache.clear();cache.materialize("metadata-0",()->{builds.incrementAndGet();return new MetadataProjection.Projection(new byte[2048],InventoryPart.T.create(),true);});assertEquals(401,builds.get());
 }
}

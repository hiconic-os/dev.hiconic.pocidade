// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.processing;
import java.util.concurrent.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class OperationMetricsTest {
 @Test public void aggregatesExplicitWorkerBindingsAndRestoresWithoutLeaking()throws Exception{
  var m=new OperationMetrics("{\"previous\":7}");try(var pool=Executors.newFixedThreadPool(2)){var tasks=new java.util.ArrayList<Future<?>>();for(int i=0;i<20;i++)tasks.add(pool.submit(()->{try(var binding=m.bind();var trace=ResolutionTrace.phase("work",null,null)){OperationMetrics.count("bytes",3);}assertNull(OperationMetrics.current());}));for(var f:tasks)f.get();}
  var values=(java.util.Map<?,?>)GitHubInventoryJson.read(m.snapshot());assertEquals(20,((Number)values.get("work.count")).intValue());assertEquals(60,((Number)values.get("bytes")).intValue());assertEquals(7,((Number)values.get("previous")).intValue());assertNull(OperationMetrics.current());
 }
}

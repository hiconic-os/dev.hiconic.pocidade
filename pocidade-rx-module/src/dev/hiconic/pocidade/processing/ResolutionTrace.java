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

import java.io.IOException;
import java.net.http.*;
import jdk.jfr.*;
import org.hibernate.stat.Statistics;

/** Optional JFR diagnostics. Records relative Maven paths, never credentials, headers or payloads.
 * SQL counters are process-wide deltas; nested/parallel spans must not be added together.
 */
public final class ResolutionTrace implements AutoCloseable {
    @Name("pocidade.ResolutionPhase") @Label("Pocidade resolution phase") @Category("Pocidade") @StackTrace(false)
    static final class Phase extends Event {
        @Label("Phase") String phase;
        @Label("Repository") String repository;
        @Label("Relative path") String path;
        @Label("HTTP status") int status;
        @Label("Process SQL statement delta") long sqlStatements=-1;
        @Label("Process entity load delta") long entityLoads=-1;
    }
    private static final Phase probe=new Phase();
    private static final ResolutionTrace disabled=new ResolutionTrace(null,null);
    private static SqlSource sqlSource;
    public static synchronized void registerSqlStatistics(Statistics statistics){if(sqlSource==null)sqlSource=new SqlSource(statistics);}
    private static final class SqlSource {
        final Statistics statistics;int active;boolean originallyEnabled;
        SqlSource(Statistics statistics){this.statistics=statistics;}
        synchronized long[] acquire(){if(active++==0){originallyEnabled=statistics.isStatisticsEnabled();statistics.setStatisticsEnabled(true);}return new long[]{statistics.getPrepareStatementCount(),statistics.getEntityLoadCount()};}
        synchronized void release(Phase phase,long[] before){phase.sqlStatements=statistics.getPrepareStatementCount()-before[0];phase.entityLoads=statistics.getEntityLoadCount()-before[1];if(--active==0)statistics.setStatisticsEnabled(originallyEnabled);}
    }
    private final Phase event;private final SqlSource source;private final long[] sqlBefore;
    private OperationMetrics metrics;private String metricPhase;private long started;
    private ResolutionTrace(Phase event,SqlSource source){this.event=event;this.source=source;this.sqlBefore=source==null?null:source.acquire();if(event!=null)event.begin();}
    public static ResolutionTrace phase(String phase,String repository,String path){
        var metrics=OperationMetrics.current();
        if(!probe.isEnabled()){if(metrics==null)return disabled;var trace=new ResolutionTrace(null,null);trace.metrics=metrics;trace.metricPhase=phase;trace.started=System.nanoTime();return trace;}
        var event=new Phase();event.phase=phase;event.repository=repository;event.path=path;
        SqlSource source=null;if(phase.equals("resolve"))synchronized(ResolutionTrace.class){source=sqlSource;}
        var trace=new ResolutionTrace(event,source);trace.metrics=metrics;trace.metricPhase=phase;trace.started=System.nanoTime();return trace;
    }
    @Override public void close(){if(metrics!=null){metrics.add(metricPhase+".count",1);metrics.add(metricPhase+".nanos",System.nanoTime()-started);}if(event==null)return;event.end();if(source!=null)source.release(event,sqlBefore);event.commit();}
    static <T>HttpResponse<T> send(HttpClient client,HttpRequest request,HttpResponse.BodyHandler<T> handler,String phase,String repository,String path)throws IOException,InterruptedException{
        try(var trace=phase(phase,repository,path)){var result=client.send(request,handler);if(trace.event!=null)trace.event.status=result.statusCode();OperationMetrics.count(phase+".http."+result.statusCode(),1);if(result.headers().firstValue("Retry-After").isPresent())OperationMetrics.count("http.retryAfter",1);return result;}
    }
}

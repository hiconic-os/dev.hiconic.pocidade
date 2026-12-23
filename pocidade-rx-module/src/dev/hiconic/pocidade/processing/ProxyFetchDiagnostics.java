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
import com.braintribe.logging.Logger;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import com.braintribe.gm.model.reason.essential.InternalError;
import dev.hiconic.pocidade.model.Repository;
import dev.hiconic.pocidade.model.reason.ProxyFetchFailed;

/** Correlates unexpected failures without disclosing arbitrary exception messages or upstream secrets. */
final class ProxyFetchDiagnostics {
    private static final Logger log=Logger.getLogger(ProxyFetchDiagnostics.class);

    static UnsatisfiedMaybeTunneling failure(Repository repository,String path,String phase,Exception error) {
        String reference=UUID.randomUUID().toString();
        log.error("Proxy processing failed while "+phase+" (tracebackId="+reference+")",sanitized(error));
        var reason=ProxyFetchFailed.T.create();
        reason.setRepositoryName(repository.getName());reason.setPath(path);
        reason.setText("Proxy processing failed while "+phase+". Diagnostic reference: "+reference);
        var cause=InternalError.T.create();cause.setTracebackId(reference);
        cause.setText(error.getClass().getSimpleName()+" while "+phase+"; consult the server log using the diagnostic reference");
        reason.getReasons().add(cause);
        return new UnsatisfiedMaybeTunneling(reason.asMaybe());
    }

    // Exception messages can contain signed S3 URLs, credentials, response bodies or SQL values.
    // Preserve original exception identities, frame locations and cause/suppressed structure instead.
    static Throwable sanitized(Throwable error) {
        return sanitized(error,Collections.newSetFromMap(new IdentityHashMap<>()),0);
    }
    private static Throwable sanitized(Throwable error,Set<Throwable> visited,int depth) {
        if(error==null)return null;
        if(depth>=16||visited.size()>=128||!visited.add(error))return new RuntimeException("Further exception causes omitted");
        var safe=new RuntimeException(error.getClass().getName()+" (message omitted)");
        var frames=error.getStackTrace();safe.setStackTrace(Arrays.copyOf(frames,Math.min(frames.length,128)));
        if(error.getCause()!=null)safe.initCause(sanitized(error.getCause(),visited,depth+1));
        var suppressed=error.getSuppressed();
        for(int i=0;i<Math.min(suppressed.length,8);i++)safe.addSuppressed(sanitized(suppressed[i],visited,depth+1));
        return safe;
    }
}

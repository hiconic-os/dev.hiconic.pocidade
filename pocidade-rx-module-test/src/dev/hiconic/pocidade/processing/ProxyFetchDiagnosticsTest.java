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
import org.junit.Test;
import static org.junit.Assert.*;
import dev.hiconic.pocidade.model.Repository;

public class ProxyFetchDiagnosticsTest {
    @Test public void preservesLocationsAndCauseTypesWithoutLeakingMessages() {
        var root=new IOException("https://user:password@example.test/?X-Amz-Signature=secret");
        root.setStackTrace(new StackTraceElement[]{new StackTraceElement("Storage","store","Storage.java",42)});
        var outer=new IllegalStateException("Authorization: Bearer secret",root);
        outer.addSuppressed(new IOException("SQL INSERT password='secret'"));
        var safe=ProxyFetchDiagnostics.sanitized(outer);
        var text=new StringWriter();safe.printStackTrace(new PrintWriter(text));String output=text.toString();
        assertTrue(output.contains("java.lang.IllegalStateException"));
        assertTrue(output.contains("java.io.IOException"));assertTrue(output.contains("Storage.java:42"));
        assertTrue(output.contains("Suppressed"));
        for(String forbidden:new String[]{"password","secret","Authorization","example.test","SQL INSERT"})assertFalse(output,output.contains(forbidden));
    }
    @Test public void boundsCyclicCauses() {
        var first=new IOException("first");var second=new IOException("second",first);first.initCause(second);
        var safe=ProxyFetchDiagnostics.sanitized(first);
        assertTrue(safe.getCause().getCause().getMessage().contains("omitted"));
    }
    @Test public void exposesThePhaseAndCorrelatedReferenceInsteadOfACredentialGuess() {
        var repository=Repository.T.create();repository.setName("central");
        var failure=ProxyFetchDiagnostics.failure(repository,"a/b/1/b-1.pom","committing repository transaction",new NullPointerException("secret"));
        var reason=failure.getMaybe().whyUnsatisfied();
        assertTrue(reason.getText().contains("committing repository transaction"));
        assertFalse(reason.stringify().contains("secret"));
        assertFalse(reason.getText().contains("credentials"));
        assertEquals(1,reason.getReasons().size());
        var cause=(com.braintribe.gm.model.reason.essential.InternalError)reason.getReasons().get(0);
        assertNotNull(cause.getTracebackId());assertTrue(cause.getText().contains("tracebackId="+cause.getTracebackId()));
    }
}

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
import org.junit.Test;
import static org.junit.Assert.*;
import dev.hiconic.pocidade.model.*;
import org.apache.http.*;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.conn.ClientConnectionManager;
import org.apache.http.params.*;
import org.apache.http.protocol.HttpContext;
import org.apache.http.impl.client.CloseableHttpClient;
public class UpstreamSyncReflectionTest {
 private static class TrackingClient extends CloseableHttpClient{boolean closed;@Override public void close(){closed=true;}@Override protected CloseableHttpResponse doExecute(HttpHost h,HttpRequest r,HttpContext c){throw new AssertionError("Unexpected network access");}@Override public HttpParams getParams(){return new BasicHttpParams();}@Override public ClientConnectionManager getConnectionManager(){return null;}}
 @Test public void reusesTransportAndClosesItWhenCredentialsOrUpstreamChange()throws Exception{
  var created=new ArrayList<TrackingClient>();var reflection=new UpstreamSyncReflection(null){@Override CloseableHttpClient createGithubClient(String authorization){var c=new TrackingClient();created.add(c);return c;}};var repo=Repository.T.create();repo.setName("github");var nature=ProxyNature.T.create();nature.setUpstreamUrl("https://maven.pkg.github.com/example/project/");repo.setNature(nature);
  var first=reflection.githubClient(repo,"token-a");assertSame(first,reflection.githubClient(repo,"token-a"));assertEquals(1,created.size());assertFalse(created.get(0).closed);var second=reflection.githubClient(repo,"token-b");assertNotSame(first,second);assertTrue(created.get(0).closed);nature.setUpstreamUrl("https://maven.pkg.github.com/example/other/");var third=reflection.githubClient(repo,"token-b");assertNotSame(second,third);assertTrue(created.get(1).closed);reflection.close();assertTrue(created.get(2).closed);reflection.close();assertThrows(IllegalStateException.class,()->reflection.githubClient(repo,"token-b"));
 }
 @Test public void excludesAllKnownHashPartsButRetainsRealSignatures(){var files=new UpstreamSyncReflection.Files(List.of("a.jar","a.jar.md5","a.jar.sha1","a.jar.sha256","a.jar.SHA512","a.jar.asc"),true,Map.of("a.jar.sha256","a".repeat(64),"a.jar.sha256.md5","b".repeat(32)));assertEquals(List.of("a.jar","a.jar.asc"),files.paths());assertEquals(Map.of("a.jar.sha256","a".repeat(64)),files.checksums());assertTrue(files.complete());}
}

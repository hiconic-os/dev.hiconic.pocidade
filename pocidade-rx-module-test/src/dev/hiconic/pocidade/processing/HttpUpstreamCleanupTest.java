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
import java.util.*;
import java.util.concurrent.atomic.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.zip.*;
import dev.hiconic.pocidade.model.*;
import com.braintribe.devrock.mc.core.repository.index.*;
public class HttpUpstreamCleanupTest {
 private static final byte[] EMPTY=new byte[0];
 private static byte[] bytes(String value){return value.getBytes(StandardCharsets.UTF_8);}
 private static String text(byte[] value){return new String(value,StandardCharsets.UTF_8);}
 private Repository repository(boolean github){var r=Repository.T.create();r.setName("test");var p=ProxyNature.T.create();p.setUpstreamUrl("https://maven.example/repo/");p.setUpstreamAccess(MavenUpstreamAccess.T.create());if(github){p.setUpstreamUrl("https://maven.pkg.github.com/owner/repo");var g=GitHubUpstreamAccess.T.create();g.setOwner("owner");g.setRepository("repo");p.setUpstreamAccess(g);}else{var source=ArtifactIndexChangeSource.T.create();source.setIndexPath("index.gz");source.setCompleteInventory(true);p.setChangeSource(source);}r.setNature(p);return r;}
 private final class Control implements UpstreamCleanupBackend.Control {
  final GitHubSyncInventory.Pages pages=GitHubSyncInventory.memoryPages();public void check(){}public boolean stopping(){return false;}public void progress(RepositorySyncPhase p,int c,int t,String a){}public GitHubSyncInventory.Pages pages(){return pages;}
 }
 private byte[] index(String source)throws Exception{var b=new ByteArrayOutputStream();try(var gzip=new GZIPOutputStream(b)){gzip.write(bytes(source));}return b.toByteArray();}
 private ArtifactIndex index(byte[] gzip)throws Exception{try(var in=new GZIPInputStream(new ByteArrayInputStream(gzip))){return ArtifactIndex.read(in,true);}}
 @Test public void genericDeletionAndGroupedMetadataRepairUseConditionalWritesAndDurableCheckpoints()throws Exception{
  var values=new HashMap<String,byte[]>();values.put("/repo/index.gz",index("2 test:lib#1.2 U\n1 test:lib#1.1 U\n0 test:lib#1.0 U\n"));values.put("/repo/test/lib/maven-metadata.xml",bytes("<metadata><extension>keep</extension><versioning><versions><version>1.0</version><version>1.1</version><version>1.2</version></versions></versioning></metadata>"));var metadataWrites=new AtomicInteger();var deletes=new AtomicInteger();var failIndexChecksum=new AtomicBoolean(true);
  HttpUpstreamCleanup.Transport transport=(uri,method,headers,body)->{String path=uri.getPath();if(method.equals("GET"))return new HttpUpstreamCleanup.Response(values.containsKey(path)?200:404,values.getOrDefault(path,EMPTY),"\"v1\"");if(method.equals("DELETE")){deletes.incrementAndGet();assertTrue(path.endsWith("/1.0/")||path.endsWith("/1.1/"));return new HttpUpstreamCleanup.Response(204,EMPTY,null);}if(path.endsWith("maven-metadata.xml")){assertEquals("\"v1\"",headers.get("If-Match"));metadataWrites.incrementAndGet();}if(path.equals("/repo/index.gz"))assertEquals("\"v1\"",headers.get("If-Match"));if(path.equals("/repo/index.gz.sha256")&&failIndexChecksum.getAndSet(false))return new HttpUpstreamCleanup.Response(503,EMPTY,null);values.put(path,body);return new HttpUpstreamCleanup.Response(201,EMPTY,null);};
  var control=new Control();try(var backend=new HttpUpstreamCleanup(repository(false),null,URI.create("https://api.example/"),transport,"Basic test")){var all=backend.inventory(control);var deleted=new ArrayList<UpstreamCleanupBackend.Version>();for(var version:all)if(!version.coordinate().endsWith("#1.2")){backend.prepare(version);deleted.add(version);backend.delete(List.of(version),"id",null,key->{},control);}assertEquals(2,deletes.get());assertThrows(Exception.class,()->backend.repair(deleted,control));assertEquals(1,metadataWrites.get());backend.repair(deleted,control);assertEquals("Metadata already repaired must not be rewritten",1,metadataWrites.get());assertEquals(List.of("1.2"),UpstreamMetadata.versions(values.get("/repo/test/lib/maven-metadata.xml")));assertTrue(text(values.get("/repo/test/lib/maven-metadata.xml")).contains("<extension>keep</extension>"));var finalIndex=index(values.get("/repo/index.gz"));assertEquals(ArtifactIndexOperation.DELETED,finalIndex.get("test:lib#1.0").getLastOperation());assertEquals(ArtifactIndexOperation.DELETED,finalIndex.get("test:lib#1.1").getLastOperation());assertNotEquals(ArtifactIndexOperation.DELETED,finalIndex.get("test:lib#1.2").getLastOperation());assertEquals("done",control.pages().load("index-publication"));}
 }
 @Test public void genericMetadataWithoutStrongEtagStopsBeforeDestructiveCall()throws Exception{var calls=new ArrayList<String>();try(var backend=new HttpUpstreamCleanup(repository(false),null,URI.create("https://api.example/"),(uri,method,headers,body)->{calls.add(method);return new HttpUpstreamCleanup.Response(200,bytes("<metadata/>"),"W/\"weak\"");},"test")){assertThrows(Exception.class,()->backend.prepare(new UpstreamCleanupBackend.Version("test:lib#1.0","id","0",0,0)));assertEquals(List.of("GET"),calls);}}
 @Test public void unsupportedMavenDirectoryDeleteDoesNotGuessOtherMutatingEndpoints()throws Exception{var calls=new ArrayList<String>();byte[] index=index("0 test:lib#1.0 U\n");try(var backend=new HttpUpstreamCleanup(repository(false),null,URI.create("https://api.example/"),(uri,method,headers,body)->{calls.add(method+" "+uri.getPath());return new HttpUpstreamCleanup.Response(method.equals("GET")?200:405,method.equals("GET")?index:EMPTY,"\"v\"");},"test")){assertThrows(Exception.class,()->backend.delete(List.of(new UpstreamCleanupBackend.Version("test:lib#1.0","id","0",0,0)),"id",null,key->{},new Control()));assertEquals(List.of("GET /repo/index.gz","DELETE /repo/test/lib/1.0/"),calls);}}
 @Test public void githubDeletesOnlyFrozenNumericIdentityAndLeavesSyntheticMetadataAlone()throws Exception{var calls=new ArrayList<String>();String row="{\"id\":123,\"name\":\"1.0\",\"updated_at\":\"u\",\"created_at\":\"c\"}";try(var backend=new HttpUpstreamCleanup(repository(true),null,URI.create("https://api.example/"),(uri,method,headers,body)->{calls.add(method+" "+uri.getPath());return new HttpUpstreamCleanup.Response(method.equals("DELETE")?204:200,bytes(row),null);},"test")){var v=new UpstreamCleanupBackend.Version("test:lib#1.0","test.lib|123","u|c",0,0);assertEquals(Set.of(v.coordinate()),backend.delete(List.of(v),"id",null,key->{},new Control()));assertEquals(List.of("GET /orgs/owner/packages/maven/test.lib/versions/123","DELETE /orgs/owner/packages/maven/test.lib/versions/123"),calls);}}
 @Test public void githubChangedIdentityCannotBeDeleted()throws Exception{var deletes=new AtomicInteger();try(var backend=new HttpUpstreamCleanup(repository(true),null,URI.create("https://api.example/"),(uri,method,headers,body)->{if(method.equals("DELETE"))deletes.incrementAndGet();return new HttpUpstreamCleanup.Response(200,bytes("{\"id\":124,\"name\":\"1.0\",\"updated_at\":\"u\",\"created_at\":\"c\"}"),null);},"test")){assertThrows(Exception.class,()->backend.delete(List.of(new UpstreamCleanupBackend.Version("test:lib#1.0","test.lib|123","u|c",0,0)),"id",null,key->{},new Control()));assertEquals(0,deletes.get());}}
 @Test public void githubForbiddenIsNotTreatedAsAlreadyDeleted()throws Exception{try(var backend=new HttpUpstreamCleanup(repository(true),null,URI.create("https://api.example/"),(uri,method,headers,body)->new HttpUpstreamCleanup.Response(403,EMPTY,null),"test")){assertThrows(Exception.class,()->backend.delete(List.of(new UpstreamCleanupBackend.Version("test:lib#1.0","test.lib|123","u|c",0,0)),"id",null,key->{},new Control()));}}
 @Test public void republishedMavenCoordinateIsNotRemovedDuringMetadataRepair()throws Exception{byte[] current=index("1 test:lib#1.0 U\n");var mutations=new AtomicInteger();try(var backend=new HttpUpstreamCleanup(repository(false),null,URI.create("https://api.example/"),(uri,method,headers,body)->{if(!method.equals("GET"))mutations.incrementAndGet();return new HttpUpstreamCleanup.Response(200,current,"\"v\"");},"test")){backend.repair(List.of(new UpstreamCleanupBackend.Version("test:lib#1.0","id","0",0,0)),new Control());assertEquals(0,mutations.get());}}
}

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
import java.nio.file.*;import org.junit.Test;import static org.junit.Assert.*;
public class MavenPathTest {
 @Test public void preservesReleaseSnapshotAndLiteralAddresses(){var release=MavenPath.parse("dev/test/library/1.0/library-1.0-sources.jar");assertEquals("dev.test",release.group());assertEquals("sources",release.classifier());assertEquals("jar",release.type());assertEquals("dev/test/library/1.0/library-1.0-sources.jar",release.path());var snapshot=MavenPath.parse("dev/test/library/1.0-SNAPSHOT/library-1.0-20261117.070000-2.jar");assertEquals("1.0-20261117.070000-2",snapshot.resolved());assertEquals("",snapshot.classifier());assertNull(MavenPath.parse("dev/test/library/1.0/LICENSE.txt").classifier());}
 @Test public void metadataXmlDefinesItsActualScopeAndExternalEntitiesAreRejected()throws Exception{Path file=Files.createTempFile("metadata-test-",".xml");try{Files.writeString(file,"<metadata><plugins/></metadata>");var group=MavenPath.parse("org/apache/maven/plugins/maven-metadata.xml").metadata(file,"org/apache/maven/plugins/maven-metadata.xml");assertEquals("org.apache.maven.plugins",group.group());assertNull(group.artifact());Files.writeString(file,"<metadata><groupId>dev.test</groupId><artifactId>library</artifactId></metadata>");assertEquals("dev.test",MavenPath.parse("dev/test/library/maven-metadata.xml").metadata(file,"dev/test/library/maven-metadata.xml").group());Files.writeString(file,"<!DOCTYPE metadata [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><metadata>&x;</metadata>");try{MavenPath.parse("dev/test/library/maven-metadata.xml").metadata(file,"dev/test/library/maven-metadata.xml");fail();}catch(org.xml.sax.SAXException expected){}}finally{Files.deleteIfExists(file);}}
 @Test public void githubFlattenedDottedArtifactIdentityUsesRequestedAddressOnlyForGithub()throws Exception{
  String path="tribefire/extension/jdbcdriver/informix-4.10/maven-metadata.xml";Path file=Files.createTempFile("github-metadata-",".xml");
  try{Files.writeString(file,"<metadata><groupId>tribefire.extension.jdbcdriver.informix-4</groupId><artifactId>10</artifactId><versioning><versions><version>3.0.6</version></versions></versioning></metadata>");var guess=MavenPath.parse(path);assertThrows(IllegalArgumentException.class,()->guess.metadata(file,path));var fixed=guess.metadata(file,path,true);assertEquals("tribefire.extension.jdbcdriver",fixed.group());assertEquals("informix-4.10",fixed.artifact());assertEquals(path,fixed.path());Files.writeString(file,"<metadata><groupId>other</groupId><artifactId>10</artifactId></metadata>");assertThrows(IllegalArgumentException.class,()->guess.metadata(file,path,true));}finally{Files.deleteIfExists(file);}
 }
}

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
import dev.hiconic.pocidade.model.api.*;
public class RepositoryPartAddressesTest {
 private ArtifactCoordinates scope(String artifact,String version){var scope=ArtifactCoordinates.T.create();scope.setGroupId("test.parts");scope.setArtifactId(artifact);scope.setVersion(version);return scope;}
 private NamedRepositoryPartAddress named(String artifact,String version,String file){var p=NamedRepositoryPartAddress.T.create();p.setArtifact(scope(artifact,version));p.setFileName(file);return p;}
 @Test public void conventionalAndSnapshotAddressing(){var p=ConventionalRepositoryPartAddress.T.create();p.setArtifact(scope("lib","1.0"));p.setClassifier("sources");p.setType("jar");assertEquals("test/parts/lib/1.0/lib-1.0-sources.jar",RepositoryPartAddresses.toPath(p));p.getArtifact().setVersion("1.1-SNAPSHOT");p.setResolvedVersion("1.1-20261119.123456-7");assertEquals("test/parts/lib/1.1-SNAPSHOT/lib-1.1-20261119.123456-7-sources.jar",RepositoryPartAddresses.toPath(p));}
 @Test public void namedFilesAndMetadataKeepTheirScope(){assertEquals("test/parts/lib/1.0/LICENSE.txt",RepositoryPartAddresses.toPath(named("lib","1.0","LICENSE.txt")));assertEquals("test/parts/lib/maven-metadata.xml",RepositoryPartAddresses.toPath(named("lib",null,"maven-metadata.xml")));assertEquals("test/parts/lib/1.1-SNAPSHOT/maven-metadata.xml",RepositoryPartAddresses.toPath(named("lib","1.1-SNAPSHOT","maven-metadata.xml")));assertEquals("test/parts/maven-metadata.xml",RepositoryPartAddresses.toPath(named(null,null,"maven-metadata.xml")));}
 @Test public void rejectsContradictoryOrUnsafeCoordinates(){assertThrows(IllegalArgumentException.class,()->RepositoryPartAddresses.toPath(named(null,"1.0","x")));assertThrows(IllegalArgumentException.class,()->RepositoryPartAddresses.toPath(named("lib","1.0","../secret")));assertThrows(IllegalArgumentException.class,()->RepositoryPartAddresses.toPath(named("lib","[1,2)","x")));var p=ConventionalRepositoryPartAddress.T.create();p.setArtifact(scope("lib",null));p.setType("jar");assertThrows(IllegalArgumentException.class,()->RepositoryPartAddresses.toPath(p));p.getArtifact().setVersion("1.0");p.setResolvedVersion("2.0");assertThrows(IllegalArgumentException.class,()->RepositoryPartAddresses.toPath(p));p.setResolvedVersion(null);p.getArtifact().setGroupId("test..parts");assertThrows(IllegalArgumentException.class,()->RepositoryPartAddresses.toPath(p));}
}

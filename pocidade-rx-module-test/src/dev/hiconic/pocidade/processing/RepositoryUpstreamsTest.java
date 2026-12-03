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
import dev.hiconic.pocidade.model.*;

public class RepositoryUpstreamsTest {
 private ProxyNature proxy(String url){var proxy=ProxyNature.T.create();proxy.setUpstreamUrl(url);return proxy;}
 @Test public void explicitMavenDisablesGithubExpertiseDespiteGithubUrl(){
  var nature=proxy("https://maven.pkg.github.com/owner/repo");nature.setUpstreamAccess(MavenUpstreamAccess.T.create());var repository=Repository.T.create();repository.setNature(nature);
  RepositoryUpstreams.validate(nature);assertFalse(UpstreamSyncReflection.github(repository));assertSame(nature.getUpstreamAccess(),RepositoryUpstreams.access(nature));
 }
 @Test public void legacyGithubGetsExplicitCapabilitiesWithoutDependingOnChangeFeed(){
  var nature=proxy("https://maven.pkg.github.com/owner/repo");var feed=ArtifactIndexChangeSource.T.create();nature.setChangeSource(feed);
  var access=(GitHubUpstreamAccess)RepositoryUpstreams.legacy(nature);assertEquals("owner",access.getOwner());assertEquals("repo",access.getRepository());assertSame(feed,nature.getChangeSource());
 }
 @Test public void githubApiTargetMustMatchMavenTarget(){
  var nature=proxy("https://maven.pkg.github.com/owner/repo");var access=GitHubUpstreamAccess.T.create();nature.setUpstreamAccess(access);access.setOwner("other");access.setRepository("repo");assertThrows(IllegalArgumentException.class,()->RepositoryUpstreams.validate(nature));
  access.setOwner("OWNER");RepositoryUpstreams.validate(nature);nature.setUpstreamUrl("https://elsewhere.example/owner/repo");assertThrows(IllegalArgumentException.class,()->RepositoryUpstreams.validate(nature));
 }
 @Test public void pocidadeCapabilitiesAreIndependentOfFeedSelection(){
  var nature=proxy("https://example.test/maven/library");var api=PocidadeUpstreamAccess.T.create();api.setEndpointUrl("https://example.test/services/web-rpc");api.setRepositoryName("library");nature.setUpstreamAccess(api);RepositoryUpstreams.validate(nature);assertNull(nature.getChangeSource());assertSame(api,RepositoryUpstreams.access(nature));
  api.setEndpointUrl("https://user:password@example.test/services/web-rpc");assertThrows(IllegalArgumentException.class,()->RepositoryUpstreams.validate(nature));
 }
 @Test public void legacyPocidadeMigratesApiAddressAndDerivedRepository(){
  var nature=proxy("https://example.test/maven/library/");var feed=PocidadeApiChangeSource.T.create();feed.setEndpointUrl("https://example.test/services/web-rpc");nature.setChangeSource(feed);var access=(PocidadeUpstreamAccess)RepositoryUpstreams.legacy(nature);assertEquals("library",access.getRepositoryName());assertEquals(feed.getEndpointUrl(),access.getEndpointUrl());
 }
 @Test public void conflictingPocidadeFeedIsRejected(){
  var nature=proxy("https://example.test/maven/library");var api=PocidadeUpstreamAccess.T.create();api.setEndpointUrl("https://example.test/api");api.setRepositoryName("library");nature.setUpstreamAccess(api);var feed=PocidadeApiChangeSource.T.create();feed.setEndpointUrl("https://other.test/api");nature.setChangeSource(feed);assertThrows(IllegalArgumentException.class,()->RepositoryUpstreams.validate(nature));
 }
}

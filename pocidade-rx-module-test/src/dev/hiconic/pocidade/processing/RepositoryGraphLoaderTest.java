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
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import hiconic.rx.db.module.api.DatabaseContract;
import hiconic.rx.hibernate.module.api.HibernateContract;
import hiconic.rx.hibernate.model.configuration.HibernatePersistenceConfiguration;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.resource.source.FileSystemSource;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import tribefire.extension.hibernate.graphfetching.HibernateSessionFetchQueryFactory;

public class RepositoryGraphLoaderTest extends AbstractRxTest {
 @Test public void hydratesPartMapsAndLocatorsInBulksWithoutPayloadReadsOrPendingWrites(){
  var access=resolveExportContract(AccessContract.class);var databases=resolveExportContract(DatabaseContract.class);var hibernate=resolveExportContract(HibernateContract.class);var domain=access.accessDomains().byId("pocidade");
  var factory=new HibernateSessionFetchQueryFactory(hibernate.persistence((HibernatePersistenceConfiguration)domain.access(),domain.configuredDataModel(),databases.dataSource("pocidade-db").get()).sessionFactory());var requests=new AtomicInteger();
  var graphs=new RepositoryGraphLoader(()->new com.braintribe.gm.graphfetching.api.query.FetchQueryFactory(){
   public com.braintribe.gm.graphfetching.api.query.FetchQuery createQuery(com.braintribe.model.generic.reflection.EntityType<?> type,String partition,com.braintribe.gm.graphfetching.api.query.FetchQueryOptions options){requests.incrementAndGet();return factory.createQuery(type,partition,options);}
   public boolean supportsSubTypeJoin(){return factory.supportsSubTypeJoin();}
  },()->domain.configuredDataModel().modelOracle());
  var s=access.systemSessionFactory().newSession("pocidade");var repo=s.create(Repository.T);repo.setName("graph-bulk-"+UUID.randomUUID());repo.setNature(s.create(NativeNature.T));repo.setFormat(PackageFormat.maven);var allow=s.create(RepositoryRule.T);allow.setEveryone(true);allow.setEffect(RuleEffect.allow);allow.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));repo.getRules().add(allow);
  var a=s.create(Artifact.T);a.setRepository(repo);a.setGroupId("dev.graph");a.setArtifactId("bulk");a.setVersion("1.0");a.setState(PublicationState.published);a.getReleaseMarkers().add("release");
  var source=s.create(FileSystemSource.T);source.setPath("/nonexistent-pocidade-graph-test-payload");
  for(int i=0;i<40;i++){var p=s.create(Part.T);p.setArtifact(a);p.setClassifier("c"+i);p.setType("jar");p.setResolvedVersion("1.0");p.setSize(3L);p.setSource(source);p.getChecksums().put("sha256","checksum-"+i);}
  var license=s.create(NamedPart.T);license.setRepository(repo);license.setGroupId("dev.graph");license.setArtifactId("bulk");license.setVersion("1.0");license.setFileName("LICENSE.txt");license.setSource(source);license.setSize(3L);
  var metadata=s.create(RepositoryMetadata.T);metadata.setRepository(repo);metadata.setGroupId("dev.graph");metadata.setArtifactId("bulk");metadata.setFileName("maven-metadata.xml");metadata.setSource(source);metadata.setSize(3L);s.commit();
  try(var memory=new RepositoryMemory(()->access.systemSessionFactory().newSession("pocidade"),()->graphs,dev.hiconic.pocidade.model.configuration.PocidadeConfiguration.T.create())){
   assertEquals(Set.of("release"),memory.artifact(repo,"dev.graph","bulk","1.0").artifacts().get(0).getReleaseMarkers());
   assertEquals(Set.of("release"),memory.versions(repo,"dev.graph","bulk").get(0).getReleaseMarkers());
   assertEquals(Set.of("release"),memory.artifact(repo,"dev.graph","bulk","1.0").artifacts().get(0).getReleaseMarkers());
  }
  requests.set(0); // Measure the following 40-part fetch independently from cache-regression queries.
  var read=access.systemSessionFactory().newSession("pocidade");List<Part> parts=read.query().entities(EntityQueryBuilder.from(Part.T).where().property("artifact.id").eq(a.getId()).done()).list();graphs.parts(read,parts);
  assertEquals(40,parts.size());assertTrue("Fetching should execute real bulk queries",requests.get()>0);assertTrue("Fetching must not scale to one query per part",requests.get()<20);
  for(var part:parts){assertEquals("checksum-"+part.getClassifier().substring(1),part.getChecksums().get("sha256"));assertEquals("/nonexistent-pocidade-graph-test-payload",((FileSystemSource)part.getSource()).getPath());assertEquals(repo.getName(),part.getArtifact().getRepository().getName());}
  assertFalse("Read-only fetching must not create pending writes",read.getTransaction().hasManipulations());
  var selector=s.create(ContentSelector.T);selector.setTypePattern("jar");allow.setSelector(selector);
  var composite=s.create(Repository.T);composite.setName("graph-composite-"+UUID.randomUUID());composite.setFormat(PackageFormat.maven);var nature=s.create(CompositeNature.T);composite.setNature(nature);var delegate=s.create(RepositoryDelegate.T);delegate.setRepository(repo);nature.getDelegates().add(delegate);var compositeAllow=s.create(RepositoryRule.T);compositeAllow.setEveryone(true);compositeAllow.setEffect(RuleEffect.allow);compositeAllow.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));composite.getRules().add(compositeAllow);s.commit();
  var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true);browser.setGraphLoader(graphs);var request=ListRepositoryPath.T.create();request.setRepositoryName(repo.getName());request.setPath("dev/graph/bulk/1.0/");var readScope=new ArtifactBrowser.Scope(read,repo.getName(),Set.of(),false,false,Map.of(),graphs);assertNull("Policy projection must be detached",readScope.owners.get(repo.getName()).session());readScope.scanPath("dev/graph/bulk/1.0",(artifact,files)->{for(var file:files){assertNull("Browse parts must be detached",file.session());assertNotNull("Detailed part checksums: "+file.entityType().getShortName(),file.getChecksums());}return true;});
  var inventory=(RepositoryInventory)browser.browse(request,Set.of());assertEquals(40,inventory.getEntries().stream().filter(e->e instanceof InventoryPart&&!(e instanceof InventoryChecksum)).count());
  request.setRepositoryName(composite.getName());request.setPath("dev/graph/");var folders=(RepositoryInventory)browser.browse(request,Set.of());assertEquals(List.of("bulk"),folders.getEntries().stream().map(InventoryEntry::getName).toList());browser.closeSync();
 }
}

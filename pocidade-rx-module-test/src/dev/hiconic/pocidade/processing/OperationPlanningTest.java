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
import static org.junit.Assert.*;
import org.junit.Test;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.ReentrantLock;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;
public class OperationPlanningTest extends AbstractRxTest {
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private final ReentrantLock lock=new ReentrantLock();
 private final class Fixture implements AutoCloseable {
  final Repository repo;final RepositorySyncJob job;final ArtifactBrowser browser;final String token=UUID.randomUUID().toString();
  Fixture(){var s=session();repo=s.create(Repository.T);repo.setName("planning-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);repo.setNature(s.create(NativeNature.T));var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(new HashSet<>(List.of(RepositoryAction.values())));repo.getRules().add(rule);job=s.create(RepositorySyncJob.T);job.setKey(UUID.randomUUID().toString());job.setRepositoryName(repo.getName());job.setStatus(RepositorySyncStatus.discovering);job.setLeaseOwner(token);job.setLeaseUntil(new Date(System.currentTimeMillis()+120000));s.commit();browser=new ArtifactBrowser(OperationPlanningTest.this::session,()->true,lock,()->platformContract.serviceProcessing().systemEvaluator());browser.setConfiguration(PocidadeConfiguration.T.create());}
  RepositoryDeletionService.Control control(boolean interrupt){return new RepositoryDeletionService.Control(){public void check(){}public void progress(RepositorySyncPhase phase,int done,int total,String coordinate)throws InterruptedException{if(interrupt&&done>=250)throw new InterruptedException("Pause after durable batch");}};}
  OperationPlanStore store(boolean interrupt){return new OperationPlanStore(OperationPlanningTest.this::session,lock,job.getKey(),token,control(interrupt));}
  String snapshot(String source){return browser.rules().capture(null,source,null,repo.getName(),Set.of()).payload();}
  public void close(){browser.closeSync();}
 }
 @Test public void partialSelectionResumesAtCommittedCoordinateWithoutDuplicates()throws Exception{try(var f=new Fixture()){var store=f.store(false);var values=new ArrayList<UpstreamCleanupBackend.Version>();for(int i=0;i<701;i++)values.add(new UpstreamCleanupBackend.Version("test.plan:library#1.0."+i,null,null,0,0));store.append(values);store.freeze(values.size(),"frozen",true);String snapshot=f.snapshot("groupId is \"test.plan\"");var interrupted=f.store(true);var rule=new OperationRuleSelection(snapshot,f.browser.rules(),interrupted,f.repo.getName(),Set.of(),f.control(true));assertThrows(InterruptedException.class,()->interrupted.families(null,rows->{var chosen=rule.family(rows);interrupted.select(rows,chosen.selected()::contains,(s,j,source,item)->{});}));assertNotNull(store.cursor());assertEquals(250,store.job(session()).getTotalArtifacts());var resumed=new OperationRuleSelection(snapshot,f.browser.rules(),store,f.repo.getName(),Set.of(),f.control(false));store.families(store.cursor(),rows->{var chosen=resumed.family(rows);store.select(rows,chosen.selected()::contains,(s,j,source,item)->{});});assertEquals(701,store.job(session()).getTotalArtifacts());var rows=session().query().entities(EntityQueryBuilder.from(RepositorySyncItem.T).where().property("jobKey").eq(f.job.getKey()).done()).<RepositorySyncItem>list();assertEquals(701,rows.size());assertEquals(701,rows.stream().map(RepositorySyncItem::getCoordinate).distinct().count());}}
 @Test public void latestIsEvaluatedAcrossAllVersionsOfEachFamily()throws Exception{try(var f=new Fixture()){var store=f.store(false);store.append(List.of(new UpstreamCleanupBackend.Version("test.plan:library#1.0.1",null,null,0,0),new UpstreamCleanupBackend.Version("test.plan:library#1.0.2",null,null,0,0),new UpstreamCleanupBackend.Version("test.plan:other#1.0.9",null,null,0,0)));store.freeze(3,"frozen",true);var rule=new OperationRuleSelection(f.snapshot("version in \"[1.0.0,1.0.2)\" and latest(\"#.#~\")"),f.browser.rules(),store,f.repo.getName(),Set.of(),f.control(false));var selected=new HashSet<String>();store.families(null,rows->rule.family(rows).selected().forEach(id->selected.add(id.coordinate())));assertTrue(selected.isEmpty());}}
 @Test public void moreThan256ViewCandidatesArePreparedInCheckpointedChunks()throws Exception{try(var f=new Fixture()){var store=f.store(false);var values=new ArrayList<UpstreamCleanupBackend.Version>();for(int i=0;i<270;i++)values.add(new UpstreamCleanupBackend.Version("test.plan:missing-view#1.0."+i,null,null,0,0));store.append(values);store.freeze(values.size(),"frozen",true);var rule=new OperationRuleSelection(f.snapshot("requiredByViews(artifactId matches \"*-view\")"),f.browser.rules(),store,f.repo.getName(),Set.of(),f.control(false));store.families(null,rows->assertTrue(rule.family(rows).selected().isEmpty()));long chunks=session().query().entities(EntityQueryBuilder.from(RepositorySyncInventoryPage.T).where().property("jobKey").eq(f.job.getKey()).done()).list().size();assertTrue(chunks>=6);}}
 @Test public void pausedDiscoveryKeepsItsFrozenInventory()throws Exception{try(var f=new Fixture()){var store=f.store(false);store.append(List.of(new UpstreamCleanupBackend.Version("test.plan:library#1.0",null,null,0,0)));store.freeze(1,"frozen",true);var s=session();RepositorySyncJob j=s.query().entities(EntityQueryBuilder.from(RepositorySyncJob.T).where().property("key").eq(f.job.getKey()).done()).first();j.setStatus(RepositorySyncStatus.paused);j.setLeaseOwner(null);j.setLeaseUntil(null);s.commit();new OperationWorkReclaimer(OperationPlanningTest.this::session,lock).tick();assertEquals(1,session().query().entities(EntityQueryBuilder.from(RepositoryPlanningEntry.T).where().property("jobKey").eq(f.job.getKey()).done()).list().size());}}
}

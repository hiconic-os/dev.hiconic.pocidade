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

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.locks.Lock;
import java.util.function.Supplier;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.security.reason.Forbidden;
import com.braintribe.model.generic.manipulation.DeleteMode;
import com.braintribe.model.generic.reflection.ConfigurableCloningContext;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.reason.UpstreamCleanupFailed;

/** Durable remote cleanup; no HTTP call is made while holding a persistence transaction/lock. */
final class UpstreamDeletionService {
    private final Supplier<PersistenceGmSession> sessions;
    private final Lock mutation;
    private final ArtifactBrowser browser;
    private UpstreamCleanupBackend.Factory backends;

    UpstreamDeletionService(Supplier<PersistenceGmSession> sessions, Lock mutation, ArtifactBrowser browser,
            UpstreamSyncReflection reflection) {
        this.sessions=sessions; this.mutation=mutation; this.browser=browser;
        backends=(repo,auth)->RepositoryUpstreams.access(RepositoryNatures.proxy(repo)) instanceof PocidadeUpstreamAccess
                ? new PocidadeUpstreamCleanup(repo,auth) : new HttpUpstreamCleanup(repo,auth,reflection);
    }
    void setBackends(UpstreamCleanupBackend.Factory value) { backends=Objects.requireNonNull(value); }
    static boolean upstream(RepositorySyncJob job) { return Boolean.TRUE.equals(job.getUpstreamDeletion()); }
    private static void require(boolean value,String message) { if(!value)throw new IllegalArgumentException(message); }
    private RepositorySyncJob owned(PersistenceGmSession s,String key,String token) {
        RepositorySyncJob job=s.query().entities(EntityQueryBuilder.from(RepositorySyncJob.T).where().property("key").eq(key).done()).first();
        require(job!=null&&token.equals(job.getLeaseOwner())&&job.getLeaseUntil()!=null&&job.getLeaseUntil().after(new Date()),"Upstream cleanup lease expired or changed");
        return job;
    }
    private Repository repository(String name) {
        Repository repo=sessions.get().query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(name).done()).first();
        require(repo!=null&&RepositoryNatures.proxy(repo)!=null,"Upstream cleanup requires a proxy repository");
        return repo;
    }
    void validate(String name,Set<String> roles) {
        Repository repo=repository(name); authorize(repo,roles,null); authorization(name);
    }
    private String authorization(String name) {
        UpstreamAdministrationAuthentication secret=sessions.get().query().entities(EntityQueryBuilder.from(UpstreamAdministrationAuthentication.T).where().property("repositoryName").eq(name).done()).first();
        require(secret!=null&&secret.getUsername()!=null&&secret.getPassword()!=null,"Configure separate upstream administration credentials first");
        return "Basic "+Base64.getEncoder().encodeToString((secret.getUsername()+":"+secret.getPassword()).getBytes(StandardCharsets.UTF_8));
    }
    private void authorize(Repository repo,Set<String> roles,String coordinate) {
        var scope=new ArtifactBrowser.Scope(sessions.get(),repo.getName(),roles,browser.unrestricted(),true);
        var address=coordinate==null?new RepositoryPolicies.Address(null,null,null,null,null):address(coordinate);
        // Management admission precedes discovery. Content-scoped deleteUpstream is checked for every selected version.
        if(!scope.unrestricted&&(!RepositoryPolicies.decide(scope.global,repo.getRules(),roles,RepositoryAction.manage,address).allowed()
                ||coordinate!=null&&!RepositoryPolicies.decide(scope.global,repo.getRules(),roles,RepositoryAction.deleteUpstream,address).allowed()))
            throw new UnsatisfiedMaybeTunneling(Reasons.build(Forbidden.T).text("Upstream deletion is not permitted"+(coordinate==null?"":" for "+coordinate)).toMaybe());
    }
    private static RepositoryPolicies.Address address(String coordinate) {
        var id=com.braintribe.model.artifact.essential.VersionedArtifactIdentification.parse(coordinate);
        return new RepositoryPolicies.Address(id.getGroupId(),id.getArtifactId(),id.getVersion(),null,null);
    }
    private List<RepositorySyncItem> rows(String key,boolean completed,int limit) {
        return sessions.get().query().entities(EntityQueryBuilder.from(RepositorySyncItem.T).where().conjunction().property("jobKey").eq(key).property("completed").eq(completed).close().orderBy("coordinate").paging(limit,0).done()).list();
    }
    private List<RepositorySyncItem> interruptedRows(String key,int limit){return sessions.get().query().entities(EntityQueryBuilder.from(RepositorySyncItem.T).where().conjunction().property("jobKey").eq(key).property("completed").eq(false).property("remoteDeletionKey").ne(null).close().orderBy("coordinate").paging(limit,0).done()).list();}
    private List<RepositorySyncItem> allCompletedRows(String key){var result=new ArrayList<RepositorySyncItem>();String after=null;while(true){var q=EntityQueryBuilder.from(RepositorySyncItem.T).where().conjunction().property("jobKey").eq(key).property("completed").eq(true);if(after!=null)q.property("coordinate").gt(after);List<RepositorySyncItem> batch=sessions.get().query().entities(q.close().orderBy("coordinate").paging(250,0).done()).list();if(batch.isEmpty())return result;result.addAll(batch);after=batch.get(batch.size()-1).getCoordinate();}}
    private static UpstreamCleanupBackend.Version version(RepositorySyncItem row) {
        return new UpstreamCleanupBackend.Version(row.getCoordinate(),row.getUpstreamVersionId(),row.getDeletionRevision(),Objects.requireNonNullElse(row.getPlannedParts(),0L),Objects.requireNonNullElse(row.getPlannedBytes(),0L));
    }
    void run(String key,String token,RepositoryDeletionService.Control outer) throws Exception {
        RepositorySyncJob initial=owned(sessions.get(),key,token);
        Repository repo=repository(initial.getRepositoryName());
        Repository copy=repo.clone(ConfigurableCloningContext.build().withCanResolveAbsentPropertyTest((p,e,a)->true).done());
        UpstreamCleanupBackend.Control control=new UpstreamCleanupBackend.Control() {
            private final GitHubSyncInventory.Pages pages=new GitHubSyncInventory.Pages(){
                public String load(String pageKey){mutation.lock();try{var s=sessions.get();owned(s,key,token);RepositorySyncInventoryPage page=s.query().entities(EntityQueryBuilder.from(RepositorySyncInventoryPage.T).where().conjunction().property("jobKey").eq(key).property("pageKey").eq("cleanup:"+pageKey).close().done()).first();return page==null?null:page.getPayload();}finally{mutation.unlock();}}
                public void save(String pageKey,String payload){mutation.lock();try{var s=sessions.get();owned(s,key,token);RepositorySyncInventoryPage page=s.query().entities(EntityQueryBuilder.from(RepositorySyncInventoryPage.T).where().conjunction().property("jobKey").eq(key).property("pageKey").eq("cleanup:"+pageKey).close().done()).first();if(page==null){page=s.create(RepositorySyncInventoryPage.T);page.setJobKey(key);page.setPageKey("cleanup:"+pageKey);}page.setPayload(payload);s.commit();}finally{mutation.unlock();}}
            };
            public GitHubSyncInventory.Pages pages(){return pages;}
            public void check() throws InterruptedException { outer.check(); }
            public void progress(RepositorySyncPhase phase,int done,int total,String coordinate) throws InterruptedException { outer.progress(phase,done,total,coordinate); }
            public boolean stopping() { var job=owned(sessions.get(),key,token);return Boolean.TRUE.equals(job.getDeletionLogicalStopped())||Boolean.TRUE.equals(job.getCancelRequested()); }
        };
        try(var backend=backends.open(copy,authorization(repo.getName()))) {
            if(!initial.getPlanned()) { plan(key,token,backend,control); if(!Boolean.TRUE.equals(initial.getAutomatic()))return; }
            require(Boolean.TRUE.equals(owned(sessions.get(),key,token).getDeletionConfirmed()),"Confirm the upstream cleanup preview before execution");
            Exception failure=null;
            try {
                while(true) {
                    control.check(); boolean stopping=control.stopping();
                    var batch=stopping?interruptedRows(key,backend.batchSize()):rows(key,false,backend.batchSize()); if(batch.isEmpty())break;
                    var versions=batch.stream().map(UpstreamDeletionService::version).toList();
                    var job=owned(sessions.get(),key,token);
                    for(var v:versions)authorize(repository(job.getRepositoryName()),Set.copyOf(job.getActorRoles()),v.coordinate());
                    String id=UUID.nameUUIDFromBytes((key+"|"+versions.stream().map(UpstreamCleanupBackend.Version::coordinate).toList()).getBytes(StandardCharsets.UTF_8)).toString();
                    String remote=batch.get(0).getRemoteDeletionKey();
                    java.util.function.Consumer<String> checkpoint=value->{mutation.lock();try{var s=sessions.get();var owned=owned(s,key,token);owned.setUpstreamMutationStarted(true);owned.setUpstreamMetadataRepaired(false);for(var row:batch){RepositorySyncItem current=s.query().entities(EntityQueryBuilder.from(RepositorySyncItem.T).where().property("id").eq(row.getId()).done()).first();current.setRemoteDeletionKey(value);}s.commit();}finally{mutation.unlock();}};
                    if(!stopping)checkpoint.accept(remote==null?id:remote);
                    Set<String> deleted=stopping?backend.reconcile(versions,remote,control):backend.delete(versions,id,remote,checkpoint,control);
                    require(versions.stream().map(UpstreamCleanupBackend.Version::coordinate).toList().containsAll(deleted),"Upstream returned an unexpected deleted version");
                    mutation.lock();try {
                        var s=sessions.get();job=owned(s,key,token);
                        for(var row:batch)if(deleted.contains(row.getCoordinate())){RepositorySyncItem current=s.query().entities(EntityQueryBuilder.from(RepositorySyncItem.T).where().property("id").eq(row.getId()).done()).first();if(!current.getCompleted()){current.setCompleted(true);job.setCompletedArtifacts(job.getCompletedArtifacts()+1);job.setUpstreamMetadataRepaired(false);}}else if(stopping){RepositorySyncItem current=s.query().entities(EntityQueryBuilder.from(RepositorySyncItem.T).where().property("id").eq(row.getId()).done()).first();current.setRemoteDeletionKey(null);}
                        s.commit();
                    } finally {mutation.unlock();}
                    control.progress(RepositorySyncPhase.deletingUpstreamVersions,job.getCompletedArtifacts(),job.getTotalArtifacts(),null);
                    require(deleted.size()==versions.size()||control.stopping(),"Upstream deletion did not complete the requested batch");
                }
            } catch(Exception error) { failure=error; }
            // Pauses/shutdown keep repair pending; cancellation drains index repair before becoming terminal.
            if(!(failure instanceof InterruptedException)&&!Thread.currentThread().isInterrupted())try { repair(key,token,backend,control); }
            catch(Exception repairFailure){if(failure!=null)failure.addSuppressed(repairFailure);else failure=repairFailure;}
            if(failure!=null)throw failure;
        } catch(InterruptedException error){throw error;}
        catch(Exception error){var reason=UpstreamCleanupFailed.T.create();reason.setRepositoryName(repo.getName());reason.setText("Upstream cleanup could not finish; completed remote deletions and pending metadata repair are retained");reason.getReasons().add(FailureReasons.from(error));throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}
    }
    private void plan(String key,String token,UpstreamCleanupBackend backend,UpstreamCleanupBackend.Control control) throws Exception {
        var initial=owned(sessions.get(),key,token);
        var store=new OperationPlanStore(sessions,mutation,key,token,control);
        if(!store.frozen()){var inventory=backend.inventory(control);store.resetUnfrozen();int done=0;for(int offset=0;offset<inventory.size();offset+=250){var batch=inventory.subList(offset,Math.min(offset+250,inventory.size()));store.append(batch);control.progress(RepositorySyncPhase.readingInventory,done+=batch.size(),inventory.size(),null);}store.freeze(inventory.size(),"upstream",true);}
        var selection=new OperationRuleSelection(initial.getSelectionPayload(),browser.rules(),store,initial.getRepositoryName(),Set.copyOf(initial.getActorRoles()),control);
        store.families(store.cursor(),family->{var chosen=selection.family(family);var prepared=new HashMap<String,UpstreamCleanupBackend.Version>();for(var source:family){var id=OperationPlanStore.id(source.getCoordinate());if(store.cursor()!=null&&source.getCoordinate().compareTo(store.cursor())<=0||!chosen.selected().contains(id)||backend.protectedVersion(id.coordinate()))continue;control.check();authorize(repository(initial.getRepositoryName()),Set.copyOf(initial.getActorRoles()),id.coordinate());prepared.put(id.coordinate(),backend.prepare(new UpstreamCleanupBackend.Version(source.getCoordinate(),source.getSourceIdentity(),source.getSourceRevision(),Objects.requireNonNullElse(source.getPartCount(),0L),Objects.requireNonNullElse(source.getBytes(),0L))));}store.select(family,id->prepared.containsKey(id.coordinate()),(s,job,source,row)->{var v=prepared.get(source.getCoordinate());row.setUpstreamVersionId(v.identity());row.setDeletionRevision(v.revision());row.setPlannedParts(v.parts());row.setPlannedBytes(v.bytes());row.setSelectionExplanation(chosen.explanation().apply(OperationPlanStore.id(source.getCoordinate())));});});
        String revision=store.selectionRevision();mutation.lock();try{var s=sessions.get();var job=owned(s,key,token);job.setDeletionPlanRevision(revision);job.setPlanned(true);if(!Boolean.TRUE.equals(job.getAutomatic())){job.setPlanOnly(true);job.setIntent(RepositoryOperationIntent.paused);job.setStatus(RepositorySyncStatus.paused);job.setLeaseOwner(null);job.setLeaseUntil(null);}if(!job.getSteps().isEmpty()){var last=job.getSteps().get(job.getSteps().size()-1);last.setCompleted(job.getInventoryArtifacts());last.setTotal(job.getInventoryArtifacts());last.setStatus(RepositoryStepStatus.completed);last.setFinishedAt(new Date());}s.commit();}finally{mutation.unlock();}
    }
    private void repair(String key,String token,UpstreamCleanupBackend backend,UpstreamCleanupBackend.Control control) throws Exception {
        var job=owned(sessions.get(),key,token);if(Boolean.TRUE.equals(job.getUpstreamMetadataRepaired()))return;
        var done=allCompletedRows(key).stream().map(UpstreamDeletionService::version).toList();
        control.progress(RepositorySyncPhase.repairingUpstreamMetadata,0,done.size(),null);
        backend.repair(done,control);
        mutation.lock();try{var s=sessions.get();owned(s,key,token).setUpstreamMetadataRepaired(interruptedRows(key,1).isEmpty());s.commit();}finally{mutation.unlock();}
        control.progress(RepositorySyncPhase.repairingUpstreamMetadata,done.size(),done.size(),null);
    }
}

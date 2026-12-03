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
import java.util.function.Consumer;
import com.braintribe.devrock.model.repository.ResolvingMavenHttpRepository;
import com.braintribe.gm.model.reason.*;
import dev.hiconic.pocidade.client.PocidadeRepositoryClient;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;

/** Delegate bounded exact selections to durable, idempotent operations on the owning Pocidade. */
final class PocidadeUpstreamCleanup implements UpstreamCleanupBackend {
    private final PocidadeRepositoryClient client;
    private final String name;
    PocidadeUpstreamCleanup(Repository repository,String authorization) {
        var access=(PocidadeUpstreamAccess)RepositoryUpstreams.access(RepositoryNatures.proxy(repository));
        name=access.getRepositoryName();var remote=ResolvingMavenHttpRepository.T.create();remote.setRepositoryName(name);remote.setApiUrl(access.getEndpointUrl());remote.setUrl(RepositoryNatures.proxy(repository).getUpstreamUrl());client=new PocidadeRepositoryClient(remote,authorization);
    }
    PocidadeUpstreamCleanup(String name,PocidadeRepositoryClient client){this.name=name;this.client=client;}
    private static <T>T value(Maybe<T> result){if(result.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(result);return result.get();}
    @Override public List<Version> inventory(Control control) throws Exception {
        var config=GetRepository.T.create();config.setName(name);Repository repo=value(client.administration(config));
        if(!(RepositoryNatures.get(repo) instanceof StoredNature))throw new IllegalArgumentException("Remote Pocidade cleanup requires a native or proxy storage repository");
        var scope=value(client.openScope(null,false));var page=scope.getChanges();if(!page.getCompleteInventory())throw new IllegalArgumentException("Remote Pocidade inventory is incomplete");
        var versions=new TreeSet<String>();var cursors=new HashSet<String>();
        for(int count=0;;count++) {
            control.check();if(count>10000)throw new IllegalArgumentException("Remote inventory exceeds page limit");
            for(var change:page.getChanges()){var a=change.getArtifact();if(a.getArtifactId()==null||a.getVersion()==null)continue;String coordinate=a.getGroupId()+":"+a.getArtifactId()+"#"+a.getVersion();UpstreamSyncReflection.validate(coordinate);if(change.getDeleted())versions.remove(coordinate);else versions.add(coordinate);}
            control.progress(RepositorySyncPhase.readingInventory,versions.size(),0,null);if(!page.getHasMore())break;
            if(!cursors.add(page.getNextCursor()))throw new IllegalArgumentException("Remote inventory cursor did not advance");page=value(client.changes(page.getNextCursor(),scope.getToken(),false));
        }
        return versions.stream().map(coordinate->new Version(coordinate,coordinate,"pocidade-exact",0,0)).toList();
    }
    @Override public int batchSize(){return 25;}
    private RepositorySyncJob get(String key){var request=GetRepositorySync.T.create();request.setKey(key);return value(client.administration(request));}
    private Set<String> completed(String key,List<Version> batch,boolean all) {
        if(all)return batch.stream().map(Version::coordinate).collect(java.util.stream.Collectors.toSet());
        var result=new HashSet<String>();for(int offset=0;;offset+=200){var request=GetRepositorySyncPlan.T.create();request.setKey(key);request.setOffset(offset);request.setLimit(200);RepositorySyncPlan page=value(client.administration(request));for(var row:page.getItems())if(row.getCompleted()){var a=row.getArtifact();result.add(a.getGroupId()+":"+a.getArtifactId()+"#"+a.getVersion());}if(!page.getHasMore()){result.retainAll(batch.stream().map(Version::coordinate).collect(java.util.stream.Collectors.toSet()));return result;}}
    }
    private Set<String> selection(String key) {
        var result=new HashSet<String>();for(int offset=0;;offset+=200){var r=GetRepositorySyncPlan.T.create();r.setKey(key);r.setOffset(offset);r.setLimit(200);RepositorySyncPlan page=value(client.administration(r));for(var row:page.getItems()){var a=row.getArtifact();result.add(a.getGroupId()+":"+a.getArtifactId()+"#"+a.getVersion());}if(!page.getHasMore())return result;}
    }
    @Override public Set<String> delete(List<Version> versions,String idempotencyKey,String remoteKey,Consumer<String> checkpoint,Control control) throws Exception {
        String key=remoteKey==null?idempotencyKey:remoteKey;checkpoint.accept(key); // commit routing before a potentially ambiguous network outcome
        var plan=PlanRepositoryDeletion.T.create();plan.setRepositoryName(name);plan.setIdempotencyKey(key);plan.setSelectionSource(exactRule(versions));
        RepositorySyncJob current=value(client.administration(plan));
        boolean resumed=false;
        long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.MINUTES.toNanos(15);
        try {
            while(true) {
                control.check();if(System.nanoTime()>deadline)throw new IllegalStateException("Remote cleanup is still running; its operation is retained for resume");
                if(control.stopping()&&current.getStatus()!=RepositorySyncStatus.completed&&current.getStatus()!=RepositorySyncStatus.cancelled){var cancel=CancelRepositorySync.T.create();cancel.setKey(key);current=value(client.administration(cancel));}
                if(current.getStatus()==RepositorySyncStatus.completed)return completed(key,versions,true);
                if(current.getStatus()==RepositorySyncStatus.cancelled)return completed(key,versions,false);
                if(current.getStatus()==RepositorySyncStatus.paused&&current.getPlanned()&&Boolean.TRUE.equals(current.getPlanOnly())) {
                    if(current.getTotalArtifacts()!=versions.size()||!selection(key).equals(versions.stream().map(Version::coordinate).collect(java.util.stream.Collectors.toSet())))throw new IllegalStateException("Remote preview no longer contains the exact requested versions");
                    var confirm=ConfirmRepositoryDeletion.T.create();confirm.setKey(key);confirm.setExpectedPlanRevision(current.getDeletionPlanRevision());
                    Maybe<RepositorySyncJob> confirmed=client.administration(confirm);
                    if(confirmed.isSatisfied())current=confirmed.get();
                    else if(!confirmed.whyUnsatisfied().stringify().contains("Preview worker is still stopping"))throw new UnsatisfiedMaybeTunneling(confirmed);
                } else if(current.getStatus()==RepositorySyncStatus.failed||current.getStatus()==RepositorySyncStatus.paused||current.getStatus()==RepositorySyncStatus.interrupted) {
                    if(resumed)throw new IllegalStateException("Remote cleanup stopped; inspect its retained operation and resume after correcting its cause: "+(current.getFailure()==null?current.getStatus():current.getFailure().stringify()));
                    resumed=true;var resume=ResumeRepositorySync.T.create();resume.setKey(key);current=value(client.administration(resume));
                }
                Thread.sleep(500);current=get(key);
            }
        } catch(InterruptedException interrupted) {
            // A pending network outcome remains linked. Never forget an independently running child.
            boolean restore=Thread.interrupted();try{var pause=PauseRepositorySync.T.create();pause.setKey(key);client.administration(pause);}catch(Exception ignored){}finally{if(restore)Thread.currentThread().interrupt();}
            throw interrupted;
        }
    }
    @Override public Set<String> reconcile(List<Version> versions,String remoteKey,Control control) throws Exception {return delete(versions,remoteKey,remoteKey,key->{},control);}
    static String exactRule(List<Version> versions){return versions.stream().map(v->{var a=com.braintribe.model.artifact.essential.VersionedArtifactIdentification.parse(v.coordinate());return "(groupId is "+quote(a.getGroupId())+" and artifactId is "+quote(a.getArtifactId())+" and version is "+quote(a.getVersion())+")";}).collect(java.util.stream.Collectors.joining(" or ","(",")"));}
    private static String quote(String value){try{return GitHubInventoryJson.write(value);}catch(java.io.IOException e){throw new IllegalArgumentException("Invalid coordinate",e);}}
    @Override public void repair(List<Version> deleted,Control control){/* Remote native deletion maintains its own metadata and change feed. */}
    @Override public void close(){client.close();}
}

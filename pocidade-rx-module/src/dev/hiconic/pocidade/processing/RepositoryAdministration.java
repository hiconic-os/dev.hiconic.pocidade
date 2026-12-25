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

import java.net.URI;
import com.braintribe.gm.model.reason.Reasons;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import com.braintribe.gm.model.reason.essential.NotFound;
import com.braintribe.gm.model.reason.essential.AlreadyExists;
import dev.hiconic.pocidade.model.reason.*;
import java.util.*;
import java.util.concurrent.locks.Lock;
import java.util.function.Supplier;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.manipulation.DeleteMode;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.RepositoryPage;

/** Administration transactions. Lock must be shared by every writer to this access. */
public class RepositoryAdministration {
    private final Supplier<PersistenceGmSession> sessions;
    private final Lock lock;
    public RepositoryAdministration(Supplier<PersistenceGmSession> sessions, Lock lock) {
        this.sessions = sessions; this.lock = lock;
    }
    public RepositoryPage list(PackageFormat format,int offset,int limit){return list(format,offset,limit,dev.hiconic.pocidade.model.api.RepositoryOrder.name,false);}
    public RepositoryPage list(PackageFormat format,int offset,int limit,dev.hiconic.pocidade.model.api.RepositoryOrder order,boolean descending) {
        return list(format,offset,limit,order,descending,null);
    }
    public RepositoryPage list(PackageFormat format,int offset,int limit,dev.hiconic.pocidade.model.api.RepositoryOrder order,boolean descending,String query) {
        require(offset>=0 && limit>0 && limit<=200,"offset >= 0 and limit in 1..200 required");require(order!=null,"Repository ordering required");
        var builder=EntityQueryBuilder.from(Repository.T);if(format!=null)builder.where().property(Repository.format).eq(format);
        List<Repository> rows=sessions.get().query().entities(builder.done()).list();
        var matches=RepositoryNamePatterns.search(query);rows.removeIf(r->!matches.test(r.getName()));
        Comparator<Repository> comparator=switch(order) {
            case name->Comparator.comparing(Repository::getName);
            case description->Comparator.comparing(r->Objects.toString(r.getDescription(),""));
            case kind->Comparator.comparing(RepositoryNatures::kind);
            case ruleCount->Comparator.comparingInt(r->r.getAccessPolicy()==null?r.getRules().size():AccessPolicyTrees.count(r.getAccessPolicy()));
        };
        if(descending)comparator=comparator.reversed();rows.sort(comparator.thenComparing(Repository::getName));
        int start=Math.min(offset,rows.size()),end=(int)Math.min(rows.size(),(long)start+limit);
        var result=RepositoryPage.T.create();result.setRepositories(rows.subList(start,end).stream().map(RepositoryAdministration::detached).toList());result.setHasMore(end<rows.size());return result;
    }
    public Repository get(String name) { return detached(find(sessions.get(), name, true)); }
    public Repository save(Repository incoming, boolean create) {return save(incoming,create,null,null);}
    public Repository save(Repository incoming,boolean create,String username,String password) {return save(incoming,create,username,password,Set.of(),null);}
    public Repository save(Repository incoming,boolean create,String username,String password,Set<String> roles,SelectionRuleService rules) {
        String ruleScope=find(sessions.get(),incoming.getName(),false)==null?null:incoming.getName();
        var supplied=RepositoryNatures.get(incoming);
        if(supplied instanceof UpstreamNature upstream){ArtifactRuleCompiler.prepare(upstream.getArtifactFilter(),ruleScope,roles,rules);if(upstream.getUpstreamAccess() instanceof PocidadeUpstreamAccess api){var feed=PocidadeApiChangeSource.T.create();feed.setEndpointUrl(api.getEndpointUrl());feed.setRepositoryName(api.getRepositoryName());upstream.setChangeSource(feed);}}
        if(supplied instanceof CompositeNature composite)for(var edge:composite.getDelegates())ArtifactRuleCompiler.prepare(edge.getFilter(),ruleScope,roles,rules);
        boolean credentials=username!=null||password!=null;
        if(credentials){require(create&&RepositoryNatures.get(incoming) instanceof UpstreamNature,"Initial credentials require a new upstream repository");validateCredentials(username,password);require(password!=null,"A password is required for initial authentication setup");}
        lock.lock();
        try {
            if(create&&RepositoryNatures.get(incoming) instanceof RemoteNature&&(incoming.getRules()==null||incoming.getRules().isEmpty())&&(incoming.getAccessPolicy()==null||incoming.getAccessPolicy() instanceof AccessPolicySequence sequence&&sequence.getPolicies().isEmpty())){var boundary=RepositoryRule.T.create();boundary.setName("Internal source boundary");boundary.setEffect(RuleEffect.deny);boundary.setEveryone(true);boundary.setActions(new HashSet<>(List.of(RepositoryAction.values())));var rule=RepositoryRule.T.create();rule.setName("Internal import access");rule.setEffect(RuleEffect.allow);rule.setRoles(new HashSet<>(List.of("repo-admin","admin")));rule.setActions(new HashSet<>(List.of(RepositoryAction.values())));incoming.setRules(new ArrayList<>(List.of(boundary,rule)));incoming.setAccessPolicy(AccessPolicyEvaluator.legacy(incoming.getRules()));}
            if(rules!=null)rules.prepareAccessPolicy(incoming.getAccessPolicy(),create?null:incoming.getName(),roles,!create);
            validate(incoming);var session=sessions.get();Repository current=find(session,incoming.getName(),false);
            if(create&&current!=null)UnsatisfiedMaybeTunneling.tunnel(Reasons.build(AlreadyExists.T).text("Repository already exists: "+incoming.getName()).toReason());
            if(!create&&current==null)UnsatisfiedMaybeTunneling.tunnel(notFound(incoming.getName()));
            RepositoryNature requested=RepositoryNatures.get(incoming);
            if(current!=null){
                require(current.getFormat()==incoming.getFormat(),"Package format cannot be changed");checkRevision(incoming.getName(),incoming.getRevision(),current.getRevision());
                var previous=RepositoryNatures.get(current);
                require(!(previous instanceof ProxyNature) || requested instanceof ProxyNature,"Removing a proxy upstream requires the verified Repository takeover operation");

                if(!(requested instanceof StoredNature))notInUse(current.getName(),!hasContent(session,current),"A repository with stored content must retain a storage nature");
            }else{require(incoming.getRevision()==0,"New repository must have revision 0");current=session.create(Repository.T);current.setName(incoming.getName());current.setFormat(incoming.getFormat());}
            if(requested instanceof ProxyNature proxy&&proxy.getSyncRuleId()!=null){SelectionRule rule=session.query().entities(EntityQueryBuilder.from(SelectionRule.T).where().property("ruleId").eq(proxy.getSyncRuleId()).done()).first();require(rule!=null,"Sync selection rule does not exist");require(rule.getRepositoryName()==null||rule.getRepositoryName().equals(current.getName()),"Sync rule belongs to another repository");}
            for(String consumer:incoming.getDelegatedReadConsumerIds()){var allowed=session.query().entities(EntityQueryBuilder.from(Repository.T).done()).<Repository>list().stream().filter(row->Objects.equals(Objects.toString(row.getId(),null),consumer)).findFirst().orElse(null);require(allowed!=null&&!allowed.getName().equals(current.getName()),"Delegated consumers must be existing other repositories");require(RepositoryNatures.composite(allowed)!=null||RepositoryNatures.view(allowed)!=null,"Delegated read consumers must be composites or views");}
            for(var child:children(requested)){
                Repository actual=find(session,child.getName(),true);require(actual.getFormat()==incoming.getFormat(),"Related repositories must use the same package format");
                if(reaches(actual,current.getName(),new HashSet<>())){var reason=RepositoryCycle.T.create();reason.setRepositoryName(current.getName());reason.setMemberName(actual.getName());reason.setText("Repository nature would create a cycle");UnsatisfiedMaybeTunneling.tunnel(reason);}
            }

            if(!create && RepositoryNatures.get(current) instanceof NativeNature && requested instanceof ProxyNature){
                java.util.List<Artifact> artifacts=session.query().entities(EntityQueryBuilder.from(Artifact.T).where().property("repository.id").eq(current.getId()).done()).list();
                for(var artifact:artifacts)artifact.setLocallyPublished(true);
                java.util.List<Part> parts=session.query().entities(EntityQueryBuilder.from(Part.T).where().property("artifact.repository.id").eq(current.getId()).done()).list();for(var part:parts)part.setOrigin(ContentOrigin.local);
                java.util.List<NamedPart> named=session.query().entities(EntityQueryBuilder.from(NamedPart.T).where().property("repository.id").eq(current.getId()).done()).list();for(var part:named){part.setOrigin(ContentOrigin.local);if(part instanceof RepositoryMetadata metadata)ContentOrigins.preserveLocal(session,metadata);}
            }
            var previous=current.getNature();var replacement=copyNature(session,requested);current.setNature(replacement);RepositorySchedulingService.disableIncompatible(session,current);if(replacement instanceof ProxyNature proxy){RepositoryOperationSchedule schedule=session.query().entities(EntityQueryBuilder.from(RepositoryOperationSchedule.T).where().conjunction().property("repositoryName").eq(current.getName()).property("kind").eq(RepositoryOperationKind.sync).close().done()).first();if(schedule!=null&&!Objects.equals(schedule.getSelectionRuleId(),proxy.getSyncRuleId())){schedule.setSelectionRuleId(proxy.getSyncRuleId());schedule.setRevision(schedule.getRevision()+1);}}
            if(previous!=null)deleteNature(session,previous);
            clearLegacy(session,current);
            if(incoming.getAccessPolicy()!=null){var oldPolicy=current.getAccessPolicy();current.setAccessPolicy(AccessPolicyTrees.copy(session,incoming.getAccessPolicy()));AccessPolicyTrees.delete(session,oldPolicy);}
            else if(current.getAccessPolicy()==null)current.setAccessPolicy(AccessPolicyTrees.copy(session,AccessPolicyEvaluator.legacy(incoming.getRules())));
            current.setDelegatedReadConsumerIds(new HashSet<>(incoming.getDelegatedReadConsumerIds()));
            current.setUseFileCache(!Boolean.FALSE.equals(incoming.getUseFileCache()));current.setDescription(incoming.getDescription());current.setRules(new ArrayList<>());current.setRevision(current.getRevision()+1);
            if(credentials){var secret=session.create(ProxyAuthentication.T);secret.setRepositoryName(current.getName());secret.setUsername(username);secret.setPassword(password);RepositoryNatures.upstream(current).setCredentialReference(null);}
            session.commit();return detached(current);
        }finally{lock.unlock();}
    }
    /** Atomic, idempotent upgrade under the cluster mutation lock. Former global decisions become
     * an ordinary, visible library reference on existing repositories only. */
    public int migrateAccessPolicies(){
        lock.lock();try{var session=sessions.get();int changed=0;
            var repositories=session.query().entities(EntityQueryBuilder.from(Repository.T).done()).<Repository>list();
            for(var repository:repositories)if(repository.getAccessPolicy()==null){repository.setAccessPolicy(AccessPolicyTrees.copy(session,AccessPolicyEvaluator.legacy(repository.getRules())));repository.setRules(new ArrayList<>());repository.setRevision(repository.getRevision()+1);changed++;}
            var state=security(session);
            if(state!=null){
                var previous=state.getAccessPolicy();var inherited=previous==null?AccessPolicyEvaluator.legacy(state.getRules()):previous;
                if(AccessPolicyTrees.count(inherited)>0){
                    var shared=session.create(NamedAccessPolicy.T);shared.setPolicyId(UUID.randomUUID().toString());
                    String key="migrated-global-access";var keys=session.query().entities(EntityQueryBuilder.from(NamedAccessPolicy.T).done()).<NamedAccessPolicy>list().stream().filter(p->p.getRepositoryName()==null).map(NamedAccessPolicy::getKey).collect(java.util.stream.Collectors.toSet());
                    for(int suffix=2;keys.contains(key);suffix++)key="migrated-global-access-"+suffix;
                    shared.setKey(key);shared.setName("Migrated access rules");shared.setDescription("Former global rules. Applied only through explicit references on repositories that existed during migration.");shared.setRevision(1);shared.setPolicy(AccessPolicyTrees.copy(session,inherited));
                    for(var repository:repositories){var group=session.create(AccessPolicySequence.T);group.setName("Repository access rules");var ref=session.create(AccessPolicyReference.T);ref.setPolicyId(shared.getPolicyId());ref.setName(shared.getName());group.getPolicies().add(ref);group.getPolicies().add(repository.getAccessPolicy());repository.setAccessPolicy(group);repository.setRevision(repository.getRevision()+1);changed++;}
                }
                if(previous!=null||!state.getRules().isEmpty()){state.setAccessPolicy(null);state.setRules(new ArrayList<>());AccessPolicyTrees.delete(session,previous);state.setRevision(state.getRevision()+1);changed++;}
            }
            if(changed>0)session.commit();return changed;
        }finally{lock.unlock();}
    }
    /** Prior audiences were free-form names. Preserve that explicit legacy status once, not
     * on every restart: subsequently removed catalog roles must require a new manual decision. */
    public void migrateAccessRoleBindings(){
        lock.lock();try{var s=sessions.get();var existing=s.query().entities(EntityQueryBuilder.from(RepositorySecurity.T).where().property("key").eq("role-bindings-v1").done()).first();if(existing!=null)return;
            for(var rule:s.query().entities(EntityQueryBuilder.from(AccessRule.T).done()).<AccessRule>list())rule.setManualRoles(new HashSet<>(rule.getRoles()));
            var marker=s.create(RepositorySecurity.T);marker.setKey("role-bindings-v1");marker.setRevision(1);s.commit();
        }finally{lock.unlock();}
    }
    /** One-time schema/data upgrade. Keeps every Repository id and incoming content/reference intact. */
    public int migrateLegacyNatures(){
        lock.lock();try{var session=sessions.get();List<Repository> rows=session.query().entities(EntityQueryBuilder.from(Repository.T).where().property("nature").eq(null).done()).list();
            for(var repository:rows){repository.setNature(copyNature(session,RepositoryNatures.get(repository)));clearLegacy(session,repository);repository.setRevision(repository.getRevision()+1);}
            int migrated=rows.size();
            List<Repository> proxies=session.query().entities(EntityQueryBuilder.from(Repository.T).done()).list();
            for(var repository:proxies){var proxy=RepositoryNatures.upstream(repository);if(proxy!=null&&proxy.getUpstreamAccess()==null){RepositoryUpstreams.validate(proxy);proxy.setUpstreamAccess(copyUpstreamAccess(session,RepositoryUpstreams.legacy(proxy)));repository.setRevision(repository.getRevision()+1);migrated++;}}
            if(migrated>0)session.commit();return migrated;
        }finally{lock.unlock();}
    }
    private static List<Repository> children(RepositoryNature nature){
        if(nature instanceof ViewNature view)return List.of(view.getBase());
        if(nature instanceof CompositeNature composite)return composite.getDelegates().stream().map(RepositoryDelegate::getRepository).toList();return List.of();
    }
    private static boolean hasContent(PersistenceGmSession session,Repository repository){
        return !session.query().entities(EntityQueryBuilder.from(Artifact.T).where().property("repository").eq(repository).paging(1,0).done()).list().isEmpty()
            ||!session.query().entities(EntityQueryBuilder.from(NamedPart.T).where().property("repository").eq(repository).paging(1,0).done()).list().isEmpty();
    }
    private static RepositoryNature copyNature(PersistenceGmSession session,RepositoryNature source){
        RepositoryNature target=session.create(source.entityType());
        if(source instanceof UpstreamNature proxy){var copy=(UpstreamNature)target;copy.setArtifactFilter(ArtifactFilters.copy(session,proxy.getArtifactFilter()));copy.setSealed(proxy.getSealed());copy.setChangeSource(copyChangeSource(session,proxy.getChangeSource()));copy.setUpstreamUrl(proxy.getUpstreamUrl());copy.setUpstreamAccess(copyUpstreamAccess(session,RepositoryUpstreams.access(proxy)));copy.setCredentialReference(proxy.getCredentialReference());if(proxy instanceof ProxyNature p)((ProxyNature)copy).setSyncRuleId(p.getSyncRuleId());}
        if(source instanceof CompositeNature composite){var copy=(CompositeNature)target;for(var edge:composite.getDelegates()){var d=session.create(RepositoryDelegate.T);d.setRepository(find(session,edge.getRepository().getName(),true));d.setExclusive(edge.getExclusive());d.setUseDelegatedAccess(edge.getUseDelegatedAccess());d.setFilter(ArtifactFilters.copy(session,edge.getFilter()));d.setSealed(edge.getSealed());copy.getDelegates().add(d);}}
        if(source instanceof ViewNature view){var copy=(ViewNature)target;copy.setBase(find(session,view.getBase().getName(),true));copy.setUseDelegatedAccess(view.getUseDelegatedAccess());copy.setViewDependencies(new ArrayList<>(view.getViewDependencies()));copy.setQuality(view.getQuality());copy.setDevelopmentMode(view.getDevelopmentMode());copy.setRefreshSeconds(view.getRefreshSeconds());copy.setRepositoryMappings(new LinkedHashMap<>(view.getRepositoryMappings()));}
        return target;
    }
    private static RepositoryUpstreamAccess copyUpstreamAccess(PersistenceGmSession session,RepositoryUpstreamAccess source){
        RepositoryUpstreamAccess copy=session.create(source.entityType());
        if(source instanceof GitHubUpstreamAccess github){var target=(GitHubUpstreamAccess)copy;target.setOwner(github.getOwner());target.setRepository(github.getRepository());}
        if(source instanceof PocidadeUpstreamAccess api){var target=(PocidadeUpstreamAccess)copy;target.setEndpointUrl(api.getEndpointUrl());target.setRepositoryName(api.getRepositoryName());}
        return copy;
    }
    private static void deleteNature(PersistenceGmSession session,RepositoryNature nature){
        if(nature instanceof CompositeNature composite)for(var edge:new ArrayList<>(composite.getDelegates())){ArtifactFilters.deleteOwned(session,edge.getFilter());session.deleteEntity(edge,DeleteMode.ignoreReferences);}
        if(nature instanceof UpstreamNature proxy){ArtifactFilters.deleteOwned(session,proxy.getArtifactFilter());if(proxy.getChangeSource()!=null)session.deleteEntity(proxy.getChangeSource(),DeleteMode.ignoreReferences);if(proxy.getUpstreamAccess()!=null)session.deleteEntity(proxy.getUpstreamAccess(),DeleteMode.ignoreReferences);}
        session.deleteEntity(nature,DeleteMode.ignoreReferences);
    }
    private static void clearLegacy(PersistenceGmSession session,Repository repository){
        if(repository instanceof StoredRepository stored){ArtifactFilters.deleteOwned(session,stored.getContentFilter());if(stored.getChangeSource()!=null)session.deleteEntity(stored.getChangeSource(),DeleteMode.ignoreReferences);stored.setContentFilter(null);stored.setChangeSource(null);stored.setSealed(false);}
        if(repository instanceof ProxyRepository proxy){proxy.setUpstreamUrl(null);proxy.setCredentialReference(null);}
        if(repository instanceof VirtualRepository virtual){for(var edge:new ArrayList<>(virtual.getDelegates())){ArtifactFilters.deleteOwned(session,edge.getFilter());session.deleteEntity(edge,DeleteMode.ignoreReferences);}virtual.setDelegates(List.of());virtual.setMembers(List.of());}
        if(repository instanceof ViewRepository view){view.setBase(null);view.setViewDependencies(List.of());view.setRepositoryMappings(Map.of());}
    }
    public dev.hiconic.pocidade.model.api.ProxyAuthenticationStatus authentication(String name) {return authentication(name,false);}
    public dev.hiconic.pocidade.model.api.ProxyAuthenticationStatus authentication(String name,boolean administration) {
        if(administration){var session=sessions.get();var repository=proxy(session,name);var secret=administrationAuthentication(session,name);var status=dev.hiconic.pocidade.model.api.ProxyAuthenticationStatus.T.create();status.setRepositoryRevision(repository.getRevision());if(secret!=null){status.setUsername(secret.getUsername());status.setPasswordConfigured(secret.getPassword()!=null);}return status;}
        var session=sessions.get();return authenticationStatus(proxy(session,name),authentication(session,name));
    }
    public dev.hiconic.pocidade.model.api.ProxyAuthenticationStatus updateAuthentication(dev.hiconic.pocidade.model.api.UpdateProxyAuthentication request) {
        if(request.getAdministration())return updateAdministrationAuthentication(request);
        lock.lock();
        try {
            var session=sessions.get();var repository=proxy(session,request.getName());
            checkRevision(repository.getName(),request.getExpectedRevision(),repository.getRevision());
            var credentials=authentication(session,repository.getName());
            if(request.getRemove()) {
                require(request.getUsername()==null && request.getPassword()==null,"Removal must not include credentials");
                if(credentials!=null)session.deleteEntity(credentials,DeleteMode.ignoreReferences);
                credentials=null;
            } else {
                String username=request.getUsername(),password=request.getPassword();
                validateCredentials(username,password);
                require(credentials!=null || password!=null,"A password is required for initial authentication setup");
                if(credentials==null){credentials=session.create(ProxyAuthentication.T);credentials.setRepositoryName(repository.getName());}
                credentials.setUsername(username);if(password!=null)credentials.setPassword(password);
            }
            RepositoryNatures.upstream(repository).setCredentialReference(null);repository.setRevision(repository.getRevision()+1);
            session.commit();return authenticationStatus(repository,credentials);
        } finally {lock.unlock();}
    }
    private static UpstreamAdministrationAuthentication administrationAuthentication(PersistenceGmSession session,String name){
        return session.query().entities(EntityQueryBuilder.from(UpstreamAdministrationAuthentication.T).where().property("repositoryName").eq(name).done()).first();
    }
    private dev.hiconic.pocidade.model.api.ProxyAuthenticationStatus updateAdministrationAuthentication(dev.hiconic.pocidade.model.api.UpdateProxyAuthentication request){
        lock.lock();try{var session=sessions.get();var repository=proxy(session,request.getName());checkRevision(repository.getName(),request.getExpectedRevision(),repository.getRevision());var secret=administrationAuthentication(session,repository.getName());
            if(request.getRemove()){require(request.getUsername()==null&&request.getPassword()==null,"Removal must not include credentials");if(secret!=null)session.deleteEntity(secret,DeleteMode.ignoreReferences);}
            else{validateCredentials(request.getUsername(),request.getPassword());require(secret!=null||request.getPassword()!=null,"A password is required for initial administration authentication");if(secret==null){secret=session.create(UpstreamAdministrationAuthentication.T);secret.setRepositoryName(repository.getName());}secret.setUsername(request.getUsername());if(request.getPassword()!=null)secret.setPassword(request.getPassword());}
            repository.setRevision(repository.getRevision()+1);session.commit();return authentication(repository.getName(),true);
        }finally{lock.unlock();}
    }
    private static void validateCredentials(String username,String password){
        require(username!=null&&!username.isBlank()&&username.length()<=512&&username.indexOf(':')<0&&username.chars().noneMatch(Character::isISOControl),"A valid Basic authentication username is required");
        require(password==null||password.length()<=8192,"Password is too long");
    }
    private static Repository proxy(PersistenceGmSession session,String name) {
        var repository=find(session,name,true);require(RepositoryNatures.upstream(repository)!=null,"Authentication can only be configured for proxy repositories");return repository;
    }
    private static ProxyAuthentication authentication(PersistenceGmSession session,String name) {
        return session.query().entities(EntityQueryBuilder.from(ProxyAuthentication.T).where().property(ProxyAuthentication.repositoryName).eq(name).done()).first();
    }
    private static dev.hiconic.pocidade.model.api.ProxyAuthenticationStatus authenticationStatus(Repository repository,ProxyAuthentication credentials) {
        var status=dev.hiconic.pocidade.model.api.ProxyAuthenticationStatus.T.create();status.setRepositoryRevision(repository.getRevision());
        if(credentials!=null){status.setUsername(credentials.getUsername());status.setPasswordConfigured(credentials.getPassword()!=null);}
        else status.setExternalProfile(RepositoryNatures.upstream(repository).getCredentialReference());
        return status;
    }
    public void delete(String name, long expectedRevision) {
        lock.lock();
        try {
            PersistenceGmSession s = sessions.get();
            Repository repository = find(s, name, true);
            checkRevision(name, expectedRevision, repository.getRevision());
            List<Repository> all=s.query().entities(EntityQueryBuilder.from(Repository.T).done()).list();
            notInUse(name,all.stream().filter(r->!r.getName().equals(name)).noneMatch(r->children(RepositoryNatures.get(r)).stream().anyMatch(child->name.equals(child.getName()))),"Repository is referenced by another repository nature");
            notInUse(name,s.query().entities(EntityQueryBuilder.from(SelectionRule.T).where().property("repositoryName").eq(name).done()).list().isEmpty(),"Repository owns selection rules");
            notInUse(name,s.query().entities(EntityQueryBuilder.from(NamedAccessPolicy.T).where().property("repositoryName").eq(name).paging(1,0).done()).list().isEmpty(),"Repository owns access policies");
            notInUse(name,s.query().entities(EntityQueryBuilder.from(CleanupPolicy.T).where().property("targetRepositoryName").eq(name).done()).list().isEmpty(),"Repository is targeted by a saved cleanup policy");
            notInUse(name,!hasContent(s,repository),"Repository still contains artifacts or named files");
            notInUse(name,s.query().entities(EntityQueryBuilder.from(RepositorySyncJob.T).where().property("repositoryName").eq(name).done()).list().isEmpty(),"Repository owns operation history; remove its stopped operations first");
            for(var schedule:s.query().entities(EntityQueryBuilder.from(RepositoryOperationSchedule.T).where().property("repositoryName").eq(name).done()).<RepositoryOperationSchedule>list())s.deleteEntity(schedule,DeleteMode.ignoreReferences);
            if(repository.getNature()!=null)deleteNature(s,repository.getNature());clearLegacy(s,repository);
            var credentials=authentication(s,name);if(credentials!=null)s.deleteEntity(credentials,DeleteMode.ignoreReferences);var admin=administrationAuthentication(s,name);if(admin!=null)s.deleteEntity(admin,DeleteMode.ignoreReferences);
            java.util.List<PendingChecksum> assertions=s.query().entities(EntityQueryBuilder.from(PendingChecksum.T).where().property("repository.id").eq(repository.getId()).done()).list();
            for(var assertion:assertions)s.deleteEntity(assertion,DeleteMode.ignoreReferences);
            AccessPolicyTrees.delete(s,repository.getAccessPolicy());
            // Incoming references are checked explicitly above; avoid access-wide referee analysis.
            s.deleteEntity(repository, DeleteMode.ignoreReferences);
            s.commit();
        } finally { lock.unlock(); }
    }
    /** Internal revision/legacy-migration state, never an implicitly evaluated policy. */
    public RepositorySecurity security() {
        var state=security(sessions.get());if(state!=null)return detached(state);
        state=RepositorySecurity.T.create();state.setKey("global");return state;
    }
    /** RPC must receive ordinary model collections, not Hibernate lazy collection implementations. */
    private static <T extends GenericEntity> T detached(T value){var context=new com.braintribe.model.generic.reflection.StandardCloningContext();context.setAbsenceResolvable(true);return value.clone(context);}
    private static RepositorySecurity security(PersistenceGmSession s) {
        return s.query().entities(EntityQueryBuilder.from(RepositorySecurity.T).where()
                .property(RepositorySecurity.key).eq("global").done()).first();
    }
    private static Repository find(PersistenceGmSession s, String name, boolean required) {
        require(name != null && !name.isBlank(), "Repository name required");
        Repository found = s.query().entities(EntityQueryBuilder.from(Repository.T).where()
                .property(Repository.name).eq(name).done()).first();
        if (required && found == null) UnsatisfiedMaybeTunneling.tunnel(notFound(name)); return found;
    }
    private static boolean reaches(Repository repository, String name, Set<String> visited) {
        if (repository.getName().equals(name)) return true;
        if (!visited.add(repository.getName())) return false;
        return RepositoryViewService.children(repository).stream().anyMatch(child->reaches(child,name,visited));
    }
    static void validate(Repository r) {
        require(r != null, "Repository required");
        require(r.getName()!=null && r.getName().matches("[A-Za-z0-9][A-Za-z0-9._-]{0,99}"),"Invalid repository name");
        var nature=RepositoryNatures.get(r);
        require(nature.entityType().equals(RemoteNature.T) || nature.entityType().equals(NativeNature.T) || nature.entityType().equals(ProxyNature.T) || nature.entityType().equals(CompositeNature.T) || nature.entityType().equals(ViewNature.T),"Unsupported repository nature");
        require(r.getFormat()==PackageFormat.maven,"Only Maven repositories are supported yet");
        RepositoryPolicies.validate(r.getRules());
        if(nature instanceof UpstreamNature upstream){ArtifactFilters.validate(upstream.getArtifactFilter());validateChangeSource(upstream.getChangeSource());}
        if(nature instanceof CompositeNature virtual) {
            require(virtual.getDelegates().size()<=100,"At most 100 delegates are supported");
            for(var delegate:virtual.getDelegates()){require(delegate!=null && delegate.getRepository()!=null,"Delegate repository is required");ArtifactFilters.validate(delegate.getFilter());}
        }
        if(nature instanceof ViewNature view){
            require(view.getBase()!=null && view.getBase().getName()!=null,"View base repository is required");
            require(view.getQuality()!=null,"View quality is required");
            require(!view.getViewDependencies().isEmpty() && view.getViewDependencies().size()<=100,"1..100 view dependencies are required");
            for(String dependency:view.getViewDependencies()){require(dependency!=null && dependency.length()<=2048,"Invalid view dependency");com.braintribe.model.artifact.compiled.CompiledDependencyIdentification.parse(dependency);}
            require(view.getRefreshSeconds()!=null && view.getRefreshSeconds()>=0 && view.getRefreshSeconds()<=3600,"View refresh must be in 0..3600 seconds");
            require(view.getRepositoryMappings().size()<=100,"At most 100 repository mappings are supported");
        }
        if (nature instanceof UpstreamNature p) {
            require(p.getUpstreamUrl() != null, "Upstream URL required");
            URI uri = URI.create(p.getUpstreamUrl());
            require(("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) && uri.getHost() != null
                    && uri.getRawUserInfo() == null && uri.getRawQuery() == null && uri.getRawFragment() == null,
                    "Upstream must be an HTTP(S) base URL without credentials, query or fragment");
            RepositoryUpstreams.validate(p);
        }
    }
    private static void validateChangeSource(RepositoryChangeSource source) {
        if(source==null)return;
        require(source.getFreshnessSeconds()!=null && source.getFreshnessSeconds()>=0 && source.getFreshnessSeconds()<=31536000,"Change-source freshness must be in 0..31536000 seconds");
        if(source instanceof ArtifactIndexChangeSource index){String path=index.getIndexPath();
            if(path!=null){require(!path.isBlank() && !path.startsWith("/") && !path.endsWith("/"),"A relative artifact-index file path is required");URI uri=URI.create(path);require(!uri.isAbsolute() && uri.getRawQuery()==null && uri.getRawFragment()==null,"Artifact-index path must not contain a query, fragment or URL");MavenInventory.normalize(path);}
            else{require(index.getGroupId()!=null && !index.getGroupId().isBlank() && index.getArtifactId()!=null && index.getVersionRange()!=null && !index.getVersionRange().isBlank(),"Index artifact coordinates and version range are required");ArtifactBrowser.validateFileName(index.getGroupId());ArtifactBrowser.validateFileName(index.getArtifactId());com.braintribe.model.version.VersionExpression.parse(index.getVersionRange());}
        }
        else if(source instanceof PocidadeApiChangeSource api){require(api.getEndpointUrl()!=null,"Pocidade API endpoint required");URI uri=URI.create(api.getEndpointUrl());require(Set.of("http","https").contains(uri.getScheme()) && uri.getHost()!=null && uri.getRawUserInfo()==null && uri.getRawQuery()==null && uri.getRawFragment()==null,"Pocidade API endpoint must be an HTTP(S) URL without credentials, query or fragment");}
        else require(false,"Unsupported repository change source");
    }
    private static RepositoryChangeSource copyChangeSource(PersistenceGmSession s,RepositoryChangeSource source) {
        if(source==null)return null;RepositoryChangeSource result;
        if(source instanceof ArtifactIndexChangeSource index){var copy=s.create(ArtifactIndexChangeSource.T);copy.setIndexPath(index.getIndexPath());copy.setGroupId(index.getGroupId());copy.setArtifactId(index.getArtifactId());copy.setVersionRange(index.getVersionRange());result=copy;}
        else{var copy=s.create(PocidadeApiChangeSource.T);copy.setEndpointUrl(((PocidadeApiChangeSource)source).getEndpointUrl());copy.setRepositoryName(((PocidadeApiChangeSource)source).getRepositoryName());result=copy;}
        result.setFreshnessSeconds(source.getFreshnessSeconds());result.setCompleteInventory(source.getCompleteInventory());return result;
    }
    private static void verifyExistingContent(PersistenceGmSession session,Repository repository,ArtifactFilter filter) {
        if(filter==null)return;
        for(var type:List.of(Part.T,NamedPart.T)) {
            int offset=0;while(true){String property=type==Part.T?"artifact.repository.id":"repository.id";
                List<Part> parts=session.query().entities(EntityQueryBuilder.from(type).where().property(property).eq(repository.getId()).paging(200,offset).done()).list();
                for(var part:parts)if(!ArtifactFilters.permits(filter,ArtifactFilters.address(part))) {
                    var reason=RepositoryContentConflict.T.create();reason.setRepositoryName(repository.getName());reason.setPath(ArtifactBrowser.fileName(part));reason.setText("Content constraint excludes existing content; no configuration was saved");UnsatisfiedMaybeTunneling.tunnel(reason);
                }
                if(parts.size()<200)break;offset+=parts.size();
            }
        }
        int offset=0;while(true){List<Artifact> artifacts=session.query().entities(EntityQueryBuilder.from(Artifact.T).where().property("repository.id").eq(repository.getId()).paging(200,offset).done()).list();
            for(var a:artifacts)if(!ArtifactFilters.permits(filter,new RepositoryPolicies.Address(a.getGroupId(),a.getArtifactId(),a.getVersion(),null,null))){var reason=RepositoryContentConflict.T.create();reason.setRepositoryName(repository.getName());reason.setPath(a.getGroupId()+":"+a.getArtifactId()+"#"+a.getVersion());reason.setText("Content constraint excludes an existing artifact");UnsatisfiedMaybeTunneling.tunnel(reason);}
            if(artifacts.size()<200)break;offset+=artifacts.size();}
    }
    private static List<RepositoryRule> copyRules(PersistenceGmSession s, List<RepositoryRule> input) {
        List<RepositoryRule> result = new ArrayList<>();
        Map<ContentSelector, ContentSelector> selectors = new IdentityHashMap<>();
        if (input != null) for (RepositoryRule rule : input) {
            RepositoryRule target = rule.getId() == null ? s.create(RepositoryRule.T)
                    : s.query().entity(RepositoryRule.T, rule.getId()).require();
            target.setName(rule.getName()); target.setEffect(rule.getEffect());
            target.setEveryone(rule.getEveryone());
            target.setRoles(new HashSet<>(rule.getRoles())); target.setActions(new HashSet<>(rule.getActions()));
            ContentSelector source = rule.getSelector();
            if (source != null) target.setSelector(selectors.computeIfAbsent(source, x -> {
                ContentSelector c = x.getId() == null ? s.create(ContentSelector.T)
                        : s.query().entity(ContentSelector.T, x.getId()).require(); c.setName(x.getName());
                c.setGroupIdPattern(x.getGroupIdPattern()); c.setArtifactIdPattern(x.getArtifactIdPattern());
                c.setVersionPattern(x.getVersionPattern()); c.setClassifierPattern(x.getClassifierPattern()); c.setTypePattern(x.getTypePattern());
                return c;
            }));
            result.add(target);
        }
        return result;
    }
    private static RepositoryNotFound notFound(String name) {
        RepositoryNotFound reason = RepositoryNotFound.T.create(); reason.setRepositoryName(name);
        reason.setText("Repository not found: " + name); return reason;
    }
    private static void notInUse(String name, boolean available, String usage) {
        if (!available) {
            RepositoryInUse reason = RepositoryInUse.T.create(); reason.setRepositoryName(name);
            reason.setUsage(usage); reason.setText(usage); UnsatisfiedMaybeTunneling.tunnel(reason);
        }
    }
    private static void checkRevision(String name, long expected, long actual) {
        if (expected != actual) {
            RepositoryRevisionConflict reason = RepositoryRevisionConflict.T.create();
            reason.setRepositoryName(name); reason.setExpectedRevision(expected); reason.setActualRevision(actual);
            reason.setText("Repository configuration changed; reload before retrying");
            UnsatisfiedMaybeTunneling.tunnel(reason);
        }
    }
    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }
}

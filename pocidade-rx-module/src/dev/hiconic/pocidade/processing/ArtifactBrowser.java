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
import java.util.function.*;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import com.braintribe.model.generic.manipulation.DeleteMode;
import com.braintribe.model.generic.eval.Evaluator;
import com.braintribe.model.service.api.ServiceRequest;
import com.braintribe.model.resource.Resource;
import dev.hiconic.pocidade.model.reason.PartRevisionConflict;
import com.braintribe.gm.model.reason.essential.NotFound;
import com.braintribe.gm.model.reason.essential.UnsupportedOperation;
import com.braintribe.gm.model.security.reason.Forbidden;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.InvalidArgument;
import com.braintribe.gm.model.reason.essential.InternalError;
import com.braintribe.gm.model.security.reason.MissingSession;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.processing.service.api.ServiceRequestContext;
import com.braintribe.model.processing.service.common.context.UserSessionAspect;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;

/** Server-authorized inventory browsing. Returns projections, never storage locators or repository policy objects. */
public class ArtifactBrowser {
    private final Supplier<PersistenceGmSession> sessions;
    private final BooleanSupplier securityActive;
    private final Lock mutationLock;
    private final Supplier<Evaluator<ServiceRequest>> storageEvaluator;
    private Set<String> configurationAdministratorRoles=Set.of("repo-admin");
    final RepositoryRoleDirectory roleDirectory=new RepositoryRoleDirectory();
    public void setRoleDirectory(Supplier<List<com.braintribe.model.user.Role>> provider){roleDirectory.setProvider(provider);}
    /** Platform roles only; this exemption never participates in content authorization. */
    public void setConfigurationAdministratorRoles(Set<String> roles){if(roles==null||roles.isEmpty()||roles.stream().anyMatch(role->role==null||role.isBlank()))throw new IllegalArgumentException("At least one valid repository configuration administrator role is required");configurationAdministratorRoles=Set.copyOf(roles);}
    boolean configurationAdministrator(Set<String> roles){return unrestricted()||roles.stream().anyMatch(configurationAdministratorRoles::contains);}
    private RepositoryGraphLoader graphLoader;
    public void setGraphLoader(RepositoryGraphLoader value){graphLoader=value;if(freshness!=null)freshness.setGraphLoader(value);}
    private ResourceSourceAccess resourceSources;
    private RepositoryMemory memory;
    private RepositoryCacheNotifications cacheNotifications;
    public void setMemory(RepositoryMemory value,RepositoryCacheNotifications notifications){memory=value;cacheNotifications=notifications;freshness().setMemory(value);value.setDocumentWarmer(part->{
        var resource=resourceSources().resource(part);var data=new com.braintribe.devrock.mc.core.resolver.BasicArtifactDataResolution(resource);String hash=part.getChecksums().get("sha256");
        var parsed=part instanceof RepositoryMetadata?resolutionModels().metadata(data,hash):resolutionModels().declared(data,hash);if(parsed.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(parsed);
    });}
    public void invalidateCaches(java.util.List<dev.hiconic.pocidade.model.api.RepositoryCacheNotice> notices,boolean documents){
        if(graphLoader!=null&&(documents||notices.stream().anyMatch(n->n.getConfigurationOnly()||n.getWholeRepository())))graphLoader.accessPolicies.invalidate();
        if(memory!=null)memory.invalidate(notices);
        resolutionModels().invalidate(documents);
        effectiveDescriptors.invalidate(documents);
        if(documents||notices.stream().anyMatch(dev.hiconic.pocidade.model.api.RepositoryCacheNotice::getWholeRepository))metadataCache.clear();
        if(proxyCache!=null)proxyCache.clearAbsences();
        // Publish changed read-context epochs after invalidating the backing projections.
        routingEpoch.incrementAndGet();
        if(documents||notices.stream().anyMatch(n->n.getWholeRepository()||n.getConfigurationOnly()))policyEpoch.incrementAndGet();
    }
    Scope scope(PersistenceGmSession session,String repository,Set<String> roles,boolean unrestricted){return scope(session,repository,roles,unrestricted,false);}
    Scope scope(PersistenceGmSession session,String repository,Set<String> roles,boolean unrestricted,boolean definition){return new Scope(session,repository,roles,unrestricted,definition,Map.of(),graphLoader);}
    Scope scope(PersistenceGmSession session,String repository,Set<String> roles,boolean unrestricted,boolean definition,Map<String,CompiledRepositoryView> views){return new Scope(session,repository,roles,unrestricted,definition,views,graphLoader);}
    public void startMemory(){freshness().ensureJournal();}
    public void resetReadScopes(){freshness().clearScopes();}
    public java.util.List<dev.hiconic.pocidade.model.api.RepositoryCacheNotice> cacheNotices(String repository,Set<String> roles){
        if(repository==null||repository.isBlank())return java.util.List.of(RepositoryCacheNotifications.whole(null));
        var scope=new Scope(sessions.get(),repository,roles,unrestricted(),true,Map.of(),graphLoader);
        if(scope.owners.isEmpty())validateResolutionRepository(repository);
        return scope.owners.keySet().stream().map(RepositoryCacheNotifications::whole).toList();
    }
    public dev.hiconic.pocidade.model.api.RepositoryMemoryStatus memoryStatus(){var status=memory==null?dev.hiconic.pocidade.model.api.RepositoryMemoryStatus.T.create():memory.status();if(cacheNotifications!=null)status.setPendingNotices(cacheNotifications.pending());return status;}
    private final java.util.concurrent.atomic.AtomicLong routingEpoch=new java.util.concurrent.atomic.AtomicLong(),policyEpoch=new java.util.concurrent.atomic.AtomicLong();
    private record RoutingKey(String root,String group,String artifact,Boolean fetch,boolean catalog) {}
    private final EffectiveDescriptorService effectiveDescriptors=new EffectiveDescriptorService(this);
    private final ResolutionModelCaches resolutionModels=new ResolutionModelCaches();
    ResolutionModelCaches resolutionModels(){return resolutionModels;}
    EffectiveDescriptorService effectiveDescriptors(){return effectiveDescriptors;}
    synchronized ResourceSourceAccess resourceSources(){if(resourceSources==null)resourceSources=new ResourceSourceAccess(configuration==null?dev.hiconic.pocidade.model.configuration.PocidadeConfiguration.T.create():configuration,storageEvaluator);return resourceSources;}
    private ProxyCache proxyCache;
    private RepositorySyncService sync;
    public synchronized RepositorySyncService sync(){if(sync==null){if(proxyCache==null)throw new IllegalArgumentException("Sync storage is not configured");sync=new RepositorySyncService(sessions,mutationLock,this,new UpstreamSyncReflection(proxyCache));}return sync;}
    public void closeSync(){RepositorySyncService manager;synchronized(this){manager=sync;}if(manager!=null)manager.close();if(resourceSources!=null)resourceSources.close();}
    private RepositoryDeletionService deletions;
    synchronized RepositoryDeletionService deletions(){if(deletions==null)deletions=new RepositoryDeletionService(sessions,mutationLock,this,storageEvaluator).withResourceSources(resourceSources());return deletions;}
    private SelectionRuleService rules;
    private AccessPolicyService accessPolicyService;
    public synchronized AccessPolicyService accessPolicies(){if(accessPolicyService==null)accessPolicyService=new AccessPolicyService(sessions,mutationLock,this);return accessPolicyService;}
    public synchronized SelectionRuleService rules(){if(rules==null)rules=new SelectionRuleService(sessions,mutationLock,this);return rules;}
    private CleanupService cleanup;
    public synchronized CleanupService cleanup(){if(cleanup==null)cleanup=new CleanupService(sessions,mutationLock,this);return cleanup;}
    private RepositoryFreshness freshness;
    boolean unrestricted(){return !securityActive.getAsBoolean();}
    private RepositoryViewService views;
    public synchronized RepositoryViewService views(){if(views==null)views=new RepositoryViewService(this,sessions,mutationLock);return views;}

    public synchronized RepositoryFreshness freshness(){if(freshness==null)freshness=new RepositoryFreshness(sessions,securityActive,mutationLock,configuration==null?dev.hiconic.pocidade.model.configuration.PocidadeConfiguration.T.create():configuration);freshness.setGraphLoader(graphLoader);freshness.setMemory(memory);freshness.setViewPreparation((name,roles,force)->views().ensure(name,roles,force));freshness.setViewCompatibility((results,roles)->views().compatible(results,roles));return freshness;}
    private final MetadataProjectionCache metadataCache=new MetadataProjectionCache();
    private dev.hiconic.pocidade.model.configuration.PocidadeConfiguration configuration;
    public void setConfiguration(dev.hiconic.pocidade.model.configuration.PocidadeConfiguration configuration){this.configuration=configuration;if(this.resourceSources!=null)this.resourceSources.close();this.resourceSources=new ResourceSourceAccess(configuration,storageEvaluator);if(storageEvaluator!=null){this.proxyCache=new ProxyCache(sessions,storageEvaluator,mutationLock,configuration,freshness(),metadataCache).withResourceSources(resourceSources()).withReadInvalidation(routingEpoch::incrementAndGet);freshness().setSources(new RepositoryChangeSources(sessions,mutationLock,proxyCache));}}
    public ArtifactBrowser(Supplier<PersistenceGmSession> sessions, BooleanSupplier securityActive) {
        this(sessions, securityActive, new ReentrantLock(), null);
    }
    public ArtifactBrowser(Supplier<PersistenceGmSession> sessions, BooleanSupplier securityActive,
            Lock mutationLock, Supplier<Evaluator<ServiceRequest>> storageEvaluator) {
        this.sessions = sessions; this.securityActive = securityActive; this.mutationLock = mutationLock; this.storageEvaluator = storageEvaluator;
    }
    public dev.hiconic.pocidade.model.api.PublicationResult publish(dev.hiconic.pocidade.model.api.PublishRepositoryPart request,Set<String> roles)throws Exception {
        freshness().ensureJournal();
        return new RepositoryPublisher(sessions,storageEvaluator,mutationLock,configuration==null?dev.hiconic.pocidade.model.configuration.PocidadeConfiguration.T.create():configuration,unrestricted()).withResourceSources(resourceSources()).publish(request,roles);
    }
    public void validateResolutionRepository(String name) {
        List<Repository> found=sessions.get().query().entities(EntityQueryBuilder.from(Repository.T).where().property(Repository.name).eq(name).done()).list();
        if(found.isEmpty()){var reason=dev.hiconic.pocidade.model.reason.RepositoryNotFound.T.create();reason.setRepositoryName(name);reason.setText("Repository not found");throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}
        require(found.get(0).getFormat()==PackageFormat.maven,"Resolution requires a Maven repository");
    }
    public Maybe<?> part(ServiceRequestContext context, ArtifactPartRequest request) {
        var user = context == null ? null : context.findOrNull(UserSessionAspect.class);
        return partAction(request, user == null ? Set.of() : user.getEffectiveRoles());
    }
    public Maybe<?> partAction(ArtifactPartRequest request, Set<String> roles) {return partAction(request,roles,false);}
    private Maybe<?> partAction(ArtifactPartRequest request, Set<String> roles,boolean definition) {return partAction(request,roles,definition,null);}
    private Maybe<?> partAction(ArtifactPartRequest request,Set<String> roles,boolean definition,Scope supplied) {
        boolean deleting = request instanceof DeleteArtifactPart;
        if (deleting) {freshness().ensureJournal();mutationLock.lock();}
        try {
            ArtifactPartAddress selector = request.getPart();
            require(selector != null && selector.getArtifact() != null, "Complete part address required");
            ArtifactAddress address = selector.getArtifact();
            require(address.getRepositoryName()!=null && address.getGroupId()!=null && (selector.getFileName()!=null || address.getArtifactId()!=null),"Complete coordinate scope required");
            String selectedName=selector.getFileName();
            if(selectedName==null && address.getArtifactId()!=null && selector.getResolvedVersion()!=null && selector.getClassifier()!=null && selector.getType()!=null)selectedName=address.getArtifactId()+"-"+selector.getResolvedVersion()+(selector.getClassifier().isEmpty()?"":"-"+selector.getClassifier())+"."+selector.getType();
            if(selectedName!=null && ChecksumParts.algorithm(selectedName)!=null){
                validateFileName(selectedName);
                if(request instanceof DeleteArtifactPart)return Reasons.build(UnsupportedOperation.T).text("Checksum files are derived from their base content and cannot be deleted separately").toMaybe();
                if(request instanceof DownloadArtifactPart download){
                    var query=DownloadRepositoryFile.T.create();query.setRepositoryName(request.getRepositoryName()==null?address.getRepositoryName():request.getRepositoryName());query.setPath(address.getGroupId().replace('.','/')+"/"+(address.getArtifactId()==null?"":address.getArtifactId()+"/")+(address.getVersion()==null?"":address.getVersion()+"/")+selectedName);query.setFile(true);query.setFetch(false);query.setExpectedRevision(download.getExpectedRevision());query.setRangeStart(download.getRangeStart());query.setRangeEnd(download.getRangeEnd());query.setResolutionScope(request.getResolutionScope());return Maybe.complete(browse(query,roles,definition));
                }
            }
            if(EffectiveDescriptorService.file(address.getArtifactId(),address.getVersion()).equals(selectedName) || ("artifact".equals(selector.getClassifier()) && "yaml".equals(selector.getType()))){
                if(deleting)return Reasons.build(UnsupportedOperation.T).text("Effective descriptors are generated and cannot be deleted separately").toMaybe();
                String repository=request.getRepositoryName()==null?address.getRepositoryName():request.getRepositoryName();
                var syntheticScope=freshness().scopeFor(request.getResolutionScope(),repository,roles);
                var value=effective(syntheticScope,repository,address.getGroupId(),address.getArtifactId(),address.getVersion(),request.getResolutionScope());
                if(!value.inventory().getFile().getCanDownload())return Reasons.build(Forbidden.T).text("Effective descriptor download is not permitted").toMaybe();
                if(request instanceof PreviewArtifactPart preview){require(preview.getMaxBytes()>0&&preview.getMaxBytes()<=262144,"Invalid preview limit");try(var input=value.resource().openStream()){var bytes=input.readNBytes(preview.getMaxBytes()+1);var result=PartPreview.T.create();result.setText(new String(bytes,0,Math.min(bytes.length,preview.getMaxBytes()),StandardCharsets.UTF_8));result.setTruncated(bytes.length>preview.getMaxBytes());result.setLanguage("yaml");return Maybe.complete(result);}}
                if(request instanceof DownloadArtifactPart download){checkLogicalRevision(repository,download.getExpectedRevision(),value.inventory().getFile().getRevision());return Maybe.complete(rangeResource(value.resource(),download.getRangeStart(),download.getRangeEnd(),value.inventory().getFile().getSize()));}
                return Reasons.build(UnsupportedOperation.T).text("This action is not supported for an effective descriptor").toMaybe();
            }
            if(definition)freshness().validateScope(request.getResolutionScope(),request.getRepositoryName()==null?address.getRepositoryName():request.getRepositoryName(),roles);
            var scope = supplied!=null?supplied:definition?new Scope(sessions.get(),request.getRepositoryName()==null?address.getRepositoryName():request.getRepositoryName(),roles,unrestricted(),true,Map.of(),graphLoader):freshness().scopeFor(request.getResolutionScope(),request.getRepositoryName()==null?address.getRepositoryName():request.getRepositoryName(),roles);
            if(!deleting&&address.getArtifactId()!=null)scope=routeCoordinates(scope,request.getRepositoryName()==null?address.getRepositoryName():request.getRepositoryName(),address.getGroupId(),address.getArtifactId(),address.getVersion(),false,request.getResolutionScope());
            if(deleting)scope.memory=null; // Mutations must retain managed DB lookups.
            Part[] found={null};
            if(selector.getFileName()!=null) {
                validateFileName(selector.getFileName());
                for(NamedPart candidate:scope.named(address))if(candidate.getFileName().equals(selector.getFileName()))found[0]=candidate;
            } else {
                require(address.getVersion()!=null && selector.getClassifier()!=null && selector.getType()!=null && selector.getResolvedVersion()!=null,"Complete conventional part address required");
                scope.scan(address.getGroupId(),address.getArtifactId(),address.getVersion(),(artifact,parts)->{
                    if(!artifact.getRepository().getName().equals(address.getRepositoryName()))return true;
                    for(Part candidate:parts)if(!(candidate instanceof NamedPart) && candidate.getClassifier().equals(selector.getClassifier()) && candidate.getType().equals(selector.getType()) && candidate.getResolvedVersion().equals(selector.getResolvedVersion()))found[0]=candidate;
                    return false;
                });
            }
            Part part=found[0];
            if (part == null) return Reasons.build(NotFound.T).text("Artifact part not found in the selected repository scope").toMaybe();
            RepositoryAction action = deleting ? RepositoryAction.delete : RepositoryAction.download;
            if (!scope.eligible(part)) return Reasons.build(NotFound.T).text("Part is outside the selected repository content scope").toMaybe();
            if (!scope.allowed(part, action)) return Reasons.build(Forbidden.T).text("This account cannot " + action + " the selected part").toMaybe();
            if(part instanceof RepositoryMetadata metadata && scope.projectsMetadata() && (request instanceof DownloadArtifactPart || request instanceof PreviewArtifactPart)) {
                String logicalPath=metadata.getGroupId().replace('.','/')+"/"+(metadata.getArtifactId()==null?"":metadata.getArtifactId()+"/")+(metadata.getVersion()==null?"":metadata.getVersion()+"/")+metadata.getFileName();
                var projection=new MetadataProjection(scope,storageEvaluator,metadataCache,resourceSources()).project(logicalPath);
                if(projection!=null){checkLogicalRevision(request.getRepositoryName(),request instanceof DownloadArtifactPart d?d.getExpectedRevision():null,projection.file().getRevision());
                    if(request instanceof PreviewArtifactPart preview){require(preview.getMaxBytes()>0 && preview.getMaxBytes()<=262144,"Invalid preview limit");var result=PartPreview.T.create();result.setText(new String(projection.bytes(),0,Math.min(preview.getMaxBytes(),projection.bytes().length),StandardCharsets.UTF_8));result.setLanguage("xml");result.setTruncated(projection.bytes().length>preview.getMaxBytes());return Maybe.complete(result);}
                    return Maybe.complete(request instanceof DownloadArtifactPart ranged?rangeResource(projection.resource(),ranged.getRangeStart(),ranged.getRangeEnd(),projection.file().getSize()):projection.resource());}
            }
            String expected=request instanceof DownloadArtifactPart download?download.getExpectedRevision():request instanceof ArtifactArchiveRequest archive?archive.getExpectedRevision():null;
            if(expected!=null && !expected.equals(revision(part))) {
                var conflict=PartRevisionConflict.T.create();conflict.setRepositoryName(address.getRepositoryName());
                conflict.setExpectedRevision(expected);conflict.setActualRevision(revision(part));
                conflict.setText("The part changed; resolve it again before downloading");return conflict.asMaybe();
            }
            if (request instanceof DownloadArtifactPart || request instanceof PreviewArtifactPart || request instanceof ArtifactArchiveRequest) {
                String language=previewLanguage(type(part));
                if(request instanceof PreviewArtifactPart preview) {
                    require(preview.getMaxBytes()>0 && preview.getMaxBytes()<=262144,"Preview limit must be between 1 and 262144 bytes");
                    if(language==null)return Reasons.build(UnsupportedOperation.T).text("No text preview is available for this part type").toMaybe();
                }
                if (storageEvaluator == null) return Reasons.build(UnsupportedOperation.T).text("Resource storage is not configured").toMaybe();
                var range=request instanceof DownloadArtifactPart ranged?normalizeRange(ranged.getRangeStart(),ranged.getRangeEnd(),part.getSize()):null;
                Resource resource=resourceSources().resource(part,range);
                resource.setFileSize(range==null?part.getSize():range.getEnd()-range.getStart()+1);if(range!=null)resource.setMd5(null);
                if(request instanceof ArtifactArchiveRequest archive)return Maybe.complete(new ArchiveBrowser(configuration).process(resource,type(part),archive));
                if(request instanceof PreviewArtifactPart preview) {
                    try(var input=resource.openStream()) {
                        byte[] bytes=input.readNBytes(preview.getMaxBytes()+1);
                        var value=PartPreview.T.create();value.setText(new String(bytes,0,Math.min(bytes.length,preview.getMaxBytes()),StandardCharsets.UTF_8));
                        value.setLanguage(language);value.setTruncated(bytes.length>preview.getMaxBytes());return Maybe.complete(value);
                    }
                }
                String name = fileName(part);
                resource.setName(name); resource.setMimeType("application/octet-stream");
                return Maybe.complete(resource);
            }
            if (request instanceof DeleteArtifactPart delete) {
                if(part instanceof RepositoryMetadata)return Reasons.build(UnsupportedOperation.T).text("Managed Maven metadata cannot be deleted as an ordinary file").toMaybe();
                require(delete.getExpectedRevision() != null && !delete.getExpectedRevision().isBlank(), "Expected part revision required");
                String actual = revision(part);
                if (!actual.equals(delete.getExpectedRevision())) {
                    var reason = PartRevisionConflict.T.create(); reason.setRepositoryName(address.getRepositoryName());
                    reason.setExpectedRevision(delete.getExpectedRevision()); reason.setActualRevision(actual);
                    reason.setText("The part changed; reload it before deleting"); return reason.asMaybe();
                }
                // Part has no incoming references in the repository model. Payload/source may be shared and are retained.
                PayloadReferences.detach(scope.session,part);RepositoryJournal.changed(scope.session,part,false);scope.session.deleteEntity(part, DeleteMode.ignoreReferences); scope.session.commit();
                var result = ArtifactPartDeletion.T.create(); result.setDeleted(true); result.setPayloadRetained(true); return Maybe.complete(result);
            }
            return Reasons.build(UnsupportedOperation.T).text("Unsupported part action").toMaybe();
        } catch (UnsatisfiedMaybeTunneling e) { return e.getMaybe(); }
        catch (IllegalArgumentException e) { return Reasons.build(InvalidArgument.T).text(e.getMessage()).toMaybe(); }
        catch (Exception e) { return InternalError.from(e).asMaybe(); }
        finally { if (deleting) mutationLock.unlock(); }
    }
    static String revision(Part part) {
        try {
            List<String> fields = List.of(Objects.toString((Object) part.getId()), Objects.toString((Object) part.getSource().getId()),
                    Objects.toString(part.getSize()), Objects.toString(part.getCreatedAt() == null ? null : part.getCreatedAt().getTime()),
                    new TreeMap<>(part.getChecksums()).toString(), classifier(part), type(part), Objects.toString(part.getResolvedVersion(),""), fileName(part));
            String input = fields.stream().map(value -> value.length() + ":" + value).collect(java.util.stream.Collectors.joining());
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    public Maybe<?> process(ServiceRequestContext context, ArtifactBrowseRequest request) {
        var user = context == null ? null : context.findOrNull(UserSessionAspect.class);
        try {
            Set<String> roles = user == null ? Set.of() : user.getEffectiveRoles();
            return Maybe.complete(browse(request, roles));
        } catch (UnsatisfiedMaybeTunneling e) {
            if(user==null && securityActive.getAsBoolean() && e.getMaybe().whyUnsatisfied() instanceof Forbidden)
                return Reasons.build(com.braintribe.gm.model.security.reason.MissingCredentials.T).text("Authentication required to browse this repository path").toMaybe();
            return e.getMaybe();
        }
        catch (IllegalArgumentException e) { return Reasons.build(InvalidArgument.T).text(e.getMessage()).toMaybe(); }
        catch (Exception e) { return InternalError.from(e).asMaybe(); }
    }
    /** Proxy cache contents never prove exhaustive upstream part inventory. */
    public boolean hasCompleteInventory(String repositoryName,ArtifactCoordinates artifact,Set<String> roles){return hasCompleteInventory(repositoryName,artifact,roles,null);}
    public boolean hasCompleteInventory(String repositoryName,ArtifactCoordinates artifact,Set<String> roles,String token) {
        return hasCompleteInventory(freshness().scopeFor(token,repositoryName,roles),artifact);
    }
    private boolean hasCompleteInventory(Scope scope,ArtifactCoordinates artifact){
        var address=new RepositoryPolicies.Address(artifact.getGroupId(),artifact.getArtifactId(),artifact.getVersion(),null,null);
        return !scope.owners.isEmpty() && scope.owners.values().stream().noneMatch(repo->RepositoryNatures.proxy(repo)!=null && scope.eligible(repo.getName(),address));
    }
    public Object browse(ArtifactBrowseRequest request, Set<String> roles) {return browse(request,roles,false);}
    /** Internal sync assertions are obtained from authenticated inventory, never accepted from public requests. */
    Object browseSync(ListRepositoryPath request,Set<String> roles,Map<String,String> assertions){
        Scope scope=new Scope(sessions.get(),request.getRepositoryName(),roles,unrestricted(),false,Map.of(),graphLoader);scope.upstreamAssertions=Map.copyOf(assertions);return resolve(request,scope).inventory();
    }
    Object browseImport(ListRepositoryPath request,Set<String> roles,Map<String,String> assertions){Scope scope=freshness().scopeFor(request.getResolutionScope(),request.getRepositoryName(),roles);scope.upstreamAssertions=Map.copyOf(assertions);return resolve(request,scope).inventory();}
    RepositoryImportSource importSource(String repository,Set<String> roles){return new RepositoryImportSource(this,freshness().scopeFor(null,repository,roles),proxyCache);}
    String resultStorageId(){return configuration.getStorageId();}
    Object browseDefinition(ArtifactBrowseRequest request, Set<String> roles){return browse(request,roles,true);}
    private Object browse(ArtifactBrowseRequest request, Set<String> roles,boolean definition) {return browse(request,roles,definition,null);}
    Object browse(ArtifactBrowseRequest request,Set<String> roles,boolean definition,Scope supplied) {
        try(var resolutionTrace=ResolutionTrace.phase("api.browse",request.getRepositoryName(),request instanceof ListRepositoryPath p?p.getPath():request instanceof DownloadRepositoryFile d?d.getPath():"")){
        require(request.getPageOffset() >= 0 && request.getPageLimit() >= 0, "Pagination values must not be negative");
        if(definition)freshness().validateScope(request.getResolutionScope(),request.getRepositoryName(),roles);
        Scope scope = supplied!=null?supplied:definition?new Scope(sessions.get(),request.getRepositoryName(),roles,unrestricted(),true,Map.of(),graphLoader):freshness().scopeFor(request.getResolutionScope(),request.getRepositoryName(),roles);
        if(request instanceof ListRepositoryPath inventory)return resolve(inventory,scope).inventory();
        if(request instanceof DownloadRepositoryFile download)return selectDownload(download,roles,definition,scope).resource();
        if(request instanceof GetArtifactOverview overview) {
            require(overview.getGroupId()!=null && overview.getArtifactId()!=null,"Artifact coordinates required");
            Set<String> owners=new TreeSet<>();
            var selected=routeListings(scope,request.getRepositoryName(),request.getResolutionScope());
            selected.scan(overview.getGroupId(),overview.getArtifactId(),null,(artifact,parts)->{if(selected.visible(artifact,parts))owners.add(artifact.getRepository().getName());return true;});
            var result=ArtifactOverview.T.create();result.setRepositories(new ArrayList<>(owners));return result;
        }
        if (request instanceof SearchArtifacts search) return search(routeListings(scope,request.getRepositoryName(),request.getResolutionScope()), search);
        if (request instanceof ListArtifactParts parts) return parts(scope, parts);
        throw new IllegalArgumentException("Unknown artifact browse request");

        }
}
    record SelectedDownload(InventoryPart file,Resource resource) {}
    /** One request-local policy/read context; never shared across callers or worker threads. */
    final class ReadBatch {
        private final String repository,token;private final Set<String> roles;private Scope scope;private long policyVersion;private boolean anonymous;
        ReadBatch(String repository,String token,Set<String> roles){this.repository=repository;this.token=token;this.roles=Set.copyOf(roles);this.policyVersion=policyEpoch.get();this.scope=freshness().scopeFor(token,repository,roles);}
        private void checkLease(){
            long current=policyEpoch.get();
            if(policyVersion!=current){scope=freshness().scopeFor(token,repository,roles);policyVersion=current;inventoryScope=null;}
            freshness().checkReadLease(scope,token,repository);
        }
        private void check(ArtifactBrowseRequest request){require(Objects.equals(repository,request.getRepositoryName())&&Objects.equals(token,request.getResolutionScope()),"Read batch repository/scope mismatch");checkLease();}
        Object browse(ArtifactBrowseRequest request){check(request);return ArtifactBrowser.this.browse(request,roles,false,scope);}
        private String inventoryScope;private long inventoryGeneration;
        RepositoryInventory inventory(ArtifactCoordinates artifact){
            checkLease();
            if(token==null)return loadInventory(artifact);
            if(inventoryScope==null){inventoryScope=freshness().modelScope(token,repository);inventoryGeneration=freshness().watermark();}
            String identification=artifact.getGroupId()+":"+artifact.getArtifactId()+"#"+artifact.getVersion();
            return resolutionModels().inventory(inventoryScope,inventoryGeneration,identification,()->loadInventory(artifact));
        }
        private RepositoryInventory loadInventory(ArtifactCoordinates artifact){
            var selected=routeCoordinates(scope,repository,artifact.getGroupId(),artifact.getArtifactId(),artifact.getVersion(),false,token);
            var query=ListRepositoryPath.T.create();query.setRepositoryName(repository);query.setResolutionScope(token);query.setFetch(false);query.setPageLimit(0);query.setPath(artifact.getGroupId().replace('.','/')+"/"+artifact.getArtifactId()+"/"+artifact.getVersion()+"/");
            var projection=new MetadataProjection(selected,storageEvaluator,metadataCache,resourceSources());
            return new MavenInventory(selected,path->{var value=projection.potential(path);return value!=null&&value.browsable()?value.file():null;}).inspect(query,artifact);
        }
        InventoryPart effective(ArtifactCoordinates artifact,com.braintribe.model.artifact.compiled.CompiledArtifact compiled,Map<String,InventoryPart> inputs){
            checkLease();
            var selected=routeCoordinates(scope,repository,artifact.getGroupId(),artifact.getArtifactId(),artifact.getVersion(),false,token);
            if(!effectiveBrowsable(selected,artifact.getGroupId(),artifact.getArtifactId(),artifact.getVersion()))throw new UnsatisfiedMaybeTunneling(Reasons.build(Forbidden.T).text("Effective descriptor access is not permitted").toMaybe());
            var file=describeEffective(selected,repository,artifact.getGroupId(),artifact.getArtifactId(),artifact.getVersion());if(!file.getCanDownload())throw new UnsatisfiedMaybeTunneling(Reasons.build(Forbidden.T).text("Effective descriptor download is not permitted").toMaybe());
            var projection=effectiveDescriptors.remember(repository,token,selected,compiled,inputs);file.setPotential(false);file.setSize((long)projection.bytes().length);file.setRevision("effective-v1:"+projection.fingerprint());file.getChecksums().put("sha256",projection.sha256());file.setImmutable(projection.immutable());return file;
        }
        boolean hasCompleteInventory(ArtifactCoordinates artifact){checkLease();return ArtifactBrowser.this.hasCompleteInventory(scope,artifact);}
        SelectedDownload download(DownloadRepositoryFile request){check(request);try{return selectDownload(request,roles,false,scope);}catch(UnsatisfiedMaybeTunneling failure){if(anonymous&&securityActive.getAsBoolean()&&failure.getMaybe().whyUnsatisfied() instanceof Forbidden)throw new UnsatisfiedMaybeTunneling(Reasons.build(com.braintribe.gm.model.security.reason.MissingCredentials.T).text("Authentication required to browse this repository path").toMaybe());throw failure;}}
    }
    java.util.function.Function<ArtifactBrowseRequest,Object> scopedReader(String repository,String token,Set<String> roles){return readBatch(repository,token,roles)::browse;}
    ReadBatch readBatch(String repository,String token,Set<String> roles){return new ReadBatch(repository,token,roles);}
    ReadBatch readBatch(ServiceRequestContext context,String repository,String token){var user=context==null?null:context.findOrNull(UserSessionAspect.class);var batch=readBatch(repository,token,user==null?Set.of():user.getEffectiveRoles());batch.anonymous=user==null;return batch;}
    private SelectedDownload selectDownload(DownloadRepositoryFile download,Set<String> roles,boolean definition,Scope scope){
            var query=ListRepositoryPath.T.create();query.setRepositoryName(download.getRepositoryName());query.setPath(download.getPath());query.setFetch(download.getExpectedRevision()!=null?Boolean.FALSE:download.getFetch());query.setFile(download.getFile());query.setResolutionScope(download.getResolutionScope());
            var logical=resolve(query,scope);var inventory=logical.inventory();require(!inventory.getDirectory(),"A file path is required");var file=inventory.getFile();
            if(!file.getCanDownload())throw new UnsatisfiedMaybeTunneling(Reasons.build(Forbidden.T).text("Download is not permitted").toMaybe());
            checkLogicalRevision(download.getRepositoryName(),download.getExpectedRevision(),file.getRevision());
            if(logical.resource()!=null)return new SelectedDownload(file,rangeResource(logical.resource(),download.getRangeStart(),download.getRangeEnd(),file.getSize()));
            var physical=DownloadArtifactPart.T.create();physical.setRepositoryName(download.getRepositoryName());physical.setPart(file.getPart());physical.setExpectedRevision(file.getRevision());physical.setRangeStart(download.getRangeStart());physical.setRangeEnd(download.getRangeEnd());
            var result=partAction(physical,roles,definition,scope);if(result.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(result);return new SelectedDownload(file,(Resource)result.get());
    }
    private static com.braintribe.model.resourceapi.stream.range.StreamRange normalizeRange(Long start,Long end,long size){
        if(start==null&&end==null)return null;long first=start==null?0:start,last=end==null?size-1:Math.min(end,size-1);
        require(first>=0&&last>=first&&first<size,"Requested byte range is outside the file");return com.braintribe.model.resourceapi.stream.range.StreamRange.create(first,last);
    }
    private static Resource rangeResource(Resource original,Long start,Long end,long size){
        var range=normalizeRange(start,end,size);if(range==null)return original;
        var result=Resource.createTransient(()->new com.braintribe.utils.stream.RangeInputStream(original.openStream(),range.getStart(),range.getEnd()+1));result.setFileSize(range.getEnd()-range.getStart()+1);result.setName(original.getName());result.setMimeType(original.getMimeType());return result;
    }
    private Scope routeListings(Scope source,String root,String token){
        var result=source.union(List.of(source));source.useCatalogForRouting=true;result.useCatalogForRouting=true;var selected=new java.util.HashMap<String,Scope>();
        result.routing=address->{if(address.groupId()==null||address.artifactId()==null)return source;return selected.computeIfAbsent(address.groupId()+":"+address.artifactId(),key->routeCoordinates(source,root,address.groupId(),address.artifactId(),null,false,token));};return result;
    }
    Scope routeCoordinates(Scope scope,String root,String group,String artifact,String version,boolean fetch,String token){
        var request=ListRepositoryPath.T.create();request.setRepositoryName(root);request.setFetch(fetch);request.setResolutionScope(token);
        return route(scope,root,new MavenPath(group,artifact,version,"",null,null,null,false),request);
    }
    Scope route(Scope scope,String root,MavenPath parsed,ListRepositoryPath request){
        boolean memoize=!request.getRefreshMetadata()&&!request.getVerifyChecksum();
        long epoch=routingEpoch.get();var key=new RoutingKey(root,parsed.group(),parsed.artifact(),request.getFetch(),scope.useCatalogForRouting);
        if(memoize){
            if(scope.routingVersion!=epoch){scope.routingSelections.clear();scope.routingVersion=epoch;}
            var hit=scope.routingSelections.get(key);if(hit!=null)return hit.union(List.of(hit));
        }
        var selected=selectRoute(scope,root,parsed,request);
        if(memoize&&!selected.owners.isEmpty()&&epoch==routingEpoch.get())scope.routingSelections.put(key,selected.union(List.of(selected)));
        return selected;
    }
    private Scope selectRoute(Scope scope,String root,MavenPath parsed,ListRepositoryPath request){
        var selectedScope=scope.union(List.of(scope));selectedScope.allowMembershipRefresh=!Boolean.FALSE.equals(request.getFetch());
        return ExclusiveRouting.select(selectedScope,root,parsed.group(),parsed.artifact(),candidate->{
            var probe=ListRepositoryPath.T.create();probe.setRepositoryName(root);probe.setPath(parsed.group().replace('.','/')+"/"+parsed.artifact()+"/maven-metadata.xml");probe.setFile(true);probe.setFetch(request.getFetch());probe.setResolutionScope(request.getResolutionScope());probe.setRefreshMetadata(request.getRefreshMetadata());
            // Filter/authorization eligibility is checked before any upstream request.
            var address=new RepositoryPolicies.Address(parsed.group(),parsed.artifact(),null,null,null);
            candidate.owners.keySet().removeIf(owner->!candidate.eligible(owner,address));
            candidate.paths.keySet().retainAll(candidate.owners.keySet());if(candidate.owners.isEmpty())return false;
            if(candidate.owners.keySet().stream().anyMatch(owner->candidate.known(owner,address)))return true;
            if(proxyCache!=null)proxyCache.ensure(candidate,probe);
            var projection=new MetadataProjection(candidate,storageEvaluator,metadataCache,resourceSources()).project(probe.getPath());
            try{return projection!=null&&!UpstreamMetadata.versions(projection.bytes()).isEmpty();}catch(Exception invalid){throw new IllegalArgumentException("Invalid artifact version metadata",invalid);}
        });
    }

    private boolean effectiveBrowsable(Scope scope,String group,String artifact,String version){var address=new RepositoryPolicies.Address(group,artifact,version,"artifact","yaml");return scope.owners.keySet().stream().anyMatch(owner->scope.eligible(owner,address)&&scope.rank(owner,address,RepositoryAction.browse,scope.roles)!=Integer.MAX_VALUE);}
    private Logical effective(Scope scope,String repository,String group,String artifact,String version,String token){
        require(group!=null&&artifact!=null&&version!=null,"A versioned artifact is required for an effective descriptor");
        var address=new RepositoryPolicies.Address(group,artifact,version,"artifact","yaml");
        boolean browse=scope.owners.keySet().stream().anyMatch(owner->scope.eligible(owner,address)&&scope.rank(owner,address,RepositoryAction.browse,scope.roles)!=Integer.MAX_VALUE);
        boolean download=scope.owners.keySet().stream().anyMatch(owner->scope.eligible(owner,address)&&scope.rank(owner,address,RepositoryAction.download,scope.roles)!=Integer.MAX_VALUE);
        if(!browse&&!download)throw new UnsatisfiedMaybeTunneling(Reasons.build(Forbidden.T).text("Effective descriptor access is not permitted").toMaybe());
        var outcome=effectiveDescriptors.get(repository,group,artifact,version,token,scope);if(outcome.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(outcome);var projection=outcome.get();
        var file=describeEffective(scope,repository,group,artifact,version);file.setPotential(false);file.setSize((long)projection.bytes().length);file.setRevision("effective-v1:"+projection.fingerprint());file.setImmutable(projection.immutable());file.getChecksums().put("sha256",projection.sha256());
        var inventory=RepositoryInventory.T.create();inventory.setRepositoryName(repository);inventory.setPath(file.getPath());inventory.setFile(file);var resource=projection.resource();resource.setName(file.getName());return new Logical(inventory,resource);
    }
    private boolean hasBrowsablePom(Scope scope,String group,String artifact,String version){
        boolean[] found={false};scope.scan(group,artifact,version,(owner,parts)->{found[0]=parts.stream().anyMatch(p->!(p instanceof NamedPart)&&"pom".equals(type(p))&&classifier(p).isEmpty()&&scope.allowed(p,RepositoryAction.browse)&&scope.allowed(p,RepositoryAction.download));return !found[0];});return found[0];
    }
    private InventoryPart describeEffective(Scope scope,String repository,String group,String artifact,String version){
        var address=new RepositoryPolicies.Address(group,artifact,version,"artifact","yaml");
        boolean download=scope.owners.keySet().stream().anyMatch(owner->scope.eligible(owner,address)&&scope.rank(owner,address,RepositoryAction.download,scope.roles)!=Integer.MAX_VALUE);
        var file=InventoryPart.T.create();String filename=EffectiveDescriptorService.file(artifact,version);file.setName(filename);file.setPath(group.replace('.','/')+"/"+artifact+"/"+version+"/"+filename);file.setClassifier("artifact");file.setType("yaml");file.setLiteral(false);file.setGenerated(true);file.setCanDownload(download);file.setPotential(true);
        var coordinates=ArtifactAddress.T.create();coordinates.setRepositoryName(repository);coordinates.setGroupId(group);coordinates.setArtifactId(artifact);coordinates.setVersion(version);var selector=ArtifactPartAddress.T.create();selector.setArtifact(coordinates);selector.setClassifier("artifact");selector.setType("yaml");selector.setResolvedVersion(version);file.setPart(selector);
        return file;
    }
    private record Logical(RepositoryInventory inventory,Resource resource) {}
    private Logical resolve(ListRepositoryPath request,Scope initial) {
        Scope scope=initial;String path=Objects.toString(request.getPath(),"");
        String normalized=MavenInventory.normalize(path);
        String checksumBase=ChecksumParts.base(normalized);
        if(checksumBase!=null && ChecksumParts.algorithm(checksumBase)!=null)throw new UnsatisfiedMaybeTunneling(Reasons.build(NotFound.T).text("Checksums of checksum files are not provided").toMaybe());
        if(checksumBase!=null && !path.endsWith("/")) {
            var baseRequest=ListRepositoryPath.T.create();baseRequest.setRepositoryName(request.getRepositoryName());baseRequest.setPath(checksumBase);baseRequest.setFile(true);baseRequest.setFetch(request.getFetch());baseRequest.setVerifyChecksum(request.getVerifyChecksum());baseRequest.setRefreshMetadata(request.getRefreshMetadata());baseRequest.setResolutionScope(request.getResolutionScope());
            var base=resolve(baseRequest,scope).inventory();
            if(!base.getDirectory() && base.getFile().getChecksums().containsKey(ChecksumParts.algorithm(normalized))) {
                var file=ChecksumParts.file(base.getFile(),ChecksumParts.algorithm(normalized));var inventory=RepositoryInventory.T.create();inventory.setRepositoryName(request.getRepositoryName());inventory.setPath(normalized);inventory.setFile(file);
                byte[] bytes=(file.getValue()+"\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII);var resource=Resource.createTransient(()->new java.io.ByteArrayInputStream(bytes));resource.setName(file.getName());resource.setFileSize((long)bytes.length);resource.setMimeType("text/plain");return new Logical(inventory,resource);
            }
        }
        MavenPath routingPath=null;try{if(!path.endsWith("/"))routingPath=MavenPath.parse(normalized);}catch(IllegalArgumentException directory){if(Boolean.TRUE.equals(request.getFile()))throw directory;}
        if(routingPath!=null&&routingPath.artifact()!=null)scope=route(scope,request.getRepositoryName(),routingPath,request);
        if(routingPath!=null && EffectiveDescriptorService.matches(routingPath))return effective(scope,request.getRepositoryName(),routingPath.group(),routingPath.artifact(),routingPath.version(),request.getResolutionScope());
        int suffix=normalized.lastIndexOf("maven-metadata.xml.");
        var upstream=request;
        if(scope.projectsMetadata() && suffix>=0) {upstream=ListRepositoryPath.T.create();upstream.setRepositoryName(request.getRepositoryName());upstream.setFetch(request.getFetch());upstream.setResolutionScope(request.getResolutionScope());upstream.setVerifyChecksum(request.getVerifyChecksum());upstream.setRefreshMetadata(request.getRefreshMetadata());upstream.setPath(normalized.substring(0,suffix)+"maven-metadata.xml");}
        if(proxyCache!=null && proxyCache.ensure(scope,upstream)){
            var refreshed=new Scope(sessions.get(),request.getRepositoryName(),scope.roles,scope.unrestricted,scope.definition,scope.viewResults,graphLoader);
            freshness().inheritProof(scope,refreshed,request.getResolutionScope(),request.getRepositoryName());refreshed.memory=scope.memory;var selected=scope;refreshed.owners.keySet().retainAll(selected.owners.keySet());refreshed.paths.clear();refreshed.paths.putAll(selected.paths);scope=refreshed;
        }
        var metadata=new MetadataProjection(scope,storageEvaluator,metadataCache,resourceSources());
        MetadataProjection.Projection generated=path.endsWith("/")?null:metadata.sidecar(normalized);
        if(generated==null && !path.endsWith("/"))generated=metadata.project(normalized);
        if(generated!=null){var result=RepositoryInventory.T.create();result.setRepositoryName(request.getRepositoryName());result.setPath(normalized);result.setFile(generated.file());return new Logical(result,generated.resource());}
        scope=routeListings(scope,request.getRepositoryName(),request.getResolutionScope());
        var listingMetadata=new MetadataProjection(scope,storageEvaluator,metadataCache,resourceSources());
        final Scope selectedScope=scope;
        var result=new MavenInventory(scope,key->{var value=listingMetadata.potential(key);return value!=null && value.browsable()?value.file():null;},location->{if(!effectiveBrowsable(selectedScope,location.getGroupId(),location.getArtifactId(),location.getVersion())||!hasBrowsablePom(selectedScope,location.getGroupId(),location.getArtifactId(),location.getVersion()))return null;return describeEffective(selectedScope,request.getRepositoryName(),location.getGroupId(),location.getArtifactId(),location.getVersion());}).inspect(request);

        return new Logical(result,null);
    }
    private static void checkLogicalRevision(String repository,String expected,String actual){if(expected!=null && !expected.equals(actual)){var reason=PartRevisionConflict.T.create();reason.setRepositoryName(repository);reason.setExpectedRevision(expected);reason.setActualRevision(actual);reason.setText("Logical file changed; resolve it again before downloading");throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}}
    public ArtifactCoordinateSuggestions completeCoordinates(CompleteArtifactCoordinates request,Set<String> roles){
        require(request.getRepositoryName()!=null&&!request.getRepositoryName().isBlank(),"Repository required");
        var completion=new ArtifactCoordinateCompletion(request.getPrefix());
        var scope=routeListings(freshness().scopeFor(request.getResolutionScope(),request.getRepositoryName(),roles),request.getRepositoryName(),request.getResolutionScope());
        scope.scan(completion.exactGroup(),completion.exactArtifact(),null,(artifact,parts)->{
            if(artifact.getState()==PublicationState.published&&scope.visible(artifact,parts))completion.accept(artifact.getGroupId(),artifact.getArtifactId(),artifact.getVersion());
            return true;
        });
        return completion.result();
    }
    private ArtifactSearchPage search(Scope scope, SearchArtifacts request) {
        require(request.getMode() != null, "Search mode required");
        String query = Objects.toString(request.getQuery(), "").trim().toLowerCase(Locale.ROOT);
        require(query.length() <= 256, "Search text exceeds 256 characters");
        String[] terms = query.isEmpty() ? new String[0] : query.split("\\s+");
        require(terms.length <= 12, "Search text contains too many terms");
        Set<RuleEvaluator.ArtifactKey> selected=null;
        if(request.getSelectionRuleId()!=null){
            String repository=RepositoryNamePatterns.wildcard(request.getRepositoryName())?null:request.getRepositoryName();
            var snapshot=rules().captureForSearch(request.getSelectionRuleId(),repository,scope.roles);
            var universe=new LinkedHashSet<RuleEvaluator.ArtifactKey>();
            scope.scan(null,null,null,(artifact,parts)->{if(artifact.getState()==PublicationState.published&&scope.visible(artifact,parts)){require(universe.size()<100000,"Search rule evaluation exceeds 100000 known versions");universe.add(new RuleEvaluator.ArtifactKey(artifact.getGroupId(),artifact.getArtifactId(),artifact.getVersion()));}return true;});
            selected=rules().evaluateSnapshot(snapshot.payload(),repository,scope.roles,universe).selected();
        }
        final Set<RuleEvaluator.ArtifactKey> selection=selected;
        boolean grouped = request.getMode() == ArtifactSearchMode.artifacts;
        require(request.getOrderBy()!=null,"Artifact ordering required");
        boolean collectForVersionSort=grouped && request.getOrderBy()==ArtifactOrder.version;
        Page<ArtifactSearchRow> page = collectForVersionSort ? new Page<>(0,0) : new Page<>(request);
        ArtifactSearchRow[] pending = {null};
        String[] previous = {null};
        BooleanSupplier flush = () -> {
            var value = pending[0]; pending[0] = null;
            return value == null || page.add(() -> value);
        };
        scope.scan(request.getGroupId(), request.getArtifactId(), request.getVersion(),
                collectForVersionSort?ArtifactOrder.groupId:request.getOrderBy(),!collectForVersionSort && request.getDescending(), (artifact, parts) -> {
            String key = artifact.getGroupId() + "\0" + artifact.getArtifactId() + (grouped ? "" : "\0" + artifact.getVersion());
            if (!key.equals(previous[0])) {
                if (!flush.getAsBoolean()) return false;
                previous[0] = key;
            }
            String text = (artifact.getGroupId() + " " + artifact.getArtifactId() + " " + artifact.getVersion()).toLowerCase(Locale.ROOT);
            if (Arrays.stream(terms).anyMatch(term -> !text.contains(term)) || !scope.visible(artifact, parts) || selection!=null&&!selection.contains(new RuleEvaluator.ArtifactKey(artifact.getGroupId(),artifact.getArtifactId(),artifact.getVersion()))) return true;
            if (pending[0] == null) {
                if (grouped) { var group = ArtifactGroup.T.create(); group.setVersions(new ArrayList<>()); pending[0] = group; }
                else { var version = ArtifactVersionInfo.T.create(); version.setVersion(artifact.getVersion()); version.setOccurrences(new ArrayList<>()); pending[0] = version; }
                pending[0].setGroupId(artifact.getGroupId()); pending[0].setArtifactId(artifact.getArtifactId());
            }
            if (pending[0] instanceof ArtifactGroup group) {
                var versions = group.getVersions();
                if (versions.isEmpty() || !versions.get(versions.size() - 1).equals(artifact.getVersion())) versions.add(artifact.getVersion());
            } else if (pending[0] instanceof ArtifactVersionInfo version) {
                var occurrence = ArtifactOccurrence.T.create(); occurrence.setAddress(address(artifact)); occurrence.setState(artifact.getState());
                occurrence.setReleaseMarkers(new HashSet<>(artifact.getReleaseMarkers())); version.getOccurrences().add(occurrence);
            }
            return true;
        });
        flush.getAsBoolean();
        if(collectForVersionSort) {
            Comparator<ArtifactSearchRow> comparator=Comparator.comparing(row->((ArtifactGroup)row).getVersions().get(0));
            if(request.getDescending())comparator=comparator.reversed();
            page.items.sort(comparator.thenComparing(ArtifactSearchRow::getGroupId).thenComparing(ArtifactSearchRow::getArtifactId));
            int start=Math.min(request.getPageOffset(),page.items.size());
            int end=request.getPageLimit()==0?page.items.size():(int)Math.min(page.items.size(),(long)start+request.getPageLimit());
            var result=ArtifactSearchPage.T.create();result.setRows(new ArrayList<>(page.items.subList(start,end)));result.setHasMore(end<page.items.size());return result;
        }
        var result = ArtifactSearchPage.T.create(); result.setRows(page.items); result.setHasMore(page.more); return result;
    }
    private ArtifactPartPage parts(Scope suppliedScope,ListArtifactParts request) {
        ArtifactAddress address=request.getArtifact();
        require(address!=null && address.getRepositoryName()!=null && address.getGroupId()!=null && address.getArtifactId()!=null,"Complete coordinate scope required");
        final Scope scope=routeCoordinates(request.getRepositoryName()==null?new Scope(suppliedScope.session,address.getRepositoryName(),suppliedScope.roles,suppliedScope.unrestricted,suppliedScope.definition,suppliedScope.viewResults,graphLoader):suppliedScope,request.getRepositoryName()==null?address.getRepositoryName():request.getRepositoryName(),address.getGroupId(),address.getArtifactId(),address.getVersion(),false,request.getResolutionScope());
        List<Part> files=new ArrayList<>(scope.named(address));
        if(address.getVersion()!=null)scope.scan(address.getGroupId(),address.getArtifactId(),address.getVersion(),(artifact,parts)->{
            if(artifact.getRepository().getName().equals(address.getRepositoryName()))files.addAll(parts.stream().filter(p->!(p instanceof NamedPart)).toList());return true;
        });
        if(scope.graphs!=null){var hydrated=scope.graphs.parts(scope.session,files);files.clear();files.addAll(hydrated);}
        InventoryPart effectiveFile=null;
        if(address.getVersion()!=null && effectiveBrowsable(scope,address.getGroupId(),address.getArtifactId(),address.getVersion()) && files.stream().anyMatch(p->!(p instanceof NamedPart)&&"pom".equals(type(p))&&classifier(p).isEmpty()&&scope.allowed(p,RepositoryAction.browse)&&scope.allowed(p,RepositoryAction.download))){
            effectiveFile=describeEffective(scope,request.getRepositoryName()==null?address.getRepositoryName():request.getRepositoryName(),address.getGroupId(),address.getArtifactId(),address.getVersion());
        }
        final InventoryPart generatedDescriptor=effectiveFile;
        Part synthetic=null;
        if(generatedDescriptor!=null){synthetic=Part.T.create();var owner=Artifact.T.create();owner.setGroupId(address.getGroupId());owner.setArtifactId(address.getArtifactId());owner.setVersion(address.getVersion());synthetic.setArtifact(owner);synthetic.setClassifier("artifact");synthetic.setType("yaml");synthetic.setSize(generatedDescriptor.getSize());synthetic.setResolvedVersion(address.getVersion());files.add(synthetic);}
        final Part syntheticPart=synthetic;
        files.sort(partComparator(request.getOrderBy(),request.getDescending()));
        Page<ArtifactPartInfo> page=new Page<>(request);
        var metadataProjection=new MetadataProjection(scope,storageEvaluator,metadataCache,resourceSources());
        for(Part part:files) {
            if(part==syntheticPart){if(!page.add(()->{var info=ArtifactPartInfo.T.create();info.setClassifier("artifact");info.setType("yaml");info.setFileName(generatedDescriptor.getName());info.setLiteral(false);info.setResolvedVersion(address.getVersion());info.setSize(generatedDescriptor.getSize());info.setChecksums(generatedDescriptor.getChecksums());info.setRevision(generatedDescriptor.getRevision());info.setPotential(true);info.setCode("artifact:yaml");info.setCanPreview(generatedDescriptor.getCanDownload());info.setCanDownload(generatedDescriptor.getCanDownload());info.setCanDelete(false);return info;}))break;continue;}
            if(!scope.allowed(part,RepositoryAction.browse))continue;
            if(!page.add(()->{
                var info=ArtifactPartInfo.T.create();info.setClassifier(classifier(part));info.setType(type(part));
                info.setFileName(fileName(part));info.setLiteral(part instanceof NamedPart);info.setMetadata(part instanceof RepositoryMetadata);
                info.setResolvedVersion(part.getResolvedVersion());info.setSize(part.getSize());info.setChecksums(new HashMap<>(part.getChecksums()));
                info.setCreatedAt(part.getCreatedAt());info.setRevision(revision(part));info.setCode(part instanceof NamedPart?fileName(part):classifier(part)+":"+type(part));
                info.setCanDownload(scope.allowed(part,RepositoryAction.download));
                if(part instanceof RepositoryMetadata metadata && scope.projectsMetadata() && info.getCanDownload()) {
                    String path=metadata.getGroupId().replace('.','/')+"/"+(metadata.getArtifactId()==null?"":metadata.getArtifactId()+"/")+(metadata.getVersion()==null?"":metadata.getVersion()+"/")+metadata.getFileName();
                    var projected=metadataProjection.potential(path);if(projected!=null){info.setPotential(true);info.setSize(projected.file().getSize());info.setChecksums(projected.file().getChecksums());info.setRevision(projected.file().getRevision());info.setCreatedAt(null);}
                }
                info.setCanPreview(previewLanguage(type(part))!=null && info.getCanDownload());
                info.setCanDelete(!(part instanceof RepositoryMetadata) && scope.allowed(part,RepositoryAction.delete));return info;
            }))break;
        }
        var result=ArtifactPartPage.T.create();result.setParts(page.items);result.setHasMore(page.more);return result;
    }
    public static void validateFileName(String name) {
        require(!name.isBlank() && !name.equals(".") && !name.equals("..") && name.indexOf('/')<0 && name.indexOf('\\')<0 && name.chars().noneMatch(Character::isISOControl),"A literal filename must be a single safe path segment");
    }
    public static String fileName(Part part) {
        if(part instanceof NamedPart named)return named.getFileName();
        return part.getArtifact().getArtifactId()+"-"+part.getResolvedVersion()+(part.getClassifier().isEmpty()?"":"-"+part.getClassifier())+"."+part.getType();
    }
    public static String classifier(Part part) {
        if(!(part instanceof NamedPart named))return part.getClassifier();
        String name=named.getFileName();int dot=name.lastIndexOf('.');return dot>0?name.substring(0,dot):name;
    }
    public static String type(Part part) {
        if(!(part instanceof NamedPart named))return part.getType();
        String name=named.getFileName();int dot=name.lastIndexOf('.');return dot>0?name.substring(dot+1):"";
    }
    static String previewLanguage(String type) {
        if(type.equals("pom") || type.equals("xml") || type.endsWith(".xml"))return "xml";
        if(type.equals("json"))return "json";
        if(type.equals("yaml")||type.equals("yml"))return "yaml";
        if(type.equals("properties"))return "properties";
        if(Set.of("txt","md","yaml","yml","java","js","ts","asc","sha1","sha256","sha512","md5").contains(type)
                || type.matches(".*\\.(sha1|sha256|sha512|md5|asc)"))return "plaintext";
        return null;
    }
    public static Comparator<Part> partComparator(PartOrder order,boolean descending) {
        require(order!=null,"Part ordering required");
        Comparator<Part> natural=Comparator.<Part>comparingInt(ArtifactBrowser::naturalRank).thenComparing(ArtifactBrowser::classifier).thenComparing(ArtifactBrowser::type).thenComparing(ArtifactBrowser::fileName);
        if(order==PartOrder.natural)return natural;
        Comparator<Part> selected=switch(order) {
            case classifier->Comparator.comparing(ArtifactBrowser::classifier);
            case type->Comparator.comparing(ArtifactBrowser::type);
            case size->Comparator.comparing(Part::getSize,Comparator.nullsLast(Comparator.naturalOrder()));
            case createdAt->Comparator.comparing(Part::getCreatedAt,Comparator.nullsLast(Comparator.naturalOrder()));
            default->natural;
        };
        Comparator<Part> directed=(descending?selected.reversed():selected).thenComparing(natural);
        // Unknown synthetic values remain last in either direction.
        if(order==PartOrder.size)return Comparator.<Part,Boolean>comparing(p->p.getSize()==null).thenComparing(directed);
        if(order==PartOrder.createdAt)return Comparator.<Part,Boolean>comparing(p->p.getCreatedAt()==null).thenComparing(directed);
        return directed;
    }
    private static int naturalRank(Part part) {return naturalRank(classifier(part),type(part),part instanceof RepositoryMetadata,part instanceof NamedPart);}
    public static int naturalRank(String classifier,String extension,boolean metadata,boolean literal) {
        if("artifact".equals(classifier)&&"yaml".equals(extension))return -10;
        if("publish-complete".equals(extension)||"publish-complete".equals(classifier))return 100;
        if(metadata)return 45;if(literal)return 60;String type=extension.split("\\.")[0];
        if(type.equals("pom"))return 0;if(classifier.isEmpty() && Set.of("jar","war","ear","zip","tar").contains(type))return 10;
        if(classifier.isEmpty())return 20;if(classifier.equals("sources"))return 30;if(classifier.equals("javadoc"))return 40;return 50;
    }
    private static ArtifactAddress address(Artifact artifact) {
        var address = ArtifactAddress.T.create(); address.setRepositoryName(artifact.getRepository().getName());
        address.setGroupId(artifact.getGroupId()); address.setArtifactId(artifact.getArtifactId()); address.setVersion(artifact.getVersion()); return address;
    }
    private static void require(boolean valid, String message) { if (!valid) throw new IllegalArgumentException(message); }
    private static class Page<E> {
        final List<E> items = new ArrayList<>(); final int offset, limit; long index; boolean more;
        Page(ArtifactBrowseRequest request) { this(request.getPageOffset(),request.getPageLimit()); }
        Page(int offset,int limit){this.offset=offset;this.limit=limit;}
        boolean add(Supplier<E> value) {
            if (index++ < offset) return true;
            if (limit > 0 && items.size() == limit) { more = true; return false; }
            items.add(value.get()); return true;
        }
    }
    static class Scope {
        RepositoryMemory memory;
        RepositoryFreshness.AccessProof freshnessProof;
        Map<String,String> upstreamAssertions=Map.of();
        final PersistenceGmSession session;
        record Branch(List<Repository> repositories,List<ArtifactFilter> filters,int order,boolean sealed,List<RepositoryDelegate> edges) {}
        final Map<String, List<Branch>> paths = new HashMap<>();
        private int branchOrder;
        private final Map<ArtifactFilter,java.util.function.Function<RepositoryPolicies.Address,ArtifactFilters.Match>> compiled=new IdentityHashMap<>();
        private boolean permits(ArtifactFilter filter,RepositoryPolicies.Address address){return compiled.computeIfAbsent(filter,ArtifactFilters::compile).apply(address)!=ArtifactFilters.Match.no;}
        boolean virtual;
        boolean projectsMetadata(){return true;}
        boolean requiresMetadataProjection(){return definition || virtual || paths.values().stream().flatMap(List::stream).anyMatch(branch->!branch.filters().isEmpty());}
        final Map<String,Repository> entrypoints;
        final Map<String, Repository> owners = new LinkedHashMap<>();
        final Set<String> roles; final boolean unrestricted; final boolean definition;
        final Map<String,CompiledRepositoryView> viewResults;
        // Thread-confined, request-owned selections only. Cached snapshots are never handed
        // directly to callers; hits receive lightweight copies of the selected policy paths.
        private long routingVersion=-1;
        private final Map<RoutingKey,Scope> routingSelections=new LinkedHashMap<>(16,.75f,true){
            @Override protected boolean removeEldestEntry(Map.Entry<RoutingKey,Scope> eldest){return size()>1024;}
        };
        Scope(PersistenceGmSession session, String filter, Set<String> roles, boolean unrestricted) {this(session,filter,roles,unrestricted,false);}
        Scope(PersistenceGmSession session,String filter,Set<String> roles,boolean unrestricted,boolean definition){this(session,filter,roles,unrestricted,definition,Map.of());}
        Scope(PersistenceGmSession session,String filter,Set<String> roles,boolean unrestricted,boolean definition,Map<String,CompiledRepositoryView> viewResults){this(session,filter,roles,unrestricted,definition,viewResults,null);}
        final RepositoryGraphLoader graphs;
        long policyLibraryRevision;
        Map<String,AccessPolicyNode> accessPolicies=new HashMap<>();
        Map<String,AccessPolicySnapshot> accessLookups=new HashMap<>();
        Set<String> accessErrors=new HashSet<>();
        RepositoryPolicies.Decision decide(Repository repository,Set<String> actorRoles,RepositoryAction action,RepositoryPolicies.Address address){
            if(unrestricted)return new RepositoryPolicies.Decision(true,"privileged-access");
            if(accessErrors.contains(repository.getName())||!accessPolicies.containsKey(repository.getName()))return new RepositoryPolicies.Decision(false,"invalid-access-policy");
            return accessLookups.get(repository.getName()).decide(actorRoles,action,address);
        }
        boolean branchAllowed(Branch branch,Set<String> actorRoles,RepositoryAction action,RepositoryPolicies.Address address){
            if(unrestricted)return true;
            return RepositoryDelegation.allowed(branch.repositories(),branch.edges(),action,repository->decide(repository,actorRoles,action,address).allowed());
        }

        Scope(PersistenceGmSession session,String filter,Set<String> roles,boolean unrestricted,boolean definition,Map<String,CompiledRepositoryView> viewResults,RepositoryGraphLoader graphs){
        try(var resolutionTrace=ResolutionTrace.phase("scope.build",filter,"")){
            this.graphs=graphs;
            this.viewResults=Map.copyOf(viewResults);this.definition=definition;
            this.session = session; this.roles = roles; this.unrestricted = unrestricted;
            var repositoryQuery=EntityQueryBuilder.from(Repository.T);
            if(filter!=null&&!filter.isBlank()&&!RepositoryNamePatterns.wildcard(filter))repositoryQuery.where().property(Repository.name).eq(filter);
            List<Repository> repos = readQueries().entities(repositoryQuery.done()).list();
            if(graphs!=null)repos=graphs.repositories(session,repos);
            var entries=new HashMap<String,Repository>();for(var repo:repos)entries.put(repo.getName(),repo);entrypoints=Map.copyOf(entries);
            List<RepositorySecurity> policies = readQueries().entities(EntityQueryBuilder.from(RepositorySecurity.T).where().property(RepositorySecurity.key).eq("global").done()).list();
            policyLibraryRevision=policies.isEmpty()?0:policies.get(0).getRevision();
            var allPolicyRepositories=new HashMap<String,Repository>();for(var repo:repos)allPolicyRepositories.put(repo.getName(),repo);
            for(var repo:repos)accessPolicies.put(repo.getName(),repo.getAccessPolicy()==null?AccessPolicyEvaluator.legacy(repo.getRules()):repo.getAccessPolicy());

            var repositoryMatches=RepositoryNamePatterns.scope(filter);
            for (Repository repo : repos) {
                if (repo.getFormat() != PackageFormat.maven) continue;
                if (filter == null || filter.isBlank()) { if (RepositoryNatures.stored(repo)!=null) collect(repo, List.of(), List.of()); }
                else if (repositoryMatches.test(repo.getName())) {virtual|=RepositoryNatures.composite(repo)!=null || RepositoryNatures.view(repo)!=null;collect(repo, List.of(), List.of());}
            }
            for(var branches:paths.values())for(var branch:branches)for(var repo:branch.repositories()){allPolicyRepositories.put(repo.getName(),repo);accessPolicies.computeIfAbsent(repo.getName(),key->repo.getAccessPolicy()==null?AccessPolicyEvaluator.legacy(repo.getRules()):repo.getAccessPolicy());}
            if(!unrestricted)for(var entry:accessPolicies.entrySet())try{accessLookups.put(entry.getKey(),graphs==null?new AccessPolicySnapshot(session,List.of(entry.getValue())):graphs.accessPolicies.get(session,allPolicyRepositories.get(entry.getKey()),policies.isEmpty()?0:policies.get(0).getRevision(),entry.getValue()));}catch(RuntimeException invalid){accessErrors.add(entry.getKey());}


        }
}
        void collect(Repository repo,List<Repository> ancestors,List<ArtifactFilter> inherited) {collect(repo,ancestors,inherited,false,List.of());}
        void collect(Repository repo,List<Repository> ancestors,List<ArtifactFilter> inherited,boolean sealed,List<RepositoryDelegate> edges) {
            if(ancestors.stream().anyMatch(r->r.getName().equals(repo.getName()))){var reason=dev.hiconic.pocidade.model.reason.RepositoryCycle.T.create();reason.setRepositoryName(ancestors.get(0).getName());reason.setMemberName(repo.getName());reason.setText("Repository cycle: "+ancestors.stream().map(Repository::getName).collect(java.util.stream.Collectors.joining(" -> "))+" -> "+repo.getName());throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}
            var path=new ArrayList<>(ancestors);path.add(repo);
            if(RepositoryNatures.get(repo) instanceof StoredNature stored) {
                Repository physical=repo;
                var filters=new ArrayList<>(inherited);if(!definition && stored instanceof UpstreamNature upstream && upstream.getArtifactFilter()!=null)filters.add(upstream.getArtifactFilter());
                owners.putIfAbsent(repo.getName(),physical);paths.computeIfAbsent(repo.getName(),key->new ArrayList<>()).add(new Branch(path,filters,branchOrder++,sealed||stored instanceof UpstreamNature upstream && Boolean.TRUE.equals(upstream.getSealed()),List.copyOf(edges)));
            }else if(RepositoryNatures.get(repo) instanceof RemoteNature remote){
                var remoteFilters=new ArrayList<>(inherited);if(!definition&&remote.getArtifactFilter()!=null)remoteFilters.add(remote.getArtifactFilter());
                owners.putIfAbsent(repo.getName(),repo);paths.computeIfAbsent(repo.getName(),key->new ArrayList<>()).add(new Branch(path,remoteFilters,branchOrder++,sealed,List.copyOf(edges)));
            }else if(RepositoryNatures.get(repo) instanceof ViewNature view) {
                int first=branchOrder;collect(view.getBase(),path,inherited,sealed,edges);
                if(!definition){
                    CompiledRepositoryView projection=viewResults.get(repo.getName());
                    if(projection==null)RepositoryViewService.invalid(repo.getName(),null,"View has no successfully compiled in-memory evaluation");
                    for(var entry:paths.entrySet())entry.setValue(entry.getValue().stream().map(branch->{
                        if(branch.order()<first)return branch;
                        var matching=projection.getConstraints().stream().filter(c->branch.repositories().stream().anyMatch(r->r.getName().equals(c.getTargetRepository()))).map(ViewConstraint::getFilter).toList();
                        var union=ArtifactFilterGroup.T.create();union.setOperator(FilterOperator.any);union.getOperands().addAll(matching);
                        var filters=new ArrayList<>(branch.filters());filters.add(union);return new Branch(branch.repositories(),filters,branch.order(),branch.sealed(),branch.edges());
                    }).toList());
                }
            }else if(RepositoryNatures.get(repo) instanceof CompositeNature virtual)for(var delegate:virtual.getDelegates()) {
                var filters=new ArrayList<>(inherited);if(!definition && delegate.getFilter()!=null)filters.add(delegate.getFilter());var childEdges=new ArrayList<>(edges);childEdges.add(delegate);collect(delegate.getRepository(),path,filters,sealed||Boolean.TRUE.equals(delegate.getSealed()),childEdges);
            }
        }
        @FunctionalInterface interface Membership {boolean permits(Repository repository,RepositoryPolicies.Address address,boolean sealed);}
        Membership membership=(repository,address,sealed)->true;
        java.util.function.BiFunction<Repository,Boolean,List<RepositoryIndexSnapshots.Coordinate>> catalog=(repository,refresh)->List.of();
        boolean useCatalogForRouting;
        boolean allowMembershipRefresh=true;
        java.util.function.Function<RepositoryPolicies.Address,Scope> routing;
        private Scope(Scope source,String owner){
            policyLibraryRevision=source.policyLibraryRevision;accessPolicies=source.accessPolicies;accessLookups=source.accessLookups;accessErrors=source.accessErrors;
            entrypoints=source.entrypoints;freshnessProof=source.freshnessProof;catalog=source.catalog;useCatalogForRouting=source.useCatalogForRouting;membership=source.membership;allowMembershipRefresh=source.allowMembershipRefresh;session=source.session;graphs=source.graphs;viewResults=source.viewResults;definition=source.definition;roles=source.roles;unrestricted=source.unrestricted;virtual=source.virtual;
            if(source.owners.containsKey(owner)){owners.put(owner,source.owners.get(owner));paths.put(owner,source.paths.get(owner));}memory=source.memory;upstreamAssertions=source.upstreamAssertions;
        }
        Scope subtree(List<String> prefix,RepositoryDelegate edge){
            var result=new Scope(this,"");result.owners.clear();result.paths.clear();
            for(var entry:paths.entrySet()){var branches=entry.getValue().stream().filter(b->{if(!b.edges().contains(edge)||b.repositories().size()<prefix.size())return false;for(int i=0;i<prefix.size();i++)if(!prefix.get(i).equals(b.repositories().get(i).getName()))return false;return true;}).toList();
                if(!branches.isEmpty()){result.owners.put(entry.getKey(),owners.get(entry.getKey()));result.paths.put(entry.getKey(),branches);}}
            return result;
        }
        Scope union(List<Scope> scopes){var result=new Scope(this,"");result.owners.clear();result.paths.clear();for(var scope:scopes)for(var entry:scope.paths.entrySet()){result.owners.putIfAbsent(entry.getKey(),scope.owners.get(entry.getKey()));result.paths.computeIfAbsent(entry.getKey(),key->new ArrayList<>()).addAll(entry.getValue());}return result;}
        Scope only(String owner){return new Scope(this,owner);}
        private boolean known(String owner,RepositoryPolicies.Address a){
            var repository=owners.get(owner);
            if(useCatalogForRouting&&catalog.apply(repository,false).stream().anyMatch(c->Objects.equals(c.group(),a.groupId())&&Objects.equals(c.artifact(),a.artifactId())&&(a.version()==null||Objects.equals(c.version(),a.version()))&&filtersPermit(owner,new RepositoryPolicies.Address(c.group(),c.artifact(),c.version(),null,null))))return true;
            List<Artifact> versions=memory!=null?memory.coordinateVersions(repository,a.groupId(),a.artifactId()):session.query().entities(EntityQueryBuilder.from(Artifact.T).where().conjunction().property("repository.id").eq(repository.getId()).property("groupId").eq(a.groupId()).property("artifactId").eq(a.artifactId()).close().done()).list();
            return versions.stream().filter(version->version.getState()==PublicationState.published).filter(version->RepositoryNatures.get(repository) instanceof NativeNature || Boolean.TRUE.equals(version.getLocallyPublished())).anyMatch(version->filtersPermit(owner,new RepositoryPolicies.Address(a.groupId(),a.artifactId(),version.getVersion(),null,null)));

        }
        boolean sealed(String owner,RepositoryPolicies.Address address){return paths.getOrDefault(owner,List.of()).stream().filter(b->b.filters().stream().allMatch(f->permits(f,address))).allMatch(Branch::sealed);}
        boolean eligible(Part part){var owner=part instanceof NamedPart n?n.getRepository():part.getArtifact().getRepository();return eligible(owner.getName(),ArtifactFilters.address(part));}
        private boolean filtersPermit(String owner,RepositoryPolicies.Address address){return paths.getOrDefault(owner,List.of()).stream().anyMatch(branch->branch.filters().stream().allMatch(f->permits(f,address)));}
        boolean eligible(String owner,RepositoryPolicies.Address address){if(routing!=null)return routing.apply(address).eligible(owner,address);return filtersPermit(owner,address) && (membership.permits(owners.get(owner),address,sealed(owner,address)||!allowMembershipRefresh) || known(owner,address));}
        int rank(Part part,RepositoryAction action){return rankPart(part,action,roles);}
        private int rankPart(Part part,RepositoryAction action,Set<String> actorRoles){var owner=part instanceof NamedPart n?n.getRepository():part.getArtifact().getRepository();var address=ArtifactFilters.address(part);return rank(owner.getName(),address,part instanceof RepositoryMetadata?new RepositoryPolicies.Address(address.groupId(),address.artifactId(),address.version(),classifier(part),type(part)):address,action,actorRoles);}
        boolean metadataAllowed(String owner,String group,String artifact,String version,String classifier,String type,Set<String> actorRoles) {
            return metadataRank(owner,group,artifact,version,classifier,type,actorRoles)!=Integer.MAX_VALUE;
        }
        int metadataRank(String owner,String group,String artifact,String version,String classifier,String type,Set<String> actorRoles) {
            var content=new RepositoryPolicies.Address(group,artifact,version,classifier,type);
            var security=new RepositoryPolicies.Address(group,artifact,version,"maven-metadata","xml");
            return rank(owner,content,security,RepositoryAction.download,actorRoles);
        }
        private int rank(String owner,RepositoryPolicies.Address address,RepositoryAction action,Set<String> actorRoles) {
            return rank(owner,address,address,action,actorRoles);
        }
        private int rank(String owner,RepositoryPolicies.Address address,RepositoryPolicies.Address securityAddress,RepositoryAction action,Set<String> actorRoles) {
            if(routing!=null)return routing.apply(address).rank(owner,address,securityAddress,action,actorRoles);
            return paths.getOrDefault(owner,List.of()).stream().filter(branch->branch.filters().stream().allMatch(f->permits(f,address)))
                .filter(branch->unrestricted || branchAllowed(branch,actorRoles,action,securityAddress))
                .mapToInt(Branch::order).min().orElse(Integer.MAX_VALUE);
        }
        Part find(Repository owner,String path,MavenPath parsed){return memory==null?StoredParts.find(session,owner,path,parsed):memory.find(owner,path,parsed);}
        List<NamedPart> named(ArtifactAddress address) {
            Repository owner=owners.get(address.getRepositoryName());if(owner==null)return List.of();
            if(memory!=null)return memory.named(owner,address.getGroupId(),address.getArtifactId(),address.getVersion());
            List<NamedPart> result=session.query().entities(EntityQueryBuilder.from(NamedPart.T).where().conjunction()
                .property("repository.id").eq(owner.getId()).property(NamedPart.groupId).eq(address.getGroupId())
                .property(NamedPart.artifactId).eq(address.getArtifactId()).property(NamedPart.version).eq(address.getVersion()).close().done()).list();
            if(graphs!=null)result=graphs.parts(session,result);return result;
        }
        boolean allowed(Part part,RepositoryAction action) {return allowed(part,action,roles);}
        boolean allowed(Part part,RepositoryAction action,Set<String> actorRoles) {
            var owner=part instanceof NamedPart named?named.getRepository():part.getArtifact().getRepository();
            return rankPart(part,action,actorRoles)!=Integer.MAX_VALUE;
        }
        boolean visible(Artifact artifact, List<Part> parts) {
            return parts.isEmpty() ? allowed(artifact, null) : parts.stream().anyMatch(part -> allowed(artifact, part));
        }
        boolean allowed(Artifact artifact, Part part) { return allowed(artifact, part, RepositoryAction.browse); }
        boolean allowed(Artifact artifact, Part part, RepositoryAction action) {return allowed(artifact,part,action,roles);}
        boolean allowed(Artifact artifact, Part part, RepositoryAction action,Set<String> actorRoles) {
            if(part!=null)return allowed(part,action,actorRoles);
            var address=new RepositoryPolicies.Address(artifact.getGroupId(),artifact.getArtifactId(),artifact.getVersion(),null,null);
            return rank(artifact.getRepository().getName(),address,action,actorRoles)!=Integer.MAX_VALUE;
        }
        void scan(String group,String name,String version,BiPredicate<Artifact,List<Part>> visitor){scan(group,name,version,ArtifactOrder.groupId,false,visitor);}
        void scan(String group, String name, String version, ArtifactOrder order, boolean descending, BiPredicate<Artifact, List<Part>> visitor) {
            scan(group,name,version,order,descending,null,visitor);
        }
        // A graph-backed read projection does not need managed entity attachment. Mutation scans remain managed.
        com.braintribe.model.processing.session.api.managed.SessionQueryBuilder readQueries(){return graphs==null?session.query():session.queryDetached();}
        private final Map<String,Boolean> partSensitiveBrowsing=new HashMap<>();
        private boolean needsPathParts(Artifact artifact,String path) {
            String base=artifact.getGroupId().replace('.','/')+"/"+artifact.getArtifactId()+"/"+artifact.getVersion();
            if(path.equals(base)||path.startsWith(base+"/"))return true;
            // Higher folders need coordinates only, unless filters/permissions depend on the parts.
            return partSensitiveBrowsing.computeIfAbsent(artifact.getRepository().getName(),owner->{
                java.util.function.Predicate<List<RepositoryRule>> sensitive=rules->rules.stream().anyMatch(rule->rule.getSelector()!=null && (rule.getSelector().getClassifierPattern()!=null || rule.getSelector().getTypePattern()!=null));
                return paths.getOrDefault(owner,List.of()).stream().anyMatch(branch->!branch.filters().isEmpty() || !unrestricted && branch.repositories().stream().anyMatch(repo->sensitive.test(repo.getRules())));
            });
        }
        void scanPath(String path,BiPredicate<Artifact,List<Part>> visitor) {
            if(owners.isEmpty())return;
            // Browse-only projections; never enter the physical content/ownership caches.
            if(!definition)for(var owner:owners.values())for(var coordinate:catalog.apply(owner,freshnessProof==null&&paths.getOrDefault(owner.getName(),List.of()).stream().anyMatch(branch->!branch.sealed()))){
                String base=coordinate.group().replace('.','/')+"/"+coordinate.artifact()+"/"+coordinate.version();
                if(!path.isEmpty()&&!base.equals(path)&&!base.startsWith(path+"/")&&!path.startsWith(base+"/"))continue;
                var address=new RepositoryPolicies.Address(coordinate.group(),coordinate.artifact(),coordinate.version(),null,null);
                if(!filtersPermit(owner.getName(),address))continue;
                var artifact=Artifact.T.create();artifact.setRepository(owner);artifact.setGroupId(coordinate.group());artifact.setArtifactId(coordinate.artifact());artifact.setVersion(coordinate.version());
                if(!visitor.test(artifact,List.of()))return;
            }
            if(memory!=null){
                var all=new ArrayList<Artifact>();boolean complete=true;for(var owner:owners.values()){var values=memory.browseCoordinates(owner,path);if(values==null){complete=false;break;}all.addAll(values);}
                if(complete){all.sort(Comparator.comparing(Artifact::getGroupId).thenComparing(Artifact::getArtifactId).thenComparing(Artifact::getVersion));for(var a:all){String base=a.getGroupId().replace('.','/')+"/"+a.getArtifactId()+"/"+a.getVersion();if(!path.isEmpty()&&!base.equals(path)&&!base.startsWith(path+"/")&&!path.startsWith(base+"/"))continue;var parts=needsPathParts(a,path)?memory.artifact(owners.get(a.getRepository().getName()),a.getGroupId(),a.getArtifactId(),a.getVersion()).parts():List.<Part>of();if(!visitor.test(a,parts))return;}return;}
            }
            var ownerById=new HashMap<Object,Repository>();owners.values().forEach(repo->ownerById.put(repo.getId(),repo));
            for(int offset=0;;offset+=1000) {
                // Folder browsing needs coordinate tuples, not thousands of full managed entity graphs.
                var builder=new com.braintribe.model.processing.query.fluent.SelectQueryBuilder().from(Artifact.T,"a")
                    .select("a","id").select("a","repository.id").select("a","groupId").select("a","artifactId").select("a","version")
                    .where().conjunction().property("repository.id").in(ownerById.keySet());
                MavenPathCandidates.constrain(builder,path,false);
                var query=builder.close().orderByCascade().property("groupId").property("artifactId").property("version").property("id").close().paging(1000,offset).done();
                List<com.braintribe.model.record.ListRecord> rows=session.queryDetached().select(query).list();if(rows.isEmpty())return;
                var batch=new ArrayList<Artifact>();
                for(var value:rows) {
                    List<?> row=value.getValues();
                    var artifact=Artifact.T.create();artifact.setId(row.get(0));artifact.setRepository(ownerById.get(row.get(1)));
                    artifact.setGroupId((String)row.get(2));artifact.setArtifactId((String)row.get(3));artifact.setVersion((String)row.get(4));batch.add(artifact);
                }
                var ids=batch.stream().filter(artifact->needsPathParts(artifact,path)).map(a->(Object)a.getId()).collect(java.util.stream.Collectors.toSet());
                List<Part> parts=ids.isEmpty()?List.of():readQueries().entities(EntityQueryBuilder.from(Part.T).where().property("artifact.id").in(ids).done()).list();
                if(graphs!=null){
                    boolean detail=batch.stream().anyMatch(artifact->{String base=artifact.getGroupId().replace('.','/')+"/"+artifact.getArtifactId()+"/"+artifact.getVersion();return path.equals(base)||path.startsWith(base+"/");});
                    parts=detail?graphs.parts(session,parts):graphs.visibility(session,parts);
                }
                var byArtifact=new HashMap<Object,List<Part>>();for(var part:parts)byArtifact.computeIfAbsent(part.getArtifact().getId(),key->new ArrayList<>()).add(part);
                for(var artifact:batch)if(!visitor.test(artifact,byArtifact.getOrDefault(artifact.getId(),List.of())))return;
                if(rows.size()<1000)return;
            }
        }
        void scan(String group, String name, String version, ArtifactOrder order, boolean descending,String path, BiPredicate<Artifact, List<Part>> visitor) {
            if (owners.isEmpty()) return;
            if(memory!=null&&group!=null&&name!=null){
                var artifacts=new ArrayList<Artifact>();
                for(var owner:owners.values())if(version!=null)artifacts.addAll(memory.artifact(owner,group,name,version).artifacts());else artifacts.addAll(memory.versions(owner,group,name));
                java.util.Comparator<Artifact> comparator=java.util.Comparator.comparing(a->Objects.toString((Object)a.entityType().getProperty(order.name()).get(a),""));if(descending)comparator=comparator.reversed();
                comparator=comparator.thenComparing(Artifact::getGroupId).thenComparing(Artifact::getArtifactId).thenComparing(Artifact::getVersion).thenComparing(a->a.getRepository().getName());artifacts.sort(comparator);
                for(var a:artifacts){var owner=owners.get(a.getRepository().getName());var parts=path==null||needsPathParts(a,path)?memory.artifact(owner,a.getGroupId(),a.getArtifactId(),a.getVersion()).parts():List.<Part>of();if(!visitor.test(a,parts))return;}return;
            }
            int offset = 0;
            while (true) {
                var builder = EntityQueryBuilder.from(Artifact.T).where().conjunction().property("repository.id").in(owners.values().stream().map(r -> (Object) r.getId()).collect(java.util.stream.Collectors.toSet()));
                if(path!=null)MavenPathCandidates.constrain(builder,path,false);
                if (group != null) builder.property(Artifact.groupId).eq(group);
                if (name != null) builder.property(Artifact.artifactId).eq(name);
                if (version != null) builder.property(Artifact.version).eq(version);
                String primary=order.name();
                var ordering=builder.close().orderByCascade();
                ordering.dir(descending?com.braintribe.model.query.OrderingDirection.descending:com.braintribe.model.query.OrderingDirection.ascending).property(primary);
                for(String field:List.of(Artifact.groupId,Artifact.artifactId,Artifact.version,"repository.name"))if(!field.equals(primary))ordering.property(field);
                var query=ordering.close().paging(200,offset).done();
                List<Artifact> batch = session.query().entities(query).list();
                if (batch.isEmpty()) return;
                var partIds=batch.stream().filter(artifact->path==null || needsPathParts(artifact,path)).map(a->(Object)a.getId()).collect(java.util.stream.Collectors.toSet());
                List<Part> batchParts = partIds.isEmpty()?List.of():session.query().entities(EntityQueryBuilder.from(Part.T).where().property("artifact.id").in(partIds).done()).list();
                Map<Object, List<Part>> byArtifact = new HashMap<>();
                for (Part part : batchParts) byArtifact.computeIfAbsent(part.getArtifact().getId(), key -> new ArrayList<>()).add(part);
                for (Artifact artifact : batch) if (!visitor.test(artifact, byArtifact.getOrDefault(artifact.getId(), new ArrayList<>()))) return;
                if (batch.size() < 200) return;
                offset += batch.size();
            }
        }
    }
}

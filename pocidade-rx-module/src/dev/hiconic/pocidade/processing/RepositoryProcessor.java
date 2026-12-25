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
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.InvalidArgument;
import com.braintribe.gm.model.reason.essential.InternalError;
import com.braintribe.gm.model.reason.essential.UnsupportedOperation;
import com.braintribe.model.processing.service.api.ReasonedServiceProcessor;
import com.braintribe.model.processing.service.api.ServiceRequestContext;
import dev.hiconic.pocidade.model.api.*;

public class RepositoryProcessor implements ReasonedServiceProcessor<PocidadeRequest, Object> {
    private final RepositoryAdministration administration;
    private final ArtifactBrowser browser;
    private ResolutionOperations resolutionOperations;
    public void setResolutionOperations(ResolutionOperations service){resolutionOperations=service;}
    private final Runnable migration;
    private volatile boolean migrated;
    public RepositoryProcessor(RepositoryAdministration administration) { this(administration, null); }
    public RepositoryProcessor(RepositoryAdministration administration, ArtifactBrowser browser) {this(administration,browser,()->{});}
    public RepositoryProcessor(RepositoryAdministration administration,ArtifactBrowser browser,Runnable migration){this.administration=administration;this.browser=browser;this.migration=migration;}
    private void ensureMigrated(){if(migrated)return;synchronized(this){if(!migrated){migration.run();migrated=true;}}}
    public void initialize(){ensureMigrated();}
    @Override public Maybe<?> processReasoned(ServiceRequestContext context,PocidadeRequest request){
        var result=processRequest(context,request);
        if(result.isUnsatisfied()&&result.whyUnsatisfied() instanceof com.braintribe.gm.model.security.reason.Forbidden)
            AccessPolicyAudit.denied(context,request,browser);
        if(!result.isUnsatisfied())AccessPolicyAudit.configurationChanged(context,request,browser);
        return result;
    }
    private Maybe<?> processRequest(ServiceRequestContext context, PocidadeRequest request) {
        try {
            ensureMigrated();
            if(resolutionOperations!=null){
                if(request instanceof StartResolutionOperation r)return resolutionOperations.start(context,r.getRequest());
                if(request instanceof GetResolutionOperation r)return resolutionOperations.access(context,r.getToken(),ResolutionOperationAction.status,r.getKnownRevision());
                if(request instanceof GetResolutionOperationResult r)return resolutionOperations.access(context,r.getToken(),ResolutionOperationAction.result,-1);
                if(request instanceof ReleaseResolutionOperation r)return resolutionOperations.access(context,r.getToken(),ResolutionOperationAction.release,-1);
                if(request instanceof CancelResolutionOperation r)return resolutionOperations.access(context,r.getToken(),ResolutionOperationAction.cancel,-1);
            }
            var user=context==null?null:context.findOrNull(com.braintribe.model.processing.service.common.context.UserSessionAspect.class);java.util.Set<String> roles=user==null?java.util.Set.of():user.getEffectiveRoles();
            if(browser!=null){
                if(request instanceof ListRepositoryRoles r)return Maybe.complete(browser.accessPolicies().roles(r,roles));
                if(request instanceof ListAccessPolicies r)return Maybe.complete(browser.accessPolicies().list(r,roles));
                if(request instanceof GetAccessPolicy r)return Maybe.complete(browser.accessPolicies().get(r.getPolicyId(),roles));
                if(request instanceof SaveAccessPolicy r)return Maybe.complete(browser.accessPolicies().save(r.getPolicy(),roles));
                if(request instanceof DeleteAccessPolicy r)return Maybe.complete(browser.accessPolicies().delete(r.getPolicyId(),r.getExpectedRevision(),roles));
                if(request instanceof InspectAccessPolicy r)return Maybe.complete(browser.accessPolicies().inspect(r,roles));
                if(request instanceof RenewResolutionScope r)return Maybe.complete(browser.freshness().renew(r,roles));
                if(request instanceof CompleteArtifactCoordinates r)return Maybe.complete(browser.completeCoordinates(r,roles));
                if(request instanceof GetRepositoryMemoryStatus)return Maybe.complete(browser.memoryStatus());
                if(request instanceof GetRepositoryOperationSchedule r)return Maybe.complete(browser.sync().schedules().get(r.getRepositoryName(),r.getKind(),roles,r.getUpstream()));
                if(request instanceof SaveRepositoryOperationSchedule r)return Maybe.complete(browser.sync().schedules().save(r.getSchedule(),roles));
                if(request instanceof KeepRepositoryOperation r)return Maybe.complete(browser.sync().keep(r.getKey(),r.getKeep(),roles));
                if(request instanceof PlanRepositoryDeletion r)return Maybe.complete(browser.sync().planDeletion(r,roles));
                if(request instanceof ConfirmRepositoryDeletion r)return Maybe.complete(browser.sync().confirmDeletion(r,roles));
                if(request instanceof PreviewSelectionRule r)return Maybe.complete(browser.rules().preview(r,roles));
                if(request instanceof ListSelectionRules r)return Maybe.complete(browser.rules().list(r,roles));
                if(request instanceof GetSelectionRule r)return Maybe.complete(browser.rules().get(r.getRuleId(),roles));
                if(request instanceof SaveSelectionRule r)return Maybe.complete(browser.rules().save(r,roles));
                if(request instanceof DeleteSelectionRule r)return Maybe.complete(browser.rules().delete(r,roles));
                if(request instanceof ValidateSelectionRule r)return Maybe.complete(browser.rules().validate(r,roles));
                if(request instanceof ListCleanupPolicies r)return Maybe.complete(browser.cleanup().list(r,roles));
                if(request instanceof SaveCleanupPolicy r)return Maybe.complete(browser.cleanup().save(r,roles));
                if(request instanceof DeleteCleanupPolicy r)return Maybe.complete(browser.cleanup().delete(r,roles));
                if(request instanceof PreviewCleanup r)return Maybe.complete(browser.cleanup().preview(r,roles));
                if(request instanceof GetCleanupPreview r)return Maybe.complete(browser.cleanup().get(r,roles));
                if(request instanceof ListCleanupPreviews r)return Maybe.complete(browser.cleanup().history(r,roles));
                if(request instanceof ListCleanupPreviewEntries r)return Maybe.complete(browser.cleanup().entries(r,roles));
            }
            if(request instanceof StartDependencyImport r&&browser!=null)return Maybe.complete(browser.sync().importDependencies(r,roles));
            if(request instanceof UpdateDependencyImportSelection r&&browser!=null)return Maybe.complete(browser.sync().updateImportSelection(r,roles));
            if(request instanceof ConfirmDependencyImport r&&browser!=null)return Maybe.complete(browser.sync().confirmImport(r,roles));
            if(request instanceof GetDependencyImportAnalysis r&&browser!=null)return Maybe.complete(browser.sync().importAnalysis(r.getKey(),roles));
            if(request instanceof StartRepositoryTakeover r && browser!=null)return Maybe.complete(browser.sync().takeover(r.getRepositoryName(),roles,r.getUpstreamWritesStopped()));
            if(request instanceof DeleteRepositorySync r && browser!=null)return Maybe.complete(browser.sync().delete(r.getKey(),roles,r.getIncludeRetained()));
            if(request instanceof CancelRepositorySync r && browser!=null)return Maybe.complete(browser.sync().cancel(r.getKey(),roles));
            if(request instanceof StartRepositorySync r && browser!=null)return Maybe.complete(browser.sync().start(r,roles));
            if(request instanceof GetRepositorySyncPlan r && browser!=null)return Maybe.complete(browser.sync().plan(r,roles));
            if(request instanceof GetRepositorySync r && browser!=null)return Maybe.complete(browser.sync().get(r.getKey()));
            if(request instanceof ListRepositorySyncs r && browser!=null)return Maybe.complete(browser.sync().page(r.getRepositoryName(),r.getOffset(),r.getLimit()));
            if(request instanceof PauseRepositorySync r && browser!=null)return Maybe.complete(browser.sync().pause(r.getKey(),roles));
            if(request instanceof ResumeRepositorySync r && browser!=null)return Maybe.complete(browser.sync().resume(r.getKey(),roles));
            if(request instanceof PublishRepositoryPart publish && browser!=null)return Maybe.complete(browser.publish(publish,roles));
            if(request instanceof CompileRepositoryView r && browser!=null)return Maybe.complete(browser.views().compile(r,roles));
            if(request instanceof InspectRepositoryView r && browser!=null)return Maybe.complete(browser.views().inspect(r.getName(),roles,r.getRefresh()));
            if(request instanceof GetRepositoryUsage r && browser!=null)return Maybe.complete(browser.views().usage(r.getName()));
            if(request instanceof CompleteViewDependencies r && browser!=null)return Maybe.complete(browser.views().complete(r.getRepositoryName(),r.getPrefix(),roles));
            if(request instanceof CreateRepository || request instanceof UpdateRepository){
                var proposed=request instanceof CreateRepository create?create.getRepository():((UpdateRepository)request).getRepository();
                if(browser!=null&&request instanceof UpdateRepository)browser.accessPolicies().manage(proposed.getName(),roles);
                RepositoryAdministration.validate(proposed);
                if(browser!=null && RepositoryNatures.view(proposed)!=null)browser.views().validate(proposed,roles);
            }
            if(request instanceof OpenResolutionScope open&&browser!=null){RepositoryScopeValidation.validate(open);return Maybe.complete(RepositoryScopeValidation.prove(browser,open,browser.freshness().open(open,roles),roles));}
            if(request instanceof GetRepositoryChanges changes&&browser!=null)return Maybe.complete(browser.freshness().changes(changes,roles));
            if (request instanceof PrepareResolution prepare && browser != null) return new ResolutionPreparationService(browser).prepare(context,prepare);
            if (request instanceof BulkDownload bulk && browser != null) return new BulkDownloadService(browser).transfer(context,bulk);
            if (request instanceof ResolveArtifacts resolve && browser != null) return new ArtifactResolutionService(browser).resolve(context,resolve);
            if (request instanceof ArtifactPartRequest part && browser != null) return browser.part(context, part);
            if (request instanceof ArtifactBrowseRequest browse && browser != null) return browser.process(context, browse);
            if(browser!=null){
                String managedRepository=request instanceof GetRepository r?r.getName():request instanceof DeleteRepository r?r.getName():request instanceof GetProxyAuthentication r?r.getName():request instanceof UpdateProxyAuthentication r?r.getName():null;
                if(managedRepository!=null)browser.accessPolicies().manage(managedRepository,roles);
            }
            Object result;
            if (request instanceof ListRepositories r) result = administration.list(r.getFormat(), r.getOffset(), r.getLimit(),r.getOrderBy(),r.getDescending(),r.getQuery());
            else if (request instanceof GetProxyAuthentication r) {result = administration.authentication(r.getName(),r.getAdministration());}
            else if (request instanceof UpdateProxyAuthentication r) result = administration.updateAuthentication(r);
            else if (request instanceof GetRepository r) {var repository=administration.get(r.getName());if(browser!=null)browser.accessPolicies().refreshSources(repository.getAccessPolicy(),repository.getName(),roles);result=repository;}
            else if (request instanceof CreateRepository r) result = administration.save(r.getRepository(),true,r.getUsername(),r.getPassword(),roles,browser==null?null:browser.rules());
            else if (request instanceof UpdateRepository r) result = administration.save(r.getRepository(),false,null,null,roles,browser==null?null:browser.rules());
            else if (request instanceof DeleteRepository r) {
                administration.delete(r.getName(), r.getExpectedRevision());
                if(browser!=null)try{browser.freshness().forgetRepository(r.getName());}catch(Exception cleanup){com.braintribe.logging.Logger.getLogger(RepositoryProcessor.class).warn("Repository deleted; retired index snapshot cleanup will be retried",cleanup);}
                RepositoryDeletion deletion = RepositoryDeletion.T.create(); deletion.setName(r.getName()); deletion.setDeleted(true); result = deletion;
            }
            else if (request instanceof GetRepositorySecurity || request instanceof UpdateRepositorySecurity) return Reasons.build(UnsupportedOperation.T).text("Global access rules have been replaced by explicit repository policy references").toMaybe();
            else return Reasons.build(UnsupportedOperation.T).text("Unsupported Pocidade request").toMaybe();
            return Maybe.complete(result);
        } catch (UnsatisfiedMaybeTunneling e) { return e.getMaybe(); }
        catch (IllegalArgumentException e) { return Reasons.build(InvalidArgument.T).text(e.getMessage()).toMaybe(); }
        catch (Exception e) {
            if(e instanceof NullPointerException && !(request instanceof UpdateProxyAuthentication))com.braintribe.logging.Logger.getLogger(RepositoryProcessor.class).warn("Unexpected null while processing "+request.entityType().getTypeSignature(),e);
            if(request instanceof UpdateProxyAuthentication)return Reasons.build(InternalError.T).text("Could not update upstream authentication").toMaybe();
            return InternalError.from(e).asMaybe();
        }
    }
}

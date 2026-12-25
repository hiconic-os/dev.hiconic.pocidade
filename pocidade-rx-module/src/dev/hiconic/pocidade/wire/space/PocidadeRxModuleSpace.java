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
package dev.hiconic.pocidade.wire.space;

import static com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling.getOrTunnel;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import com.braintribe.model.meta.data.prompt.Hidden;
import com.braintribe.model.meta.selector.NegationSelector;
import com.braintribe.model.meta.selector.RoleSelector;
import com.braintribe.model.access.security.SecurityAspect;
import com.braintribe.model.access.security.manipulation.experts.EntityDeletionExpert;
import com.braintribe.model.access.security.manipulation.experts.EntityInstantiationDisabledExpert;
import com.braintribe.model.access.security.manipulation.experts.MandatoryPropertyExpert;
import com.braintribe.model.access.security.manipulation.experts.PropertyModifiableExpert;
import com.braintribe.model.access.security.manipulation.experts.UniqueKeyPropertyExpert;
import tribefire.extension.auth.rbac.rx.api.RbacModelSymbols;
import com.braintribe.model.processing.service.api.ReasonedServiceProcessor;
import com.braintribe.model.processing.service.common.context.UserSessionAspect;
import hiconic.rx.access.hibernate.model.configuration.HibernateAccess;
import com.braintribe.wire.api.annotation.Import;
import com.braintribe.wire.api.annotation.Managed;
import com.braintribe.gm.model.reason.Maybe;
import com.braintribe.gm.model.reason.Reasons;
import com.braintribe.gm.model.security.reason.Forbidden;
import com.braintribe.model.processing.service.api.ReasonedServicePreProcessor;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;
import dev.hiconic.pocidade.processing.*;
import hiconic.rx.access.module.api.AccessContract;
import hiconic.rx.locking.api.LockingContract;
import hiconic.rx.module.api.service.ModelConfigurations;
import hiconic.rx.module.api.service.ServiceDomainConfigurations;
import hiconic.rx.module.api.wire.RxModuleContract;
import hiconic.rx.module.api.wire.RxPlatformContract;

@Managed
public class PocidadeRxModuleSpace implements RxModuleContract {
    private volatile RepositorySyncService operations;
    @Import private RxPlatformContract platform;
    @Import private AccessContract access;
    @Import private hiconic.rx.hibernate.module.api.HibernateContract hibernate;
    @Import private hiconic.rx.db.module.api.DatabaseContract database;
    /** Idempotent, fail-closed data upgrade, run after the schema update under its platform lock. */
    public static com.braintribe.model.accessdeployment.hibernate.meta.DbUpdateStatement delegatedReadDefaultUpdate(){
        var statement=com.braintribe.model.accessdeployment.hibernate.meta.DbUpdateStatement.T.create();
        statement.setExpression("UPDATE ${TABLE} SET ${TABLE/useDelegatedAccess} = false WHERE ${TABLE/useDelegatedAccess} IS NULL");
        statement.setStopOnError(true);
        return statement;
    }
    @Override public void configureModels(ModelConfigurations configurations) {
        access.configureModels(accessDenotation());
        var dataModel = access.accessModelConfigurations().dataModelConfiguration(configuration().getAccessId());
        dataModel.addModelByName("dev.hiconic.pocidade:pocidade-data-model");
        configuration().getResourceSourceModelNames().forEach(dataModel::addModelByName);
        dataModel.configureModel(editor -> {
            // Concrete parent types must remain instantiable after introducing file specialisations.
            for (var type : java.util.List.of(dev.hiconic.pocidade.model.Repository.T, dev.hiconic.pocidade.model.Part.T, dev.hiconic.pocidade.model.NamedPart.T, dev.hiconic.pocidade.model.VirtualRepository.T)) {
                var mapping = com.braintribe.model.accessdeployment.hibernate.meta.EntityMapping.T.create();
                mapping.setForceMapping(true);
                editor.onEntityType(type).addMetaData(mapping);
            }
            // CompoundUnique expresses model identity; it does not create these physical indexes here.
            // DbUpdateStatement participates in the schema fingerprint and resolves mapped table/column names.
            // New primitive columns are NULL on pre-upgrade rows. Backfill before Hibernate hydrates
            // delegates/views; the normal entity migration cannot run until those rows can be read.
            for(var type:java.util.List.of(dev.hiconic.pocidade.model.RepositoryDelegate.T,dev.hiconic.pocidade.model.ViewNature.T))
                editor.onEntityType(type).addMetaData(delegatedReadDefaultUpdate());
            var artifactCoordinates=com.braintribe.model.accessdeployment.hibernate.meta.DbUpdateStatement.T.create();
            artifactCoordinates.setExpression("CREATE INDEX IF NOT EXISTS ix_pocidade_artifact_coordinates ON ${TABLE} (${TABLE/repository}, ${TABLE/groupId}, ${TABLE/artifactId}, ${TABLE/version})");
            artifactCoordinates.setStopOnError(true);
            editor.onEntityType(dev.hiconic.pocidade.model.Artifact.T).addMetaData(artifactCoordinates);
            var namedCoordinates=com.braintribe.model.accessdeployment.hibernate.meta.DbUpdateStatement.T.create();
            namedCoordinates.setExpression("CREATE INDEX IF NOT EXISTS ix_pocidade_named_coordinates ON ${TABLE} (${TABLE/repository}, ${TABLE/groupId}, ${TABLE/artifactId}, ${TABLE/version}, ${TABLE/fileName})");
            namedCoordinates.setStopOnError(true);
            editor.onEntityType(dev.hiconic.pocidade.model.NamedPart.T).addMetaData(namedCoordinates);
            var indexInventory=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();indexInventory.setType("materialized_clob");editor.onEntityType(dev.hiconic.pocidade.model.RepositoryUpstreamState.T).addPropertyMetaData("artifactInventory",indexInventory);
            var compilerPayload=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();
            compilerPayload.setType("materialized_clob");
            editor.onEntityType(dev.hiconic.pocidade.model.ViewCompilationCacheEntry.T).addPropertyMetaData("payload",compilerPayload);
            var previewPayload=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();previewPayload.setType("materialized_clob");
            editor.onEntityType(dev.hiconic.pocidade.model.CleanupPreviewPayload.T).addPropertyMetaData("payload",previewPayload);
            var rulePayload=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();rulePayload.setType("materialized_clob");
            editor.onEntityType(dev.hiconic.pocidade.model.SelectionRulePayload.T).addPropertyMetaData("payload",rulePayload);
            var accessCondition=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();accessCondition.setType("materialized_clob");
            editor.onEntityType(dev.hiconic.pocidade.model.AccessRule.T).addPropertyMetaData("conditionSource",accessCondition);
            editor.onEntityType(dev.hiconic.pocidade.model.AccessRule.T).addPropertyMetaData("conditionDocument",accessCondition);
            editor.onEntityType(dev.hiconic.pocidade.model.NamedAccessPolicy.T).addPropertyMetaData("description",accessCondition);
            var importWarning=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();importWarning.setType("materialized_clob");editor.onEntityType(dev.hiconic.pocidade.model.RepositorySyncItem.T).addPropertyMetaData("importWarning",importWarning);
            var routingSource=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();routingSource.setType("materialized_clob");
            editor.onEntityType(dev.hiconic.pocidade.model.RuleArtifactFilter.T).addPropertyMetaData("source",routingSource);
            var routingExpanded=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();routingExpanded.setType("materialized_clob");
            editor.onEntityType(dev.hiconic.pocidade.model.RuleArtifactFilter.T).addPropertyMetaData("expandedSource",routingExpanded);
            var ruleDescription=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();ruleDescription.setType("materialized_clob");
            editor.onEntityType(dev.hiconic.pocidade.model.SelectionRule.T).addPropertyMetaData("description",ruleDescription);
            var syncSelection=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();syncSelection.setType("materialized_clob");
            editor.onEntityType(dev.hiconic.pocidade.model.RepositorySyncJob.T).addPropertyMetaData("selectionPayload",syncSelection);
            var cleanupPolicyPayload=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();cleanupPolicyPayload.setType("materialized_clob");editor.onEntityType(dev.hiconic.pocidade.model.RepositorySyncJob.T).addPropertyMetaData("cleanupPolicyPayload",cleanupPolicyPayload);
            var inventoryPage=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();inventoryPage.setType("materialized_clob");
            editor.onEntityType(dev.hiconic.pocidade.model.RepositorySyncInventoryPage.T).addPropertyMetaData("payload",inventoryPage);
            var dependencyImportPayload=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();dependencyImportPayload.setType("materialized_clob");editor.onEntityType(dev.hiconic.pocidade.model.RepositorySyncJob.T).addPropertyMetaData("dependencyImportPayload",dependencyImportPayload);
            var importLicenses=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();importLicenses.setType("materialized_clob");editor.onEntityType(dev.hiconic.pocidade.model.RepositorySyncItem.T).addPropertyMetaData("licenseInfo",importLicenses);editor.onEntityType(dev.hiconic.pocidade.model.RepositoryPlanningEntry.T).addPropertyMetaData("licenseInfo",importLicenses);
            var syncFailure=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();syncFailure.setType("materialized_clob");
            editor.onEntityType(dev.hiconic.pocidade.model.RepositorySyncJob.T).addPropertyMetaData("failurePayload",syncFailure);
            editor.onEntityType(dev.hiconic.pocidade.model.RepositorySyncJob.T).addPropertyMetaData("transferStatistics",syncFailure);
            editor.onEntityType(dev.hiconic.pocidade.model.RepositorySyncItem.T).addPropertyMetaData("syncWarning",syncFailure);
            var scheduleFailure=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();scheduleFailure.setType("materialized_clob");
            editor.onEntityType(dev.hiconic.pocidade.model.RepositoryOperationSchedule.T).addPropertyMetaData("lastFailure",scheduleFailure);
            var reasonText=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();reasonText.setType("materialized_clob");
            editor.onEntityType(com.braintribe.gm.model.reason.Reason.T).addPropertyMetaData("text",reasonText);
            var syncExplanation=com.braintribe.model.accessdeployment.hibernate.meta.PropertyMapping.T.create();syncExplanation.setType("materialized_clob");
            editor.onEntityType(dev.hiconic.pocidade.model.RepositorySyncItem.T).addPropertyMetaData("selectionExplanation",syncExplanation);
            if (!platform.auth().roleAuthorization().securityActive()) return;
            Set<String> roles = new HashSet<>(configuration().getRepositoryConfigurationAdminRoles());
            roles.add("repo-admin");
            RoleSelector admins = RoleSelector.T.create();
            admins.setRoles(roles);
            NegationSelector others = NegationSelector.T.create();
            others.setOperand(admins);
            Hidden hidden = Hidden.T.create();
            hidden.setSelector(others);
            editor.addModelMetaData(hidden);
        });
        dataModel.bindDefaultAspect("model-security", () -> platform.auth().roleAuthorization().securityActive())
                .bind(this::repositoryModelSecurity);
    }
    @Managed private SecurityAspect repositoryModelSecurity() {
        SecurityAspect result = new SecurityAspect();
        Set<String> trustedRoles = new HashSet<>();
        platform.auth().systemUser().getRoles().forEach(role -> trustedRoles.add(role.getName()));
        result.setTrustedRoles(trustedRoles);
        result.setManipulationSecurityExperts(Set.of(new UniqueKeyPropertyExpert(), new MandatoryPropertyExpert(),
                new EntityInstantiationDisabledExpert(), new EntityDeletionExpert(), new PropertyModifiableExpert()));
        return result;
    }
    @Override public void configureServiceDomains(ServiceDomainConfigurations configurations) {
        access.deploy(accessDenotation());
        var internal=configurations.internal();internal.addModelByName("dev.hiconic.pocidade:pocidade-api-model");
        internal.bindRequest(ResolutionPeerRequest.T,()->(ReasonedServiceProcessor<ResolutionPeerRequest,Object>)(context,request)->resolutionOperations().peer(context,request));
        internal.bindRequest(InvalidateRepositoryCaches.T,()->(ReasonedServiceProcessor<InvalidateRepositoryCaches,Boolean>)(context,request)->{
            if(!configuration().getAccessId().equals(request.getAccessId()))return com.braintribe.gm.model.reason.Reasons.build(com.braintribe.gm.model.reason.essential.InvalidArgument.T).text("Cache notification targets another access").toMaybe();
            if(!platform.application().nodeId().equals(request.getSourceNodeId())){browser().invalidateCaches(request.getNotices(),request.getIncludeDocuments());if(request.getResetScopes())browser().resetReadScopes();}
            return Maybe.complete(true);
        });
        var domain = configurations.byId("pocidade");
        domain.setDisplayName("Pocidade Repository");
        domain.addModelByName("dev.hiconic.pocidade:pocidade-api-model");
        configuration().getResourceSourceModelNames().forEach(domain::addModelByName);
        domain.addModel(RbacModelSymbols.configuredRbacApiModel);
        domain.configureModel(editor -> {
            var allowed = tribefire.extension.auth.rbac.model.meta.AllowRoles.T.create();
            Set<String> roles = new HashSet<>(configuration().getRepositoryConfigurationAdminRoles());
            roles.add("repo-admin");
            allowed.setRoles(roles);
            editor.onEntityType(RepositoryAdminRequest.T).addMetaData(allowed);
        });
        domain.bindRequest(ClearRepositoryCaches.T,()->(ReasonedServiceProcessor<ClearRepositoryCaches,Boolean>)(context,request)->{
            var user=context.findOrNull(UserSessionAspect.class);var roles=user==null?java.util.Set.<String>of():user.getEffectiveRoles();
            var notices=browser().cacheNotices(request.getRepositoryName(),roles);browser().invalidateCaches(notices,request.getIncludeDocuments());browser().resetReadScopes();
            if(request.getCluster()){
                var update=InvalidateRepositoryCaches.T.create();update.setDomainId("internal");update.setAccessId(configuration().getAccessId());update.setSourceNodeId(platform.application().nodeId());update.setNotices(notices);update.setIncludeDocuments(request.getIncludeDocuments());update.setResetScopes(true);
                var multicast=com.braintribe.model.service.api.MulticastRequest.T.create();multicast.setServiceRequest(update);multicast.setAsynchronous(false);multicast.setTimeout(5000L);multicast.setAddressee(com.braintribe.model.service.api.InstanceId.of(null,platform.application().applicationId()));
                var expected=java.util.Set.copyOf(platform.application().liveInstances().liveInstances(multicast.getAddressee()));
                var result=multicast.eval(platform.serviceProcessing().systemEvaluator()).getReasoned();if(result.isUnsatisfied())return Maybe.empty(result.whyUnsatisfied());
                var acknowledged=new java.util.HashSet<String>();if(result.get()!=null)result.get().getResponses().keySet().forEach(instance->acknowledged.add(instance.stringify()));
                if(!acknowledged.containsAll(expected))return com.braintribe.gm.model.reason.essential.InternalError.create("Cache purge was applied locally, but not all known replicas acknowledged it; retry when the cluster is reachable").asMaybe();
                if(result.get()!=null)for(var response:result.get().getResponses().values()){
                    if(response instanceof com.braintribe.model.service.api.result.Unsatisfied unsatisfied)return Maybe.empty(unsatisfied.getWhy());
                    if(response instanceof com.braintribe.model.service.api.result.Failure failure)return com.braintribe.gm.model.reason.essential.InternalError.create("Cluster cache purge failed: "+failure.getMessage()).asMaybe();
                }
            }
            return Maybe.complete(true);
        });
        domain.bindRequest(GetPocidadeCapabilities.T, this::capabilities);
        domain.bindRequest(RepositoryAdminRequest.T, this::processor);
        domain.bindRequest(RepositoryContentRequest.T, this::processor);
    }
    private ReasonedServiceProcessor<GetPocidadeCapabilities, PocidadeCapabilities> capabilities() {
        return (context, request) -> {
            PocidadeCapabilities result = PocidadeCapabilities.T.create();
            var auth = platform.auth().roleAuthorization();
            var session = context.findOrNull(UserSessionAspect.class);
            result.setSecurityActive(auth.securityActive());
            result.setAuthenticated(!auth.securityActive() || session != null);
            var actorRoles=session==null?Set.<String>of():session.getEffectiveRoles();
            result.setCanManage(!auth.securityActive() || actorRoles.contains("repo-admin") || actorRoles.stream().anyMatch(configuration().getRepositoryConfigurationAdminRoles()::contains));
            if (session != null && session.getUser() != null) result.setUserName(session.getUser().getName());
            return Maybe.complete(result);
        };
    }
    /** Coordination uses the content database even when the host platform is configured as one JVM. */
    @Managed private com.braintribe.model.processing.locking.db.impl.DbLocking repositoryLocking(){
        var result=new com.braintribe.model.processing.locking.db.impl.DbLocking();
        result.setDataSource(getOrTunnel(database.dataSource(configuration().getDatabaseName())));
        result.setNodeId(platform.application().nodeId());result.setLockExpirationInSecs(60);
        var refresh=platform.execution().taskScheduler().scheduleAtFixedRate("pocidade-lock-refresh",result::refreshLockedLocks,20,20,java.util.concurrent.TimeUnit.SECONDS).done();
        com.braintribe.wire.api.scope.InstanceConfiguration.currentInstance().onDestroy(refresh::cancel);
        return result;
    }
    @Managed private java.util.concurrent.locks.Lock repositoryMutationLock(){return repositoryLocking().forIdentifier("pocidade-mutations:"+configuration().getAccessId()).writeLock();}
    @Override public void onApplicationReady(){
        processor().initialize();browser().startMemory();repositoryMemory().start();
        var service=browser().sync();operations=service;
        platform.execution().workerManager().deploy(new com.braintribe.model.processing.worker.api.Worker(){
            // Each replica may dispatch; DB claims, not JVM-local leadership, establish operation singletons.
            private Runnable cancelMaintenance=()->{};
            @Override public void start(com.braintribe.model.processing.worker.api.WorkerContext context){service.startDispatcher();var task=platform.execution().taskScheduler().scheduleAtFixedRate("pocidade-operation-schedules",service::maintainSchedules,0,15,java.util.concurrent.TimeUnit.SECONDS).done();cancelMaintenance=task::cancel;}
            @Override public void stop(com.braintribe.model.processing.worker.api.WorkerContext context){cancelMaintenance.run();service.close();}
        });
    }
    @Override public void onApplicationShutdown(){var service=operations;if(service!=null)service.close();resolutionOperations().close();cacheNotifications().close();repositoryMemory().close();}
    @Managed private RepositoryProcessor processor() {
        var administration=new RepositoryAdministration(
                this::repositorySession,
                repositoryMutationLock());
        var processor=new RepositoryProcessor(administration,browser(),()->{administration.migrateLegacyNatures();administration.migrateAccessPolicies();administration.migrateAccessRoleBindings();});
        processor.setResolutionOperations(resolutionOperations());return processor;
    }
    @Managed private dev.hiconic.pocidade.processing.ResolutionOperations resolutionOperations(){
        var config=getOrTunnel(platform.configuration().readConfig(dev.hiconic.pocidade.model.configuration.ResolutionOperationConfiguration.T));
        var service=new dev.hiconic.pocidade.processing.ResolutionOperations(config,platform.application().instanceId(),
            platform.application().incarnationId(),platform.application().applicationId()+":"+configuration().getAccessId(),
            (request,roles,control)->new dev.hiconic.pocidade.processing.ArtifactResolutionService(browser()).resolve(request,roles,control),
            (target,request)->{
                var unicast=com.braintribe.model.service.api.UnicastRequest.T.create();unicast.setAddressee(target);unicast.setLiveOnly(true);
                unicast.setTimeout(10000L);unicast.setServiceRequest(request);
                return unicast.eval(platform.serviceProcessing().systemEvaluator()).getReasoned();
            });
        com.braintribe.wire.api.scope.InstanceConfiguration.currentInstance().onDestroy(service::close);return service;
    }

    @Managed private ArtifactBrowser browser() {
        var browser=new ArtifactBrowser(this::repositorySession,
            () -> platform.auth().roleAuthorization().securityActive(),
            repositoryMutationLock(),
            () -> platform.serviceProcessing().systemEvaluator());
        browser.setConfigurationAdministratorRoles(configuration().getRepositoryConfigurationAdminRoles());browser.setRoleDirectory(()->platform.auth().roleAuthorization().listRoles());browser.setGraphLoader(graphLoader());browser.setConfiguration(configuration());browser.setMemory(repositoryMemory(),cacheNotifications());com.braintribe.wire.api.scope.InstanceConfiguration.currentInstance().onDestroy(browser::closeSync);return browser;
    }

    private com.braintribe.model.processing.session.api.persistence.PersistenceGmSession repositorySession(){return cacheNotifications().watch(access.systemSessionFactory().newSession(configuration().getAccessId()));}
    @Managed private RepositoryMemory repositoryMemory(){
        var memory=new RepositoryMemory(()->access.systemSessionFactory().newSession(configuration().getAccessId()),this::graphLoader,configuration());
        com.braintribe.wire.api.scope.InstanceConfiguration.currentInstance().onDestroy(memory::close);return memory;
    }
    @Managed private RepositoryCacheNotifications cacheNotifications(){
        var notifications=new RepositoryCacheNotifications(configuration().getRepositoryInvalidationBatchMillis(),batch->browser().invalidateCaches(batch,false),batch->{
            var request=InvalidateRepositoryCaches.T.create();request.setDomainId("internal");request.setAccessId(configuration().getAccessId());request.setSourceNodeId(platform.application().nodeId());request.setNotices(batch);
            var multicast=com.braintribe.model.service.api.MulticastRequest.T.create();multicast.setServiceRequest(request);multicast.setAsynchronous(true);multicast.setAddressee(com.braintribe.model.service.api.InstanceId.of(null,platform.application().applicationId()));
            var result=multicast.eval(platform.serviceProcessing().systemEvaluator()).getReasoned();if(result.isUnsatisfied())throw new com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling(result);
        });com.braintribe.wire.api.scope.InstanceConfiguration.currentInstance().onDestroy(notifications::close);return notifications;
    }
    @Managed private RepositoryGraphLoader graphLoader(){
        return new RepositoryGraphLoader(()->{
            var domain=access.accessDomains().byId(configuration().getAccessId());
            var config=(hiconic.rx.hibernate.model.configuration.HibernatePersistenceConfiguration)domain.access();
            var factory=hibernate.persistence(config,domain.configuredDataModel(),getOrTunnel(database.dataSource(configuration().getDatabaseName()))).sessionFactory();
            ResolutionTrace.registerSqlStatistics(factory.getStatistics());
            return new tribefire.extension.hibernate.graphfetching.HibernateSessionFetchQueryFactory(factory);
        },()->access.accessDomains().byId(configuration().getAccessId()).configuredDataModel().modelOracle());
    }

    @Managed private HibernateAccess accessDenotation() {
        HibernateAccess result = HibernateAccess.T.create();
        result.setAccessId(configuration().getAccessId());
        result.setDisplayName("Pocidade repositories");
        result.setDatabaseName(configuration().getDatabaseName());
        result.setResourceStorageId(configuration().getStorageId());
        var modelNames = new java.util.ArrayList<String>();
        modelNames.add("dev.hiconic.pocidade:pocidade-data-model");
        modelNames.addAll(configuration().getResourceSourceModelNames());
        result.setDataModelNames(modelNames);
        return result;
    }
    @Managed private PocidadeConfiguration configuration() {
        return getOrTunnel(platform.configuration().readConfig(PocidadeConfiguration.T));
    }
}

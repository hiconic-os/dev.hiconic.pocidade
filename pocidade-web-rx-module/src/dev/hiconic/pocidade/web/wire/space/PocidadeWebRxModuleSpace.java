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
package dev.hiconic.pocidade.web.wire.space;
import java.util.Map;
import java.util.List;
import hiconic.rx.access.module.api.AccessContract;
import hiconic.rx.access.smood.model.configuration.SmoodAccess;
import hiconic.rx.workbench.api.WorkbenchContract;
import hiconic.rx.explorer.processing.SystemWorkbenchInitializer;
import hiconic.rx.explorer.processing.SystemWorkbenchInitializer.Entry;
import hiconic.rx.module.api.service.ModelConfigurations;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;
import java.util.Set;
import java.util.HashSet;
import hiconic.rx.module.api.wire.RxPlatformContract;
import com.braintribe.wire.api.annotation.Import;
import com.braintribe.wire.api.annotation.Managed;
import com.braintribe.gm.model.reason.meta.HttpStatusCode;
import dev.hiconic.pocidade.model.reason.*;
import hiconic.rx.module.api.service.ServiceDomainConfigurations;
import hiconic.rx.module.api.wire.RxModuleContract;
import hiconic.rx.web.server.api.WebServerContract;
import hiconic.rx.web.server.api.WebAppNavigationEntry;
import hiconic.rx.security.web.api.WebSecurityContract;

@Managed
public class PocidadeWebRxModuleSpace implements RxModuleContract {
    @Import private AccessContract access;
    @Import private WorkbenchContract workbenches;
    @Import private RxPlatformContract platform;
    @Import private WebServerContract web;
    @Import private WebSecurityContract security;
    @Managed private PocidadeConfiguration configuration() {
        return platform.configuration().readConfig(PocidadeConfiguration.T).get();
    }
    @Managed private SmoodAccess repositoryWorkbench() {
        SmoodAccess result = SmoodAccess.T.create();
        result.setAccessId(configuration().getAccessId() + ".wb");
        result.setDisplayName("Repository Explorer Workbench");
        result.setDataModelNames(List.of("com.braintribe.gm:legacy-workbench-model",
                "com.braintribe.gm:essential-meta-data-model", "com.braintribe.gm:basic-value-descriptor-model"));
        return result;
    }
    @Override public void configureModels(ModelConfigurations configurations) {
        access.configureModels(repositoryWorkbench());
    }
    @Override public void configureServiceDomains(ServiceDomainConfigurations domains) {
        access.deploy(repositoryWorkbench());
        domains.byId("pocidade").configureModel(editor -> {
            HttpStatusCode conflict = HttpStatusCode.T.create(); conflict.setCode(409);
            editor.onEntityType(RepositoryRevisionConflict.T).addMetaData(conflict);
            editor.onEntityType(PartRevisionConflict.T).addMetaData(conflict);
            editor.onEntityType(PublicationConflict.T).addMetaData(conflict);
            HttpStatusCode tooLarge=HttpStatusCode.T.create();tooLarge.setCode(413);editor.onEntityType(PublicationTooLarge.T).addMetaData(tooLarge);
            editor.onEntityType(RepositoryInUse.T).addMetaData(conflict);
            HttpStatusCode badMetadata=HttpStatusCode.T.create();badMetadata.setCode(500);editor.onEntityType(dev.hiconic.pocidade.model.reason.InvalidRepositoryMetadata.T).addMetaData(badMetadata);
            HttpStatusCode upstreamFailure=HttpStatusCode.T.create();upstreamFailure.setCode(502);editor.onEntityType(ProxyFetchFailed.T).addMetaData(upstreamFailure);
            for(var type:java.util.List.of(dev.hiconic.pocidade.model.reason.UpstreamChecksumMismatch.T,dev.hiconic.pocidade.model.reason.UpstreamChecksumUnavailable.T,dev.hiconic.pocidade.model.reason.UpstreamChecksumInvalid.T))editor.onEntityType(type).addMetaData(upstreamFailure);
            HttpStatusCode badRequest = HttpStatusCode.T.create(); badRequest.setCode(400);
            editor.onEntityType(RepositoryCycle.T).addMetaData(badRequest);
        });
    }
    @Managed private dev.hiconic.pocidade.web.processing.MavenRepositoryServlet mavenServlet() {
        return new dev.hiconic.pocidade.web.processing.MavenRepositoryServlet(
                () -> platform.serviceProcessing().evaluator(), platform.marshalling().marshallers());
    }
    @Override public void onDeploy() {
        web.addServlet("", "pocidade-maven", "/maven/*", mavenServlet());
        web.addFilterMapping("", hiconic.rx.web.server.api.WebServerFilters.authenticationContext, "/maven/*", jakarta.servlet.DispatcherType.REQUEST);
        workbenches.registerWorkbench(configuration().getAccessId(), repositoryWorkbench().getAccessId(),
                new SystemWorkbenchInitializer(List.of(
                    new Entry("repositories", "Repositories", "dev.hiconic.pocidade.model.Repository"),
                    new Entry("artifacts", "Artifacts", "dev.hiconic.pocidade.model.Artifact"),
                    new Entry("parts", "Parts", "dev.hiconic.pocidade.model.Part"),
                    new Entry("named-files", "Literal files", "dev.hiconic.pocidade.model.NamedPart"),
                    new Entry("metadata", "Maven metadata", "dev.hiconic.pocidade.model.RepositoryMetadata"),
                    new Entry("security", "Global security", "dev.hiconic.pocidade.model.RepositorySecurity")), path -> null));
        // Preserve the configured endpoint path, but let the browser supply its public host/scheme/port.
        // A configured loopback hostname is not the public origin (localhost, forwarded ports, reverse proxy).
        String endpointPath = java.util.Objects.requireNonNullElse(java.net.URI.create(web.defaultEndpointUrl()).getRawPath(), "")
                .replaceAll("/+$", "");
        web.addWebAppRuntimeConfiguration("pocidade", () -> {
            Map<String, Object> runtime = new java.util.LinkedHashMap<>(Map.of(
                "servicesUrl", endpointPath.isEmpty() ? "/" : endpointPath,
                "loginUrl", endpointPath + (security.defaultLoginPath().startsWith("/") ? "" : "/") + security.defaultLoginPath(),
                "logoutUrl", endpointPath + "/logout",
                "explorerUrl", "/tribefire-explorer/?accessId=pocidade#default",
                "swaggerUrl", endpointPath+"/openapi/ui/services/pocidade",
                "mavenBaseUrl", "/maven/"));
            if (configuration().getBrandingLogoUrl() != null && !configuration().getBrandingLogoUrl().isBlank()) {
                runtime.put("brandingLogoUrl", configuration().getBrandingLogoUrl());
                if (configuration().getBrandingName() != null)
                    runtime.put("brandingName", configuration().getBrandingName());
            }
            if (web.isWebAppRegistered("log-reflection"))
                runtime.put("logReflectionUrl", "/log-reflection/");
            return runtime;
        });
        Set<String> adminRoles = new HashSet<>(platform.auth().roleAuthorization().adminRoles());
        adminRoles.add("repo-admin");
        web.addWebAppNavigation(new WebAppNavigationEntry("pocidade", "Pocidade",
                "Manage package repositories and access rules", adminRoles, 110));
    }
}

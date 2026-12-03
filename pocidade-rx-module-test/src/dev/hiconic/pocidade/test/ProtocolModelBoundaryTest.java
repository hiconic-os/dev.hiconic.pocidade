// Licensed under the Apache License, Version 2.0.
package dev.hiconic.pocidade.test;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;
import com.braintribe.model.generic.GMF;
import com.braintribe.model.generic.reflection.Model;
import dev.hiconic.pocidade.model.api.OpenResolutionScope;
import dev.hiconic.pocidade.model.reason.RepositoryReason;

public class ProtocolModelBoundaryTest {
    private Set<String> dependencies(String name) {
        var names = new HashSet<String>();
        var queue = new ArrayDeque<Model>();
        queue.add(GMF.getTypeReflection().getModel(name));
        while (!queue.isEmpty()) {
            var model = queue.remove();
            if (names.add(model.name())) queue.addAll(model.getDependencies());
        }
        return names;
    }

    @Test public void sharedContractHasNoApplicationBackEdge() {
        var names = dependencies("com.braintribe.devrock:extended-maven-api-model");
        assertFalse(names.toString(), names.stream().anyMatch(n -> n.startsWith("dev.hiconic.pocidade:")));
        assertTrue(names.contains("com.braintribe.devrock:extended-maven-reason-model"));
    }

    @Test public void persistenceNeverPullsInTheServiceContract() {
        var names = dependencies("dev.hiconic.pocidade:pocidade-data-model");
        assertFalse(names.toString(), names.contains("com.braintribe.devrock:extended-maven-api-model"));
        assertFalse(names.toString(), names.contains("com.braintribe.gm:service-api-model"));
    }

    @Test public void protocolTypesHaveOneNewOwnerAndKeepTheirIdentities() {
        var protocol = GMF.getTypeReflection().getModel("com.braintribe.devrock:extended-maven-api-model");
        var application = GMF.getTypeReflection().getModel("dev.hiconic.pocidade:pocidade-api-model");
        var reasons = GMF.getTypeReflection().getModel("com.braintribe.devrock:extended-maven-reason-model");
        assertTrue(protocol.getDeclaredJavaTypes().contains(OpenResolutionScope.class));
        assertFalse(application.getDeclaredJavaTypes().contains(OpenResolutionScope.class));
        assertTrue(reasons.getDeclaredJavaTypes().contains(RepositoryReason.class));
        assertEquals("dev.hiconic.pocidade.model.api.OpenResolutionScope", OpenResolutionScope.T.getTypeSignature());
    }
}

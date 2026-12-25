// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.model.api;
import com.braintribe.model.generic.*;
import com.braintribe.model.generic.reflection.*;
import java.util.*;
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.service.api.ServiceRequest;
public interface ListRepositoryRoles extends RepositoryAdminRequest {
 EntityType<ListRepositoryRoles> T=EntityTypes.T(ListRepositoryRoles.class);
 String getRepositoryName();void setRepositoryName(String value);
 String getQuery();void setQuery(String value);
 Set<String> getNames();void setNames(Set<String> names);
 int getOffset();void setOffset(int value);
 @com.braintribe.model.generic.annotation.Initializer("50") int getLimit();void setLimit(int value);
 @Override EvalContext<RepositoryRolePage> eval(Evaluator<ServiceRequest> evaluator);
}

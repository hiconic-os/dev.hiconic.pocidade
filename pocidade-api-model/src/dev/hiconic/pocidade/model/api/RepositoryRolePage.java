// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.model.api;
import com.braintribe.model.generic.*;
import com.braintribe.model.generic.reflection.*;
import java.util.*;
public interface RepositoryRolePage extends GenericEntity {
 EntityType<RepositoryRolePage> T=EntityTypes.T(RepositoryRolePage.class);
 List<RepositoryRole> getRoles();void setRoles(List<RepositoryRole> roles);
 boolean getAvailable();void setAvailable(boolean value);
 boolean getHasMore();void setHasMore(boolean value);
}

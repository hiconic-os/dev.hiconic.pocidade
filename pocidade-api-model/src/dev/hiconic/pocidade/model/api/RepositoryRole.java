// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.model.api;
import com.braintribe.model.generic.*;
import com.braintribe.model.generic.reflection.*;
import java.util.*;
/** Role identity projection; never contains users or credentials. */
public interface RepositoryRole extends GenericEntity {
 EntityType<RepositoryRole> T=EntityTypes.T(RepositoryRole.class);
 String getName();void setName(String name);
 String getRoleId();void setRoleId(String id);
}

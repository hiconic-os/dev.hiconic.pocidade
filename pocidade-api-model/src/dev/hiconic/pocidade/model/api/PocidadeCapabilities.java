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
package dev.hiconic.pocidade.model.api;

import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;

public interface PocidadeCapabilities extends GenericEntity {
    EntityType<PocidadeCapabilities> T = EntityTypes.T(PocidadeCapabilities.class);

    String authenticated = "authenticated";
    boolean getAuthenticated();
    void setAuthenticated(boolean authenticated);

    String canManage = "canManage";
    boolean getCanManage();
    void setCanManage(boolean canManage);

    String securityActive = "securityActive";
    boolean getSecurityActive();
    void setSecurityActive(boolean securityActive);

    String userName = "userName";
    String getUserName();
    void setUserName(String userName);
}

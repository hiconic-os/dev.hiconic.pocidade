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
package dev.hiconic.pocidade.model.configuration;

import java.util.Set;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.annotation.Initializer;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;

public interface PocidadeConfiguration extends GenericEntity {
    EntityType<PocidadeConfiguration> T = EntityTypes.T(PocidadeConfiguration.class);

    /** Optional instance branding shown below the Pocidade wordmark; URL may point to a locally packaged asset. */
    String getBrandingLogoUrl();
    void setBrandingLogoUrl(String url);
    /** Accessible name of the organization or instance represented by the optional logo. */
    String getBrandingName();
    void setBrandingName(String name);

    /** Roles allowed to repair configuration independently of repository content permissions. */
    @Initializer("{'repo-admin'}")
    Set<String> getRepositoryConfigurationAdminRoles();
    void setRepositoryConfigurationAdminRoles(Set<String> roles);

    /** Legacy configuration, ignored. Administration follows platform roles; content access requires explicit repository rules. */
    Set<String> getInitialRepositoryAdminRoles();
    void setInitialRepositoryAdminRoles(Set<String> roles);

    java.util.Map<String,ProxyCredentials> getProxyCredentials();
    void setProxyCredentials(java.util.Map<String,ProxyCredentials> credentials);
    /** Mutable proxy content is revalidated after this many seconds; released files stay cached. */
    /** Fixed window after successful metadata validation for requests without a scope; reads do not extend it. Zero disables it. New resolution scopes bypass it. */
    @Initializer("60L") Long getProxyMutableTtlSeconds(); void setProxyMutableTtlSeconds(Long seconds);
    @Initializer("268435456L") Long getMaxPublishPartBytes(); void setMaxPublishPartBytes(Long bytes);
    @Initializer("268435456L") Long getMaxProxyPartBytes(); void setMaxProxyPartBytes(Long bytes);
    @Initializer("67108864L") Long getMaxArchiveBytes(); void setMaxArchiveBytes(Long bytes);
    @Initializer("33554432L") Long getMaxArchiveEntryBytes(); void setMaxArchiveEntryBytes(Long bytes);
    @Initializer("5000") Integer getMaxArchiveEntries(); void setMaxArchiveEntries(Integer entries);
    /** Replica-local cache. Use a different directory per process; never a shared payload store. */
    @Initializer("'./data/pocidade-payload-cache'")
    String getPayloadCacheDirectory(); void setPayloadCacheDirectory(String value);
    @Initializer("10737418240L")
    Long getPayloadCacheMaxBytes(); void setPayloadCacheMaxBytes(Long value);
    @Initializer("50000")
    Integer getPayloadCacheMaxEntries(); void setPayloadCacheMaxEntries(Integer value);
    @Initializer("100000")
    Integer getPayloadCacheHistoryEntries(); void setPayloadCacheHistoryEntries(Integer value);
    @Initializer("3")
    Integer getPayloadCacheMinimumAccesses(); void setPayloadCacheMinimumAccesses(Integer value);
    @Initializer("3600L")
    Long getPayloadCacheStatisticsHalfLifeSeconds(); void setPayloadCacheStatisticsHalfLifeSeconds(Long value);
    @Initializer("25")
    Integer getPayloadCacheAdmissionMarginPercent(); void setPayloadCacheAdmissionMarginPercent(Integer value);
    /** Independent backend operations; explicitly dependent source-composition calls share a lease.
     * Actual physical connection count can exceed this budget for nested sources. */
    /** Simultaneous backend payload operations per replica, independent of HTTP download count. */
    @Initializer("10")
    Integer getMaxConcurrentPayloadAccesses(); void setMaxConcurrentPayloadAccesses(Integer value);
    @Initializer("30")
    Integer getPayloadReadWaitSeconds(); void setPayloadReadWaitSeconds(Integer value);

    /** Replica-local physical descriptor working set, independent of the payload file cache. */
    @Initializer("onDemand") RepositoryWarmupMode getRepositoryWarmupMode(); void setRepositoryWarmupMode(RepositoryWarmupMode mode);
    @Initializer("200000") int getRepositoryMemoryMaxEntries(); void setRepositoryMemoryMaxEntries(int value);
    @Initializer("500") int getRepositoryWarmupBatchSize(); void setRepositoryWarmupBatchSize(int value);
    /** Wait for the selected warm-up before reporting application-ready; false warms in background. */
    boolean getRepositoryWarmupBlocking(); void setRepositoryWarmupBlocking(boolean value);
    @Initializer("25") int getRepositoryInvalidationBatchMillis(); void setRepositoryInvalidationBatchMillis(int value);

    String accessId = "accessId";
    @Initializer("'pocidade'")
    String getAccessId();
    void setAccessId(String accessId);

    String databaseName = "databaseName";
    @Initializer("'pocidade-db'")
    String getDatabaseName();
    void setDatabaseName(String databaseName);

    String storageId = "storageId";
    @Initializer("'pocidade-parts'")
    String getStorageId();
    void setStorageId(String storageId);
    /** Concrete ResourceSource models required by the selected storage backend. */
    Set<String> getResourceSourceModelNames();
    void setResourceSourceModelNames(Set<String> resourceSourceModelNames);
 @com.braintribe.model.generic.annotation.Initializer("300L") Long getFreshnessScopeSeconds(); void setFreshnessScopeSeconds(Long value);
 @com.braintribe.model.generic.annotation.Initializer("10000") Integer getMaxFreshnessScopes(); void setMaxFreshnessScopes(Integer value);
}

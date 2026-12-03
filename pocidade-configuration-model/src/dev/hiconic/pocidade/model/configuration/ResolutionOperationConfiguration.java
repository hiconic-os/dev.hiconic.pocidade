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
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.reflection.*;
public interface ResolutionOperationConfiguration extends GenericEntity {
 EntityType<ResolutionOperationConfiguration> T=EntityTypes.T(ResolutionOperationConfiguration.class);
 /** Base64-encoded AES-256 keys shared by all replicas. Empty generates a local-only ephemeral key. */
 @com.braintribe.model.generic.annotation.meta.Confidential java.util.Map<String,String> getTokenKeys(); void setTokenKeys(java.util.Map<String,String> value);
 @com.braintribe.model.generic.annotation.Initializer("'current'") String getActiveKeyId(); void setActiveKeyId(String value);
 @com.braintribe.model.generic.annotation.Initializer("2") int getParallelism(); void setParallelism(int value);
 @com.braintribe.model.generic.annotation.Initializer("16") int getMaxOperations(); void setMaxOperations(int value);
 @com.braintribe.model.generic.annotation.Initializer("4") int getMaxOperationsPerUser(); void setMaxOperationsPerUser(int value);
 @com.braintribe.model.generic.annotation.Initializer("60L") long getRetentionSeconds(); void setRetentionSeconds(long value);
 @com.braintribe.model.generic.annotation.Initializer("300L") long getTimeoutSeconds(); void setTimeoutSeconds(long value);
 /** Absolute token lifetime; authenticated interest renews only the idle retention, never this bound. */
 @com.braintribe.model.generic.annotation.Initializer("3600L") long getMaxLifetimeSeconds(); void setMaxLifetimeSeconds(long value);
}

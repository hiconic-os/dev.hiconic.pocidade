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
/** Warm only persisted physical data; never crawl upstream or load ordinary part payloads. */
public enum RepositoryWarmupMode implements com.braintribe.model.generic.base.EnumBase<RepositoryWarmupMode> {
 disabled, onDemand, structure, full;
 public static final com.braintribe.model.generic.reflection.EnumType<RepositoryWarmupMode> T=com.braintribe.model.generic.reflection.EnumTypes.T(RepositoryWarmupMode.class);
 @Override public com.braintribe.model.generic.reflection.EnumType<RepositoryWarmupMode> type(){return T;}
}

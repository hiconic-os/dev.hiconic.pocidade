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
import {Repository,NativeRepository,NativeNature,ProxyRepository,VirtualRepository,ViewRepository,StoredRepository,ProxyNature,CompositeNature,ViewNature,StoredNature,RemoteNature} from "@dev.hiconic/pocidade_pocidade-data-model";
/** The persisted nature wins over the historical identity subtype. Fallback is for old fixtures only. */
export function natureOf(repository:Repository):any {
 if(repository.nature)return repository.nature;
 if(ProxyRepository.isInstance(repository))return Object.assign(ProxyNature.create(),{upstreamUrl:(repository as ProxyRepository).upstreamUrl,credentialReference:(repository as ProxyRepository).credentialReference,artifactFilter:(repository as ProxyRepository).contentFilter,changeSource:(repository as ProxyRepository).changeSource,sealed:(repository as ProxyRepository).sealed});
 if(NativeRepository.isInstance(repository))return NativeNature.create();
 if(ViewRepository.isInstance(repository))return repository;
 if(VirtualRepository.isInstance(repository))return repository;
 return repository;
}
export function isProxy(repository:Repository){return repository.nature?ProxyNature.isInstance(repository.nature):ProxyRepository.isInstance(repository);}
export function isView(repository:Repository){return repository.nature?ViewNature.isInstance(repository.nature):ViewRepository.isInstance(repository);}
export function isComposite(repository:Repository){return repository.nature?CompositeNature.isInstance(repository.nature):VirtualRepository.isInstance(repository);}
export function isStored(repository:Repository){return repository.nature?StoredNature.isInstance(repository.nature):StoredRepository.isInstance(repository);}

export function isRemote(repository:Repository){return !!repository.nature&&RemoteNature.isInstance(repository.nature);}

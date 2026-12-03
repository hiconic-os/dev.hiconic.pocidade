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
import { ArtifactIndexChangeSource,PocidadeApiChangeSource,RepositoryChangeSource } from '@dev.hiconic/pocidade_pocidade-data-model';
export type ChangeSourceDraft={kind:'none'|'artifact-index'|'pocidade-api';completeInventory:boolean;freshnessSeconds:string;indexPath:string;groupId:string;artifactId:string;versionRange:string;endpointUrl:string;repositoryName:string};
export const noChangeSource=():ChangeSourceDraft=>({kind:'none',completeInventory:false,freshnessSeconds:'60',indexPath:'',groupId:'meta',artifactId:'artifact-index',versionRange:'[1,)',endpointUrl:'',repositoryName:''});
export function changeSourceDraft(source:RepositoryChangeSource|null|undefined):ChangeSourceDraft {const result=noChangeSource();if(!source)return result;result.freshnessSeconds=String(source.freshnessSeconds??60n);result.completeInventory=source.completeInventory;if(ArtifactIndexChangeSource.isInstance(source)){result.kind='artifact-index';const index=source as ArtifactIndexChangeSource;result.indexPath=index.indexPath??'';result.groupId=index.groupId;result.artifactId=index.artifactId;result.versionRange=index.versionRange;}else if(PocidadeApiChangeSource.isInstance(source)){result.kind='pocidade-api';result.endpointUrl=(source as PocidadeApiChangeSource).endpointUrl;result.repositoryName=(source as PocidadeApiChangeSource).repositoryName??'';}else throw new Error('Unsupported change source');return result;}
export function modeledChangeSource(draft:ChangeSourceDraft):RepositoryChangeSource|null {if(draft.kind==='none')return null;const result=draft.kind==='artifact-index'?ArtifactIndexChangeSource.create():PocidadeApiChangeSource.create();result.freshnessSeconds=BigInt(draft.freshnessSeconds);result.completeInventory=draft.completeInventory;if(ArtifactIndexChangeSource.isInstance(result)){const index=result as ArtifactIndexChangeSource;index.indexPath=draft.indexPath||null;index.groupId=draft.groupId;index.artifactId=draft.artifactId;index.versionRange=draft.versionRange;}else{(result as PocidadeApiChangeSource).endpointUrl=draft.endpointUrl;(result as PocidadeApiChangeSource).repositoryName=draft.repositoryName||null;}return result;}

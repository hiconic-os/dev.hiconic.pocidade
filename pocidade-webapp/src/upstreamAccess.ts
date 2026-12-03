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
import {MavenUpstreamAccess,GitHubUpstreamAccess,PocidadeUpstreamAccess,PocidadeApiChangeSource,ProxyNature} from '@dev.hiconic/pocidade_pocidade-data-model';
export type UpstreamDraft={kind:'maven'|'github'|'pocidade';owner:string;repository:string;endpointUrl:string;repositoryName:string};
export const noUpstreamAccess=():UpstreamDraft=>({kind:'maven',owner:'',repository:'',endpointUrl:'',repositoryName:''});
export function upstreamDraft(proxy:ProxyNature|null|undefined):UpstreamDraft {
 const result=noUpstreamAccess(),access=proxy?.upstreamAccess;
 if(!proxy)return result;
 if(access&&GitHubUpstreamAccess.isInstance(access)){const value=access as GitHubUpstreamAccess;return {...result,kind:'github',owner:value.owner,repository:value.repository};}
 if(access&&PocidadeUpstreamAccess.isInstance(access)){const value=access as PocidadeUpstreamAccess;return {...result,kind:'pocidade',endpointUrl:value.endpointUrl,repositoryName:value.repositoryName};}
 if(!access&&proxy){const github=suggestedGitHubAccess(proxy.upstreamUrl);if(github)return github;if(proxy.changeSource&&PocidadeApiChangeSource.isInstance(proxy.changeSource)){const feed=proxy.changeSource as PocidadeApiChangeSource;const path=new URL(proxy.upstreamUrl).pathname.replace(/\/+$/,'');return {...result,kind:'pocidade',endpointUrl:feed.endpointUrl,repositoryName:feed.repositoryName??path.slice(path.lastIndexOf('/')+1)};}}
 return result;
}
export function modeledUpstreamAccess(draft:UpstreamDraft){
 if(draft.kind==='github'){const value=GitHubUpstreamAccess.create();value.owner=draft.owner;value.repository=draft.repository;return value;}
 if(draft.kind==='pocidade'){const value=PocidadeUpstreamAccess.create();value.endpointUrl=draft.endpointUrl;value.repositoryName=draft.repositoryName;return value;}
 return MavenUpstreamAccess.create();
}
/** A suggestion for new input only; dispatch uses the saved model type. */
export function suggestedGitHubAccess(url:string):UpstreamDraft|null {
 try{const uri=new URL(url),match=uri.pathname.match(/^\/([A-Za-z0-9_.-]+)\/([A-Za-z0-9_.-]+)\/?$/);if(uri.protocol==='https:'&&uri.hostname==='maven.pkg.github.com'&&!uri.username&&!uri.password&&!uri.search&&!uri.hash&&(!uri.port||uri.port==='443')&&match)return {...noUpstreamAccess(),kind:'github',owner:match[1],repository:match[2]};}catch{}
 return null;
}

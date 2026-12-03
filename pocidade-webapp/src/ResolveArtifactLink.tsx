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
import {t} from "./i18n";
import {Workflow} from "lucide-solid";
import type {RepositoryClient} from "./api";
export function resolverRoute(group:string,artifact:string,version:string,repository?:string){return "#/maven/resolve?"+new URLSearchParams({terminal:`${group}:${artifact}#${version}`,...(repository?{repo:repository}:{})});}
/** Exact coordinates, kept separate from the normal artifact/part navigation. */
export function ResolveArtifactLink(props:{group:string;artifact:string;version:string;repository?:string;api?:RepositoryClient;openTarget:(route:string)=>void;onFailure?:(error:unknown)=>void}){
 const title=()=>t("Resolve {0}",`${props.group}:${props.artifact}#${props.version}`);
 const exactRepository=()=>props.repository&&!/[?*]/.test(props.repository)?props.repository:undefined;
 return <a class="resolve-artifact-link" aria-label={title()} title={title()} href={resolverRoute(props.group,props.artifact,props.version,exactRepository())} onClick={async event=>{
  event.stopPropagation();if(event.ctrlKey||event.metaKey||event.shiftKey||event.altKey)return;event.preventDefault();
  try{let repository=exactRepository();if(!repository&&props.api){const page=await props.api.searchArtifacts({query:"",repository:props.repository||"",mode:"versionedArtifacts",groupId:props.group,artifactId:props.artifact,version:props.version},0);const match=page.items.find(row=>row.kind==="version");if(match?.kind==="version")repository=match.value.occurrences[0]?.address.repositoryName;}
   props.openTarget(resolverRoute(props.group,props.artifact,props.version,repository));
  }catch(error){props.onFailure?.(error);}
 }}><Workflow size={14}/></a>;
}

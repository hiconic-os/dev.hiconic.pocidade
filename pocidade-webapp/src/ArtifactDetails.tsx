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
import {HelpButton} from "./help/context";
import {t} from "./i18n";
import {ResolveArtifactLink} from "./ResolveArtifactLink";
import { createSignal, createEffect, onCleanup, For, Show } from "solid-js";
import type { RepositoryClient, ArtifactGroupItem } from "./api";
import { ArtifactFiles } from "./ArtifactFiles";
/** Shared between quick inspection in search and the permanent artifact overview. */
export function ArtifactDetails(props:{api:RepositoryClient;artifact:ArtifactGroupItem;repository:string;openTarget:(route:string)=>void;onFailure:(error:unknown)=>void;onSuccess:(message:string)=>void;embedded?:boolean;onClose?:()=>void}) {
  const [repositories,setRepositories]=createSignal<string[]>([]),[owner,setOwner]=createSignal(""),[loading,setLoading]=createSignal(false);let generation=0;
  createEffect(()=>{const artifact=props.artifact,scope=props.repository,current=++generation;setRepositories([]);setOwner("");setLoading(true);
    void props.api.artifactRepositories(artifact.groupId,artifact.artifactId,scope).then(values=>{if(current===generation){setRepositories(values);setOwner(values[0] || "");}}).catch(error=>{if(current===generation)props.onFailure(error);}).finally(()=>{if(current===generation)setLoading(false);});
  });onCleanup(()=>generation++);
  const route=(version?:string)=>"#/maven/artifacts?"+new URLSearchParams({group:props.artifact.groupId,artifact:props.artifact.artifactId,...(props.repository?{repo:props.repository}:{}),...(version?{version,detail:"1",mode:"versions"}:{detail:"artifact",mode:"versions"})}).toString();
  return <section class="artifact-details" data-help="parts#metadata" aria-label={t("Artifact details")}><div class="section-heading"><div><div class="identity-group">{props.artifact.groupId}</div><div class="help-heading"><h2>{props.artifact.artifactId}</h2><HelpButton target="parts#metadata"/></div></div><div class="part-list-actions"><Show when={props.embedded}><a class="button" href={route()} onClick={e=>{if(!e.ctrlKey&&!e.metaKey&&!e.shiftKey){e.preventDefault();props.openTarget(route());}}}>{t("Open in tab")}</a></Show><Show when={props.onClose}><button aria-label={t("Close artifact details")} onClick={props.onClose}>×</button></Show></div></div>
  <Show when={loading()}><p role="status">{t("Loading artifact details…")}</p></Show><Show when={repositories().length}><label class="artifact-owner">{t("Repository")}<select value={owner()} onChange={e=>setOwner(e.currentTarget.value)}><For each={repositories()}>{name=><option>{name}</option>}</For></select></label></Show>
  <Show when={props.embedded && props.artifact.versions?.length}><div class="version-badges"><For each={props.artifact.versions}>{version=><span class="version-with-resolve"><a class="badge" href={route(version)} onClick={e=>{if(!e.ctrlKey&&!e.metaKey&&!e.shiftKey){e.preventDefault();props.openTarget(route(version));}}}>{version}</a><ResolveArtifactLink group={props.artifact.groupId} artifact={props.artifact.artifactId} version={version} repository={props.repository||owner()} api={props.api} openTarget={props.openTarget} onFailure={props.onFailure}/></span>}</For></div></Show>
  <Show when={owner()}><ArtifactFiles api={props.api} address={{groupId:props.artifact.groupId,artifactId:props.artifact.artifactId,repositoryName:owner(),version:null}} repository={props.repository} onFailure={props.onFailure} onSuccess={props.onSuccess}/></Show>
  <Show when={!loading()&&!repositories().length}><p class="muted">{t("No accessible repositories for this artifact.")}</p></Show></section>;
}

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
import {ReasonTree} from "./ReasonTree";
import {t} from "./i18n";
import {For,Show,onMount,onCleanup} from "solid-js";
import {Portal} from "solid-js/web";
import {X} from "lucide-solid";
import {ArtifactCoordinate} from "./ArtifactCoordinate";
import {ResolveArtifactLink} from "./ResolveArtifactLink";
import type {ResolutionNode,ResolutionClash} from "./resolution";
import {artifactOf,coordinates,reasonOf,reasonText,childrenOf,dependersOf} from "./resolution";
export interface NodeSelection{node:ResolutionNode;via?:ResolutionNode;relation?:string;clash?:ResolutionClash;}
export function ResolutionNodeDetails(props:{selection?:NodeSelection;repository:string;openTarget:(route:string)=>void}){
 return <section class="resolver-node-details" aria-label={t("Selected node details")}><h3>{t("Selected node")}</h3><Show when={props.selection} fallback={<p class="muted">{t("Select a tree node to see its reasons and details here.")}</p>}>{selection=><div class="resolution-details">
  <h4><ArtifactCoordinate node={artifactOf(selection().node)}/></h4><dl>
  <dt>{selection().relation?.includes("depender") ? t("Requires") : t("Requested")}</dt><dd><ArtifactCoordinate node={selection().via??selection().node} dependency/></dd>
  <dt>{t("Scope")}</dt><dd>{(selection().via??selection().node).scope??"—"}</dd><dt>{t("Optional")}</dt><dd>{(selection().via??selection().node).optional ? t("Yes") : t("No")}</dd>
  <dt>{t("Declared by")}</dt><dd>{(selection().via??selection().node).declarator?coordinates((selection().via??selection().node).declarator!):"—"}</dd>
  <dt>{t("Dependencies")}</dt><dd>{childrenOf(selection().node).length}</dd><dt>{t("Dependers")}</dt><dd>{dependersOf(selection().node).length}</dd></dl>
  <Show when={reasonOf(selection().node)}><h4>{t("Reason")}</h4><ReasonTree reason={reasonOf(selection().node)}/></Show>
  <Show when={selection().clash}>{clash=><><h4>{t("Version clash")}</h4><p>{t("Selected: ")}<ArtifactCoordinate node={clash().solution}/></p><ul><For each={Array.from(clash().involvedDependencies)}>{dependency=><li><ArtifactCoordinate node={dependency} dependency/> → <ArtifactCoordinate node={clash().replacedSolutions?.get(dependency)??artifactOf(dependency)}/></li>}</For></ul></>}</Show>
  <Show when={artifactOf(selection().node).version&&(selection().node.solution||selection().node.dependencies)}><ResolveArtifactLink group={artifactOf(selection().node).groupId!} artifact={artifactOf(selection().node).artifactId!} version={artifactOf(selection().node).version!} repository={props.repository} openTarget={props.openTarget}/></Show>
 </div>}</Show></section>;
}

export function ResolutionNodeDialog(props:{selection:NodeSelection;repository:string;openTarget:(route:string)=>void;onClose:()=>void}){
 let dialog!:HTMLDialogElement;const previous=document.activeElement as HTMLElement|null;
 onMount(()=>dialog.showModal());onCleanup(()=>{dialog.close();if(previous?.isConnected)previous.focus();});
 return <Portal><dialog ref={dialog} class="resolver-node-dialog" aria-label={t("Selected node details")} onCancel={event=>{event.preventDefault();props.onClose();}}><header><h2>{t("Selected node details")}</h2><button type="button" class="icon-button" aria-label={t("Close")} onClick={props.onClose}><X size={17}/></button></header><ResolutionNodeDetails selection={props.selection} repository={props.repository} openTarget={route=>{props.onClose();props.openTarget(route);}}/></dialog></Portal>;
}

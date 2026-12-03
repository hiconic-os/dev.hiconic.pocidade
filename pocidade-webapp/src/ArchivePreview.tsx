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
import { createSignal, createMemo, createEffect, onCleanup, For, Show } from "solid-js";
import { Folder, FileText, Download } from "lucide-solid";
import type { RepositoryClient, ArtifactAddressItem, ArtifactPartItem, ArchiveEntryItem, ArchiveInventoryItem } from "./api";
import { TextPreview } from "./TextPreview";
type Node={name:string;path:string;entry?:ArchiveEntryItem;children:Map<string,Node>};
export function ArchivePreview(props:{api:RepositoryClient;address:ArtifactAddressItem;repository:string;part:ArtifactPartItem;onFailure:(error:unknown)=>void;onSuccess:(message:string)=>void}) {
 const [inventory,setInventory]=createSignal<ArchiveInventoryItem>(),[selected,setSelected]=createSignal<ArchiveEntryItem>(),[loading,setLoading]=createSignal(false),[preview,setPreview]=createSignal<{text:string;language:string;truncated:boolean}>(),[entryLoading,setEntryLoading]=createSignal(false),[downloading,setDownloading]=createSignal(false);
 let generation=0,entryGeneration=0;
 createEffect(()=>{const part=props.part,address=props.address,repository=props.repository,current=++generation;setInventory(undefined);setSelected(undefined);setLoading(true);
  void props.api.inspectArchive(address,repository,part).then(value=>{if(current===generation)setInventory(value);}).catch(error=>{if(current===generation)props.onFailure(error);}).finally(()=>{if(current===generation)setLoading(false);});
 });
 createEffect(()=>{const entry=selected(),current=++entryGeneration;setPreview(undefined);setEntryLoading(false);if(!entry?.canPreview)return;setEntryLoading(true);
  void props.api.previewArchiveEntry(props.address,props.repository,props.part,entry.name).then(value=>{if(current===entryGeneration)setPreview(value);}).catch(error=>{if(current===entryGeneration)props.onFailure(error);}).finally(()=>{if(current===entryGeneration)setEntryLoading(false);});
 });onCleanup(()=>{generation++;entryGeneration++;});
 const tree=createMemo(()=>{const root:Node={name:"",path:"",children:new Map()};for(const entry of inventory()?.entries || []){let parent=root,path="";for(const name of entry.name.replace(/\/$/,"").split("/")){path+=name+"/";if(!parent.children.has(name))parent.children.set(name,{name,path,children:new Map()});parent=parent.children.get(name)!;}parent.entry=entry;}return root;});
 const ordered=(node:Node)=>[...node.children.values()].sort((a,b)=>Number(!(a.children.size || a.entry?.directory))-Number(!(b.children.size || b.entry?.directory)) || a.name.localeCompare(b.name));
 const Nodes=(p:{node:Node})=><ul><For each={ordered(p.node)}>{node=><li><Show when={node.children.size || node.entry?.directory} fallback={<button class="archive-entry" classList={{selected:selected()?.name===node.entry?.name}} onClick={()=>setSelected(node.entry)} title={node.entry?.name}><FileText size={14}/>{node.name}</button>}><details><summary><Folder size={14}/>{node.name}</summary><Nodes node={node}/></details></Show></li>}</For></ul>;
 async function download(){const entry=selected();if(!entry)return;setDownloading(true);try{const result=await props.api.downloadArchiveEntry(props.address,props.repository,props.part,entry.name);const url=URL.createObjectURL(result.blob),a=document.createElement("a");a.href=url;a.download=result.name;document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),30000);props.onSuccess(t("Archive entry download started."));}catch(error){props.onFailure(error);}finally{setDownloading(false);}}
 return <section class="archive-browser" aria-label={t("Archive contents")}><h4>{t("Archive contents")}</h4><Show when={loading()}><p role="status">{t("Reading archive…")}</p></Show><Show when={inventory()}>{value=><><div class="archive-tree"><Nodes node={tree()}/></div><Show when={value().truncated}><p class="muted">{t("Inventory limited by the configured entry/path limit.")}</p></Show><Show when={value().ignoredEntries}><p class="muted">{value().ignoredEntries} {t(" unsafe paths omitted.")}</p></Show></>}</Show>
 <Show when={selected()}>{entry=><section class="archive-entry-detail"><div class="section-heading"><strong>{entry().name}</strong><button aria-label={t("Download archive entry {0}", entry().name)} disabled={downloading()} onClick={download}><Download size={15}/></button></div><p class="muted">{String(entry().size)} {t(" bytes")}</p><Show when={entryLoading()}><p role="status">{t("Loading entry…")}</p></Show><Show when={preview()}>{value=><TextPreview value={value()}/>}</Show><Show when={!entry().canPreview}><p class="muted">{t("Binary entry — download to inspect.")}</p></Show></section>}</Show></section>;
}

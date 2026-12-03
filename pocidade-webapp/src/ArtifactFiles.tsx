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
import {RowActions,type RowAction} from './RowActions';
import {useConfirmation} from "./Confirmation";
import {HelpButton} from "./help/context";
import {t,localeTag} from "./i18n";
import { SplitPane } from "./SplitPane";
import { createSignal, createEffect, onCleanup, For, Show } from "solid-js";
import { File, FileCode2, FileText, Archive, BookOpen, Braces, Download, Trash2, ArrowDown, ArrowUp } from "lucide-solid";
import { TextPreview } from "./TextPreview";
import { ArchivePreview } from "./ArchivePreview";
import type { RepositoryClient, ArtifactAddressItem, ArtifactPartItem } from "./api";
export const fileLabel=(part:ArtifactPartItem)=>part.fileName || `${part.classifier || "main"} ${part.type}`;
const key=(part:ArtifactPartItem)=>part.fileName || JSON.stringify([part.classifier,part.type,part.resolvedVersion]);
export function FileIcon(props:{part:ArtifactPartItem}) {
  const icon=()=>props.part.metadata?Braces:["pom","xml","yaml","yml"].includes(props.part.type)?FileCode2:props.part.classifier==="javadoc"?BookOpen:props.part.classifier==="sources"?FileCode2:["jar","war","ear","zip","gz"].includes(props.part.type)?Archive:["txt","md","properties"].includes(props.part.type)?FileText:File;
  return <span class="file-icon" title={props.part.metadata ? t("Maven metadata") : props.part.literal ? t("Literal filename") : t("Maven part")}>{icon()({size:17,"aria-hidden":true})}</span>;
}
function sizeLabel(size:bigint|null) { if(size==null)return "—";const bytes=Number(size);if(bytes<1024)return `${bytes} B`;const scale=Math.min(Math.floor(Math.log(bytes)/Math.log(1024)),4);return `${new Intl.NumberFormat(localeTag(),{maximumFractionDigits:1}).format(bytes/1024**scale)} ${["KiB","MiB","GiB","TiB"][scale-1]}`; }
export function ArtifactFiles(props:{api:RepositoryClient;address:ArtifactAddressItem;repository:string;onFailure:(e:unknown)=>void;onSuccess:(message:string)=>void}) {
 const confirm=useConfirmation();
  const [files,setFiles]=createSignal<ArtifactPartItem[]>([]),[selected,setSelected]=createSignal<ArtifactPartItem>(),[loading,setLoading]=createSignal(false),[more,setMore]=createSignal(false);
  const [order,setOrder]=createSignal("natural"),[descending,setDescending]=createSignal(false),[refresh,setRefresh]=createSignal(0);
  const [preview,setPreview]=createSignal<{text:string;language:string;truncated:boolean}>(),[previewLoading,setPreviewLoading]=createSignal(false),[previewFailed,setPreviewFailed]=createSignal(false);
  const [pending,setPending]=createSignal<string[]>([]);
  let generation=0,previewGeneration=0;
  const selectionTitle=()=>selected()?fileLabel(selected()!):t("File details");
  async function load(append=false) {
    const current=generation;setLoading(true);
    try {
      const page=await props.api.artifactParts(props.address,props.repository,append?files().length:0,order(),descending());
      if(current!==generation)return;
      setFiles(values=>append?[...values,...page.items]:page.items);setMore(page.hasMore);
      if(!append)setSelected(page.items.find(p=>p.type==="pom") || page.items[0]);
    }catch(error){if(current===generation)props.onFailure(error);}finally{if(current===generation)setLoading(false);}
  }
  createEffect(()=>{props.address;props.repository;order();descending();refresh();generation++;setFiles([]);setSelected(undefined);setMore(false);void load();});
  createEffect(()=>{
    const part=selected(),address=props.address,repository=props.repository,current=++previewGeneration;
    setPreview(undefined);setPreviewFailed(false);setPreviewLoading(false);
    if(!part?.canPreview)return;
    setPreviewLoading(true);
    void props.api.previewArtifactPart(address,repository,part).then(value=>{if(current===previewGeneration)setPreview(value);}).catch(error=>{if(current===previewGeneration){setPreviewFailed(true);props.onFailure(error);}}).finally(()=>{if(current===previewGeneration)setPreviewLoading(false);});
  });
  onCleanup(()=>{generation++;previewGeneration++;});
  function sort(column:string) {if(column==="natural"){setDescending(false);setOrder(column);}else if(order()===column)setDescending(!descending());else{setDescending(false);setOrder(column);}}
  const Header=(p:{column:string;label:string})=><th aria-sort={order()===p.column?(descending()?"descending":"ascending"):"none"}><button class="sort-heading" title={p.column==="natural" ? t("Natural order") : t("Sort by {0}", p.label)} onClick={()=>sort(p.column)}>{p.label}<Show when={order()===p.column && p.column!=="natural"}>{descending()?<ArrowDown size={12}/>:<ArrowUp size={12}/>}</Show></button></th>;
  async function action(part:ArtifactPartItem,kind:"download"|"delete") {
    if(kind==="delete" && !await confirm(t("Delete {0} from {1}?", fileLabel(part), props.address.repositoryName),{danger:true}))return;
    const current=generation,id=key(part);setPending(v=>[...v,id]);
    try {
      if(kind==="download") {
        const result=await props.api.downloadArtifactPart(props.address,props.repository,part),url=URL.createObjectURL(result.blob),a=document.createElement("a");a.href=url;a.download=result.name;document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),30000);props.onSuccess(t("Download started."));
      }else{
        await props.api.deleteArtifactPart(props.address,props.repository,part);
        if(current===generation){setFiles(v=>v.filter(p=>key(p)!==id));if(selected() && key(selected()!)===id)setSelected(files()[0]);}props.onSuccess(t("Part deleted."));
      }
    }catch(error){props.onFailure(error);}finally{setPending(v=>v.filter(p=>p!==id));}
  }
  return <section class="artifact-files" data-help="parts#files" aria-label={t("Artifact files")}><div class="section-heading"><div class="help-heading"><h3>{props.address.version ? t("Files") : t("Artifact files")}</h3><HelpButton target="parts#files"/></div><button disabled={loading()} onClick={()=>setRefresh(v=>v+1)}>{t("Refresh")}</button></div>
    <SplitPane class="file-browser" storageKey="files" label={t("Resize file inventory and preview")} master={<div class="file-inventory"><div class="table-wrap"><table class="parts-table"><thead><tr><Header column="natural" label="◇"/><Header column="classifier" label={t("Classifier")}/><Header column="type" label={t("Type")}/><Header column="size" label={t("Size")}/><Header column="createdAt" label={t("Upload datetime")}/><th>{t("Actions")}</th></tr></thead><tbody><For each={files()}>{part=><tr class="part-row" classList={{selected:selected() && key(selected()!)===key(part)}} tabindex="0" aria-selected={selected() && key(selected()!)===key(part)} onClick={()=>setSelected(part)} onKeyDown={e=>{if(e.target===e.currentTarget && (e.key==="Enter" || e.key===" ")){e.preventDefault();setSelected(part);}}}>
    <td><FileIcon part={part}/></td><td classList={{"literal-name":!!part.literal}} title={part.fileName || t("Resolved version: {0}",part.resolvedVersion)}>{part.classifier || <span class="muted">—</span>}</td><td>{part.type || <span class="muted">—</span>}</td><td title={part.potential?t("Generated on request"):t("{0} bytes", part.size)}>{sizeLabel(part.size)}</td><td><Show when={part.createdAt} fallback={<span class="muted">—</span>}>{date=><time class="upload-date" dateTime={date().toISOString()} title={date().toISOString()}>{new Intl.DateTimeFormat(localeTag(),{dateStyle:"medium",timeStyle:"short"}).format(date())}</time>}</Show></td>
    <td class="part-actions" onClick={e=>e.stopPropagation()}><RowActions label={fileLabel(part)} iconOnly items={[
 {id:'download',label:t('Download'),ariaLabel:t('Download {0} {1}',part.classifier||'main',part.type),icon:Download,disabled:!part.canDownload||pending().includes(key(part)),run:()=>action(part,'download')},
 {id:'delete',label:t('Delete'),ariaLabel:t('Delete {0} {1}',part.classifier||'main',part.type),icon:Trash2,danger:true,disabled:!part.canDelete||pending().includes(key(part)),run:()=>action(part,'delete')}]}/></td>
    </tr>}</For></tbody></table></div><Show when={!files().length && !loading()}><p class="muted">{t("No files at this scope.")}</p></Show><Show when={loading()}><p role="status">{t("Loading files…")}</p></Show><Show when={more()}><button disabled={loading()} onClick={()=>load(true)}>{t("Load more files")}</button></Show></div>} detail={<Show when={selected()}>{part=><aside class="file-detail" data-help="parts#preview" aria-label={t("File details")}><div class="file-detail-heading"><FileIcon part={part()}/><strong>{selectionTitle()}</strong></div><div class="file-facts"><Show when={part().metadata}><span>{t("Maven metadata")}</span></Show><span>{part().potential?t("Generated on request"):sizeLabel(part().size)}</span></div>
    <Show when={!part().potential}><details class="checksum-details" data-help="parts#checksums"><summary>{t("Checksums (")}{part().checksums.length})</summary><section aria-label={t("Part checksums")}><Show when={part().checksums.length} fallback={<p>{t("No checksums recorded for this part.")}</p>}><For each={[...part().checksums].sort(([a],[b])=>a.localeCompare(b))}>{([algorithm,hash])=><div class="checksum-value"><strong>{algorithm}</strong><code>{hash}</code></div>}</For></Show></section></details></Show>
    <Show when={previewLoading()}><p role="status">{t("Loading preview…")}</p></Show>    <Show when={preview()}>{value=><TextPreview value={value()}/>}</Show>
    <Show when={part().canDownload && ["jar","zip","war","ear"].includes(part().type)}><ArchivePreview api={props.api} address={props.address} repository={props.repository} part={part()} onFailure={props.onFailure} onSuccess={props.onSuccess}/></Show>
    <Show when={!part().canPreview && !["jar","zip","war","ear"].includes(part().type)}><p class="muted">{part().canDownload ? t("No text preview for this format. Download to inspect its content.") : t("You do not have permission to read this file.")}</p></Show><Show when={previewFailed()}><p class="muted">{t("Preview could not be loaded.")}</p></Show>
    </aside>}</Show>}/></section>;
}

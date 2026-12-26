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
import {RowActions} from './RowActions';
import {CircleHelp,Check,X,FolderOpen} from "lucide-solid";
import {Portal} from "solid-js/web";
import {createEffect,createMemo,on,onMount,createSignal,onCleanup,For,Show} from "solid-js";
import {t} from "./i18n";
import type {RepositoryClient} from "./api";
import {ReasonTree} from "./ReasonTree";
import {CoordinateText} from "./ArtifactCoordinate";
const coordinate=(a:any)=>`${a.groupId}:${a.artifactId}#${a.version}`;
const partName=(a:any,path:unknown)=>{const p=String(path??""),base=String(a?.groupId??"").replace(/\./g,"/")+"/"+a?.artifactId+"/";return p.endsWith("maven-metadata.xml")&&p.startsWith(base)?p.slice(base.length):p.split('/').at(-1)||t("Part inventory");};
function SelectionExplanation(props:{entry?:any;plan:any;onClose:()=>void}){
 let dialog:HTMLDialogElement|undefined;const previous=document.activeElement as HTMLElement|null;
 onMount(()=>dialog?.showModal());onCleanup(()=>{dialog?.close();queueMicrotask(()=>{if(previous?.isConnected)previous.focus();});});
 const lines=()=>String(props.entry?.explanation??t('All eligible artifacts')).split('\n').map(line=>line.trim()).filter(Boolean);
 return <Portal><dialog ref={dialog} class="selection-explanation-dialog" data-help="operations#control" aria-label={t(props.entry?(props.entry.warning?'Warning details':'Selection reason'):'Frozen rule')} onCancel={e=>{e.preventDefault();props.onClose();}}><header><h2>{t(props.entry?(props.entry.warning?'Warning details':'Selection reason'):'Frozen rule')}</h2><button type="button" class="icon-button" aria-label={t('Close')} onClick={props.onClose}><X size={17}/></button></header><div class="selection-explanation-body"><Show when={props.entry} fallback={<strong>{props.plan?.selectionName??t('All eligible artifacts')}</strong>}><div class="selection-explanation-coordinate"><CoordinateText text={coordinate(props.entry.artifact)}/></div><Show when={props.entry?.warning}><p class="notice">{props.entry.warning}</p></Show><For each={Array.from(props.entry?.transferFailures??[])}>{reason=><section class="transfer-failure"><code title={(reason as any)?.path}>{partName(props.entry?.artifact,(reason as any)?.path)}</code><ReasonTree reason={reason}/></section>}</For><p class="muted">{t('Why this version is included in the frozen selection.')}</p><ul class="selection-evidence"><For each={lines()}>{line=><li><Check size={16}/><span>{line}</span></li>}</For></ul></Show><Show when={props.plan?.selectionSource}><Show when={props.entry} fallback={<pre class="sync-rule-source">{props.plan.selectionSource}</pre>}><details><summary>{t('Frozen rule')} · {props.plan.selectionName}</summary><pre class="sync-rule-source">{props.plan.selectionSource}</pre></details></Show></Show><Show when={props.plan?.cleanupPolicySnapshot}><details><summary>{t("Cleanup policy")}</summary><pre class="sync-rule-source">{props.plan.cleanupPolicySnapshot}</pre></details></Show><Show when={props.plan?.selectionFingerprint}><p class="selection-fingerprint">SHA-256: {props.plan.selectionFingerprint}</p></Show></div><footer><button type="button" onClick={props.onClose}>{t('Close')}</button></footer></dialog></Portal>;
}
/** Inspects frozen rows; filtering and paging never repeat discovery or change the selection. */
export function SyncPlan(props:{api:RepositoryClient;job:any;licenses?:boolean;warningsOnly?:boolean;onFailure:(error:unknown)=>void;openTarget?:(route:string)=>void}){
 const licenseInfo=(row:any):{name:string;url:string;declaredBy:string}[]=>{try{return JSON.parse(row.licenseInfo??'[]');}catch{return [];}};
 const deletion=()=>{const kind=props.job.kind;return (typeof kind==="string"?kind:kind?.name?.())==="deletion";};
 const [plan,setPlan]=createSignal<any>(),[rows,setRows]=createSignal<any[]>([]),[query,setQuery]=createSignal(''),[busy,setBusy]=createSignal(false),[more,setMore]=createSignal(false),[failed,setFailed]=createSignal(false),[details,setDetails]=createSignal<{entry?:any}>();
 let epoch=0,disposed=false,timer:ReturnType<typeof setTimeout>|undefined,list:HTMLDivElement|undefined;
 onCleanup(()=>{disposed=true;epoch++;clearTimeout(timer);});
 function fill(){if(list&&list.clientHeight>0&&list.scrollHeight<=list.clientHeight+20&&more()&&!busy()&&!failed())void load(true);}
 async function load(append=false){
  if(append&&busy())return;const ticket=++epoch,key=props.job.key;setBusy(true);setFailed(false);
  try{const value=await props.api.repositorySyncPlan!(key,append?rows().length:0,query(),undefined,!!props.warningsOnly);if(disposed||ticket!==epoch)return;setPlan(value);setRows(old=>append?[...old,...value.items]:Array.from(value.items));setMore(value.hasMore);}
  catch(error){if(!disposed&&ticket===epoch){setFailed(true);props.onFailure(error);}}
  finally{if(!disposed&&ticket===epoch){setBusy(false);requestAnimationFrame(fill);}}
 }
 function showDetails(row:any){setDetails({entry:row});if(row.warning)void props.api.repositorySyncPlan!(props.job.key,0,"",coordinate(row.artifact),!!props.warningsOnly).then(value=>{if(!disposed&&details()?.entry===row&&value.items?.length)setDetails({entry:value.items[0]});}).catch(error=>{if(!disposed)props.onFailure(error);});}
 const jobKey=createMemo(()=>props.job.key);
 createEffect(on(jobKey,()=>{epoch++;setPlan(undefined);setRows([]);setQuery('');setDetails(undefined);void load();}));
 const href=(a:any)=>`#/maven/artifacts?repo=${encodeURIComponent(props.job.importSourceRepository&&(typeof props.job.status==="string"?props.job.status:props.job.status?.name?.())!=="completed"?props.job.importSourceRepository:props.job.repositoryName)}&group=${encodeURIComponent(a.groupId)}&artifact=${encodeURIComponent(a.artifactId)}&version=${encodeURIComponent(a.version)}&mode=versions&detail=1`;
 function filter(value:string){setQuery(value);epoch++;clearTimeout(timer);setRows([]);setMore(false);setBusy(true);if(list)list.scrollTop=0;timer=setTimeout(()=>void load(),250);}
 return <section class="sync-plan" aria-label={props.warningsOnly?t('Warnings'):deletion()?t('Deletion preview'):t('Sync plan')}><div class="section-heading"><div><strong>{props.warningsOnly?t('Warnings'):deletion()?t('Deletion preview'):t('Sync plan')}</strong><Show when={!props.warningsOnly} fallback={<span class="muted">{t('{0} versions with warnings',props.job.warningArtifacts)}</span>}><span class="muted">{t('Selected:')} {plan()?.totalArtifacts??props.job.totalArtifacts} · {deletion()&&!props.job.upstreamDeletion?t('Local inventory'):t('Upstream inventory')}: {plan()?.inventoryArtifacts??props.job.inventoryArtifacts} · {t('Excluded')}: {plan()?.excludedArtifacts??props.job.excludedArtifacts}</span></Show></div><button type="button" class="icon-button" aria-label={t('Frozen rule')} title={t('Frozen rule')} onClick={()=>setDetails({})}><CircleHelp size={16}/></button></div>
 <Show when={props.job.planOnly&&!deletion()&&!props.licenses&&!props.job.importSourceRepository}><p class="notice">{t('Review the selection, then start the planned sync. No selected payloads have been imported yet.')}</p></Show>
 <label class="sync-plan-filter">{t('Filter')}<input type="text" onKeyDown={e=>{if(e.key==='Enter')e.preventDefault();}} value={query()} onInput={e=>filter(e.currentTarget.value)}/></label>
 <div class="sync-plan-rows table-wrap" ref={list} onScroll={e=>{const el=e.currentTarget;if(el.scrollTop+el.clientHeight>=el.scrollHeight-100&&more()&&!failed())void load(true);}}><table><thead><tr><th>{t('Artifact')}</th><Show when={props.licenses}><th>{t('Licenses')}</th></Show><Show when={deletion()}><th>{t('Parts')}</th><th>{t('Size')}</th></Show><Show when={props.warningsOnly}><th>{t('Parts')}</th></Show><th class="sync-plan-reason"><span class="sr-only">{t('Selection reason')}</span></th></tr></thead><tbody><For each={rows()}>{row=><tr><td><a href={href(row.artifact)} onClick={e=>{if(props.openTarget&&!e.ctrlKey&&!e.metaKey&&!e.shiftKey&&!e.altKey){e.preventDefault();props.openTarget(e.currentTarget.getAttribute('href')!);}}}><CoordinateText text={coordinate(row.artifact)}/></a><RowActions contextOnly label={coordinate(row.artifact)} items={[
 {id:'browse',label:t('Browse artifact and parts'),icon:FolderOpen,href:href(row.artifact),run:props.openTarget?()=>props.openTarget!(href(row.artifact)):undefined},
 {id:'reason',label:t(row.warning?'Warning details':'Selection reason'),icon:CircleHelp,run:()=>showDetails(row)}]}/><Show when={row.warning}><span class="badge license-unknown" title={row.warning}>{t("Warning")}</span></Show><Show when={row.descriptorOnly}><span class="badge" title={t("POM input observed by MC")}>POM</span></Show></td><Show when={props.licenses}><td class="import-license-cell"><For each={licenseInfo(row)} fallback={<span class="badge license-unknown">{t("Unknown")}</span>}>{license=><div><Show when={/^https?:\/\//.test(license.url??'')} fallback={<span>{license.name||license.url}</span>}><a href={license.url} target="_blank" rel="noopener noreferrer">{license.name||license.url}</a></Show><small>{license.declaredBy}</small></div>}</For></td></Show><Show when={deletion()}><td class="number">{props.job.upstreamDeletion&&!Number(row.partCount)?"—":String(row.partCount??0)}</td><td class="number">{props.job.upstreamDeletion&&!Number(row.logicalBytes)?"—":Number(row.logicalBytes??0).toLocaleString()+" B"}</td></Show><Show when={props.warningsOnly}><td><For each={Array.from(row.failedPaths??[])} fallback={<span class="muted">{t('Part inventory')}</span>}>{path=><div><code title={String(path)}>{partName(row.artifact,path)}</code></div>}</For></td></Show><td class="sync-plan-reason"><button type="button" class="icon-button" title={t(row.warning?'Warning details':'Selection reason')} aria-label={t(row.warning?'Warning details for {0}':'Selection reason for {0}',coordinate(row.artifact))} onClick={()=>showDetails(row)}><CircleHelp size={15}/></button></td></tr>}</For></tbody></table><Show when={!busy()&&!rows().length&&!failed()}><p class="muted">{t('No matching artifacts')}</p></Show></div>
 <footer class="sync-plan-footer"><span role="status">{busy()?t('Loading…'):t('{0} versions loaded',rows().length)}</span><Show when={more()||failed()}><button type="button" disabled={busy()} onClick={()=>void load(rows().length>0)}>{failed()?t('Try again'):t('Load more')}</button></Show></footer>
 <Show when={details()}>{value=><SelectionExplanation entry={value().entry} plan={plan()} onClose={()=>setDetails(undefined)}/>}</Show></section>;
}

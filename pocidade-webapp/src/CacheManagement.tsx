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
import {createSignal,onMount,onCleanup,Show} from "solid-js";
import {Eraser,RefreshCw,Database} from "lucide-solid";
import {useConfirmation} from "./Confirmation";
import {t} from "./i18n";
import type {RepositoryClient} from "./api";

/** The same safe purge action is available globally and in repository configuration. */
export function CacheManagement(props:{api:RepositoryClient;repository?:string;compact?:boolean;active?:boolean;onFailure:(error:unknown)=>void;onSuccess:(message:string)=>void}){
 const confirm=useConfirmation(),[status,setStatus]=createSignal<any>(),[busy,setBusy]=createSignal(false),[documents,setDocuments]=createSignal(false),[cluster,setCluster]=createSignal(true);const [loading,setLoading]=createSignal(false);let disposed=false;
 const phase=(value:string)=>({onDemand:t("On demand"),structure:t("Loading structure"),documents:t("Parsing documents"),ready:t("Ready"),capacityLimited:t("Memory limit reached"),failed:t("Failed"),disabled:t("Disabled")}[value]??value);
 async function refresh(){if(loading()||!props.api.memoryStatus)return;setLoading(true);try{const value=await props.api.memoryStatus();if(!disposed)setStatus(value);}catch(error){if(!disposed)props.onFailure(error);}finally{setLoading(false);}}
 async function clear(){if(!props.api.clearCaches||busy())return;const name=props.repository??t("All repositories");if(!await confirm(t("Discard cached information for {0}? It will be rebuilt on demand.",name)))return;
  setBusy(true);try{await props.api.clearCaches({repository:props.repository,documents:documents(),cluster:cluster()});props.onSuccess(t("Cached information discarded."));if(!props.compact)await refresh();}catch(error){if(!disposed)props.onFailure(error);}finally{if(!disposed)setBusy(false);}}
 onMount(()=>{if(!props.compact)void refresh();const timer=setInterval(()=>{if(!props.compact&&props.active!==false)void refresh();},5000);onCleanup(()=>clearInterval(timer));});onCleanup(()=>{disposed=true;});
 return <section classList={{"cache-management":true,"cache-management-compact":!!props.compact}} data-help="repositories#caches">
  <div class="section-heading"><h2><Database size={17}/> {t("Memory caches")}</h2><Show when={!props.compact}><button type="button" disabled={loading()||busy()} onClick={()=>void refresh()}><RefreshCw size={15}/>{t("Refresh")}</button></Show></div>
  <Show when={!props.compact&&status()}>{value=><div class="cache-statistics" aria-live="polite"><div><span>{t("Status")}</span><strong>{phase(value().phase)}</strong></div><div><span>{t("Entries")}</span><strong>{String(value().entries??0)}</strong></div><div><span>{t("Cache hits")}</span><strong>{String(value().hits??0)}</strong></div><div><span>{t("Cache misses")}</span><strong>{String(value().misses??0)}</strong></div><div><span>{t("Evictions")}</span><strong>{String(value().evictions??0)}</strong></div><div><span>{t("Pending invalidations")}</span><strong>{String(value().pendingNotices??0)}</strong></div><Show when={value().warming}><div><span>{t("Warm-up")}</span><strong>{String(value().processed??0)} / {value().total>0?String(value().total):"…"}</strong></div></Show></div>}</Show>
  <div class="cache-purge-controls"><label class="public-audience"><input type="checkbox" checked={cluster()} onChange={event=>setCluster(event.currentTarget.checked)}/>{t("Across all replicas")}</label><label class="public-audience" title={t("Shared documents affect all repositories.")}><input type="checkbox" checked={documents()} onChange={event=>setDocuments(event.currentTarget.checked)}/>{t("Rebuild shared parsed documents")}</label><button type="button" disabled={busy()||!props.api.clearCaches} onClick={()=>void clear()}><Eraser size={15}/>{t("Clear caches")}</button></div>
 </section>;
}

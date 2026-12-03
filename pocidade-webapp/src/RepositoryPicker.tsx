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
import {createSignal,createEffect,onMount,onCleanup,For,Show} from 'solid-js';
import {Portal} from 'solid-js/web';
import {Check,Search,X} from 'lucide-solid';
import {t} from './i18n';
import type {RepositoryClient} from './api';
import {isProxy,isView,isComposite,isRemote} from './repositoryNatures';
import type {Repository} from '@dev.hiconic/pocidade_pocidade-data-model';

/** Paged selection; free-text patterns remain in the calling filter field. */
export function RepositoryPicker(props:{api:RepositoryClient;value?:string;accept?:(repository:Repository)=>boolean;onChoose:(name:string)=>void;onClose:()=>void;onFailure:(error:unknown)=>void}){
 const [query,setQuery]=createSignal(''),[rows,setRows]=createSignal<Repository[]>([]),[selected,setSelected]=createSignal(''),[loading,setLoading]=createSignal(false),[more,setMore]=createSignal(false),[failed,setFailed]=createSignal(false);
 const previousFocus=document.activeElement as HTMLElement|null;
 let dialog:HTMLDialogElement|undefined,input:HTMLInputElement|undefined,scroller:HTMLDivElement|undefined,generation=0,disposed=false,timer:ReturnType<typeof setTimeout>|undefined;
 async function load(reset=false){
  if(!reset&&loading())return;const ticket=reset?++generation:generation,offset=reset?0:rows().length;
  if(reset){setRows([]);setSelected('');setMore(false);if(scroller)scroller.scrollTop=0;}setLoading(true);setFailed(false);
  try{const result=await props.api.list(offset,'name',false,query().trim());if(disposed||ticket!==generation)return;setRows(values=>reset?result.repositories:[...values,...result.repositories]);setMore(result.hasMore);if(reset&&result.repositories.some(r=>r.name===props.value))setSelected(props.value!);}
  catch(error){if(!disposed&&ticket===generation){setFailed(true);props.onFailure(error);}}
  finally{if(!disposed&&ticket===generation)setLoading(false);}
 }
 createEffect(()=>{query();generation++;clearTimeout(timer);setSelected('');setMore(false);setRows([]);setLoading(true);timer=setTimeout(()=>void load(true),180);});
 onMount(()=>{dialog?.showModal();input?.focus();});onCleanup(()=>{disposed=true;generation++;clearTimeout(timer);dialog?.close();queueMicrotask(()=>{if(previousFocus?.isConnected)previousFocus.focus();});});
 const chosen=()=>rows().find(r=>r.name===selected()&&(!props.accept||props.accept(r)));
 const kind=(repo:Repository)=>isRemote(repo)?t("Remote"):isView(repo)?t('View'):isProxy(repo)?t('Proxy'):isComposite(repo)?t('Composite'):t('Native');
 return <Portal><dialog ref={dialog} class="repository-picker" aria-label={t('Choose repository')} data-help="search#repositories" onKeyDown={e=>{if(e.key==="Escape"){e.preventDefault();e.stopPropagation();props.onClose();}}} onCancel={e=>{e.preventDefault();props.onClose();}}><form onSubmit={e=>{e.preventDefault();if(chosen())props.onChoose(selected());}}><header><h2>{t('Choose repository')}</h2><button type="button" class="icon-button" aria-label={t('Close')} onClick={props.onClose}><X size={17}/></button></header><div class="repository-picker-filter"><label><Search size={16}/><span class="sr-only">{t('Filter repositories')}</span><input ref={input} type="search" aria-label={t('Filter repositories')} placeholder={t('Name or pattern, e.g. *release*')} maxLength={200} value={query()} onInput={e=>setQuery(e.currentTarget.value)}/></label></div><div class="repository-picker-list" ref={scroller} onScroll={e=>{const el=e.currentTarget;if(el.scrollTop+el.clientHeight>=el.scrollHeight-80&&more()&&!failed())void load();}}><table><thead><tr><th>{t('Name')}</th><th>{t('Kind')}</th><th>{t('Description')}</th></tr></thead><tbody><For each={rows()}>{repo=><tr classList={{selected:selected()===repo.name}}><td><button type="button" class="repository-choice" disabled={!!props.accept&&!props.accept(repo)} aria-pressed={selected()===repo.name} onClick={()=>setSelected(repo.name)} onDblClick={()=>{if(!props.accept||props.accept(repo))props.onChoose(repo.name);}}>{repo.name}<Show when={selected()===repo.name}><Check size={14}/></Show></button></td><td><span class="badge">{kind(repo)}</span></td><td class="repository-choice-description" title={repo.description??''}>{repo.description}</td></tr>}</For></tbody></table><Show when={!loading()&&!failed()&&!rows().length}><p class="empty">{t('No matching repositories')}</p></Show><Show when={more()||failed()}><button type="button" class="repository-picker-more" disabled={loading()} onClick={()=>void load(rows().length===0)}>{failed()?t('Try again'):t('Load more')}</button></Show></div><footer><span class="muted" role="status">{loading()?t('Loading…'):t('{0} repositories loaded',rows().length)}</span><div class="buttons"><button type="button" onClick={props.onClose}>{t('Cancel')}</button><button type="submit" class="primary" disabled={!chosen()}>{t('Use selected repository')}</button></div></footer></form></dialog></Portal>;
}

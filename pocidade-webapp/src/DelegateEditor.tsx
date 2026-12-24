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
import {createSignal,createUniqueId,onMount,onCleanup,For,Show} from 'solid-js';
import {Portal} from 'solid-js/web';
import {Plus,Pencil,ArrowUp,ArrowDown,Trash2,X,Check,Lock} from 'lucide-solid';
import {t} from './i18n';
import {HelpButton} from './help/context';
import {FilterEditor} from './FilterEditor';
import {filterSummary,type FilterDraft} from './filters';
import {RepositoryChoice} from './RepositoryChoice';
import {Repository,NativeNature,UpstreamNature} from '@dev.hiconic/pocidade_pocidade-data-model';
import {natureOf} from './repositoryNatures';
import type {RepositoryClient} from './api';
export type DelegateDraft={name:string;filter:FilterDraft|null;exclusive:boolean;sealed:boolean;useDelegatedAccess?:boolean};
const blank=():DelegateDraft=>({name:'',filter:null,exclusive:true,sealed:false,useDelegatedAccess:false});

/** Keep the priority list visible; only an explicitly applied dialog changes its draft. */
export function DelegateEditor(props:{value:DelegateDraft[];repositories:Repository[];repository?:string;api:RepositoryClient;onChange:(value:DelegateDraft[])=>void;onFailure:(error:unknown)=>void}){
 const [editing,setEditing]=createSignal<{index:number|null;value:DelegateDraft}>();
 let list!:HTMLTableElement,add!:HTMLButtonElement;
 function restoreFocus(index:number|null){queueMicrotask(()=>{const target=index===null?add:list.querySelectorAll<HTMLElement>('.delegate-name-button')[index];if(target?.isConnected)target.focus();});}
 function move(index:number,delta:number){const next=[...props.value];[next[index],next[index+delta]]=[next[index+delta],next[index]];props.onChange(next);}
 function priority(name:string){const repository=props.repositories.find(r=>r.name===name);if(!repository)return 2;const nature=natureOf(repository);if(NativeNature.isInstance(nature))return 0;if(UpstreamNature.isInstance(nature)&&nature.artifactFilter)return 1;return 2;}
 function apply(value:DelegateDraft){const item=editing()!;if(item.index===null){const next=[...props.value],index=next.findIndex(row=>priority(row.name)>priority(value.name));next.splice(index<0?next.length:index,0,value);props.onChange(next);}else props.onChange(props.value.map((row,index)=>index===item.index?value:row));setEditing(undefined);}
 return <section class="delegate-editor" data-help="composite#delegates" aria-label={t('Ordered delegates')}>
 <div class="section-heading"><div class="help-heading"><h3>{t('Ordered delegates')} <span class="badge">{props.value.length}</span></h3><HelpButton target="composite#delegates"/></div><button type="button" ref={add} class="icon-label" onClick={()=>setEditing({index:null,value:blank()})}><Plus size={16}/>{t('Add delegate')}</button></div>
 <p class="muted">{t('Order is explicit. New delegates are exclusive; known and filtered sources are inserted before open fallbacks.')}</p>
 <div class="delegate-list-scroll"><table ref={list} class="delegate-table" aria-label={t('Ordered delegates')}><thead><tr><th class="delegate-order">#</th><th>{t('Repository')}</th><th>{t('Exclusive on finding')}</th><th class="delegate-sealed"><span class="sr-only">{t('Sealed metadata on this delegation path')}</span></th><th class="delegate-actions">{t('Actions')}</th></tr></thead><tbody><For each={props.value}>{(delegate,index)=><tr>
 <td class="delegate-order">{index()+1}</td><td class="delegate-name"><button type="button" class="delegate-name-button" title={delegate.name} aria-label={t('Edit delegate {0}',delegate.name)} onClick={()=>setEditing({index:index(),value:delegate})}>{delegate.name}</button></td>
 <td class="delegate-summary" title={t(delegate.exclusive?'Exclusive on finding':'Merge with other sources')}><span>{t(delegate.exclusive?'Exclusive on finding':'Merge with other sources')}</span></td>
 <td class="delegate-sealed"><Show when={delegate.sealed}><span class="delegate-sealed-badge" role="img" aria-label={t('Sealed metadata on this delegation path')} title={t('Sealed metadata on this delegation path')}><Lock size={14}/></span></Show></td>
 <td class="delegate-actions"><RowActions label={delegate.name} primary="edit" iconOnly items={[
 {id:'edit',label:t('Edit'),icon:Pencil,run:()=>setEditing({index:index(),value:delegate})},
 {id:'up',label:t('Move delegate up'),icon:ArrowUp,disabled:index()===0,run:()=>move(index(),-1)},
 {id:'down',label:t('Move delegate down'),icon:ArrowDown,disabled:index()===props.value.length-1,run:()=>move(index(),1)},
 {id:'remove',label:t('Remove delegate'),icon:Trash2,danger:true,run:()=>props.onChange(props.value.filter((_,i)=>i!==index()))}]}/></td>
 </tr>}</For></tbody></table><Show when={!props.value.length}><p class="empty">{t('No delegates yet. Add a repository to define the resolution order.')}</p></Show></div>
 <Show when={editing()} keyed>{entry=><DelegateDialog initial={entry.value} adding={entry.index===null} repositories={props.repositories.map(r=>r.name)} repository={props.repository} api={props.api} onFailure={props.onFailure} onApply={apply} onCancel={()=>setEditing(undefined)} onFocusFallback={()=>restoreFocus(entry.index)}/>}</Show>
 </section>;
}
function DelegateDialog(props:{initial:DelegateDraft;adding:boolean;repositories:string[];repository?:string;api:RepositoryClient;onApply:(value:DelegateDraft)=>void;onCancel:()=>void;onFailure:(error:unknown)=>void;onFocusFallback:()=>void}){
 const uid=createUniqueId(),[draft,setDraft]=createSignal<DelegateDraft>(structuredClone(props.initial)),[tab,setTab]=createSignal<'selection'|'dominance'>('selection');
 const patch=(value:Partial<DelegateDraft>)=>setDraft(previous=>({...previous,...value}));
 const previousFocus=document.activeElement as HTMLElement|null;let dialog!:HTMLDialogElement,name!:HTMLInputElement;
 onMount(()=>{dialog.showModal();name.focus();});onCleanup(()=>{dialog.close();queueMicrotask(()=>{if(previousFocus?.isConnected)previousFocus.focus();else props.onFocusFallback();});});
 return <Portal><dialog ref={dialog} class="delegate-dialog" aria-labelledby={uid+'-title'} data-help="composite#delegates" onCancel={e=>{e.preventDefault();props.onCancel();}}>
 <form onSubmit={e=>{e.preventDefault();props.onApply({...draft(),name:draft().name.trim()});}}>
 <header><div class="help-heading"><h2 id={uid+'-title'}>{props.adding?t('Add delegate'):t('Edit delegate')}</h2><HelpButton target="composite#delegates"/></div><button type="button" class="icon-button" aria-label={t('Close')} onClick={props.onCancel}><X size={18}/></button></header>
 <div class="delegate-basics"><label>{t('Repository name')}<RepositoryChoice api={props.api} label={t("Repository name")} value={draft().name} names={props.repositories.filter(n=>n!==props.repository)} inputRef={el=>name=el} onChange={name=>patch({name})} required onFailure={props.onFailure}/></label><label class="public-audience"><input type="checkbox" checked={draft().sealed} onChange={e=>patch({sealed:e.currentTarget.checked})}/>{t('Sealed metadata on this delegation path')}</label></div>
 <div class="delegate-detail-scroll"><div class="access-flag"><span>{t("Use delegated read access")}</span><input type="checkbox" aria-label={t("Use delegated read access")} checked={!!draft().useDelegatedAccess} onChange={event=>patch({useDelegatedAccess:event.currentTarget.checked})}/></div><p class="muted">{t("Only effective with explicit source consent. Otherwise the caller still needs source permissions.")}</p><label class="public-audience"><input type="checkbox" checked={draft().exclusive} onChange={e=>patch({exclusive:e.currentTarget.checked})}/>{t('Exclusive on finding')}</label><p class="muted">{t('An exclusive source supplies the artifact offer without adding versions or parts from later sources. An absent artifact permits fallback; errors do not.')}</p><Show when={draft().filter}><FilterEditor title={t('Artifact filter')} api={props.api} repository={props.repository} onFailure={props.onFailure} value={draft().filter} onChange={filter=>patch({filter})}/></Show></div>
 <footer><p class="muted">{t('Apply to the draft, then save the repository to persist your changes.')}</p><div class="buttons"><button type="button" onClick={props.onCancel}>{t('Cancel')}</button><button type="submit" class="primary icon-label"><Check size={16}/>{t('Apply')}</button></div></footer>
 </form>
 </dialog></Portal>;
}

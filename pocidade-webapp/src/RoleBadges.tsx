// SPDX-License-Identifier: Apache-2.0
import {createSignal,createEffect,createUniqueId,onCleanup,For,Show} from 'solid-js';
import {Plus,X,Pencil,TriangleAlert} from 'lucide-solid';
import {t} from './i18n';
import type {RepositoryClient} from './api';
import {createDialogPresenter} from './StackDialog';
import {RolePicker} from './RolePicker';

export function RoleBadges(props:{api:RepositoryClient;repository?:string;value:string[];manualRoles:string[];disabled?:boolean;onChange:(roles:string[],manual:string[])=>void}){
 const id=createUniqueId(),layers=createDialogPresenter(),[known,setKnown]=createSignal(new Set<string>()),[available,setAvailable]=createSignal<boolean>(),[revision,setRevision]=createSignal(0);let ticket=0,disposed=false;
 const roles=()=>[...new Set(props.value)];
 const refresh=async(names:string[],version:number)=>{try{if(!props.api.repositoryRoles){setAvailable(false);return;}const batches=[];for(let i=0;i<names.length;i+=200)batches.push(names.slice(i,i+200));const pages=await Promise.all(batches.map(names=>props.api.repositoryRoles!({repository:props.repository,names})));if(disposed||version!==ticket)return;setKnown(new Set(pages.flatMap(page=>page.roles.map(role=>role.name))));setAvailable(pages.every(page=>page.available));}catch{if(!disposed&&version===ticket)setAvailable(false);}};
 createEffect(()=>{revision();const names=roles(),version=++ticket;setAvailable(undefined);setKnown(new Set<string>());if(names.length)void refresh(names,version);});onCleanup(()=>{disposed=true;ticket++;});
 const open=(name='')=>{if(props.disabled)return;layers.open({title:()=>t('Choose role'),icon:()=> <Plus size={18}/>,onDispose:()=>setRevision(value=>value+1),render:()=> <RolePicker api={props.api} repository={props.repository} initial={name} onChoose={(role,manual)=>{const selected=[...new Set([...roles().filter(value=>value!==name||value===role),role])],unverified=new Set(props.manualRoles.filter(value=>selected.includes(value)));manual?unverified.add(role):unverified.delete(role);props.onChange(selected,[...unverified].filter(value=>selected.includes(value)));}}/>});};
 const status=(role:string)=>props.manualRoles.includes(role)?'Manual role name':available()===false?'Role status unavailable':available()&& !known().has(role)?'Role no longer known':available()?'Known role':'Role status unavailable';
 return <div class="role-badges-field"><span id={id}>{t('Roles')}</span><div class="role-badges" role="group" aria-labelledby={id} aria-disabled={!!props.disabled}>
 <For each={roles()}>{role=><span class="role-token" classList={{manual:props.manualRoles.includes(role),unknown:available()===true&&!known().has(role)&&!props.manualRoles.includes(role)}} title={t(status(role))}><button type="button" class="role-token-name" disabled={props.disabled} onClick={()=>open(role)}>{role}<Show when={props.manualRoles.includes(role)}><Pencil size={11}/></Show><Show when={available()===true&&!known().has(role)&&!props.manualRoles.includes(role)}><TriangleAlert size={12}/></Show></button><button type="button" disabled={props.disabled} aria-label={t('Remove role {0}',role)} onClick={()=>props.onChange(roles().filter(value=>value!==role),props.manualRoles.filter(value=>value!==role))}><X size={12}/></button></span>}</For>
 <button type="button" class="role-add" disabled={props.disabled} onClick={()=>open()}><Plus size={13}/>{t('Add role')}</button>
 <input class="role-validation-input" tabIndex={-1} aria-hidden="true" value={roles().length?'selected':''} required disabled={props.disabled} onInvalid={event=>{event.preventDefault();open();}}/>
 </div><layers.View/></div>;
}

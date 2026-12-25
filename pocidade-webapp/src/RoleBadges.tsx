// SPDX-License-Identifier: Apache-2.0
import {createSignal,createEffect,createUniqueId,For,Show} from 'solid-js';
import {Plus,X} from 'lucide-solid';
import {t} from './i18n';

/** Explicit individual role names; these are not references to an authoritative role catalog. */
export function RoleBadges(props:{value:string;disabled?:boolean;onChange:(value:string)=>void}){
 const [adding,setAdding]=createSignal(false),[draft,setDraft]=createSignal('');let input:HTMLInputElement|undefined,addButton:HTMLButtonElement|undefined;const id=createUniqueId();
 const roles=()=>[...new Set(props.value.split(',').map(value=>value.trim()).filter(Boolean))];
 const valid=()=>!!draft().trim()&&!draft().includes(',');
 const add=(restoreFocus=false)=>{if(props.disabled||!valid())return;props.onChange([...new Set([...roles(),draft().trim()])].join(', '));setDraft('');setAdding(false);if(restoreFocus)queueMicrotask(()=>{if(!props.disabled)(addButton?.isConnected?addButton:input)?.focus();});};
 const cancel=(restoreFocus=false)=>{setDraft('');setAdding(false);if(restoreFocus)queueMicrotask(()=>{if(!props.disabled)(addButton?.isConnected?addButton:input)?.focus();});};
 createEffect(()=>{if(props.disabled)cancel();});
 return <div class="role-badges-field"><span id={id}>{t('Roles')}</span><div class="role-badges" role="group" aria-labelledby={id} aria-disabled={!!props.disabled}>
 <For each={roles()}>{role=><span class="role-token"><span>{role}</span><button type="button" disabled={props.disabled} aria-label={t('Remove role {0}',role)} title={t('Remove role {0}',role)} onClick={()=>props.onChange(roles().filter(value=>value!==role).join(', '))}><X size={12}/></button></span>}</For>
 <Show when={adding()||!roles().length} fallback={<button type="button" class="role-add" ref={addButton} disabled={props.disabled} onClick={()=>{setAdding(true);queueMicrotask(()=>input?.focus());}}><Plus size={13}/>{t('Add role')}</button>}>
 <span class="role-entry"><input ref={input} aria-label={t('Role name')} required={!roles().length} pattern="(?=.*\S)[^,]+" value={draft()} disabled={props.disabled} aria-invalid={draft().includes(',')} title={draft().includes(',')?t('Enter one role name without commas.'):undefined} onInput={event=>setDraft(event.currentTarget.value)} onBlur={()=>{if(valid())add();}} onKeyDown={event=>{if(event.key==='Enter'){event.preventDefault();event.stopPropagation();add(true);}else if(event.key==='Escape'&&(adding()||draft())){event.preventDefault();event.stopPropagation();cancel(true);}}}/><button type="button" disabled={props.disabled||!valid()} aria-label={t('Add role')} onMouseDown={event=>event.preventDefault()} onClick={()=>add(true)}><Plus size={13}/>{t('Add role')}</button><button type="button" disabled={props.disabled} aria-label={t('Cancel role entry')} onMouseDown={event=>event.preventDefault()} onClick={()=>cancel(true)}><X size={14}/></button></span>
 </Show></div></div>;
}

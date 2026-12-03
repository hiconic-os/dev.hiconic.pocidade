// SPDX-License-Identifier: Apache-2.0
import {createSignal,createEffect,createMemo,createUniqueId,onCleanup,on,For,Show} from 'solid-js';
import {SquareMousePointer} from 'lucide-solid';
import {RepositoryPicker} from './RepositoryPicker';
import type {RepositoryClient} from './api';
import type {Repository} from '@dev.hiconic/pocidade_pocidade-data-model';
import {t} from './i18n';

/** Typed repository selection. Only known choices leave the control; search patterns are opt-in. */
export function RepositoryChoice(props:{api:RepositoryClient;value:string;onChange:(name:string)=>void;onFailure:(error:unknown)=>void;label:string;chooseLabel?:string;disabled?:boolean;required?:boolean;pattern?:boolean;names?:string[];accept?:(repo:Repository)=>boolean;inputRef?:(input:HTMLInputElement)=>void}){
 const id=createUniqueId(),[text,setText]=createSignal(props.value),[remote,setRemote]=createSignal<Repository[]>([]),[picker,setPicker]=createSignal(false),[completeList,setCompleteList]=createSignal(false),[loading,setLoading]=createSignal(false);
 let input!:HTMLInputElement,timer:ReturnType<typeof setTimeout>|undefined,epoch=0,disposed=false,lastEmitted=props.value,pendingCompletion=false;
 const names=createMemo(()=>props.names??remote().filter(r=>!props.accept||props.accept(r)).map(r=>r.name));
 const known=(value:string)=>names().includes(value);
 function emit(value:string){lastEmitted=value;if(props.value!==value)props.onChange(value);}
 function validate(){input?.setCustomValidity(!props.pattern&&text().trim()&&!known(text().trim())?t('Select repository'):'');}
 function choose(value:string){setText(value);emit(value);input?.setCustomValidity('');}
 createEffect(on(()=>props.value,value=>{if(value!==lastEmitted){lastEmitted=value;setText(value);input?.setCustomValidity('');}}));
 createEffect(()=>{
  const query=text().trim(),local=props.names,ticket=++epoch;clearTimeout(timer);if(!local){setCompleteList(false);setLoading(true);}
  if(local){setLoading(false);validate();if(!props.pattern&&known(query))emit(query);return;}
  timer=setTimeout(async()=>{try{const page=await props.api.list(0,'name',false,query);if(disposed||ticket!==epoch)return;setRemote(page.repositories);setCompleteList(!page.hasMore);setLoading(false);validate();if(!props.pattern&&known(query))emit(query);if(pendingCompletion&&document.activeElement===input){pendingCompletion=false;extend();}}catch(error){if(!disposed&&ticket===epoch){setLoading(false);pendingCompletion=false;props.onFailure(error);}}},180);
 });
 onCleanup(()=>{disposed=true;epoch++;clearTimeout(timer);});
 function change(value:string){pendingCompletion=false;setText(value);if(props.pattern)emit(value);else emit(known(value.trim())?value.trim():'');validate();}
 function extend(){
  const value=text().trim();if(!value||known(value)||props.pattern||(!props.names&&!completeList()))return false;
  const matches=names().filter(name=>name.toLowerCase().startsWith(value.toLowerCase()));if(!matches.length)return false;
  let prefix=matches[0];for(const name of matches.slice(1))while(!name.toLowerCase().startsWith(prefix.toLowerCase()))prefix=prefix.slice(0,-1);
  if(prefix.length>value.length){change(prefix);return true;}return false;
 }
 function complete(event:KeyboardEvent){
  if(event.key==="Escape"){if(pendingCompletion){event.preventDefault();event.stopPropagation();}pendingCompletion=false;return;}
  if(event.key!=="Tab"&&event.key!=="Enter")return;
  if(!text().trim()||known(text().trim())||props.pattern)return;
  if(loading()){pendingCompletion=true;event.preventDefault();return;}
  if(extend())event.preventDefault();
 }
 return <span class="repository-choice-input"><input ref={el=>{input=el;props.inputRef?.(el);}} role="combobox" aria-autocomplete="list" aria-label={props.label} list={id} autocomplete="off" required={props.required} disabled={props.disabled} placeholder={t('Select repository')} value={text()} onInput={e=>change(e.currentTarget.value)} onKeyDown={complete} onBlur={()=>{pendingCompletion=false;if(known(text().trim()))choose(text().trim());else validate();}}/><datalist id={id}><For each={names()}>{name=><option value={name}/>}</For></datalist><button type="button" class="icon-button" disabled={props.disabled} title={t('Choose repository')} aria-label={props.chooseLabel??t('Choose repository')} onClick={()=>setPicker(true)}><SquareMousePointer size={16}/></button><Show when={picker()}><RepositoryPicker api={props.api} value={props.value} accept={r=>(!props.names||props.names.includes(r.name))&&(!props.accept||props.accept(r))} onChoose={name=>{choose(name);setPicker(false);}} onClose={()=>setPicker(false)} onFailure={props.onFailure}/></Show></span>;
}

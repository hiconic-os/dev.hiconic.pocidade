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
import {createEffect,createSignal,onCleanup,Show,type JSX} from 'solid-js';
import {LoaderCircle,Square} from 'lucide-solid';
import {t} from './i18n';
/** Block immediately; show feedback only when the operation exceeds the quiet interval. */
export function BusyMask(props:{busy:boolean;label:string;children:JSX.Element;progress?:JSX.Element;onCancel?:()=>void;cancelling?:boolean}){
 const [visible,setVisible]=createSignal(false);let content!:HTMLDivElement,timer:ReturnType<typeof setTimeout>|undefined,returnFocus:HTMLElement|null=null;
 createEffect(()=>{
  clearTimeout(timer);setVisible(false);
  if(props.busy){returnFocus=document.activeElement as HTMLElement;content.inert=true;timer=setTimeout(()=>setVisible(true),1000);}
  else{content.inert=false;const target=returnFocus;queueMicrotask(()=>{if(!props.busy&&document.activeElement===document.body&&target?.isConnected&&target.getClientRects().length)target.focus({preventScroll:true});});}
 });
 onCleanup(()=>clearTimeout(timer));
 return <div class="async-boundary" aria-busy={props.busy}><div class="async-content" ref={content}>{props.children}</div><Show when={props.busy}><div class="async-mask" classList={{'async-mask-visible':visible()}}><Show when={visible()}><div class="async-operation-card"><div class="async-mask-status" role="status"><LoaderCircle size={23} aria-hidden="true"/><span>{props.label}</span></div><Show when={props.progress}>{props.progress}</Show><Show when={props.onCancel}><button type="button" class="resolution-cancel" disabled={props.cancelling} onClick={props.onCancel}><Square size={14}/>{props.cancelling?t('Cancelling…'):t('Cancel resolution')}</button></Show></div></Show></div></Show></div>;
}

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
import {createContext,createSignal,useContext,onMount,onCleanup,Show} from "solid-js";
import {Portal} from "solid-js/web";
import {CircleHelp,Check,Trash2,X} from "lucide-solid";
import {t} from "./i18n";
export type Confirm=(message:string,options?:{danger?:boolean})=>Promise<boolean>;
export const ConfirmationContext=createContext<Confirm>();
export function useConfirmation(){const confirm=useContext(ConfirmationContext);if(!confirm)throw new Error("Confirmation provider missing");return confirm;}
type Request={message:string;danger:boolean;resolve:(answer:boolean)=>void};
/** Application-owned, asynchronous confirmations; cancellation never performs the action. */
export function createConfirmation(){
 const [current,setCurrent]=createSignal<Request>();const queue:Request[]=[];let disposed=false;
 const ask:Confirm=(message,options)=>new Promise(resolve=>{if(disposed){resolve(false);return;}const request={message,danger:!!options?.danger,resolve};if(current())queue.push(request);else setCurrent(request);});
 function answer(request:Request,value:boolean){if(current()!==request)return;setCurrent(undefined);request.resolve(value);queueMicrotask(()=>{if(!disposed)setCurrent(queue.shift());});}
 onCleanup(()=>{disposed=true;current()?.resolve(false);for(const request of queue)request.resolve(false);queue.length=0;});
 const View=()=> <Show when={current()} keyed>{request=><ConfirmationDialog request={request} answer={value=>answer(request,value)}/>}</Show>;
 return {ask,View};
}
function ConfirmationDialog(props:{request:Request;answer:(answer:boolean)=>void}){
 let dialog!:HTMLDialogElement,cancel!:HTMLButtonElement,previous:HTMLElement|null=null;
 onMount(()=>{previous=document.activeElement as HTMLElement|null;dialog.showModal();cancel.focus();});onCleanup(()=>{dialog.close();queueMicrotask(()=>{if(previous?.isConnected)previous.focus();});});
 return <Portal><dialog ref={dialog} class="confirmation-dialog" aria-labelledby="confirmation-title" aria-describedby="confirmation-message" onCancel={event=>{event.preventDefault();props.answer(false);}}>
 <div class="confirmation-heading"><CircleHelp size={21}/><h2 id="confirmation-title">{t("Confirm action")}</h2></div>
 <p id="confirmation-message">{props.request.message}</p><div class="confirmation-actions"><button ref={cancel} type="button" onClick={()=>props.answer(false)}><X size={15}/>{t("Cancel")}</button><button type="button" class={props.request.danger?"danger-confirm":"primary"} onClick={()=>props.answer(true)}>{props.request.danger?<Trash2 size={15}/>:<Check size={15}/>} {t("Confirm")}</button></div>
 </dialog></Portal>;
}

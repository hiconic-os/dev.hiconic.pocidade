// SPDX-License-Identifier: Apache-2.0
import {createContext,useContext,createSignal,createEffect,onCleanup,onMount,For,Show,type JSX} from 'solid-js';
import {Portal} from 'solid-js/web';
import {ArrowLeft,ChevronRight,X} from 'lucide-solid';
import {t} from './i18n';
export interface DialogStep {title:()=>string;render:()=>JSX.Element;icon?:()=>JSX.Element;onDispose?:()=>void;}
interface Frame extends DialogStep {id:number;}
interface Guard {dirty?:()=>boolean;busy?:()=>boolean;title?:()=>string;}
export interface DialogStack {push:(step:DialogStep)=>number;finish:(id:number)=>void;back:()=>void;confirm:(message:string)=>Promise<boolean>;guard:(id:number,value:Guard)=>()=>void;}
const StackContext=createContext<DialogStack>(),FrameContext=createContext<number>();let nextId=0;
export const useDialogStack=()=>useContext(StackContext);
export const useDialogFrameId=()=>useContext(FrameContext);
export function useDialogFrame(guard:Guard={}){const stack=useDialogStack(),id=useContext(FrameContext);if(!stack||id===undefined)throw Error('Dialog frame missing');const remove=stack.guard(id,guard);onCleanup(remove);return {stack,id};}
/** An entry point opens one modal; descendants push pages into that same modal. */
export function createDialogPresenter(){const parent=useDialogStack(),[initial,setInitial]=createSignal<DialogStep>();return {open:(step:DialogStep)=>{if(parent)parent.push(step);else setInitial(step);},View:()=> <Show when={initial()} keyed>{step=><StackDialog initial={step} onClose={()=>setInitial(undefined)}/>}</Show>};}
export function StackDialog(props:{initial:DialogStep;onClose:()=>void}){
 const [frames,setFrames]=createSignal<Frame[]>([{...props.initial,id:++nextId}]),[guardVersion,setGuardVersion]=createSignal(0),[confirmation,setConfirmation]=createSignal<{message:string;resolve:(answer:boolean)=>void}>();const guards=new Map<number,Guard>(),focus=new Map<number,HTMLElement>();let previousFocus:HTMLElement|undefined;let dialog!:HTMLDialogElement;
 const active=()=>frames().at(-1)!,caption=(frame:Frame)=>{guardVersion();return guards.get(frame.id)?.title?.()??frame.title();};
 const busy=()=>{guardVersion();return frames().some(frame=>guards.get(frame.id)?.busy?.());};
 function close(){props.onClose();}
 function finish(id:number){const index=frames().findIndex(frame=>frame.id===id);if(index<0)return;if(index===0)close();else setFrames(old=>old.slice(0,index));}
 function ask(message:string):Promise<boolean>{if(confirmation())return Promise.resolve(false);previousFocus=document.activeElement instanceof HTMLElement?document.activeElement:undefined;return new Promise(resolve=>setConfirmation({message,resolve}));}
 function answer(value:boolean){const request=confirmation();setConfirmation(undefined);request?.resolve(value);queueMicrotask(()=>{if(previousFocus?.isConnected)previousFocus.focus();});}
 async function go(index:number){if(busy()||confirmation())return;guardVersion();const dropped=frames().slice(index+1);if(dropped.some(frame=>guards.get(frame.id)?.dirty?.())&&!await ask(t('Discard unsaved changes?')))return;if(index<0)close();else setFrames(old=>old.slice(0,index+1));}
 const controller:DialogStack={push:step=>{if(document.activeElement instanceof HTMLElement)focus.set(active().id,document.activeElement);const frame={...step,id:++nextId};setFrames(old=>[...old,frame]);return frame.id;},finish,back:()=>void go(frames().length-2),confirm:ask,guard:(id,value)=>{guards.set(id,value);setGuardVersion(n=>n+1);return ()=>{guards.delete(id);setGuardVersion(n=>n+1);};}};
 createEffect(()=>{const id=active().id,pending=confirmation();queueMicrotask(()=>{if(!dialog?.open)return;if(pending){dialog.querySelector<HTMLButtonElement>('.access-stack-confirm button')?.focus();return;}if(active().id!==id)return;const previous=focus.get(id);if(previous?.isConnected){previous.focus();return;}const page=dialog.querySelector<HTMLElement>('[data-frame-id="'+id+'"]');page?.querySelector<HTMLElement>('input:not(:disabled),button:not(:disabled)')?.focus();});});
 onMount(()=>dialog.showModal());onCleanup(()=>{confirmation()?.resolve(false);dialog.close();});
 return <Portal><StackContext.Provider value={controller}><dialog ref={dialog} class="access-stack-dialog" aria-label={t('Access rule composer')} onCancel={event=>{event.preventDefault();if(confirmation())answer(false);else controller.back();}}>
  <header class="access-stack-header"><div class="access-stack-title">{active().icon?.()}<h2>{caption(active())}</h2></div><div class="buttons"><Show when={frames().length>1}><button type="button" class="icon-button" disabled={!!busy()||!!confirmation()} aria-label={t('Back')} onClick={controller.back}><ArrowLeft size={17}/></button></Show><button type="button" class="icon-button" disabled={!!busy()||!!confirmation()} aria-label={t('Close composer')} onClick={()=>void go(-1)}><X size={18}/></button></div></header>
  <nav class="access-stack-breadcrumb" aria-label={t('Navigation path')}><ol><For each={frames()}>{(frame,index)=><li><Show when={index()>0}><ChevronRight size={13}/></Show><button type="button" aria-current={frame.id===active().id?'step':undefined} title={caption(frame)} disabled={frame.id===active().id||!!busy()||!!confirmation()} onClick={()=>void go(index())}>{caption(frame)}</button></li>}</For></ol></nav>
  <Show when={confirmation()} keyed>{request=><div class="access-stack-confirm" role="alert"><span>{request.message}</span><button type="button" onClick={()=>answer(false)}>{t('Keep editing')}</button><button type="button" class="danger" onClick={()=>answer(true)}>{t('Discard changes')}</button></div>}</Show>
  <div class="access-stack-pages" inert={!!confirmation()}><For each={frames()}>{frame=>{onCleanup(()=>{focus.delete(frame.id);frame.onDispose?.();});return <div data-frame-id={frame.id} class="access-stack-page" hidden={frame.id!==active().id} aria-hidden={frame.id!==active().id}><FrameContext.Provider value={frame.id}>{frame.render()}</FrameContext.Provider></div>;}}</For></div>
 </dialog></StackContext.Provider></Portal>;
}

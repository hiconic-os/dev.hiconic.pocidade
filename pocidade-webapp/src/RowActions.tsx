// SPDX-License-Identifier: Apache-2.0
import {createSignal,createEffect,onMount,onCleanup,For,Show,type Component} from 'solid-js';
import {Portal} from 'solid-js/web';
import {Ellipsis} from 'lucide-solid';
import {t} from './i18n';
export interface RowAction {id:string;label:string;ariaLabel?:string;icon?:Component<{size?:number}>;run?:()=>void;href?:string;target?:string;disabled?:boolean;danger?:boolean;}
/** One action model serves inline controls, pointer context menus and keyboard menus. */
export function RowActions(props:{label:string;items:RowAction[];primary?:string;iconOnly?:boolean;contextOnly?:boolean}){
 const [position,setPosition]=createSignal<{x:number;y:number}>();
 let root!:HTMLSpanElement,menu:HTMLDivElement|undefined,trigger:HTMLButtonElement|undefined,row:HTMLElement|null=null,restore:HTMLElement|null=null,addedTabIndex=false;
 const enabled=()=>Array.from(menu?.querySelectorAll<HTMLElement>('[role=menuitem]:not([disabled]):not([aria-disabled=true])')??[]);
 function close(focus=true){const wasOpen=!!position();setPosition(undefined);if(focus&&wasOpen&&restore?.isConnected)restore.focus({preventScroll:true});}
 function open(x:number,y:number,returnTo:HTMLElement){restore=returnTo;setPosition({x,y});}
 function context(event:MouseEvent){if(event.shiftKey||!props.items.length)return;event.preventDefault();event.stopPropagation();open(event.clientX,event.clientY,row!);}
 function rowKey(event:KeyboardEvent){if(!props.items.length)return;if(event.key==='ContextMenu'||event.key==='Apps'||(event.key==='F10'&&event.shiftKey)){event.preventDefault();event.stopPropagation();const box=row!.getBoundingClientRect();open(box.left+20,box.top+Math.min(box.height,28),event.target as HTMLElement);}}
 onMount(()=>{row=root.closest<HTMLElement>('tr,[role=treeitem]');if(!row)return;addedTabIndex=!row.hasAttribute('tabindex');if(addedTabIndex)row.tabIndex=-1;row.addEventListener('contextmenu',context);row.addEventListener('keydown',rowKey);});
 onCleanup(()=>{row?.removeEventListener('contextmenu',context);row?.removeEventListener('keydown',rowKey);if(addedTabIndex)row?.removeAttribute('tabindex');});
 createEffect(()=>{
  if(!position())return;row?.setAttribute('data-action-context','');
  const outside=(event:PointerEvent)=>{if(!menu?.contains(event.target as Node)&&!trigger?.contains(event.target as Node))close(false);};
  const scroll=(event:Event)=>{if(!menu?.contains(event.target as Node))close(false);};
  const resize=()=>close(false);const escape=(event:KeyboardEvent)=>{if(event.key==='Escape'){event.preventDefault();event.stopPropagation();close();}};
  document.addEventListener('pointerdown',outside,true);document.addEventListener('keydown',escape,true);window.addEventListener('scroll',scroll,true);window.addEventListener('resize',resize);window.addEventListener('hashchange',resize);window.addEventListener('blur',resize);
  queueMicrotask(()=>{if(!menu||!position())return;const box=menu.getBoundingClientRect(),p=position()!;menu.style.left=Math.max(8,Math.min(p.x,window.innerWidth-box.width-8))+'px';menu.style.top=Math.max(8,Math.min(p.y,window.innerHeight-box.height-8))+'px';(enabled()[0]??menu).focus({preventScroll:true});});
  onCleanup(()=>{row?.removeAttribute('data-action-context');document.removeEventListener('pointerdown',outside,true);document.removeEventListener('keydown',escape,true);window.removeEventListener('scroll',scroll,true);window.removeEventListener('resize',resize);window.removeEventListener('hashchange',resize);window.removeEventListener('blur',resize);});
 });
 function menuKey(event:KeyboardEvent){
  const items=enabled(),index=items.indexOf(document.activeElement as HTMLElement);let next=-1;
  if(event.key==='Escape'){event.preventDefault();event.stopPropagation();close();return;}
  if(event.key==='Tab'){close();return;}
  if(event.key==='ArrowDown')next=(index+1)%items.length;
  else if(event.key==='ArrowUp')next=(index-1+items.length)%items.length;
  else if(event.key==='Home')next=0;else if(event.key==='End')next=items.length-1;
  if(next>=0&&items.length){event.preventDefault();event.stopPropagation();items[next].focus();}
 }
 const invoke=(event:MouseEvent,action:RowAction)=>{event.stopPropagation();if(action.disabled){event.preventDefault();return;}if(action.href&&(event.ctrlKey||event.metaKey||event.shiftKey||event.altKey)){close();return;}close();if(action.run){event.preventDefault();action.run();}};
 const Item=(p:{action:RowAction;inMenu?:boolean})=>{const action=()=>p.action;const content=()=> <><Show when={action().icon} keyed>{Icon=><Icon size={15}/>}</Show><span classList={{'sr-only':!p.inMenu&&!!props.iconOnly}}>{action().label}</span></>;
  return <Show when={action().href&&!action().disabled} fallback={<button type="button" role={p.inMenu?'menuitem':undefined} classList={{'row-action-danger':!!action().danger}} disabled={action().disabled} aria-label={action().ariaLabel??action().label} title={action().label} onClick={e=>invoke(e,action())}>{content()}</button>}><a role={p.inMenu?'menuitem':undefined} classList={{'row-action-danger':!!action().danger}} aria-label={action().ariaLabel??action().label} title={action().label} href={action().href} target={action().target} rel={action().target==='_blank'?'noopener noreferrer':undefined} onClick={e=>invoke(e,action())}>{content()}</a></Show>;
 };
 return <span ref={root} class="row-actions"><Show when={!props.contextOnly}><For each={props.items.filter(a=>props.items.length<=2||a.id===props.primary)}>{action=><Item action={action}/>}</For><Show when={props.items.length>2}><button ref={trigger} type="button" class="row-actions-trigger" aria-label={t('Actions')+' · '+props.label} title={t('Actions')} aria-haspopup="menu" aria-expanded={!!position()} onClick={event=>{event.stopPropagation();if(position()){close();return;}const box=event.currentTarget.getBoundingClientRect();open(box.left,box.bottom+4,event.currentTarget);}}><Ellipsis size={17}/></button></Show></Show><Show when={position()}>{p=><Portal mount={row?.closest('dialog[open]')??document.body}><div ref={menu} role="menu" tabindex="-1" aria-label={t('Actions')+' · '+props.label} data-help={row?.closest('[data-help]')?.getAttribute('data-help')??undefined} class="row-action-menu" style={'left:'+p().x+'px;top:'+p().y+'px'} onKeyDown={menuKey} onContextMenu={e=>{e.preventDefault();e.stopPropagation();}}><For each={props.items}>{action=><Item action={action} inMenu/>}</For></div></Portal>}</Show></span>;
}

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
import { createSignal, createEffect, onCleanup, onMount, type JSX } from "solid-js";
/** Accessible master/detail splitter with bounded, independently scrolling panes. */
export function SplitPane(props:{master:JSX.Element;detail:JSX.Element;label:string;storageKey:string;class?:string;onMasterEnd?:()=>void;initialRatio?:number;minimumRatio?:number;minimumMasterWidth?:number;maximumRatio?:number}) {
  const [ratio,setRatio]=createSignal(props.initialRatio??48),[width,setWidth]=createSignal(0);let root:HTMLDivElement|undefined;
  createEffect(()=>{root?.style.setProperty("--master-width",`${ratio()}%`);});
  const minimum=()=>Math.min(95,Math.max(props.minimumRatio??25,width()&&props.minimumMasterWidth?props.minimumMasterWidth/width()*100:0));
  const maximum=()=>Math.max(props.maximumRatio??75,minimum());
  const bounded=(value:number)=>Math.min(maximum(),Math.max(minimum(),value));
  createEffect(()=>{const current=ratio(),next=bounded(current);if(current!==next)setRatio(next);});
  onMount(()=>{if(!root)return;const measure=()=>setWidth(root!.getBoundingClientRect().width);measure();const observer=new ResizeObserver(measure);observer.observe(root);onCleanup(()=>observer.disconnect());});
  const save=()=>{try{localStorage.setItem("pocidade.split."+props.storageKey,String(ratio()));}catch{}};
  onMount(()=>{try{const value=localStorage.getItem("pocidade.split."+props.storageKey);if(value!==null && Number.isFinite(Number(value)))setRatio(bounded(Number(value)));}catch{}});
  return <div ref={root} class={`split-pane ${props.class || ""}`}><div class="split-master" onScroll={e=>{const element=e.currentTarget;if(element.scrollTop+element.clientHeight>=element.scrollHeight-120)props.onMasterEnd?.();}}>{props.master}</div><PaneSplitter label={props.label} value={ratio()} minimum={minimum()} maximum={maximum()} step={2} position={event=>{const box=root!.getBoundingClientRect();return (event.clientX-box.left)/box.width*100;}} onChange={value=>setRatio(bounded(value))} onCommit={save}/><div class="split-detail">{props.detail}</div></div>;
}

/** Shared pointer/keyboard handle; callers own sizing units and persistence. */
export function PaneSplitter(props:{label:string;value:number;minimum:number;maximum:number;step:number;position:(event:PointerEvent)=>number;onChange:(value:number)=>void;onCommit:()=>void}){
 let dragging=false;
 const change=(value:number)=>props.onChange(Math.max(props.minimum,Math.min(props.maximum,value)));
 function move(event:PointerEvent){if(dragging)change(props.position(event));}
 function finish(){if(dragging){dragging=false;props.onCommit();}}
 onMount(()=>{window.addEventListener("pointermove",move);window.addEventListener("pointerup",finish);});
 onCleanup(()=>{window.removeEventListener("pointermove",move);window.removeEventListener("pointerup",finish);});
 return <div class="pane-splitter" role="separator" aria-label={props.label} aria-orientation="vertical" aria-valuemin={props.minimum} aria-valuemax={props.maximum} aria-valuenow={Math.round(props.value)} tabindex="0" onPointerDown={event=>{if(event.button!==0)return;event.preventDefault();dragging=true;event.currentTarget.setPointerCapture(event.pointerId);}} onPointerCancel={finish} onLostPointerCapture={finish} onKeyDown={event=>{if(!["ArrowLeft","ArrowRight","Home","End"].includes(event.key))return;event.preventDefault();change(event.key==="Home"?props.minimum:event.key==="End"?props.maximum:props.value+(event.key==="ArrowRight"?props.step:-props.step));props.onCommit();}}><span/></div>;
}

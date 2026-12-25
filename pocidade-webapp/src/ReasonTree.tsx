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
import {For,Show,createSignal,createEffect,createMemo} from 'solid-js';
import {t} from './i18n';
import {reasonMessage,reasonName,reasonType,reasonNodes} from './reasonPresentation';
/** A user-facing message first; technical identities and the complete cause tree are opt-in. */
export function ReasonTree(props:{reason:any}){
 return <div class="reason-presentation"><p class="reason-message">{reasonMessage(props.reason)}</p><TracebackReferences reason={props.reason} deep/><ReasonDisclosure reason={props.reason}/></div>;
}
export function TracebackReferences(props:{reason:any;deep?:boolean}){
 const references=()=>[...new Set((props.deep?reasonNodes(props.reason):[props.reason]).map(reason=>reason?.tracebackId).filter((value):value is string=>typeof value==='string'&&!!value))];
 return <For each={references()}>{id=><label class="reason-reference"><span>{t('Reference')}</span><input aria-label={t('Reference')} readonly value={id} onFocus={event=>event.currentTarget.select()}/></label>}</For>;
}
export function ReasonDisclosure(props:{reason:any}){
 const [open,setOpen]=createSignal(false);let details!:HTMLDetailsElement;
 const identity=createMemo(()=>reasonNodes(props.reason).map(r=>[reasonType(r),r?.text,r?.tracebackId,r?.dependency].join("\u0000")).join("\u0001"));
 createEffect(()=>{identity();setOpen(false);if(details)details.open=false;});
 return <details ref={details} class="reason-technical" onToggle={e=>setOpen(e.currentTarget.open)}><summary>{t('Technical details')}</summary><Show when={open()}><ReasonDetails reason={props.reason}/></Show></details>;
}
export function ReasonDetails(props:{reason:any;ancestors?:Set<any>}){
 const repeated=()=>props.ancestors?.has(props.reason),children=()=>repeated()?[]:Array.from(props.reason?.reasons??[]),ancestors=()=>new Set([...(props.ancestors??[]),props.reason]);
 return <div class="reason-tree"><Show when={reasonName(props.reason)}><span class="reason-type" title={reasonType(props.reason)}>{reasonName(props.reason)}</span></Show><p>{props.reason?.text??reasonMessage(props.reason)}</p><TracebackReferences reason={props.reason}/><Show when={props.reason?.dependency&&!props.reason?.text?.includes(props.reason.dependency)}><code class="reason-dependency">{props.reason.dependency}</code></Show><Show when={repeated()}><span>↩</span></Show><Show when={children().length}><ul><For each={children()}>{cause=><li><ReasonDetails reason={cause} ancestors={ancestors()}/></li>}</For></ul></Show></div>;
}

/** Compact, lazily expanded reason hierarchy for the resolution's dedicated error view. */
export function ReasonOutline(props:{reason:any;depth?:number;ancestors?:Set<any>}){
 const depth=()=>props.depth??0,repeated=()=>props.ancestors?.has(props.reason)||depth()>=32;
 const children=()=>repeated()?[]:Array.from(props.reason?.reasons??[]) as any[];
 const [open,setOpen]=createSignal(depth()<2);
 const ancestors=()=>new Set([...(props.ancestors??[]),props.reason]);
 return <div class="reason-outline"><Show when={depth()===0}><TracebackReferences reason={props.reason} deep/></Show><Show when={children().length} fallback={<p class="reason-outline-leaf" title={reasonName(props.reason)}>{reasonMessage(props.reason)}<Show when={repeated()}> ↩</Show></p>}><details open={open()} onToggle={event=>setOpen(event.currentTarget.open)}><summary title={reasonName(props.reason)}>{reasonMessage(props.reason)}</summary><Show when={open()}><div class="reason-outline-children"><For each={children()}>{cause=><ReasonOutline reason={cause} depth={depth()+1} ancestors={ancestors()}/>}</For></div></Show></details></Show></div>;
}

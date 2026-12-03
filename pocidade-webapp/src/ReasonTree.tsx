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
import {For,Show,createSignal,createEffect} from 'solid-js';
import {t} from './i18n';
import {reasonMessage,reasonName,reasonType} from './reasonPresentation';
/** A user-facing message first; technical identities and the complete cause tree are opt-in. */
export function ReasonTree(props:{reason:any}){
 return <div class="reason-presentation"><p class="reason-message">{reasonMessage(props.reason)}</p><ReasonDisclosure reason={props.reason}/></div>;
}
export function ReasonDisclosure(props:{reason:any}){
 const [open,setOpen]=createSignal(false);let details!:HTMLDetailsElement;
 createEffect(()=>{props.reason;setOpen(false);if(details)details.open=false;});
 return <details ref={details} class="reason-technical" onToggle={e=>setOpen(e.currentTarget.open)}><summary>{t('Technical details')}</summary><Show when={open()}><ReasonDetails reason={props.reason}/></Show></details>;
}
export function ReasonDetails(props:{reason:any;ancestors?:Set<any>}){
 const repeated=()=>props.ancestors?.has(props.reason),children=()=>repeated()?[]:Array.from(props.reason?.reasons??[]),ancestors=()=>new Set([...(props.ancestors??[]),props.reason]);
 return <div class="reason-tree"><Show when={reasonName(props.reason)}><span class="reason-type" title={reasonType(props.reason)}>{reasonName(props.reason)}</span></Show><p>{props.reason?.text??reasonMessage(props.reason)}</p><Show when={props.reason?.dependency&&!props.reason?.text?.includes(props.reason.dependency)}><code class="reason-dependency">{props.reason.dependency}</code></Show><Show when={repeated()}><span>↩</span></Show><Show when={children().length}><ul><For each={children()}>{cause=><li><ReasonDetails reason={cause} ancestors={ancestors()}/></li>}</For></ul></Show></div>;
}

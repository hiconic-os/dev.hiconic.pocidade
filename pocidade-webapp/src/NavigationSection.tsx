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
import {onMount,type JSX} from "solid-js";
import {ChevronRight} from "lucide-solid";
/** Independent navigation groups: opening a workspace tab never changes their state. */
export function NavigationSection(props:{name:string;title:string;icon:JSX.Element;children:JSX.Element;initiallyOpen?:boolean}){
 let section!:HTMLDetailsElement;
 const key=()=>"pocidade.navigation-section."+props.name;
 const save=()=>{try{localStorage.setItem(key(),section.open?"open":"closed");}catch{}};
 onMount(()=>{try{const saved=localStorage.getItem(key());section.open=saved===null?!!props.initiallyOpen:saved==="open";}catch{section.open=!!props.initiallyOpen;}});
 return <details ref={section} class="nav-section" data-package={props.name} onToggle={save}><summary class="nav-label package-section" title={props.title} onClick={event=>{event.preventDefault();section.open=!section.open;save();}}>{props.icon}<span>{props.title}</span><ChevronRight class="nav-chevron" size={15}/></summary><div class="nav-section-body">{props.children}</div></details>;
}

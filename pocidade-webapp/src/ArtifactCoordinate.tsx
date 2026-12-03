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
import {Show} from "solid-js";
import type {ResolutionNode} from "./resolution";
/** Color only: delimiters/text are kept literal for copy/paste and coordinate editing. */
export function CoordinateText(props:{text:string;showGroup?:boolean;showVersion?:boolean;dependency?:boolean}){
 const hash=()=>props.text.indexOf("#"),colon=()=>props.text.indexOf(":"),base=()=>hash()<0?props.text:props.text.slice(0,hash());
 return <span class="coordinate" classList={{"coordinate-dependency":!!props.dependency}}><Show when={colon()>=0} fallback={<span class="coordinate-group">{base()}</span>}><Show when={props.showGroup!==false}><span class="coordinate-group">{base().slice(0,colon())}</span><span class="coordinate-separator">:</span></Show><span class="coordinate-artifact">{base().slice(colon()+1)}</span></Show><Show when={hash()>=0&&props.showVersion!==false}><span class="coordinate-separator">#</span><span class="coordinate-version">{props.text.slice(hash()+1)}</span></Show></span>;
}
export function ArtifactCoordinate(props:{node:ResolutionNode;showGroup?:boolean;showVersion?:boolean;dependency?:boolean}){
 return <CoordinateText text={`${props.node.groupId??"?"}:${props.node.artifactId??"?"}${props.node.version?"#"+props.node.version:""}`} showGroup={props.showGroup} showVersion={props.showVersion} dependency={props.dependency}/>;
}

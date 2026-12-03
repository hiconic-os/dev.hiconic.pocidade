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
import {CircleHelp} from "lucide-solid";
import {t} from "../i18n";
import {parseHelpTarget,topicById} from "./catalog";
export const helpEvent="pocidade-context-help";
export function HelpButton(props:{target:string}){
 const topic=()=>topicById(parseHelpTarget(props.target)?.topic);
 const label=()=>t("Help: {0}",t(topic()?.title??"Help"));
 return <button type="button" class="context-help" data-help={props.target} title={label()+" · F1"} aria-label={label()} onClick={event=>{event.preventDefault();event.stopPropagation();window.dispatchEvent(new CustomEvent(helpEvent,{detail:props.target}));}}><CircleHelp size={16} aria-hidden="true"/></button>;
}

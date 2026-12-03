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
import {createSignal} from "solid-js";
import definitions from "./locales/languages.json";
import messages from "./locales/messages.json";
export type Language=keyof typeof definitions;
export const languages=Object.entries(definitions).map(([code,value])=>({code:code as Language,...value}));
const columns:Language[]=["de","pt","ru","it","fr","sk","es"];
const storageKey="pocidade.language";
export function asLanguage(value:string|null|undefined):Language|undefined {const code=value?.toLowerCase().split(/[-_]/)[0];return code&&Object.hasOwn(definitions,code)?code as Language:undefined;}
function initialLanguage():Language {
 if(typeof window==="undefined")return "en";
 const route=asLanguage(new URLSearchParams(window.location.hash.split("?")[1]??"").get("lang"));if(route)return route;
 try{const saved=asLanguage(localStorage.getItem(storageKey));if(saved)return saved;}catch{/* Browser policy may disable preferences. */}
 for(const value of navigator.languages??[navigator.language]){const code=asLanguage(value);if(code)return code;}return "en";
}
const [language,setLanguage]=createSignal<Language>(initialLanguage());
export {language};
export function changeLanguage(value:string){const code=asLanguage(value);if(!code)return;setLanguage(code);try{localStorage.setItem(storageKey,code);}catch{/* Language still works for this visit. */}}
export const localeTag=()=>definitions[language()].locale;
/** English source keys are stable identifiers; coordinates, roles and protocol values are never translated. */
export function t(source:string,...values:unknown[]):string {
 const key=source.trim(),row=(messages as Record<string,string[]>)[key];
 const translated=language()==="en"?key:row?.[columns.indexOf(language())]??key;
 const text=translated.replace(/\{(\d+)\}/g,(_,index)=>String(values[Number(index)]??""));
 return (source.startsWith(" ")?" ":"")+text+(source.endsWith(" ")?" ":"");
}
if(typeof window!=="undefined")window.addEventListener("storage",event=>{if(event.key===storageKey){const code=asLanguage(event.newValue);if(code)setLanguage(code);}});

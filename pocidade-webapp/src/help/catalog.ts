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
import entries from "./manifest.json";
import {language,type Language} from "../i18n";
export const topics=entries;
export function topicById(id:string|null|undefined){return topics.find(topic=>topic.id===id);}
export function helpRoute(topic="start",section?:string,lang:Language=language(),tab?:string,query?:string){
 const page=topicById(topic)??topics[0];const p=new URLSearchParams({topic:page.id,lang});if(section&&page.sections.some(([id])=>id===section))p.set("section",section);if(tab)p.set("tab",tab);if(query)p.set("q",query);return "#/help?"+p;
}
export function parseHelpTarget(value:string){const [id,section]=value.split("#");const topic=topicById(id);return topic?{topic:topic.id,section:topic.sections.some(([key])=>key===section)?section:undefined}:undefined;}
const bundles=import.meta.glob<{default:Record<string,string>}>("./bundles/*.ts");
const cached=new Map<Language,Promise<Record<string,string>>>();
export function loadHelp(lang:Language){let result=cached.get(lang);if(!result){result=bundles[`./bundles/${lang}.ts`]().then(module=>Object.fromEntries(Object.entries(module.default).map(([path,body])=>[path.split("/").pop()!.replace(/\.md$/,""),body]))).catch(error=>{cached.delete(lang);throw error;});cached.set(lang,result);}return result;}
export function searchText(value:string){return value.normalize("NFKD").replace(/\p{M}/gu,"").replace(/ß/g,"ss").toLowerCase();}

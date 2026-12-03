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
import {Marked} from "marked";
import DOMPurify from "dompurify";
import {topicById} from "./catalog";
function escape(value:string){return value.replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]!));}
/** Markdown is shipped with the app; sanitize it nevertheless, including future authoring mistakes. */
export function renderHelp(body:string,topic:string,uid:string,route:(topic:string,section?:string)=>string){
  const parser=new Marked({async:false,gfm:true,renderer:{
   heading({text,depth}){const match=text.match(/\s*\{#([a-z0-9-]+)\}\s*$/);const label=text.replace(/\s*\{#[a-z0-9-]+\}\s*$/,"");return `<h${depth}${match?` id="help-${uid}-${match[1]}" data-help-section="${match[1]}"`:""}>${escape(label)}</h${depth}>`;},
   link({href,tokens}){const label=this.parser.parseInline(tokens);let target:string|undefined;const match=href.match(/^(?:\.\/)?([a-z0-9-]+)\.md(?:#([a-z0-9-]+))?$/);if(match&&topicById(match[1]))target=route(match[1],match[2]);else if(/^#[a-z0-9-]+$/.test(href))target=route(topic,href.slice(1));else if(/^https?:\/\//.test(href))return `<a href="${escape(href)}" target="_blank" rel="noopener noreferrer">${label}</a>`;return target?`<a href="${escape(target)}">${label}</a>`:label;}
  }});
  return DOMPurify.sanitize(parser.parse(body) as string,{ALLOWED_TAGS:["h1","h2","h3","h4","p","ul","ol","li","strong","em","code","pre","blockquote","table","thead","tbody","tr","th","td","a","hr","br"],ALLOWED_ATTR:["id","href","title","rel","target","data-help-section"],ALLOW_DATA_ATTR:false});
}

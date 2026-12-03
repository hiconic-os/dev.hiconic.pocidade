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
import type {ResolutionNode} from './resolution';
/** Wildcards are literal glob syntax, never executable regular expressions. */
function glob(pattern:string,value:string){
 let p=0,v=0,star=-1,retry=0;
 while(v<value.length){if(p<pattern.length&&(pattern[p]==='?'||pattern[p]===value[v])){p++;v++;}else if(pattern[p]==='*'){star=p++;retry=v;}else if(star>=0){p=star+1;v=++retry;}else return false;}
 while(pattern[p]==='*')p++;return p===pattern.length;
}
function matcher(input:string,camel=false):(value:string|null|undefined)=>boolean{
 let pattern=input.toLowerCase();
 if(!input)return ()=>true;
 if(input.length>=2&&input.startsWith("'")&&input.endsWith("'")){pattern=pattern.slice(1,-1);return value=>(value??'').toLowerCase()===pattern;}
 if(camel&&/^[A-Z]/.test(input))pattern=input.replace(/[A-Z]/g,(letter,index)=>(index?'*-':'')+letter.toLowerCase())+'*';
 if(!/[?*]/.test(pattern))return value=>(value??'').toLowerCase().includes(pattern);
 return value=>glob(pattern,(value??'').toLowerCase());
}
/** Space-separated terms intersect; qualifiers select group/artifact/version independently. */
export function solutionFilter(query:string):(node:ResolutionNode)=>boolean{
 const tests=(query.trim().match(/(?:'[^']*'|\S)+/g)??[]).map(term=>{
  const hash=term.indexOf('#'),head=hash<0?term:term.slice(0,hash),colon=head.indexOf(':');
  if(colon>=0||hash>=0){const group=matcher(colon<0?'':head.slice(0,colon)),artifact=matcher(colon<0?head:head.slice(colon+1),true),version=matcher(hash<0?'':term.slice(hash+1));return (n:ResolutionNode)=>group(n.groupId)&&artifact(n.artifactId)&&version(n.version);}
  const artifact=matcher(term,true),text=matcher(term);return (n:ResolutionNode)=>artifact(n.artifactId)||(!/^[A-Z]/.test(term)&&(text(n.groupId)||text(n.version)));
 });
 return node=>tests.every(test=>test(node));
}

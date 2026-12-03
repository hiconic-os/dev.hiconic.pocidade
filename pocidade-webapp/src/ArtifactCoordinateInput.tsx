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
import {t} from "./i18n";
import {CoordinateText} from "./ArtifactCoordinate";
import {createSignal,createEffect,onMount,onCleanup,For,Show} from "solid-js";
import {Portal} from "solid-js/web";
import type {RepositoryClient} from "./api";
let nextId=0;
function sharedPrefix(values:string[]){let prefix=values[0]??'';for(const value of values.slice(1)){let length=0;while(length<prefix.length&&length<value.length&&prefix[length]===value[length])length++;prefix=prefix.slice(0,length);if(!prefix)break;}return prefix;}
/** Completes only known, authorized repository content; free coordinates/ranges remain valid. */
export function ArtifactCoordinateInput(props:{viewsOnly?:boolean;api:RepositoryClient;repository:string;value:string;onChange:(value:string)=>void;label:string;onFailure:(error:unknown)=>void}){
 let input:HTMLInputElement|undefined,highlight:HTMLDivElement|undefined;
 const sync=()=>{if(input&&highlight)highlight.scrollLeft=input.scrollLeft;};
 let previewFrame:number|undefined;
 const showArtifact=()=>{if(!input||!highlight||document.activeElement===input)return;const artifact=highlight.querySelector<HTMLElement>('.coordinate-artifact');if(artifact){input.scrollLeft=Math.max(0,artifact.offsetLeft-parseFloat(getComputedStyle(highlight).paddingLeft));sync();}};
 const preview=()=>{cancelAnimationFrame(previewFrame??0);previewFrame=requestAnimationFrame(showArtifact);};
 createEffect(()=>{props.value;queueMicrotask(()=>{sync();preview();});});
 onMount(()=>{const observer=new ResizeObserver(preview);if(input)observer.observe(input);onCleanup(()=>{observer.disconnect();cancelAnimationFrame(previewFrame??0);});});
 const id=`coordinate-${++nextId}`;
 const [suggestions,setSuggestions]=createSignal<string[]>([]),[open,setOpen]=createSignal(false),[active,setActive]=createSignal(-1),[requested,setRequested]=createSignal(0);
 const [hasMore,setHasMore]=createSignal(false);
 const [prefix,setPrefix]=createSignal(''),[unique,setUnique]=createSignal<string>(),[loading,setLoading]=createSignal(false);
 const [placement,setPlacement]=createSignal("");let generation=0,pendingCompletion=false;
 function position(){if(!input)return;const rect=input.getBoundingClientRect(),below=window.innerHeight-rect.bottom-10,above=rect.top-10,height=Math.min(240,Math.max(below,above)),width=Math.min(Math.max(rect.width,380),window.innerWidth-16),left=Math.max(8,Math.min(rect.left,window.innerWidth-width-8));setPlacement(`position:fixed;left:${left}px;width:${width}px;max-height:${height}px;${below<150&&above>below?`bottom:${window.innerHeight-rect.top+4}px`:`top:${rect.bottom+4}px`}`);}
 onMount(()=>{window.addEventListener('resize',position);document.addEventListener('scroll',position,true);});
 onCleanup(()=>{window.removeEventListener('resize',position);document.removeEventListener('scroll',position,true);});
 createEffect(()=>{
  const text=props.value.trim(),repository=props.repository,forced=requested();const current=++generation;pendingCompletion=false;setHasMore(false);setSuggestions([]);setActive(-1);setPrefix('');setUnique(undefined);setLoading(false);
  if(!repository||(!forced&&text.length<2))return;
  setLoading(true);const timer=setTimeout(async()=>{try{
   if(props.viewsOnly){const values=await props.api.completeViewDependencies?.(repository,text)??[];if(current===generation){setSuggestions(values);/* The view API caps results at 20. Never infer completeness at that cap. */if(values.length<20){setPrefix(sharedPrefix(values));if(values.length===1)setUnique(values[0]);}position();}return;}
   if(props.api.completeArtifactCoordinates){const result=await props.api.completeArtifactCoordinates(repository,text);if(current===generation){setSuggestions(result.suggestions);setHasMore(result.hasMore);setPrefix(result.commonPrefix);if(result.unique)setUnique(result.commonPrefix);position();}return;}
   const hash=text.indexOf('#'),head=hash<0?text:text.slice(0,hash),colon=head.indexOf(':'),group=colon<0?'':head.slice(0,colon),artifact=colon<0?'':head.slice(colon+1),version=hash<0?'':text.slice(hash+1);
   const values=new Set<string>();let offset=0,complete=false,truncated=false;
   // Bounded pagination prevents broad completion from scanning an entire repository.
   for(let pageNumber=0;pageNumber<4;pageNumber++){
    const page=await props.api.searchArtifacts({repository,query:colon<0?head:artifact,mode:'artifacts',...(colon>=0?{groupId:group}:{}),...(hash>=0?{artifactId:artifact}:{})},offset);
    if(current!==generation)return;
    for(const row of page.items){const value=row.value,base=`${value.groupId}:${value.artifactId}`;
     const matches=colon>=0?base.toLowerCase().startsWith(head.toLowerCase()):base.toLowerCase().includes(head.toLowerCase());if(!matches)continue;
     const versions=row.kind==='group'?row.value.versions??[]:[row.value.version];
     for(const candidate of versions)if(candidate.toLowerCase().startsWith(version.toLowerCase())){if(values.size>=4096){truncated=true;break;}values.add(`${base}#${candidate}`);}if(truncated)break;
    }
    if(truncated)break;if(!page.hasMore){complete=true;break;}if(!page.items.length)break;offset+=page.items.length;
   }
   if(current===generation){setSuggestions([...values].slice(0,12));if(complete){setPrefix(sharedPrefix([...values]));if(values.size===1)setUnique([...values][0]);}position();}
  }catch(error){if(current===generation)props.onFailure(error);}finally{if(current===generation){setLoading(false);if(pendingCompletion&&open()&&document.activeElement===input){pendingCompletion=false;complete();}}}},200);
  onCleanup(()=>{clearTimeout(timer);generation++;});
 });
 const caretAfterCompletion=(value:string)=>queueMicrotask(()=>{if(input&&document.activeElement===input){input.setSelectionRange(value.length,value.length);input.scrollLeft=input.scrollWidth;sync();}});
 const choose=(value:string)=>{props.onChange(value);setOpen(value.endsWith(':')||value.endsWith('#'));setActive(-1);caretAfterCompletion(value);};
 const complete=()=>{if(!suggestions().length)return;if(unique()){choose(unique()!);return;}const common=prefix(),text=props.value.trim();if(common.length>text.length&&(common.toLowerCase().startsWith(text.toLowerCase())||(!text.includes(':')&&common.toLowerCase().includes(text.toLowerCase())))){props.onChange(common);reveal();caretAfterCompletion(common);}};
 const reveal=()=>{position();setOpen(true);};
 return <div class="coordinate-input"><div class="coordinate-input-highlight" ref={highlight} aria-hidden="true"><CoordinateText text={props.value}/></div><input ref={input} onScroll={sync} aria-label={props.label} title={props.value} aria-description={t("Tab completes the common prefix. Arrow keys and Enter select a suggestion. Ctrl+Space shows suggestions; Escape closes them. Free coordinates and version ranges are accepted.")} role="combobox" aria-autocomplete="list" aria-controls={id} aria-expanded={open()&&suggestions().length>0} aria-activedescendant={open()&&active()>=0?`${id}-${active()}`:undefined} autocomplete="off" placeholder={t("groupId:artifactId#version or [range]")} value={props.value} onFocus={reveal} onBlur={()=>{setOpen(false);preview();}} onInput={e=>{props.onChange(e.currentTarget.value);reveal();}} onKeyDown={e=>{
  if(e.ctrlKey&&e.code==='Space'){e.preventDefault();setRequested(value=>value+1);reveal();return;}
  if(e.key==='Tab'&&!e.shiftKey&&open()&&active()<0){
   if(props.api.completeArtifactCoordinates&&props.repository&&props.value.trim().length<2&&!requested()&&!loading()){e.preventDefault();setRequested(value=>value+1);queueMicrotask(()=>pendingCompletion=true);return;}
   if(loading()){e.preventDefault();pendingCompletion=true;return;}
   if(suggestions().length){e.preventDefault();complete();return;}
  }
  if(e.key==='Escape'&&open()){e.preventDefault();e.stopPropagation();setOpen(false);setActive(-1);setLoading(false);pendingCompletion=false;generation++;return;}
  if((e.key==='ArrowDown'||e.key==='ArrowUp')&&suggestions().length){e.preventDefault();reveal();setActive(index=>index<0?(e.key==='ArrowDown'?0:suggestions().length-1):(index+(e.key==='ArrowDown'?1:suggestions().length-1))%suggestions().length);queueMicrotask(()=>document.getElementById(`${id}-${active()}`)?.scrollIntoView({block:'nearest'}));}
  if(open()&&active()>=0&&(e.key==='Enter'||e.key==='Tab'&&!e.shiftKey)){e.preventDefault();choose(suggestions()[active()]);}
 }}/><Show when={open()&&suggestions().length}><Portal><ul id={id} role="listbox" aria-label={t("Known repository artifacts")} class="coordinate-suggestions coordinate-completion-popup" style={placement()}><For each={suggestions()}>{(value,index)=><li id={`${id}-${index()}`} role="option" aria-selected={active()===index()} onMouseDown={e=>{e.preventDefault();choose(value);}}><CoordinateText text={value}/></li>}</For><Show when={hasMore()}><li class="coordinate-completion-note">{t("More matches exist. Keep typing to narrow the suggestions.")}</li></Show></ul></Portal></Show></div>;
}

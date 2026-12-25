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
import { createSignal, createEffect, untrack, onMount, onCleanup, For, Show } from "solid-js";
export type WorkspaceTab = {id:string;route:string;scroll:number};
export function createWorkspace(props:{route:()=>string;enabled:()=>boolean;beforeClose?:(tab:WorkspaceTab)=>boolean|Promise<boolean>;afterClose?:(tab:WorkspaceTab)=>void}) {
  const [tabs,setTabs] = createSignal<WorkspaceTab[]>([]), [active,setActive] = createSignal("");
  const [titles,setTitles]=createSignal<Record<string,string>>({});
  let counter=0; const recent:string[]=[];
  const id = () => `s${Date.now().toString(36)}-${++counter}`;
  function params(route:string) { return new URLSearchParams(route.split("?")[1] || ""); }
  function routeFor(route:string,tab?:string) {
    const p=params(route); p.delete("tab"); if(tab) p.set("tab",tab); p.sort();
    const requestedPath=route.split("?")[0].replace(/^#\/?/, "").replace(/\/$/, "");
    const path=requestedPath==="security"?"access-policies":requestedPath;
    return "#/"+(path||"maven")+(p.size?"?"+p.toString():"");
  }
  function title(tab:WorkspaceTab) {
    if(titles()[tab.id])return titles()[tab.id].startsWith("Resolve · ")?t("Resolve")+" · "+titles()[tab.id].slice(10):titles()[tab.id];
    const p=params(tab.route), artifact=p.get("artifact"), version=p.get("version");
    const path=tab.route.split("?")[0];
    if(path==="#/")return t("Packages");
    if(path==="#/help")return t("Help");
    if(path==="#/maven/resolve")return t("Maven resolver");
    if(path==="#/maven")return t("Repositories");
    if(path==="#/maven/repository")return p.get("repo")?t("Manage repository")+" · "+p.get("repo"):t("Create repository");
    if(path==="#/imports")return t("Dependency import")+(p.get("repo")?" · "+p.get("repo"):"");
    if(path==="#/syncs")return t("Sync")+" · "+(p.get("repo")??"");
    if(path==="#/access-policies")return t("Reusable access policies");
    if(path==="#/rules")return t("Selection rules");
    if(path==="#/cleanup")return p.get("policy")?t("Cleanup")+" · "+p.get("policy"):t("Cleanup");
    if(path==="#/deletions")return t(p.get("upstream")==="1"?"Upstream cleanup":"Deletion")+(p.get("repo")?" · "+p.get("repo"):"");
    if(path==="#/operations")return t("Operations");
    if(path==="#/caches")return t("Memory caches");
    if(path.startsWith("#/npm"))return path.includes("repositories")?t("NPM repositories"):t("NPM search");
    if(p.get("detail")==="artifact")return `${artifact || t("Artifact")} · ${t("overview")}`;
    if(p.get("detail")==="1") return `${artifact || t("Artifact")} · ${version || ""}`;
    return artifact || p.get("q") || (p.get("mode")==="versions"?t("Versioned artifacts"):t("Maven search"));
  }
  function openTarget(route:string,force=false) {
    const existing=!force && tabs().find(tab=>routeFor(tab.route)===routeFor(route));
    window.location.hash=existing?existing.route:routeFor(route,id());
  }
  function replaceRoute(id:string,route:string){const value=routeFor(route,id);if(active()===id){window.history.replaceState(null,"",window.location.pathname+window.location.search+value);window.dispatchEvent(new Event("hashchange"));}else setTabs(values=>values.map(tab=>tab.id===id?{...tab,route:value,scroll:0}:tab));}
  async function close(tab:WorkspaceTab) {
    if(props.beforeClose && !await props.beforeClose(tab))return;
    if(!tabs().some(item=>item.id===tab.id))return;
    const remaining=tabs().filter(t=>t.id!==tab.id);setTabs(remaining);
    props.afterClose?.(tab);
    if(active()===tab.id) {
      const previous=recent.slice().reverse().map(key=>remaining.find(t=>t.id===key)).find(Boolean);
      window.location.hash=(previous||remaining[remaining.length-1])?.route || "#/";
    }
  }
  createEffect(()=>{
    const enabled=props.enabled(), route=props.route();
    if(!enabled) return;
    untrack(()=>{
      const previous=tabs().find(t=>t.id===active()); const panel=previous && document.getElementById("panel-"+previous.id); if(previous && panel && !panel.hidden) previous.scroll=panel.scrollTop;
      const requested=params(route).get("tab");
      let tab=requested?tabs().find(t=>t.id===requested):tabs().find(t=>routeFor(t.route)===routeFor(route));
      if(!tab) { const key=requested && /^[a-zA-Z0-9-]{1,64}$/.test(requested)?requested:id();tab={id:key,route:routeFor(route,key),scroll:0};setTabs(values=>[...values,tab!]); }
      else if(routeFor(tab.route)!==routeFor(route)) {const updated={...tab,route:routeFor(route,tab.id),scroll:0};setTabs(values=>values.map(t=>t.id===updated.id?updated:t));tab=updated;}
      setActive(tab.id);recent.push(tab.id);if(recent.length>100)recent.shift();
      if(window.location.hash!==tab.route) window.history.replaceState(null,"",window.location.pathname+window.location.search+tab.route);
      const target=tab; requestAnimationFrame(()=>{if(active()===target.id && props.enabled()) {const panel=document.getElementById("panel-"+target.id);if(panel)panel.scrollTop=target.scroll;document.getElementById("tab-"+target.id)?.scrollIntoView({block:"nearest",inline:"nearest"});}});
    });
  });
  onMount(()=>{
    const originalRestoration=history.scrollRestoration; history.scrollRestoration="manual";
    onCleanup(()=>{history.scrollRestoration=originalRestoration;});
    const saveScroll=(event:Event)=>{if(props.enabled()){const tab=tabs().find(t=>t.id===active());const panel=tab && document.getElementById("panel-"+tab.id);if(tab && panel && event.target===panel)tab.scroll=panel.scrollTop;}};
    document.addEventListener("scroll",saveScroll,{passive:true,capture:true});onCleanup(()=>document.removeEventListener("scroll",saveScroll,true));
  });
  const TabBar=()=><div class="workspace-tabs"><div class="search-tabs" role="tablist" aria-label={t("Workspace")} onKeyDown={e=>{
      if(e.key!=="ArrowRight"&&e.key!=="ArrowLeft")return;
      const values=tabs(),index=values.findIndex(t=>t.id===active());if(!values.length)return;
      e.preventDefault();const next=values[(index+(e.key==="ArrowRight"?1:values.length-1))%values.length];window.location.hash=next.route;
      requestAnimationFrame(()=>document.getElementById("tab-"+next.id)?.focus());
    }}><For each={tabs()}>{tab=><div class="search-tab" classList={{active:active()===tab.id}} role="presentation"><a id={"tab-"+tab.id} role="tab" aria-selected={active()===tab.id} aria-controls={"panel-"+tab.id} tabindex={active()===tab.id?0:-1} href={tab.route} title={title(tab)}>{title(tab)}</a><button aria-label={t("Close {0}", title(tab))} onClick={()=>close(tab)}>×</button></div>}</For></div></div>;
  return {tabs,active,rename:(id:string,title:string)=>setTitles(values=>({...values,[id]:title})),open:openTarget,replace:replaceRoute,close,title,TabBar,reset:()=>{setTitles({});setTabs([]);setActive("");recent.length=0;}};
}

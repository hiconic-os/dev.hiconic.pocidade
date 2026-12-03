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
import {createResource,createMemo,createSignal,createEffect,createUniqueId,For,Show} from "solid-js";
import {renderHelp} from "./help/render";
import {Brand} from "./Brand";
import {t,language,changeLanguage,languages} from "./i18n";
import {topics,topicById,loadHelp,helpRoute,searchText} from "./help/catalog";
export default function HelpViewer(props:{route:string;active?:boolean;public?:boolean}){
 const params=()=>new URLSearchParams(props.route.split("?")[1]??"");const page=()=>topicById(params().get("topic"))??topics[0];
 const [query,setQuery]=createSignal(params().get("q")??"");const [documents,{refetch}]=createResource(language,loadHelp);
 createEffect(()=>setQuery(params().get("q")??""));
 const uid=createUniqueId().replace(/[^a-zA-Z0-9-]/g,"");let article!:HTMLElement;
 const route=(topic:string,section?:string)=>helpRoute(topic,section,language(),params().get("tab")??undefined,query().trim());
 function navigate(target:string,replace=false){if(replace){history.replaceState(null,"",window.location.pathname+window.location.search+target);window.dispatchEvent(new HashChangeEvent("hashchange"));}else window.location.hash=target;}
 createEffect(()=>{if(props.active!==false&&params().get("lang")!==language())navigate(route(page().id,params().get("section")??undefined),true);});
 const loaded=()=>documents.error?undefined:documents();
 const body=()=>loaded()?.[page().id]??"";
 const html=createMemo(()=>{
  return renderHelp(body(),page().id,uid,route);
 });
 createEffect(()=>{const content=body(),section=params().get("section"),active=props.active;if(!content||active===false)return;queueMicrotask(()=>{if(!article?.isConnected)return;article.focus({preventScroll:true});const target=section?article.querySelector<HTMLElement>(`[data-help-section="${CSS.escape(section)}"]`):null;article.scrollTo({top:target?target.offsetTop-16:0});});});
 const matches=createMemo(()=>{const words=searchText(query()).trim().split(/\s+/).filter(Boolean);return words.length?topics.filter(topic=>words.every(word=>searchText(t(topic.title)+" "+(loaded()?.[topic.id]??"")).includes(word))):topics;});
 return <section class="help-view" data-help="start#help" lang={language()} aria-label={t("Help")}>
 <Show when={props.public}><header class="help-toolbar"><Show when={props.public}><a class="help-brand" href="#/"><Brand/></a></Show><label>{t("Language")}<select aria-label={t("Language")} value={language()} onChange={e=>changeLanguage(e.currentTarget.value)}><For each={languages}>{lang=><option value={lang.code} lang={lang.code}>{lang.name}</option>}</For></select></label><Show when={props.public}><a href="#/">{t("Back to application")}</a></Show><span class="help-shortcut">F1</span></header></Show>
 <div class="help-layout"><nav class="help-navigation" aria-label={t("Contents")}><label>{t("Search help")}<input type="search" value={query()} onInput={e=>setQuery(e.currentTarget.value)}/></label><Show when={matches().length} fallback={<p role="status">{t("No help topics match your search.")}</p>}><ul><For each={matches()}>{topic=><li><a aria-current={page().id===topic.id?"page":undefined} href={route(topic.id)}>{t(topic.title)}</a></li>}</For></ul></Show><Show when={!query().trim()}><div class="help-page-outline"><strong>{t("On this page")}</strong><For each={page().sections}>{([id,title])=><a href={route(page().id,id)}>{t(title)}</a>}</For></div></Show></nav>
 <article ref={article} class="help-article" tabIndex="-1" aria-label={t(page().title)}><Show when={!documents.loading} fallback={<p role="status">{t("Loading help…")}</p>}><Show when={!documents.error} fallback={<div role="alert"><p>{t("Help could not be loaded.")}</p><button type="button" onClick={()=>void refetch()}>{t("Try again")}</button></div>}><Show when={!params().get("topic")||topicById(params().get("topic"))}><div innerHTML={html()}/></Show><Show when={params().get("topic")&&!topicById(params().get("topic"))}><p>{t("Topic not found.")}</p><a href={route("start")}>{t("Getting started")}</a></Show></Show></Show></article>
 </div></section>;
}

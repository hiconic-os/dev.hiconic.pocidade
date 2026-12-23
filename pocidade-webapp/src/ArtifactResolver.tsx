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
import {RepositoryChoice} from './RepositoryChoice';
import {SplitPane} from "./SplitPane";
import {analysisFacets,licenseCategories,category,licenseCategoryLabel} from "./AnalysisFacets";
import {HelpButton} from "./help/context";
import {reasonNodes,reasonName} from "./reasonPresentation";
import {RefreshCw,Clock3,CirclePlus,X,PanelLeftClose,PanelLeftOpen} from "lucide-solid";
import {ResolutionProgress} from './ResolutionProgress';
import {finishedResolution,type ResolutionOperation} from './resolutionOperation';
import {BusyMask} from "./BusyMask";
import {resolutionReasons,unresolvedOf} from "./resolution";
import {ReasonOutline} from "./ReasonTree";
import {t,localeTag} from "./i18n";
import {ResolutionNodeDialog,type NodeSelection} from "./ResolutionNodeDetails";
import {batch,createMemo,createSignal,createEffect,onMount,onCleanup,For,Index,Show} from "solid-js";
import {ArtifactCoordinateInput} from "./ArtifactCoordinateInput";
import {ArtifactCoordinate,CoordinateText} from "./ArtifactCoordinate";
import {ResolutionBrowser,type BrowseDirection,type ViewOptions} from "./ResolutionBrowser";
import {ApiFailure,type ResolverFreshness,type RepositoryClient} from "./api";
import type {ResolveOptions,ResolveResult,ResolutionNode} from "./resolution";
import {artifactOf,coordinates,reasonText} from "./resolution";
interface AnalysisTab {customRoots?:ResolutionNode[];id:string;title:string;view?:string;anchor?:ResolutionNode;direction:BrowseDirection;options?:ViewOptions;}
const staticViews=[["terminals","Terminals","dependencies"],["solutions","Solutions","dependers"],["errors","Errors","dependencies"],["clashes","Clashes","dependencies"],["unresolvedDependencies","Unresolved","dependers"],["incompleteArtifacts","Incomplete","dependers"],["filteredDependencies","Filtered","dependers"]] as const;
let resolverCounter=0;
export function ArtifactResolver(props:{onSelectionBusy?:(busy:boolean)=>void;selectionEnabled?:boolean;onImportSelectionUpdated?:(job:any)=>void;analysisOnly?:boolean;reviewRevision?:string;api:RepositoryClient;route:string;onTitle?:(title:string)=>void;active?:boolean;onOperation?:(token:string,options:ResolveOptions)=>void;onFailure:(error:unknown)=>void;openTarget:(route:string)=>void}){
 const resolverId="resolver-"+(++resolverCounter),initial=new URLSearchParams(props.route.split("?")[1]??"");

 const [repository,setRepository]=createSignal(initial.get("repo")??""),[repositories,setRepositories]=createSignal<string[]>([]);
 const [terminals,setTerminals]=createSignal<string[]>(initial.getAll("terminal").length?initial.getAll("terminal"):[""]);
 const [mode,setMode]=createSignal<ResolveOptions["mode"]>(initial.get("walk")==="transitive"?"transitive":"classpath"),[scope,setScope]=createSignal<ResolveOptions["scope"]>((["compile","runtime","test"].includes(initial.get("scope")??"")?initial.get("scope"):"compile") as ResolveOptions["scope"]);
 const [parents,setParents]=createSignal(initial.get("parents")==="1"),[imports,setImports]=createSignal(initial.get("imports")==="1"),[exclusions,setExclusions]=createSignal(initial.get("exclusions")!=="0");
 const [openingFreshness,setOpeningFreshness]=createSignal(false);
 const [freshness,setFreshness]=createSignal<ResolverFreshness>(),[scopeNow,setScopeNow]=createSignal(Date.now());
 const [freshnessRejected,setFreshnessRejected]=createSignal(false);
 const freshnessExpired=()=>freshnessRejected()||!!freshness()&&Date.now()>=freshness()!.expiresAt.getTime();
 const stateAge=()=>Math.max(0,scopeNow()-(freshness()?.openedAt.getTime()??scopeNow()));
 const relativeTime=createMemo(()=>new Intl.RelativeTimeFormat(localeTag(),{numeric:'always'}));
 const scopeTimes=createMemo(()=>{const opened=freshness()?.openedAt;return {time:opened?.toLocaleTimeString(localeTag(),{hour:'2-digit',minute:'2-digit'})??'',full:opened?.toLocaleString(localeTag())??''};});
 const ageText=()=>stateAge()<60000?relativeTime().format(-Math.floor(stateAge()/1000),'second'):stateAge()<3600000?relativeTime().format(-Math.floor(stateAge()/60000),'minute'):stateAge()<86400000?scopeTimes().time:scopeTimes().full;
 const ageClass=()=>stateAge()<60000?'freshness-fresh':stateAge()<300000?'freshness-yellow':stateAge()<900000?'freshness-orange':'freshness-red';
 let renewing=false,renewAt=0,heartbeatBackoff=0;
 function keepFreshness(value:ResolverFreshness){renewAt=Date.now()+Math.max(250,Math.min(120000,(value.expiresAt.getTime()-Date.now())/2));setFreshness(value);}
 async function heartbeat(){const current=freshness();if(!current||renewing||openingFreshness()||props.active===false||document.hidden||!props.api.renewResolutionScope||Date.now()<renewAt||Date.now()<heartbeatBackoff||freshnessExpired())return;
  renewing=true;try{const lease=await props.api.renewResolutionScope(current.repository,current.token);if(alive&&freshness()?.token===current.token)keepFreshness({...current,...lease});}
  catch(error){heartbeatBackoff=Date.now()+15000;if(error instanceof ApiFailure&&reasonNodes(error.reason).some(reason=>reasonName(reason)==='FreshnessScopeExpired'))setFreshnessRejected(true);}
  finally{renewing=false;}
 }
 createEffect(()=>{if(freshness()&&freshness()!.repository!==repository()){setFreshness(undefined);setFreshnessRejected(false);}});
 onMount(()=>{const timer=setInterval(()=>{setScopeNow(Date.now());void heartbeat();},1000);onCleanup(()=>clearInterval(timer));});
 const [controlsCollapsed,setControlsCollapsed]=createSignal(initial.has("import"));
 const [artifactRepository,setArtifactRepository]=createSignal<string>();
 let showControlsButton:HTMLButtonElement|undefined,hideControlsButton:HTMLButtonElement|undefined;
 function toggleControls(collapsed:boolean){setControlsCollapsed(collapsed);queueMicrotask(()=>{(collapsed?showControlsButton:hideControlsButton)?.focus();});}
 const [nodeDetails,setNodeDetails]=createSignal<NodeSelection>();
 createEffect(()=>{if(props.active===false)setNodeDetails(undefined);});
 const [progressScrollLocked,setProgressScrollLocked]=createSignal(false),progressScrollMemory={top:0};
 const [operation,setOperation]=createSignal<ResolutionOperation>(),[cancelling,setCancelling]=createSignal(false);
 const [busy,setBusy]=createSignal(false),[result,setResult]=createSignal<ResolveResult>(),[resultToken,setResultToken]=createSignal<string>();
 const [visitedTabs,setVisitedTabs]=createSignal(new Set(["terminals"]));
 const [tabs,setTabs]=createSignal<AnalysisTab[]>([]),[activeTab,setActiveTab]=createSignal("terminals");let analysisCounter=0,alive=true;let waiting:ReturnType<typeof setTimeout>|undefined,wake:(()=>void)|undefined;
 createEffect(()=>{const id=activeTab();setVisitedTabs(values=>values.has(id)?values:new Set([...values,id]));});
 onCleanup(()=>{props.onSelectionBusy?.(false);alive=false;clearTimeout(waiting);wake?.();});
 const pause=(ms:number)=>new Promise<void>(resolve=>{wake=resolve;waiting=setTimeout(()=>{wake=undefined;resolve();},ms);});
 onMount(async()=>{try{const names:string[]=[];let offset=0;while(alive){const page=await props.api.list(offset);names.push(...page.repositories.map(r=>r.name!));if(!page.hasMore)break;offset+=page.repositories.length;if(!page.repositories.length)break;}if(alive){setRepositories(names);if(!repository()&&!initial.getAll("terminal").length&&names.length)setRepository(names[0]);}}catch(error){if(alive)props.onFailure(error);}});

 function applyResult(response:ResolveResult,token:string){
  const labels=Array.from(response.request?.terminals??terminals());props.onTitle?.("Resolve · "+(String(labels[0]??'').split(":")[1]??repository())+(labels.length>1?" +"+(labels.length-1):""));
  const extra=response.inspections&&Array.from(response.inspections).length?[{id:"licenses",view:"licenses",title:"Licenses",direction:"dependers" as BrowseDirection},...(initial.has("import")?[{id:"parts",view:"parts",title:"Part identifications",direction:"dependers" as BrowseDirection}]:[])]:[];
  const views=staticViews.filter(([view])=>view==="errors"?resolutionReasons(response.resolution).length>0:!["clashes","unresolvedDependencies","incompleteArtifacts"].includes(view)||(view==="unresolvedDependencies"?unresolvedOf(response.resolution).length:Array.from((response.resolution as any)[view]??[]).length)>0).flatMap(([view,title,direction])=>[{id:view,view,title,direction},...(view==="solutions"?extra:[])]);
  const selected=resolutionReasons(response.resolution).length&&!Array.from(response.resolution.solutions??[]).length?"errors":"terminals";
  batch(()=>{setVisitedTabs(new Set([selected]));setResult(response);setResultToken(token);setNodeDetails(undefined);setTabs(views);setActiveTab(selected);});
 }
 function applyStatus(status:ResolutionOperation){
  if(operation()&&status.revision<operation()!.revision)return;
  if(!status.unchanged)setOperation(status);
  const settings=status.request;
  if(settings){setRepository(settings.repositoryName);setTerminals(Array.from(settings.terminals as Iterable<string>));setMode(typeof settings.mode==='string'?settings.mode:settings.mode.name());setScope(typeof settings.scope==='string'?settings.scope:settings.scope.name());setParents(settings.includeParents);setImports(settings.includeImports);setExclusions(settings.respectExclusions);}
 }
 function reportFailure(error:unknown){if(error instanceof ApiFailure&&reasonNodes(error.reason).some(reason=>reasonName(reason)==='FreshnessScopeExpired'))setFreshnessRejected(true);props.onFailure(error);}
 const scopeFailure=(error:unknown)=>error instanceof ApiFailure&&error.kind==='request'&&reasonNodes(error.reason).some(reason=>reasonName(reason)==='FreshnessScopeExpired');
 async function monitor(token:string,returnScopeFailure=false){
  let delay=100;const monitoringStarted=performance.now();
  try{while(alive){
   if(props.active===false||document.hidden){await pause(1000);continue;}
   const previous=operation(),status=await props.api.resolutionOperation(token,previous?.revision??0n);
   if(!alive)return;applyStatus(status);
   if(finishedResolution(status.state)){
    if(status.state==='completed'){const response=await props.api.resolutionOperationResult(token);if(alive){applyResult(response,token);void props.api.releaseResolutionOperation(token).catch(()=>{/* Idle expiry remains the fallback. */});}}
    else if(status.state==='failed'&&status.failure){const error=ApiFailure.fromReason(status.failure);if(returnScopeFailure&&scopeFailure(error))return error;reportFailure(error);}
    return;
   }
   const minimum=performance.now()-monitoringStarted<2000?150:500;delay=status.unchanged?Math.min(1500,Math.max(minimum,Math.round(delay*1.5))):minimum;await pause(delay);
  }}catch(error){if(alive){if(returnScopeFailure&&scopeFailure(error))return error as ApiFailure;reportFailure(error);}}finally{if(alive){setBusy(false);setCancelling(false);}}
 }
 async function refreshRepositoryState(){
  if(busy()||!repository())return;
  if(terminals().some(value=>value.trim())){await resolve(true);return;}
  // Metadata freshness belongs to the repository, independently of terminal input.
  setBusy(true);setOpeningFreshness(true);
  try{const current=await props.api.openResolutionScope(repository());if(alive){keepFreshness(current);setFreshnessRejected(false);setScopeNow(Date.now());}}
  catch(error){if(alive)reportFailure(error);}
  finally{if(alive){setOpeningFreshness(false);setBusy(false);}}
 }
 async function resolve(refresh=false,canRetryScope=true){
  if(busy())return;setBusy(true);setCancelling(false);setOperation(undefined);
  try{let current=freshness();if(refresh||!current||freshnessExpired()){setOpeningFreshness(true);try{current=await props.api.openResolutionScope(repository());}finally{setOpeningFreshness(false);}if(!alive)return;keepFreshness(current);setFreshnessRejected(false);setScopeNow(Date.now());}const options:ResolveOptions={resolutionScope:current.token,repository:repository(),terminals:terminals().map(value=>value.trim()).filter(Boolean),mode:mode(),scope:scope(),includeParents:parents(),includeImports:imports(),respectExclusions:exclusions()};const status=await props.api.startResolutionOperation(options);
   if(!alive)return;applyStatus(status);
   props.onOperation?.(status.token,options);
   const scopeError=await monitor(status.token,true);if(alive&&scopeError){if(canRetryScope)await resolve(true,false);else reportFailure(scopeError);}
  }catch(error){if(alive){setBusy(false);if(canRetryScope&&scopeFailure(error))await resolve(true,false);else reportFailure(error);}}
 }
 async function cancel(){
  if(!operation()||cancelling())return;setCancelling(true);
  try{const status=await props.api.cancelResolutionOperation(operation()!.token);if(alive)applyStatus(status);}
  catch(error){if(alive){setCancelling(false);props.onFailure(error);}}
 }
 onMount(()=>{const saved=initial.get('import');if(saved&&props.api.dependencyImportAnalysis){setBusy(true);void props.api.dependencyImportAnalysis(saved).then(response=>{if(alive){const settings=response.request as any;setRepository(settings?.repositoryName??settings?.repository??response.repositoryName);if(settings){setTerminals(Array.from(settings.terminals as Iterable<string>));setMode(typeof settings.mode==='string'?settings.mode:settings.mode.name());setScope(typeof settings.scope==='string'?settings.scope:settings.scope.name());}setArtifactRepository(response.repositoryName);applyResult(response,'import:'+saved);}}).catch(error=>{if(alive)reportFailure(error);}).finally(()=>{if(alive)setBusy(false);});return;}const token=initial.get('operation');if(token){setBusy(true);void monitor(token);}});

 function openArtifact(node:ResolutionNode){const artifact=artifactOf(node);if(!artifact.version)return;const p=new URLSearchParams({repo:artifactRepository()??result()!.repositoryName,group:artifact.groupId??"",artifact:artifact.artifactId??"",version:artifact.version,mode:"versions",detail:"1"});props.openTarget("#/maven/artifacts?"+p);}
 function openAnalysis(node:ResolutionNode,direction:"dependencies"|"dependers",options?:ViewOptions){
  const anchor=artifactOf(node),id="analysis-"+(++analysisCounter);
  setTabs(values=>[...values,{id,title:"Node · "+anchor.artifactId+(anchor.version?"#"+anchor.version:""),anchor,direction,options}]);setActiveTab(id);
 }
 let loadedReview:string|undefined,reviewGeneration=0;
 createEffect(()=>{const revision=props.reviewRevision,key=initial.get('import');if(!revision||!key||!props.api.dependencyImportAnalysis)return;if(loadedReview===undefined){loadedReview=revision;return;}if(revision===loadedReview)return;loadedReview=revision;const ticket=++reviewGeneration;void props.api.dependencyImportAnalysis(key).then(response=>{if(alive&&ticket===reviewGeneration&&result()){setArtifactRepository(response.repositoryName);setResult(current=>(current?{repositoryName:response.repositoryName,resolution:current.resolution,elapsedMillis:current.elapsedMillis,request:current.request,inspections:response.inspections,importSelection:response.importSelection}:current));}}).catch(reportFailure);});
 createEffect(()=>{const tab=activeTab();queueMicrotask(()=>{if(alive)document.getElementById(resolverId+"-tab-"+tab)?.scrollIntoView({block:"nearest",inline:"nearest"});});});
 function closeAnalysis(tab:AnalysisTab){const values=tabs(),index=values.indexOf(tab);setTabs(values.filter(value=>value!==tab));if(activeTab()===tab.id)setActiveTab(values[Math.max(0,index-1)]?.id??"terminals");}
 const [selectionSaving,setSelectionSaving]=createSignal(false);
 const excludedArtifactIds=createMemo(()=>new Set(result()?.importSelection?.excludedArtifacts??[]));
 const excludedPartIds=createMemo(()=>new Set(result()?.importSelection?.excludedParts??[]));
 const inspections=createMemo(()=>new Map(Array.from(result()?.inspections??[],value=>[`${value.artifact.groupId}:${value.artifact.artifactId}#${value.artifact.version}`,value])));
 function included(node:ResolutionNode):boolean|undefined{const selection=result()?.importSelection;if(!selection)return;return node.facet?node.facet.kind==="part"?!excludedPartIds().has(node.facet.key):undefined:inspections().has(coordinates(artifactOf(node)))?!excludedArtifactIds().has(coordinates(artifactOf(node))):undefined;}
 async function changeSelection(node:ResolutionNode,include:boolean,subtree=false,reset=false){const selection=result()?.importSelection;if(!selection||!props.selectionEnabled||selectionSaving()||!props.api.updateDependencyImportSelection)return;const artifacts=new Set(selection.excludedArtifacts),parts=new Set(selection.excludedParts);if(reset){artifacts.clear();parts.clear();}else if(node.facet){if(node.facet.key===":pom")return;include?parts.delete(node.facet.key):parts.add(node.facet.key);}else{const seen=new Set<ResolutionNode>();const visit=(value:ResolutionNode)=>{const a=artifactOf(value);if(seen.has(a))return;seen.add(a);const id=coordinates(a);if(inspections().has(id)){if(include)artifacts.delete(id);else artifacts.add(id);}if(subtree){for(const child of a.dependencies??[])visit(child);if(a.parent)visit(a.parent);for(const child of a.imports??[])visit(child);}};visit(node);}setSelectionSaving(true);props.onSelectionBusy?.(true);try{const job=await props.api.updateDependencyImportSelection(selection.key,selection.expectedPlanRevision,[...artifacts],[...parts]);if(alive){setResult(current=>current?{repositoryName:current.repositoryName,resolution:current.resolution,elapsedMillis:current.elapsedMillis,request:current.request,inspections:current.inspections,importSelection:{key:job.key,expectedPlanRevision:job.importPlanRevision,excludedArtifacts:job.importExcludedArtifacts??artifacts,excludedParts:job.importExcludedParts??parts}}:current);loadedReview=String(job.importPlanRevision??"")+":"+(typeof job.status==="string"?job.status:job.status.name());props.onImportSelectionUpdated?.(job);}}catch(error){reportFailure(error);}finally{if(alive){setSelectionSaving(false);props.onSelectionBusy?.(false);}}}
 const facetInput=createMemo(()=>{const value=result();return value?{resolution:value.resolution,inspections:value.inspections}:undefined;},undefined,{equals:(a,b)=>a?.resolution===b?.resolution&&a?.inspections===b?.inspections});
 const facets=createMemo(()=>analysisFacets(facetInput()));const [licenseFilter,setLicenseFilter]=createSignal(new Set<string>(licenseCategories));
 function openFacet(node:ResolutionNode){const facet=node.facet;if(!facet)return;const id="facet-"+(++analysisCounter);setTabs(tabs=>[...tabs,{id,title:facet.label,customRoots:facet.users,direction:"dependers"}]);setActiveTab(id);}
 function count(view:string){if(view==="errors")return result()?resolutionReasons(result()!.resolution).length:0;if(view==="licenses")return facets().licenses.length;if(view==="parts")return facets().parts.length;const graph=result()?.resolution;if(view==="unresolvedDependencies")return graph?unresolvedOf(graph).length:0;return graph?Array.from((graph as unknown as Record<string,Iterable<unknown>>)[view]??[]).length:0;}
 function roots(tab:AnalysisTab):ResolutionNode[]{if(tab.customRoots)return tab.customRoots;if(tab.view==="licenses")return facets().licenses.filter(node=>licenseFilter().has(category(node.facet!)));if(tab.view==="parts")return facets().parts;if(tab.anchor)return [tab.anchor];const graph=result()!.resolution;if(tab.view==="unresolvedDependencies")return unresolvedOf(graph);if(tab.view==="clashes")return Array.from(graph.clashes).map(clash=>clash.selectedDependency??clash.solution);return Array.from((graph as unknown as Record<string,Iterable<ResolutionNode>>)[tab.view!]??[]);}
 return <BusyMask busy={busy()} label={openingFreshness()?t('Refreshing repository state…'):cancelling()||operation()?.state==='cancelling'?t('Cancelling…'):t("Resolving…")} onCancel={operation()&&!finishedResolution(operation()!.state)?()=>void cancel():undefined} cancelling={cancelling()||operation()?.state==='cancelling'} progress={<Show when={operation()}>{status=><ResolutionProgress scrollLocked={progressScrollLocked()} onScrollLockChange={setProgressScrollLocked} scrollMemory={progressScrollMemory} operation={status()}/>}</Show>}><section class="resolver-view" classList={{"resolver-controls-collapsed":controlsCollapsed(),"embedded-analysis":!!props.analysisOnly}} data-help={props.analysisOnly?"operations#dependency-import":"resolver#inputs"}><SplitPane class="resolver-split" storageKey="resolver-controls" label={t("Resize resolver controls")} initialRatio={29} minimumRatio={22} maximumRatio={55} master={<aside class="resolver-inputs"><div class="resolver-controls-heading"><h1>{t("Maven resolver")}</h1><HelpButton target="resolver#inputs"/><button type="button" ref={hideControlsButton} class="resolver-toggle-controls" aria-label={t("Hide resolver controls")} title={t("Hide resolver controls")} onClick={()=>toggleControls(true)}><PanelLeftClose size={17}/></button></div><Show when={!initial.has("import")} fallback={<div class="resolver-controls"><strong>{t("Dependency analysis")}</strong><For each={terminals()}>{terminal=><CoordinateText text={terminal}/>}</For><button type="button" onClick={()=>props.openTarget("#/imports?job="+encodeURIComponent(initial.get("import")!))}>{t("Dependency import")}</button></div>}><form class="resolver-options" onSubmit={e=>{e.preventDefault();void resolve();}}>
  <div class="resolver-controls"><label>{t("Repository")}<RepositoryChoice api={props.api} label={t("Resolve repository")} value={repository()} names={repositories()} onChange={setRepository} required onFailure={props.onFailure}/></label>
  <label>{t("Walk")}<select aria-label={t("Walk mode")} value={mode()} onChange={e=>setMode(e.currentTarget.value as ResolveOptions["mode"])}><option value="classpath">{t("Classpath")}</option><option value="transitive">{t("Transitive graph")}</option></select></label>
  <Show when={mode()==="classpath"}><label>{t("Scope")}<select aria-label={t("Resolve scope")} value={scope()} onChange={e=>setScope(e.currentTarget.value as ResolveOptions["scope"])}><option>compile</option><option>runtime</option><option>test</option></select></label></Show>
  </div>
  <div class="resolver-freshness" data-help="resolver#inputs"><Clock3 size={15} aria-hidden="true"/><Show when={freshness()} fallback={<span class="freshness-placeholder">{t('State opens on first resolve')}</span>}><span class="freshness-label">{t('Metadata state:')}</span><time class={'state-age '+ageClass()} title={scopeTimes().full}>{ageText()}</time></Show><button type="button" aria-label={t('Refresh repository state')} title={t(terminals().some(value=>value.trim())?'Refresh repository state and resolve again':'Refresh repository state')} disabled={busy()||!repository()} onClick={()=>void refreshRepositoryState()}><RefreshCw size={16}/></button></div>
  <section class="resolver-terminal-section" aria-label={t('Terminal dependencies')}><div class="resolver-terminals-heading"><strong>{t("Terminal dependencies")}</strong><button type="button" aria-label={t("Add terminal dependency")} title={t("Add terminal dependency")} onClick={()=>setTerminals(values=>[...values,""])}><CirclePlus size={18}/></button></div>
  <div class="resolver-terminals"><Index each={terminals()}>{(value,index)=><div class="resolver-terminal"><ArtifactCoordinateInput api={props.api} repository={repository()} value={value()} label={t("Terminal dependency {0}", index+1)} onChange={text=>setTerminals(values=>values.map((v,i)=>i===index?text:v))} onFailure={props.onFailure}/><button type="button" aria-label={t("Remove terminal {0}", index+1)} disabled={terminals().length===1} onClick={()=>setTerminals(values=>values.filter((_,i)=>i!==index))}><X size={14}/></button></div>}</Index></div></section>
  <Show when={mode()==="transitive"}><div class="resolver-flags"><label><input type="checkbox" checked={exclusions()} onChange={e=>setExclusions(e.currentTarget.checked)}/>{t("Respect exclusions")}</label><label><input type="checkbox" checked={parents()} onChange={e=>setParents(e.currentTarget.checked)}/>{t("Include parents")}</label><label><input type="checkbox" checked={imports()} onChange={e=>setImports(e.currentTarget.checked)}/>{t("Include imports")}</label></div></Show>
<button class="primary" type="submit" disabled={busy()||!repository()||!terminals().some(value=>value.trim())}>{busy() ? t("Resolving…") : t("Resolve")}</button></form></Show><Show when={!busy()&&operation()}>{status=><><ResolutionProgress scrollLocked={progressScrollLocked()} onScrollLockChange={setProgressScrollLocked} scrollMemory={progressScrollMemory} operation={status() as ResolutionOperation}/><Show when={!finishedResolution(status().state)||(status().state==='completed'&&resultToken()!==status().token)}><button type="button" onClick={()=>{setBusy(true);void monitor(status().token);}}>{t('Retry')}</button></Show></>}</Show></aside>} detail={<div class="resolver-results"><Show when={result()} fallback={<div class="resolver-empty-row"><Show when={!props.analysisOnly&&controlsCollapsed()}><button type="button" ref={showControlsButton} class="resolver-toggle-controls" aria-label={t("Show resolver controls")} title={t("Show resolver controls")} onClick={()=>toggleControls(false)}><PanelLeftOpen size={17}/></button></Show><p class="muted resolver-empty">{t("Choose a repository and enter terminal dependencies to inspect the dependency graph.")}</p></div>}>{response=><>
 <div class="resolver-summary"><Show when={!props.analysisOnly&&controlsCollapsed()}><button type="button" ref={showControlsButton} class="resolver-toggle-controls" aria-label={t("Show resolver controls")} title={t("Show resolver controls")} onClick={()=>toggleControls(false)}><PanelLeftOpen size={17}/></button></Show><Show when={operation()&&resultToken()!==operation()!.token}><strong>{t("Previous result")}</strong></Show><span>{response().repositoryName} · {String(response().elapsedMillis)} {t(" ms")}</span><span>{count("solutions")} {t(" solutions · ")}{count("clashes")} {t(" clashes · ")}{count("unresolvedDependencies")} {t(" unresolved")}</span></div>
 <Show when={resolutionReasons(response().resolution).length}><section class="resolver-failure" role="status"><button type="button" class="resolver-error-summary" onClick={()=>setActiveTab("errors")}>{t("Incomplete resolution — reachable artifacts remain available")} · {t("Errors")} ({count("errors")})</button></section></Show>
 <Show when={result()?.importSelection}><div class="import-selection-summary" data-help="operations#dependency-import"><button type="button" class="subtle" disabled={!props.selectionEnabled||selectionSaving()} onClick={()=>void changeSelection({} as ResolutionNode,true,false,true)}>{t("Reset selection")}</button><span>{t("{0} of {1} artifacts selected",Array.from(inspections().keys()).filter(id=>!excludedArtifactIds().has(id)).length,inspections().size)}</span><Show when={selectionSaving()}><span>{t("Saving selection…")}</span></Show><Show when={excludedArtifactIds().size}><span class="import-warning">{t("Excluded artifacts can leave dependencies unresolved.")}</span></Show></div></Show>
 <div class="resolution-analysis-tabs" role="tablist" aria-label={t("Resolution analyses")} onKeyDown={event=>{if(event.key!=="ArrowRight"&&event.key!=="ArrowLeft")return;if((event.target as HTMLElement).getAttribute("role")!=="tab")return;event.preventDefault();const values=tabs(),index=values.findIndex(tab=>tab.id===activeTab()),next=values[(index+(event.key==="ArrowRight"?1:values.length-1))%values.length];setActiveTab(next.id);document.getElementById(resolverId+"-tab-"+next.id)?.focus();}}>
  <For each={tabs()}>{tab=><div class="resolution-analysis-tab" classList={{active:activeTab()===tab.id,"has-errors":tab.view==="errors"}} role="presentation"><button id={resolverId+"-tab-"+tab.id} role="tab" aria-selected={activeTab()===tab.id} aria-controls={resolverId+"-panel-"+tab.id} tabindex={activeTab()===tab.id?0:-1} title={tab.anchor?coordinates(tab.anchor):t(tab.title)} onClick={()=>setActiveTab(tab.id)}>{tab.anchor?t("Node")+tab.title.slice(4):t(tab.title)}<Show when={tab.view}><span class="tab-count">{count(tab.view!)}</span></Show></button><Show when={tab.anchor||tab.customRoots}><button class="analysis-tab-close" aria-label={t("Close {0}",tab.anchor?t("Node")+tab.title.slice(4):t(tab.title))} onClick={()=>closeAnalysis(tab)}>×</button></Show></div>}</For>
 </div>
 <For each={tabs()}>{tab=><div class="resolution-analysis-panel" id={resolverId+"-panel-"+tab.id} role="tabpanel" aria-labelledby={resolverId+"-tab-"+tab.id} hidden={activeTab()!==tab.id}>
  <Show when={visitedTabs().has(tab.id)}><Show when={tab.anchor}><div class="resolver-direction">{t("Analysis of ")}<ArtifactCoordinate node={tab.anchor!}/></div></Show>
  <Show when={tab.view==="licenses"}><div class="license-filter-badges" role="group" aria-label={t("License categories")}><For each={licenseCategories}>{value=><button type="button" class={'resolution-option-badge license-'+value} aria-pressed={licenseFilter().has(value)} onClick={()=>setLicenseFilter(old=>{const next=new Set(old);next.has(value)?next.delete(value):next.add(value);return next;})}>{t(licenseCategoryLabel(value))}</button>}</For></div></Show>
  <Show when={tab.view==="errors"}><section class="resolution-errors" aria-label={t("Errors")}><For each={resolutionReasons(response().resolution)}>{reason=><ReasonOutline reason={reason}/>}</For></section></Show>
  <Show when={tab.view!=="errors"}><ResolutionBrowser included={included} selectionDisabled={!props.selectionEnabled||selectionSaving()} toggleIncluded={(node,value)=>void changeSelection(node,value)} excludeSubtree={node=>void changeSelection(node,false,true)} targetTotal={node=>Array.from(inspections().get(coordinates(artifactOf(node)))?.parts??[]).length} targetExisting={node=>inspections().get(coordinates(artifactOf(node)))?.existingParts??0} facetView={tab.view==="licenses"||tab.view==="parts"} columnTitle={tab.view==="licenses"?"License":tab.view==="parts"?"Part identification":undefined} warningOf={node=>facets().warnings.get(coordinates(artifactOf(node)))} facetLinks={node=>facets().byArtifact.get(coordinates(artifactOf(node)))??[]} openFacet={openFacet} filterable={roots(tab).length>1} roots={roots(tab)} defaultDirection={tab.direction} active={activeTab()===tab.id} onDetails={setNodeDetails} initialOptions={tab.options} repository={response().repositoryName} openTarget={props.openTarget} expandRoots={tab.view==="terminals"||!!tab.anchor} clashes={tab.view==="clashes"?Array.from(response().resolution.clashes):undefined} openArtifact={openArtifact} openAnalysis={openAnalysis}/></Show></Show>
 </div>}</For>
 </>}</Show></div>}/></section><Show when={nodeDetails()}>{selection=><ResolutionNodeDialog selection={selection()} repository={result()?.repositoryName??repository()} openTarget={props.openTarget} onClose={()=>setNodeDetails(undefined)}/>}</Show></BusyMask>;
}

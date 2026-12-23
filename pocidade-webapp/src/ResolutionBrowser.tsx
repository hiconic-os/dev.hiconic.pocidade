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
import {RowActions,type RowAction} from './RowActions';
import {FacetLabel} from "./AnalysisFacets";
import {solutionFilter} from './solutionFilter';
import {t} from "./i18n";
import {createStore} from "solid-js/store";
import {createSignal,createMemo,createEffect,For,Show} from "solid-js";
import {ChevronDown,ChevronRight,AlertCircle,Package,ExternalLink,GitBranch,Search,X,Info,FolderMinus,Workflow} from "lucide-solid";
import {resolverRoute} from "./ResolveArtifactLink";
import type {NodeSelection} from "./ResolutionNodeDetails";
import {ArtifactCoordinate} from "./ArtifactCoordinate";
import type {ResolutionNode,ResolutionClash} from "./resolution";
import {artifactOf,coordinates,reasonOf,reasonText,dependersOf,dependencyRelation,uniqueStructuralEdges} from "./resolution";
export type BrowseDirection="dependencies"|"dependers"|"both";
export interface ViewOptions {groups:boolean;scope:boolean;nature:boolean;dependencies:boolean;dependers:boolean;parents:boolean;imports:boolean;dependency:boolean;licenses?:boolean;parts?:boolean;}
interface Row {node:ResolutionNode;key:string;depth:number;cycle:boolean;kind:"artifact"|"dependency"|"merged";via?:ResolutionNode;relation?:string;terminal?:boolean;}
interface Edge {node:ResolutionNode;via?:ResolutionNode;relation?:string;terminal?:boolean;artifact?:boolean;}
const isDependency=(node:ResolutionNode)=>"solution" in node||!!node.depender;
let counter=0;
export function ResolutionBrowser(props:{included?:(node:ResolutionNode)=>boolean|undefined;toggleIncluded?:(node:ResolutionNode,included:boolean)=>void;excludeSubtree?:(node:ResolutionNode)=>void;selectionDisabled?:boolean;targetTotal?:(node:ResolutionNode)=>number;targetExisting?:(node:ResolutionNode)=>number;facetView?:boolean;columnTitle?:string;filterable?:boolean;roots:ResolutionNode[];defaultDirection:BrowseDirection;active?:boolean;initialOptions?:ViewOptions;onSelection?:(value:NodeSelection|undefined)=>void;onDetails?:(value:NodeSelection)=>void;repository:string;openTarget:(route:string)=>void;expandRoots?:boolean;clashes?:ResolutionClash[];warningOf?:(node:ResolutionNode)=>string|undefined;facetLinks?:(node:ResolutionNode)=>ResolutionNode[];openFacet?:(node:ResolutionNode)=>void;openArtifact:(node:ResolutionNode)=>void;openAnalysis:(node:ResolutionNode,direction:"dependencies"|"dependers",options?:ViewOptions)=>void}){
 const [filter,setFilter]=createSignal('');
 const matching=createMemo(()=>solutionFilter(props.filterable?filter():''));
 const matchCount=createMemo(()=>props.roots.filter(node=>matching()(artifactOf(node))).length);
 const id=`resolution-browser-${++counter}`;
 const [viewOptions,setOptions]=createStore<ViewOptions>({groups:false,scope:false,nature:false,dependencies:props.defaultDirection!=="dependers",dependers:props.defaultDirection!=="dependencies",parents:false,imports:false,dependency:false,licenses:false,parts:false,...props.initialOptions});
 const options=()=>viewOptions;
 const showDependency=()=>!props.facetView&&options().dependency;
 const [selected,setSelected]=createSignal<Row>();
 const [expanded,setExpanded]=createSignal(new Set(props.expandRoots?props.roots.map((_,index)=>String(index)):[]));
 const patch=(change:Partial<ViewOptions>)=>{
  const removed=(["dependencies","dependers","parents","imports","licenses","parts"] as const).some(key=>change[key]===false&&viewOptions[key]);
  setOptions(change);
  if(removed){setExpanded(new Set<string>());setSelected(undefined);}
 };

 function incoming(node:ResolutionNode):Edge[]{return dependersOf(node).filter(edge=>!edge.terminal).map(edge=>({...edge,relation:edge.relation==="dependency"?"depender":edge.relation+" depender"}));}
 function rowChildren(row:Row):Edge[]{
  if(row.terminal||row.node.facet)return [];
  const artifact=artifactOf(row.node),value=options(),edges:Edge[]=[];
  for(const node of artifact.dependencies??[]){const relation=dependencyRelation(node);if(relation==="parent"?value.parents:relation==="import"?value.imports:value.dependencies)edges.push({node,via:node,relation});}
  if(value.parents&&artifact.parent)edges.push({node:artifact.parent,via:artifact.parent,relation:"parent"});
  if(value.imports)for(const node of artifact.imports??[])edges.push({node,via:node,relation:"import"});
  if(value.dependers&&!(row.depth===0&&isDependency(row.node)&&!row.node.depender))edges.push(...incoming(row.node));
  for(const node of props.facetLinks?.(artifact)??[])if(node.facet?.kind==='license'?value.licenses:value.parts)edges.push({node,relation:node.facet?.kind});
  return uniqueStructuralEdges(edges);
 }
 const nodeIds=new WeakMap<ResolutionNode,number>();let nextNodeId=0;
 function edgeKey(edge:Edge){let value=nodeIds.get(edge.node);if(value===undefined){value=++nextNodeId;nodeIds.set(edge.node,value);}return `${edge.relation??"node"}:${value}`;}
 const rowCache=new Map<string,Row>();
 const rows=createMemo(()=>{
  const output:Row[]=[];
  function visit(edge:Edge,key:string,depth:number,ancestors:Set<ResolutionNode>){
   const {node,via,relation,terminal}=edge;
   const kind="merged";
   const artifact=artifactOf(node),cycle=!terminal&&ancestors.has(artifact);
   const source=via??(isDependency(node)?node:undefined),previous=rowCache.get(key);
   const row:Row=previous&&previous.node===node&&previous.via===source&&previous.relation===relation&&previous.terminal===terminal&&previous.depth===depth&&previous.cycle===cycle?previous:{node,via:source,relation,terminal,key,depth,cycle,kind};rowCache.set(key,row);output.push(row);
   if(cycle||terminal||!expanded().has(key))return;
   const path=new Set(ancestors);path.add(artifact);
   const occurrences=new Map<string,number>();
   rowChildren(row).forEach(child=>{const identity=edgeKey(child),occurrence=occurrences.get(identity)??0;occurrences.set(identity,occurrence+1);visit(child,`${key}.${identity}:${occurrence}`,depth+1,path);});
  }
  props.roots.forEach((node,index)=>{if(matching()(artifactOf(node)))visit({node},String(index),0,new Set());});const visible=new Set(output.map(row=>row.key));for(const key of rowCache.keys())if(!visible.has(key))rowCache.delete(key);return output;
 });
 const toggle=(key:string)=>setExpanded(values=>{const next=new Set(values);next.has(key)?next.delete(key):next.add(key);return next;});
 const displayed=(row:Row)=>artifactOf(row.node);
 const terminalArtifacts=new WeakMap<ResolutionNode,boolean>();
 function terminalArtifact(row:Row){
  if(row.node.facet)return false;
  if(isDependency(row.node)&&!row.node.depender)return true;
  const artifact=artifactOf(row.node);let terminal=terminalArtifacts.get(artifact);
  if(terminal===undefined){terminal=Array.from(artifact.dependers??[]).some(dependency=>!dependency.depender);terminalArtifacts.set(artifact,terminal);}
  return terminal;
 }
 const selectedClash=()=>selected()?props.clashes?.[Number(selected()!.key.split(".")[0])]:undefined;
 createEffect(()=>{if(props.active!==false){const row=selected();props.onSelection?.(row?{node:row.node,via:row.via,relation:row.relation,clash:selectedClash()}:undefined);}});
 const ambiguousArtifactIds=createMemo(()=>{
  const groups=new Map<string,Set<string|null>>();
  for(const row of rows()){const artifact=artifactOf(row.node),key=artifact.artifactId??"";if(!groups.has(key))groups.set(key,new Set());groups.get(key)!.add(artifact.groupId);}
  return new Set([...groups].filter(([,values])=>values.size>1).map(([key])=>key));
 });
 const groupDelta=(row:Row)=>!!row.via&&row.via.groupId!==artifactOf(row.node).groupId;
 const showArtifactGroup=(row:Row)=>options().groups||groupDelta(row)||ambiguousArtifactIds().has(artifactOf(row.node).artifactId??"");
 const sameIdentity=(row:Row)=>!!row.via&&row.via.groupId===artifactOf(row.node).groupId&&row.via.artifactId===artifactOf(row.node).artifactId;
 const reverse=(row:Row)=>!!row.relation?.includes("depender");
 const hasSolution=(row:Row)=>!!row.node.solution||!!row.node.dependencies;
 function showDetails(row:Row){setSelected(row);props.onDetails?.({node:row.node,via:row.via,relation:row.relation,clash:props.clashes?.[Number(row.key.split(".")[0])]});}
 function actions(row:Row):RowAction[]{
  const artifact=artifactOf(row.node),identity=coordinates(artifact);
  if(row.node.facet)return [{id:'users',label:t('Open artifact users tab'),ariaLabel:t('Open users tab for {0}',row.node.facet.label),icon:GitBranch,run:()=>props.openFacet?.(row.node)}];
  const items:RowAction[]=[{id:'browse',label:t('Browse artifact and parts'),ariaLabel:t('Browse artifact {0}',identity),icon:ExternalLink,disabled:!artifact.version||!hasSolution(row),run:()=>props.openArtifact(row.node)},
   {id:'analysis',label:t('Open node tab'),ariaLabel:t('Open node tab for {0}',identity),icon:GitBranch,run:()=>props.openAnalysis(artifact,options().dependers&&!options().dependencies?'dependers':'dependencies',{...options()})}];
  if(artifact.version&&hasSolution(row)){const href=resolverRoute(artifact.groupId!,artifact.artifactId!,artifact.version,props.repository);items.push({id:'resolve',label:t('Resolve'),ariaLabel:t('Resolve {0}',identity),icon:Workflow,href,run:()=>props.openTarget(href)});}
  if(props.onDetails)items.push({id:'details',label:t('Selected node details'),ariaLabel:t('Show details for {0}',identity),icon:Info,run:()=>showDetails(row)});
  if(props.included?.(row.node)!==undefined)items.push({id:'exclude',label:t('Exclude subtree'),ariaLabel:t('Exclude subtree {0}',identity),icon:FolderMinus,disabled:props.selectionDisabled,run:()=>props.excludeSubtree?.(row.node)});
  return items;
 }

 return <div class="resolution-browser">
  <Show when={!props.facetView}><div class="resolution-flags" aria-label={t("Resolution options")}>
   <fieldset data-help="resolver#graph"><legend>{t("Graph Options")}</legend><For each={[["dependencies","Dependencies"],["dependers","Dependers"],["parents","Parents"],["imports","Imports"]] as const}>{([key,label])=><button type="button" class="resolution-option-badge" aria-pressed={options()[key]} onClick={()=>patch({[key]:!options()[key]})}>{t(label)}</button>}</For><Show when={props.facetLinks}><For each={[["licenses","Licenses"],["parts","Parts"]] as const}>{([key,label])=><button type="button" class="resolution-option-badge" aria-pressed={!!options()[key]} onClick={()=>patch({[key]:!options()[key]})}>{t(label)}</button>}</For></Show></fieldset>
   <fieldset data-help="resolver#display"><legend>{t("Display Options")}</legend><For each={[["dependency","Dependency"],["groups","groupId"],["scope","Scope"],["nature","Type"]] as const}>{([key,label])=><button type="button" class="resolution-option-badge" aria-pressed={options()[key]} onClick={()=>patch({[key]:!options()[key]})}>{t(label)}</button>}</For></fieldset>
  </div>
  </Show><Show when={props.filterable}><div class="resolution-solution-filter" data-help="resolver#filter"><Search size={16} aria-hidden="true"/><input aria-label={t("Filter entries")} placeholder={t("Filter entries: text, GCA, group:artifact#version")} value={filter()} onInput={e=>{setFilter(e.currentTarget.value);setSelected(undefined);}} onKeyDown={e=>{if(e.key==="Escape"){e.preventDefault();setFilter('');}}}/><span class="muted" aria-live="polite">{matchCount()} / {props.roots.length}</span><button type="button" aria-label={t("Clear entry filter")} disabled={!filter()} onClick={()=>setFilter('')}><X size={15}/></button></div></Show>
  <div class="resolution-tree-scroll"><div role="tree" aria-label={t("Dependency resolution")} id={id} class="resolution-columns" classList={{"with-dependency":showDependency()}}>
   <div class="resolution-column-head" aria-hidden="true"><span>{t(props.columnTitle??"Artifact (solution)")}</span><Show when={showDependency()}><span>{t("Dependency")}</span></Show><span>{t("Actions")}</span></div>
   <For each={rows()}>{row=><div role="treeitem" aria-level={row.depth+1} aria-selected={selected()?.key===row.key} aria-expanded={!row.cycle&&rowChildren(row).length?expanded().has(row.key):undefined} tabindex="0" class="resolution-row" classList={{selected:selected()?.key===row.key,failed:!!reasonOf(row.node),excluded:props.included?.(row.node)===false}} onClick={()=>setSelected(row)} onKeyDown={e=>{if(e.target!==e.currentTarget)return;if(e.key==="Enter"||e.key===" "){e.preventDefault();setSelected(row);}if(e.key==="ArrowRight"&&!expanded().has(row.key)){e.preventDefault();toggle(row.key);}if(e.key==="ArrowLeft"&&expanded().has(row.key)){e.preventDefault();toggle(row.key);}}}>
    <span class="resolution-artifact-cell" style={`padding-left:${8+row.depth*18}px`}>
     <Show when={props.included?.(row.node)!==undefined}><input class="import-inclusion" type="checkbox" aria-label={t("Include {0}",row.node.facet?.label??coordinates(artifactOf(row.node)))} checked={props.included?.(row.node)} disabled={props.selectionDisabled||row.node.facet?.key===":pom"} onClick={e=>e.stopPropagation()} onChange={e=>props.toggleIncluded?.(row.node,e.currentTarget.checked)}/></Show>
     <button class="tree-toggle" aria-label={t("Toggle {0}", coordinates(row.node))} disabled={row.cycle||!rowChildren(row).length} onClick={e=>{e.stopPropagation();toggle(row.key);}}>{expanded().has(row.key)?<ChevronDown size={14}/>:<ChevronRight size={14}/>}</button>
     <Show when={!row.node.facet}><Show when={reasonOf(row.node)&&props.onDetails} fallback={reasonOf(row.node)||props.warningOf?.(artifactOf(row.node))?<AlertCircle size={15}><title>{reasonText(reasonOf(row.node))||props.warningOf?.(artifactOf(row.node))}</title></AlertCircle>:<Package size={15}/>}><button type="button" class="resolution-reason-button" aria-label={t("Show details for {0}",coordinates(artifactOf(row.node)))} title={reasonText(reasonOf(row.node))} onClick={event=>{event.stopPropagation();showDetails(row);}}><AlertCircle size={15}/></button></Show></Show>
     <Show when={terminalArtifact(row)}><span class="badge" title={t("Terminal dependencies")}>{t("terminal")}</span></Show>
     <Show when={row.node.facet} fallback={<ArtifactCoordinate node={displayed(row)} showGroup={showArtifactGroup(row)}/>}>{facet=><FacetLabel facet={facet()}/>}</Show>
     <Show when={!row.node.facet&&(props.targetExisting?.(row.node)??0)>0}><span class="badge target-existing" title={t("Files already present in target at preparation")}>{t("{0}/{1} present",props.targetExisting?.(row.node)??0,props.targetTotal?.(row.node)??0)}</span></Show>
     <Show when={!row.node.facet&&!hasSolution(row)}><span class="badge">{t("unresolved")}</span></Show>
     <Show when={row.relation&&row.relation!=="dependency"&&row.relation!=="depender"}><span class="badge relationship-badge">{t(row.relation!)}</span></Show>
     <Show when={!options().dependency&&options().scope&&(row.via??row.node).scope!==(row.relation??"").replace(" depender","")&&(row.via??row.node).scope}><span class="badge">{(row.via??row.node).scope}</span></Show>
     <Show when={options().nature&&artifactOf(row.node).origin?.packaging}><span class="badge">{artifactOf(row.node).origin?.packaging}</span></Show>
     <Show when={row.cycle}><span class="badge">{t("cycle")}</span></Show>
    </span>
    <Show when={showDependency()}><span class="resolution-dependency-cell"><Show when={row.via} fallback={<span class="muted">—</span>}>
     <span class="dependency-direction" role="img" aria-label={reverse(row) ? t("Depender requires this artifact") : t("Dependency resolves to this artifact")} title={reverse(row) ? t("The depender on the left declares this dependency") : t("This dependency resolves to the artifact on the left")}>{reverse(row)?"→":"←"}</span>
     <Show when={sameIdentity(row)} fallback={<ArtifactCoordinate node={row.via!} showGroup={groupDelta(row)} dependency/>}><span class="coordinate coordinate-dependency dependency-version" title={coordinates(row.via!)}><span class="coordinate-version">{row.via!.version??"—"}</span></span></Show>
     <Show when={options().scope&&(row.via??row.node).scope!==(row.relation??"").replace(" depender","")&&(row.via??row.node).scope}><span class="badge">{(row.via??row.node).scope}</span></Show>
    </Show></span></Show>
    <span class="resolution-row-actions"><RowActions label={row.node.facet?.label??coordinates(artifactOf(row.node))} items={actions(row)} primary="browse" iconOnly/></span>
   </div>}</For><Show when={!rows().length}><p class="muted">{t("No entries in this view.")}</p></Show></div></div>
 </div>;
}

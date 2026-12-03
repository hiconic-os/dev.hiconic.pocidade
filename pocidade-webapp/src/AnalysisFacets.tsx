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
import {Show} from 'solid-js';
import {CircleHelp,Scale,ShieldCheck,ShieldAlert,Archive,FileText} from 'lucide-solid';
import {t} from './i18n';
import {coordinates,artifactOf,type ResolutionNode,type ResolveResult,type AnalysisFacet,type LicenseCategory} from './resolution';
export const licenseCategories=['missing','unknown','permissive','copyleft','restricted','proprietary'] as const;
export const licenseCategoryLabel=(category:LicenseCategory)=>({missing:'No license declared',unknown:'Unclassified',permissive:'Permissive',copyleft:'Copyleft',restricted:'Restricted use',proprietary:'Proprietary'})[category];
export function category(facet:AnalysisFacet):LicenseCategory{const value=facet.license?.category;return typeof value==='string'?value:value?.name()??'unknown';}
export function analysisFacets(result:Pick<ResolveResult,"resolution"|"inspections">|undefined){
 const nodes=new Map<string,ResolutionNode>(),seen=new Set<ResolutionNode>();
 function visit(value:ResolutionNode){const node=artifactOf(value);if(seen.has(node))return;seen.add(node);nodes.set(coordinates(node),node);for(const child of node.dependencies??[])visit(child);if(node.parent)visit(node.parent);for(const child of node.imports??[])visit(child);}
 for(const node of result?.resolution?.solutions??[])visit(node);for(const node of result?.resolution?.terminals??[])visit(node);
 const licenses=new Map<string,ResolutionNode>(),parts=new Map<string,ResolutionNode>(),byArtifact=new Map<string,ResolutionNode[]>(),warnings=new Map<string,string>();
 for(const inspection of result?.inspections??[]){const id=inspection.artifact,text=`${id.groupId}:${id.artifactId}#${id.version}`;let artifact=nodes.get(text);if(!artifact){artifact={groupId:id.groupId,artifactId:id.artifactId,version:id.version,dependencies:[]};nodes.set(text,artifact);}const links:ResolutionNode[]=[];if(inspection.warning)warnings.set(text,inspection.warning);
  function link(kind:'license'|'part',key:string,label:string,details:Partial<AnalysisFacet>){const map=kind==='license'?licenses:parts;let node=map.get(key);if(!node){node={groupId:null,artifactId:label,facet:{kind,key,label,users:[],...details}};map.set(key,node);}if(!node.facet!.users.includes(artifact!))node.facet!.users.push(artifact!);if(details.part?.presentInTarget)node.facet!.existingCount=(node.facet!.existingCount??0)+1;links.push(node);}
  for(const license of inspection.licenses??[])link('license',license.key,license.identifier||license.name||license.url||t('No license declared'),{license});
  for(const part of inspection.parts??[]){const key=part.conventional?`${part.classifier??''}:${part.type??''}`:'file:'+part.fileName;link('part',key,part.conventional?`${part.classifier??''}:${part.type??''}`:part.fileName,{part});}
  byArtifact.set(text,links);
 }
 return {licenses:[...licenses.values()],parts:[...parts.values()],byArtifact,warnings};
}
export function FacetLabel(props:{facet:AnalysisFacet}){const value=()=>category(props.facet);return <span class={'analysis-facet facet-'+props.facet.kind+(props.facet.kind==='license'?' license-'+value():'')} title={props.facet.kind==='license'?[props.facet.license?.name,props.facet.license?.url,props.facet.license?.declaredBy].filter(Boolean).join(' · '):t('Planned import part; availability and transfer are recorded separately.')}>
 <Show when={props.facet.kind==='license'} fallback={<><Show when={props.facet.part?.type==='jar'||props.facet.part?.type==='zip'} fallback={<FileText size={15}/>}><Archive size={15}/></Show><span classList={{'literal-name':!props.facet.part?.conventional}}>{props.facet.label}</span></>}>
  <Show when={value()==='permissive'} fallback={<Show when={value()==='copyleft'} fallback={<Show when={value()==='restricted'||value()==='proprietary'} fallback={<CircleHelp size={15}/>}><ShieldAlert size={15}/></Show>}><Scale size={15}/></Show>}><ShieldCheck size={15}/></Show><span>{props.facet.label}</span><Show when={props.facet.label!==t(licenseCategoryLabel(value()))}><small>{t(licenseCategoryLabel(value()))}</small></Show>
 </Show><span class="badge">{props.facet.users.length}</span><Show when={props.facet.existingCount}><small class="target-existing">{t("{0} present",props.facet.existingCount!)}</small></Show></span>;}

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
import {reasonMessage} from "./reasonPresentation";
/** Structural view of the genuine modeled mc graph. Objects and their shared references are retained. */
export interface ResolutionReason {text?:string|null;reasons?:Iterable<ResolutionReason>;TypeSignature?:()=>string;Stringify?:()=>string;}
export interface ResolutionNode {
 facet?:AnalysisFacet;
 groupId:string|null;artifactId:string|null;version?:string|null;scope?:string|null;optional?:boolean;
 depender?:ResolutionNode|null;declarator?:ResolutionNode|null;dependers?:Iterable<ResolutionNode>;parentDependers?:Iterable<ResolutionNode>;importers?:Iterable<ResolutionNode>;
 solution?:ResolutionNode|null;dependencies?:Iterable<ResolutionNode>;parent?:ResolutionNode|null;imports?:Iterable<ResolutionNode>;
 failure?:ResolutionReason|null;origin?:{invalid?:boolean;whyInvalid?:ResolutionReason|null;packaging?:string|null};
}
export interface ResolutionClash {solution:ResolutionNode;selectedDependency:ResolutionNode;involvedDependencies:Iterable<ResolutionNode>;replacedSolutions?:Map<ResolutionNode,ResolutionNode>;}
export interface ResolutionGraph {
 terminals:Iterable<ResolutionNode>;solutions:Iterable<ResolutionNode>;clashes:Iterable<ResolutionClash>;
 unresolvedDependencies:Iterable<ResolutionNode>;incompleteArtifacts:Iterable<ResolutionNode>;filteredDependencies:Iterable<ResolutionNode>;
 failure?:ResolutionReason|null;
}
export interface ResolveOptions {resolutionScope?:string;repository:string;terminals:string[];mode:"classpath"|"transitive";scope:"compile"|"runtime"|"test";respectExclusions:boolean;includeParents:boolean;includeImports:boolean;}
export type LicenseCategory='missing'|'unknown'|'permissive'|'copyleft'|'restricted'|'proprietary';
export interface LicenseObservation {key:string;name?:string;url?:string;identifier?:string;declaredBy?:string;category:LicenseCategory|{name:()=>LicenseCategory};}
export interface PartObservation {selected?:boolean;presentInTarget?:boolean;classifier?:string;type?:string;fileName:string;conventional:boolean;status:string;}
export interface ArtifactInspection {selected?:boolean;existingParts?:number;artifact:{groupId:string;artifactId:string;version:string};licenses:Iterable<LicenseObservation>;parts:Iterable<PartObservation>;descriptorOnly?:boolean;warning?:string;}
export interface AnalysisFacet {existingCount?:number;kind:'license'|'part';key:string;label:string;users:ResolutionNode[];license?:LicenseObservation;part?:PartObservation;}
export interface ImportSelection {key:string;expectedPlanRevision:string;excludedArtifacts:Iterable<string>;excludedParts:Iterable<string>; }
export interface ResolveResult {importSelection?:ImportSelection;inspections?:Iterable<ArtifactInspection>;repositoryName:string;resolution:ResolutionGraph;elapsedMillis:bigint;request?:ResolveOptions;}
export function artifactOf(node:ResolutionNode){return node.solution??node;}
export function coordinates(node:ResolutionNode){return `${node.groupId??"?"}:${node.artifactId??"?"}${node.version?"#"+node.version:""}`;}
export function reasonOf(node:ResolutionNode){return node.failure??node.solution?.failure??node.origin?.whyInvalid??node.solution?.origin?.whyInvalid;}
/** MC can retain failed terminal dependencies outside its unresolved-dependency set. */
export function unresolvedOf(graph:ResolutionGraph):ResolutionNode[]{
 return [...new Set([...(graph.unresolvedDependencies??[]),...Array.from(graph.terminals??[]).filter(node=>!node.solution&&!node.dependencies&&!!reasonOf(node))])];
}
/** Surface genuine node causes even when the graph does not carry an aggregate failure. */
export function resolutionReasons(graph:ResolutionGraph):ResolutionReason[]{
 if(graph.failure)return [graph.failure];
 return [...new Set([...(graph.terminals??[]),...(graph.solutions??[]),...(graph.unresolvedDependencies??[]),...(graph.incompleteArtifacts??[])].map(reasonOf).filter((value):value is ResolutionReason=>!!value))];
}
export function reasonText(reason:ResolutionReason|undefined|null){if(!reason)return "";return reasonMessage(reason);}
export function childrenOf(node:ResolutionNode){const artifact=artifactOf(node);return [...(artifact.dependencies??[]),...(artifact.parent?[artifact.parent]:[]),...(artifact.imports??[])];}

export interface ResolutionEdge {node:ResolutionNode;via?:ResolutionNode;relation?:string;terminal?:boolean;}
/** Reverse relationships belong to the finished graph, not a second resolver request. */
export function dependersOf(node:ResolutionNode):ResolutionEdge[]{
 const artifact=artifactOf(node),result:ResolutionEdge[]=[];
 const append=(dependencies:Iterable<ResolutionNode>,relation:string)=>{
  for(const dependency of dependencies)result.push({node:dependency.depender??dependency,via:dependency,relation:relation==="dependency"?dependencyRelation(dependency):relation,terminal:!dependency.depender});
 };
 append(artifact.dependers??[],"dependency");append(artifact.parentDependers??[],"parent");append(artifact.importers??[],"import");
 if(!node.solution&&!node.dependencies&&node.depender)result.push({node:node.depender,via:node,relation:"dependency"});
 return result;
}

/** MC exposes structural links both in the walked dependencies and in dedicated associations. */
export function dependencyRelation(node:ResolutionNode){return ["parent","import","relocation"].includes(node.scope??"")?node.scope!:"dependency";}
export function uniqueStructuralEdges<T extends ResolutionEdge>(edges:T[]):T[]{
 const result:T[]=[],seen=new Map<string,number[]>();
 for(const edge of edges){
  const relation=edge.relation??"dependency",kind=relation.replace(" depender","");
  if(!["parent","import","relocation"].includes(kind)||!edge.via||reasonOf(edge.via)){result.push(edge);continue;}
  const via=edge.via;
  const key=JSON.stringify([relation,coordinates(artifactOf(edge.node)),coordinates(via),via.depender?coordinates(via.depender):null,via.optional??false,!!edge.terminal]);
  const candidates=seen.get(key)??[],declarator=via.declarator?coordinates(via.declarator):undefined;
  const duplicate=candidates.find(index=>{const previous=result[index].via?.declarator;return !previous||!declarator||coordinates(previous)===declarator;});
  if(duplicate!==undefined){
   // The walked structural link has no declarator; the dedicated association retains it.
   if(!result[duplicate].via?.declarator&&declarator)result[duplicate]=edge;
  }else{candidates.push(result.length);seen.set(key,candidates);result.push(edge);}
 }
 return result;
}

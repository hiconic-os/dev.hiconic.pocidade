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
import {ApiFailure,type RepositoryClient,type SelectionRuleDraft} from "../src/api";
export function rulesFixture(){let next=2;const rows:any[]=[{ruleId:"groups-id",scopeKey:"global",repositoryName:null,key:"groups",name:"Shared groups",description:"Reusable group selection",revision:1n},{ruleId:"views-id",scopeKey:"global",repositoryName:null,key:"view-candidates",name:"View candidates",description:"Candidate artifact names",revision:1n}];const documents=new Map<string,any>([["groups-id",{source:'groupId matches "foo.**"',refs:[]}],["views-id",{source:'artifactId matches "*-view" or artifactId matches "*-release"',refs:[]}]]);
 function refs(draft:SelectionRuleDraft){const found:any[]=[];for(const m of draft.source.matchAll(/@([A-Za-z0-9_.\/-]+)/g)){const name=m[1],slash=name.indexOf('/'),key=slash<0?name:name.slice(slash+1),qualifier=slash<0?null:name.slice(0,slash);const matches=rows.filter(r=>r.key===key&&(!r.repositoryName||r.repositoryName===draft.repositoryName)&&(!qualifier||qualifier==="global"&&!r.repositoryName||qualifier==="repo"&&r.repositoryName===draft.repositoryName));if(matches.length!==1)throw new ApiFailure("request","Unknown or ambiguous reference",{text:"Unknown or ambiguous reference",line:1,column:m.index!+1});found.push({token:m[0],id:matches[0].ruleId});}return found;}
 function validate(draft:SelectionRuleDraft){if(draft.artifactFilter&&/\b(latest|requiredByViews)\s*\(/.test(draft.source))throw new ApiFailure("request","InvalidSelectionRule",{text:"Only coordinate rules are allowed",line:1,column:1});if(draft.source.includes("broken"))throw new ApiFailure("request","InvalidSelectionRule",{text:"Expected expression",line:2,column:1});return refs(draft);}
 function detail(id:string){const rule=rows.find(r=>r.ruleId===id)!;const doc=documents.get(id)!;let source=doc.source;for(const ref of doc.refs){const target=rows.find(r=>r.ruleId===ref.id)!;source=source.replace(ref.token,"@"+(target.repositoryName?"repo/":"global/")+target.key);}return {rule:{...rule},source,expression:{fixtureSource:source},references:doc.refs.map((r:any)=>({...rows.find(row=>row.ruleId===r.id)})),usedBy:rows.filter(r=>documents.get(r.ruleId)?.refs.some((ref:any)=>ref.id===id)).map(r=>({...r}))};}
 const api:Pick<Required<RepositoryClient>,"selectionRules"|"selectionRule"|"saveSelectionRule"|"deleteSelectionRule"|"validateSelectionRule"|"previewSelectionRule">={
 async selectionRules(options,offset=0){const matches=rows.filter(r=>options.allScopes||(!r.repositoryName?options.includeGlobal!==false:r.repositoryName===options.repository)).filter(r=>!options.query||(r.key+" "+r.name).includes(options.query));return {items:matches.slice(offset,offset+50).map(r=>({...r})),hasMore:matches.length>offset+50};},
 async selectionRule(id){return detail(id);},
 async validateSelectionRule(draft){validate(draft);return {expression:{fixtureSource:draft.source},source:draft.source,references:[]};},
 async saveSelectionRule(draft){const bindings=validate(draft);let row=rows.find(r=>r.ruleId===draft.ruleId);if(row&&row.revision!==draft.expectedRevision)throw new Error("Rule changed");if(!row){row={ruleId:"new-"+(++next),revision:0n};rows.push(row);}Object.assign(row,{key:draft.key,name:draft.name,description:draft.description,repositoryName:draft.repositoryName||null,scopeKey:draft.repositoryName?"repo/"+draft.repositoryName:"global",revision:row.revision+1n});documents.set(row.ruleId,{source:draft.source,refs:bindings});(window as any).savedSelectionRule={...row,source:draft.source};return detail(row.ruleId);},
 async deleteSelectionRule(id){if(rows.some(r=>documents.get(r.ruleId)?.refs.some((ref:any)=>ref.id===id)))throw new Error("SelectionRuleInUse");rows.splice(rows.findIndex(r=>r.ruleId===id),1);documents.delete(id);return true;},
 async previewSelectionRule(repository,source,offset=0,expression){(window as any).rulePreviewRequest={repository,source,expression};return {inventoryCount:3,selectedCount:1,hasMore:false,items:offset?[]:[{groupId:"dev.hiconic.demo",artifactId:"artifact-000",version:"2.0"}]};}
 };return api;
}

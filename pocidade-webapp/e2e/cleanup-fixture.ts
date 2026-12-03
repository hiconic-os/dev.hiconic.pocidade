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
import type {RepositoryClient,CleanupDraft} from "../src/api";
export function cleanupFixture(){
 const policies:any[]=[{name:"development-retention",revision:1n,targetRepositoryName:"demo-releases",groupIdPattern:"dev\\.hiconic\\..*",artifactIdPattern:"",versionRange:"",minimumAgeDays:7,latestStrategy:"minor",protectReleaseMarkers:true,protectRelatedViews:true,relatedViewQuality:"any",selectedViewRepositories:new Set<string>(),additionalViewRoots:[]}];
 if(location.search.includes("scheduledCleanup=1"))policies.push({...policies[0],name:"keep-latest",targetRepositoryName:"test-repo"});
 const records=new Map<string,any>();let counter=0;
 function run(name:string,key?:string){const p={key:key??"preview-"+(++counter),policyName:name,targetRepositoryName:"demo-releases",createdAt:new Date("2026-11-22T11:20:00Z"),complete:false,candidateCount:40,protectedCount:40,undeterminedCount:40,referencedBytes:4000000n,policySnapshot:"name: "+name+"\nlatestStrategy: minor",sources:[{label:"production-release",repositoryName:"production-release",baseRepositoryName:"demo-releases",fingerprint:"reference-fingerprint",viewArtifacts:["dev.hiconic.views:production#1.0"]}],failures:[{text:"Required protection source could not be evaluated",source:"historical-release",reasons:[{text:"Repository view definition is missing"}]}]};records.set(p.key,p);return p;}
 run("development-retention","fixture-preview");
 const methods:Pick<Required<RepositoryClient>,"cleanupPolicies"|"saveCleanupPolicy"|"deleteCleanupPolicy"|"previewCleanup"|"cleanupPreview"|"cleanupHistory"|"cleanupEntries">={
  async cleanupPolicies(offset=0){if(location.search.includes("policyLoadError=1")&&!(window as any).allowCleanupPolicies)throw new Error("Unavailable policy service");return {items:policies.slice(offset,offset+100),hasMore:false};},
  async saveCleanupPolicy(draft:CleanupDraft,create:boolean){const previous=policies.find(p=>p.name===draft.name);if(create&&previous)throw new Error("Policy exists");const p={...draft,revision:(previous?.revision??0n)+1n,selectedViewRepositories:new Set(draft.selectedViewRepositories),additionalViewRoots:draft.additionalViewRoots.map(r=>({...r,repositoryMappings:new Map(Object.entries(r.repositoryMappings))}))};const index=policies.indexOf(previous);if(index>=0)policies[index]=p;else policies.push(p);(window as any).savedCleanupPolicy=p;return p;},
  async deleteCleanupPolicy(name){const index=policies.findIndex(p=>p.name===name);if(index>=0)policies.splice(index,1);return true;},
  async previewCleanup(name){return run(name);},
  async cleanupPreview(key){return records.get(key);},
  async cleanupHistory(name,offset=0){return {items:Array.from(records.values()).filter(p=>!name||p.policyName===name).slice(offset,offset+50),hasMore:false};},
  async cleanupEntries(key,offset,decision,query,order,descending){((window as any).cleanupEntryRequests??=[]).push({key,offset,decision,query,order,descending});const rows=Array.from({length:120},(_,i)=>({groupId:"dev.hiconic.demo",artifactId:`library-${String(i).padStart(3,"0")}`,version:"1.0.0",decision:["protectedVersion","candidate","undetermined"][i%3],referencedBytes:20000n, newestUpload:new Date("2026-10-01T08:00:00Z"),reasons:i%3===0?[{text:"Protected by repository view production-release",root:"production-release",baseRepository:"demo-releases",viewArtifact:"dev.hiconic.views:production#1.0",referenceKind:"lock",path:["dev.hiconic.views:production#1.0"]}]:[]})).filter(r=>(!decision||r.decision===decision)&&(!query||`${r.groupId}:${r.artifactId}#${r.version}`.includes(query)));if(descending)rows.reverse();return {items:rows.slice(offset,offset+50),hasMore:rows.length>offset+50};}
 };
 return methods;
}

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
// Initialize the model runtime before loading generated model packages.
import "@dev.hiconic/gm_gm-core-api";
import {RepositoryOperationSchedule,RepositoryOperationKind,ScheduleFrequency,Repository as RoutingRepository,NativeNature,ProxyNature,RuleArtifactFilter} from "@dev.hiconic/pocidade_pocidade-data-model";
import {copySchedule} from "../src/OperationScheduleDialog";
import {cleanupFixture} from "./cleanup-fixture";
import type {ResolutionNode} from "../src/resolution";
import "@dev.hiconic/gm_gm-core-api";
import {accessPoliciesFixture} from "./access-policies-fixture";
import {rulesFixture} from "./rules-fixture";
import { render } from "solid-js/web";
import { ProxyRepository, NativeRepository, PackageFormat, ViewRepository, ViewNature, type Repository } from "@dev.hiconic/pocidade_pocidade-data-model";
import { ApiFailure, type RepositoryClient } from "../src/api";
import "../src/styles.css";
const { App } = await import("../src/App");
const items: Repository[] = [];
if(location.search.includes('picker=1'))for(const name of ['demo-releases',...Array.from({length:120},(_,i)=>'release-'+String(i).padStart(3,'0'))]){const repo=NativeRepository.create();repo.name=name;repo.description='Repository '+name;repo.format=PackageFormat.maven;items.push(repo);}
if(location.search.includes("imports=1")){for(const name of ["source","target"]){const r=NativeRepository.create();r.name=name;r.format=PackageFormat.maven;items.push(r);}}
if(location.search.includes("cleanup=1")){const repo=NativeRepository.create();repo.name="demo-releases";repo.format=PackageFormat.maven;items.push(repo);}
if(location.search.includes("rules=1")){for(const name of ["test-repo","other-repo"]){const r=NativeRepository.create();r.name=name;r.format=PackageFormat.maven;items.push(r);}}
if(location.search.includes('routing=1')){for(const [name,kind] of [['native-store','native'],['vendor','filtered'],['central','open']]){const repository=RoutingRepository.create();repository.name=name;repository.format=PackageFormat.maven;const nature=kind==='native'?NativeNature.create():ProxyNature.create();if(ProxyNature.isInstance(nature)){nature.upstreamUrl='https://example.invalid/';if(kind==='filtered'){const filter=RuleArtifactFilter.create();filter.source='groupId is "vendor"';nature.artifactFilter=filter;}}repository.nature=nature;items.push(repository);}}
if(location.search.includes('delegateChoices=1'))for(const name of ['central',...Array.from({length:8},(_,i)=>'delegate-'+i)]){const r=RoutingRepository.create();r.nature=name==='central'?ProxyNature.create():NativeNature.create();r.name=name;r.format=PackageFormat.maven;items.push(r);}
const sampleGroups = Array.from({length:location.search.includes("wideCompletion=1")?150:60}, (_,i) => ({groupId:"dev.hiconic.demo",artifactId:`artifact-${String(i).padStart(3,"0")}`,versions:["1.0","2.0"]}));
const deletedParts=new Set<string>();
const credentials=new Map<string,{username:string;password:string}>();
const syncJobs:any[]=[],operationSchedules=new Map<string,any>();
if(location.search.includes("progress=1")){const start=new Date(Date.now()-15000),end=new Date(Date.now()-10000);syncJobs.push({key:"progress-fixture",repositoryName:"progress-repo",status:"discovering",kind:"sync",createdAt:start,inventoryRevision:"known",inventoryArtifacts:12000,totalArtifacts:0,completedArtifacts:0,completedFiles:0,skippedFiles:0,steps:[{phase:"readingInventory",activity:"readingInventory",status:"completed",startedAt:start,finishedAt:end,completed:12000,total:12000},{phase:"checkingViews",activity:"checkingViews",status:"completed",startedAt:end,finishedAt:new Date(Date.now()-5000),completed:9,total:9},{phase:"resolvingViewDependencies",activity:"resolvingViewDependencies",status:"running",startedAt:new Date(Date.now()-5000),completed:7,total:0,currentPath:"dev/example/library/1.0/library-1.0.pom"}]});}

if(location.search.includes("progress=1")&&location.search.includes("inventory=1")){const job=syncJobs[0];job.steps.splice(1);job.inventoryArtifacts=0;job.steps.push({phase:"readingPartInventory",activity:"readingPartInventory",status:"running",startedAt:new Date(),completed:2000,total:4181,processedPages:18});}
if(location.search.includes("progress=1")&&location.search.includes("planned=1")){const job=syncJobs[0];Object.assign(job,{planned:true,selectionName:"groups",totalArtifacts:12,excludedArtifacts:11988,completedArtifacts:3,completedFiles:15});job.steps[2].status="completed";job.steps[2].finishedAt=new Date();job.steps.push({phase:"savingPlan",activity:"savingPlan",status:"completed",startedAt:new Date(),finishedAt:new Date(),completed:12000,total:12000},{phase:"synchronizing",activity:"downloadingParts",status:"running",startedAt:new Date(),completed:3,total:12,currentArtifact:"dev.example:library#1.0",currentPath:"dev/example/library/1.0/library-1.0.jar"});if(location.search.includes("retry=1"))job.steps.unshift({phase:"readingInventory",status:"completed",startedAt:new Date(),finishedAt:new Date(),completed:0,total:0},{phase:"resolvingViewDependencies",status:"failed",startedAt:new Date(),finishedAt:new Date(),completed:2,total:0},{phase:"queued",status:"completed",startedAt:new Date(),finishedAt:new Date(),completed:0,total:0});}

if(location.search.includes("automatic=1"))syncJobs.push({key:"automatic-history",repositoryName:"test-repo",kind:"sync",automatic:true,keepHistory:false,status:"completed",createdAt:new Date(),completedAt:new Date(),historyExpiresAt:new Date(Date.now()+86400000),planned:true,totalArtifacts:1,completedArtifacts:1,steps:[],selectionName:"groups",successRetentionDays:30});
if(location.search.includes('continuation=1')){const job=syncJobs[0],start=new Date(Date.now()-60000),pause=new Date(Date.now()-20000),resume=new Date(Date.now()-10000);Object.assign(job,{status:'completed',planned:true,inventoryArtifacts:100,totalArtifacts:10,excludedArtifacts:90,completedArtifacts:10,completedFiles:100,skippedFiles:3,steps:[{phase:'queued',status:'completed',startedAt:start,finishedAt:start,completed:0,total:0},...Array.from({length:30},(_,i)=>({phase:'checkingViews',status:'completed',startedAt:start,finishedAt:pause,completed:i,total:30})),{phase:'synchronizing',status:'interrupted',startedAt:start,finishedAt:pause,completed:8,total:10,completedFiles:20,skippedFiles:1},{phase:'readingInventory',status:'completed',startedAt:resume,finishedAt:resume,completed:100,total:100},{phase:'synchronizing',status:'completed',startedAt:resume,finishedAt:new Date(),completed:10,total:10,completedFiles:100,skippedFiles:3}]});}
if(location.search.includes('syncTransferWarnings=1'))Object.assign(syncJobs[0],{status:'completed',warningArtifacts:1,workDataReleased:false});
if(location.search.includes('restoring=1')){const job=syncJobs[0];Object.assign(job,{status:'syncing',planned:true,inventoryArtifacts:100,totalArtifacts:10,completedArtifacts:8,completedFiles:80,skippedFiles:2,steps:[{phase:'synchronizing',activity:'restoringInventory',status:'running',startedAt:new Date(Date.now()-60000),lastResumedAt:new Date(),interruptionCount:1,completed:8,total:10,completedFiles:80,skippedFiles:2,activityCompleted:5000,activityTotal:12000,processedPages:20}]});}
if(location.search.includes("progress=1")){const repo=ProxyRepository.create();repo.name="progress-repo";repo.format=PackageFormat.maven;repo.upstreamUrl="https://upstream.example/maven/";items.push(repo);}
if(location.search.includes("persistJobs=1")){const saved=sessionStorage.getItem("fixture-jobs");if(saved)syncJobs.push(...JSON.parse(saved));window.addEventListener("pagehide",()=>sessionStorage.setItem("fixture-jobs",JSON.stringify(syncJobs,(_key,value)=>typeof value==="bigint"?String(value):value)));}
const resolverOperations=new Map<string,any>();let nextResolverOperation=0;
const resolverStatus=(entry:any,known=-1n)=>({token:entry.token,state:entry.state,revision:entry.revision,unchanged:known===entry.revision,startedAt:entry.startedAt,expiresAt:BigInt(Date.now()+60000),request:known===entry.revision?undefined:entry.request,phases:known===entry.revision?[]:location.search.includes('longProgress=1')?Array.from({length:(window as any).progressPhaseCount??12},(_,i)=>({name:'Phase '+(i+1),startedAt:entry.startedAt,finishedAt:entry.startedAt,completed:1n,activity:'dev.hiconic.demo:core#2.0'})):[{name:'walk',startedAt:entry.startedAt,finishedAt:['completed','cancelled','failed'].includes(entry.state)?BigInt(Date.now()):0n,completed:entry.state==='completed'?2n:1n,activity:'dev.hiconic.demo:core#2.0'}]});
let freshnessSequence=0;
const api: RepositoryClient = {
 async startDependencyImport(draft){(window as any).importDraft=draft;const job={key:'import-fixture',kind:'dependencyImport',repositoryName:draft.targetRepositoryName,importSourceRepository:draft.sourceRepositoryName,status:'paused',planned:true,planOnly:true,importPlanRevision:'frozen-import',totalArtifacts:12,inventoryArtifacts:12,completedArtifacts:0,completedFiles:0,skippedFiles:0,unknownLicenseArtifacts:1,importExcludedArtifacts:[],importExcludedParts:[],analysisBytes:1024n,steps:[],createdAt:new Date()};syncJobs.push(job);return {...job};},
 async dependencyImportAnalysis(key){const result=await api.resolveArtifacts({repository:'source',terminals:['dev.example:app#1.0'],mode:'transitive',scope:'runtime',includeParents:true,includeImports:true,respectExclusions:true});const response=Object.create({...result,repositoryName:syncJobs.find(j=>j.key===key)?.status==='completed'?'target':'source',inspections:[{artifact:Object.create({groupId:'dev.hiconic.demo',artifactId:'descriptor',version:'1.0'}),descriptorOnly:true,licenses:[{key:'spdx:MIT',identifier:'MIT',category:'permissive'}],parts:[{classifier:'',type:'pom',fileName:'descriptor-1.0.pom',conventional:true,status:'planned'}]},{artifact:{groupId:'dev.hiconic.demo',artifactId:'library',version:'1.0'},licenses:[{key:'spdx:Apache-2.0',identifier:'Apache-2.0',name:'Apache License, Version 2.0',category:'permissive'}],parts:[{classifier:'',type:'jar',fileName:'library-1.0.jar',conventional:true,status:'planned'},{fileName:'NOTICE',conventional:false,status:'planned'}]},{artifact:{groupId:'dev.hiconic.demo',artifactId:'helper',version:'1.0'},licenses:[{key:'missing',category:'missing'}],parts:[{classifier:'',type:'jar',fileName:'helper-1.0.jar',conventional:true,status:'planned'}]},{artifact:{groupId:'dev.hiconic.demo',artifactId:'core',version:'2.0'},licenses:[{key:'spdx:Apache-2.0',identifier:'Apache-2.0',category:'permissive'}],parts:[{classifier:'',type:'jar',fileName:'core-2.0.jar',conventional:true,status:'planned'}]}],request:{repository:'source',terminals:['dev.example:app#1.0'],mode:'transitive',scope:'runtime',includeParents:true,includeImports:true,respectExclusions:true}});const job=syncJobs.find(j=>j.key===key)!;response.importSelection=Object.create({key,expectedPlanRevision:job.importPlanRevision,excludedArtifacts:job.importExcludedArtifacts,excludedParts:job.importExcludedParts});response.inspections=response.inspections.map((value:any)=>{const id=`${value.artifact.groupId}:${value.artifact.artifactId}#${value.artifact.version}`;return {...value,selected:!job.importExcludedArtifacts.includes(id),existingParts:value.artifact.artifactId==='library'?1:0,parts:value.parts.map((part:any)=>({...part,presentInTarget:value.artifact.artifactId==='library'&&part.type==='jar',selected:!job.importExcludedArtifacts.includes(id)&&!job.importExcludedParts.includes(part.conventional?`${part.classifier??''}:${part.type}`:'file:'+part.fileName)}))};});return response;},
 async updateDependencyImportSelection(key,revision,artifacts,parts){const job=syncJobs.find(j=>j.key===key)!;if(job.importPlanRevision!==revision||job.status!=='paused')throw new Error('Selection changed');if(parts.includes(':pom'))throw new Error('POMs must be retained');job.importExcludedArtifacts=artifacts;job.importExcludedParts=parts;job.importPlanRevision=revision+':next';((window as any).selectionUpdates??=[]).push({artifacts,parts});return {...job};},
 async confirmDependencyImport(key,revision,acknowledge){if(!acknowledge)throw new Error("Review acknowledgment required");if(revision!==syncJobs.find(j=>j.key===key)!.importPlanRevision)throw new Error('Unexpected revision');(window as any).importConfirmed=true;const job=syncJobs.find(j=>j.key===key)!;Object.assign(job,{status:'completed',planOnly:false,completedArtifacts:12,completedFiles:23,skippedFiles:1});return {...job};},
 async openResolutionScope(repository){const token='freshness-'+(++freshnessSequence);((window as any).freshnessOpens??=[]).push({repository,token});return {repository,token,openedAt:new Date(),expiresAt:new Date(Date.now()+(location.search.includes('shortScope=1')?2500:300000))};},
 ...(location.search.includes('noHeartbeat=1')?{}:{async renewResolutionScope(repository:string,token:string){const count=((window as any).freshnessHeartbeats??=[]).push({repository,token});return {token:token.split('/lease')[0]+'/lease'+count,expiresAt:new Date(Date.now()+(location.search.includes('shortScope=1')?2500:300000))};}}),
 ...(location.search.includes('structuralCompletion=1')?{async completeArtifactCoordinates(repository:string,prefix:string){
   ((window as any).coordinateQueries??=[]).push(prefix);
   const known=['com.braintribe.gm:gm-core-api#2.0.138','com.braintribe.gm:gm-core-api#2.0.139','com.braintribe.gm:gm-core-api-test#1.0','com.braintribe.gm:gm-core-commons#2.0','com.braintribe.common:logging#2.0','com.braintribe.devrock:mc-core#2.0','org.unique:only-artifact#1.2.3','org.versions:only-artifact#1.2.30','org.versions:only-artifact#1.2.31'];
   const groupMatches=prefix.includes(':')||prefix.includes('#')?[]:known.filter(v=>v.split(':')[0].startsWith(prefix));
   const full=groupMatches.length?groupMatches:known.filter(v=>prefix.includes(':')?v.startsWith(prefix):v.includes(prefix));
   const values=[...new Set(full.map(v=>groupMatches.length?v.split(':')[0]+':':prefix.includes('#')?v:v.split('#')[0]+'#'))];
   let common=full[0]??'';for(const value of full){let i=0;while(i<common.length&&i<value.length&&common[i]===value[i])i++;common=common.slice(0,i);}
   return {suggestions:values.slice(0,12),commonPrefix:common,unique:full.length===1,hasMore:values.length>12};
 }}:{}),
 async memoryStatus(){return {phase:"onDemand",entries:125,hits:90,misses:12,evictions:0,pendingNotices:0,warming:false};},
 async clearCaches(options){((window as any).cachePurges??=[]).push(options);return true;},
 ...rulesFixture(),
 ...accessPoliciesFixture(),
 ...cleanupFixture(),
 async operationSchedule(repository,kind,upstream=false){const found=operationSchedules.get(repository+":"+kind+(upstream?":upstream":""));if(found){const copy=copySchedule(found);copy.nextRunAt=found.nextRunAt;return copy;}const value=RepositoryOperationSchedule.create();value.repositoryName=repository;value.upstream=upstream;value.kind=kind==="sync"?RepositoryOperationKind.sync:RepositoryOperationKind.deletion;value.frequency=ScheduleFrequency.daily;value.intervalMinutes=60;value.localTime="02:00";value.timeZone="Europe/Berlin";value.weekdays.add(1);value.successRetentionDays=30;value.failureRetentionDays=90;value.cancelledRetentionDays=30;if(location.search.includes("policyLoadError=1")&&kind==="deletion"&&!upstream){value.cleanupPolicyName="keep-latest";value.enabled=true;}value.selectionRuleId=kind==="sync"?(items.find(r=>r.name===repository)?.nature as any)?.syncRuleId??null:null;return value;},
 async saveOperationSchedule(value){const key=value.repositoryName+":"+value.kind.name()+(value.upstream?":upstream":""),old=operationSchedules.get(key);if((old?.revision??0n)!==value.revision)throw new Error("Schedule changed");const saved=copySchedule(value);saved.key="schedule-"+key;saved.revision=(old?.revision??0n)+1n;saved.nextRunAt=saved.enabled?new Date(Date.now()+3600000):null;operationSchedules.set(key,saved);(window as any).savedOperationSchedule={repository:value.repositoryName,kind:value.kind.name(),upstream:!!value.upstream,enabled:value.enabled,rule:value.selectionRuleId,cleanupPolicyName:value.cleanupPolicyName,frequency:value.frequency.name(),timeZone:value.timeZone,weekdays:Array.from(value.weekdays),successRetentionDays:value.successRetentionDays};const result=copySchedule(saved);result.nextRunAt=saved.nextRunAt;return result;},
 async keepOperation(key,keep){const job=syncJobs.find(j=>j.key===key);job.keepHistory=keep;return {...job};},
 async planRepositoryDeletion(repository,options){(window as any).deletionPlanned={repository,options};const job={key:'delete-fixture-'+syncJobs.length,kind:'deletion',upstreamDeletion:!!options.upstream,cleanupPolicyName:options.cleanupPolicyName,repositoryName:repository,status:'paused',planned:true,planOnly:true,deletionPlanRevision:'plan-revision',selectionName:'inline',totalArtifacts:12,inventoryArtifacts:12,excludedArtifacts:0,completedArtifacts:0,deletedParts:0n,releasedPayloads:0,retainedPayloads:0,createdAt:new Date(),steps:[{phase:'preparingDeletion',status:'completed',completed:12,total:12,startedAt:new Date(),finishedAt:new Date()}]};syncJobs.push(job);return {...job};},
 async getRepositorySync(key){if(location.search.includes("syncFailure=1")){(window as any).failurePolls=((window as any).failurePolls??0)+1;const j=syncJobs.find(j=>j.key===key)!;j.failure={typeSignature:"example.RepositorySyncFailed",text:"Operation failed",reasons:[{typeSignature:"example.UpstreamReflectionFailed",text:"No payload files"}]};j.warningArtifacts=1;j.transferStatistics=JSON.stringify({"upstream.part.headers.count":4,"upstream.part.headers.nanos":2000000000,"upstream.part.headers.http.200":4,"checksum.inventory":3});}const job=syncJobs.find(j=>j.key===key)!;if(location.search.includes("progress=1")&&job.status!=="completed"){if(job.planned)job.completedFiles++;else if(job.steps?.length)job.steps.at(-1).completed++;}if(job.deletionConfirmed&&job.status!=="completed"){job.fixtureReads=(job.fixtureReads??0)+1;const done=Math.min(4,job.fixtureReads+1);job.releasedPayloads=done;job.steps.at(-1).completed=done;if(done===4){job.status='completed';job.steps.at(-1).status='completed';job.steps.at(-1).finishedAt=new Date();}}return {...job,steps:(job.steps??[]).map((step:any)=>({...step}))};},
 async confirmRepositoryDeletion(key,revision){const job=syncJobs.find(j=>j.key===key)!;if(revision!==job.deletionPlanRevision)throw new Error('Plan changed');(window as any).deletionConfirmed=((window as any).deletionConfirmed??0)+1;Object.assign(job,{deletionConfirmed:true,planOnly:false,status:'syncing',completedArtifacts:12,deletedParts:24n,totalPayloads:4});job.steps.push({phase:'deletingArtifacts',status:'completed',completed:12,total:12,startedAt:new Date(),finishedAt:new Date()},{phase:'releasingPayloads',status:'running',completed:0,total:4,startedAt:new Date()});return {...job};},
 async listRepositorySyncs(name,offset=0){if(location.search.includes("progress=1")){const job=syncJobs[0];if(job.planned)job.completedFiles++;else job.steps.at(-1).completed++;}(window as any).syncStatusReads=((window as any).syncStatusReads??0)+1;return syncJobs.filter(job=>!name||job.repositoryName===name).slice(offset,offset+50).map(job=>({...job}));},
 async startRepositorySync(name,options){const configuredRule=options?.selectionRuleId??operationSchedules.get(name+":sync")?.selectionRuleId??(items.find(r=>r.name===name)?.nature as any)?.syncRuleId;(window as any).syncRuleUsed=configuredRule;(window as any).syncStart={name,...options};const job={key:"sync-fixture-"+syncJobs.length,repositoryName:name,status:"syncing",checksumVerificationVersion:1,createdAt:new Date(),totalArtifacts:12,completedArtifacts:3,completedFiles:15,skippedFiles:0,completeInventory:true,completePartReflection:false,planned:true,currentArtifact:"dev.example:library#1.0",currentPath:"dev/example/library/1.0/library-1.0.jar"};if(options?.planOnly)Object.assign(job,{status:"paused",planOnly:true,completedArtifacts:0,completedFiles:0,selectionName:(options.selectionRuleId||configuredRule)?"groups":null,inventoryArtifacts:100,excludedArtifacts:88,currentArtifact:null,currentPath:null});syncJobs.push(job);return {...job};},
 async repositorySyncPlan(key,offset=0,query="",detailsCoordinate?:string,warningsOnly=false){((window as any).planRequests??=[]).push({key,offset,query});const job=syncJobs.find(j=>j.key===key)!;const all=Array.from({length:location.search.includes("selectionMany=1")?220:12},(_,i)=>({artifact:{groupId:"dev.example",artifactId:"library-"+i,version:"1.0"},partCount:2n,logicalBytes:128n,descriptorOnly:job.kind==='dependencyImport'&&i===0,licenseInfo:JSON.stringify(i===0?[]:[{name:'Apache-2.0',url:'https://www.apache.org/licenses/LICENSE-2.0',declaredBy:'dev.example:parent#1.0'}]),explanation:'groupId matches "foo.**"\nlatest("#.#~") → 1.0~'})).map((row:any,i)=>location.search.includes('syncTransferWarnings=1')&&i===0?{...row,warning:'Some upstream files could not be imported.',failedPaths:['dev/example/library-0/1.0/library-0-1.0.jar'],transferFailures:detailsCoordinate?[{typeSignature:'dev.hiconic.pocidade.model.reason.ProxyFetchFailed',text:'Could not import library-1.0.jar',path:'dev/example/library-0/1.0/library-0-1.0.jar',reasons:[{typeSignature:'com.braintribe.gm.model.reason.essential.InternalError',text:'Metadata identity mismatch',tracebackId:'transfer-fixture-reference'}]}]:[]}:row).filter((r:any)=>(!warningsOnly||!!r.warning)&&(!query||r.artifact.artifactId.includes(query)));return {key,dependencyImport:job.kind==='dependencyImport'?(window as any).importDraft:undefined,ready:true,totalArtifacts:12,inventoryArtifacts:100,excludedArtifacts:88,selectionName:job.selectionName,selectionSource:job.frozenSource??(job.selectionName?'groupId matches "foo.**"':null),selectionFingerprint:"a".repeat(64),items:all.slice(offset,offset+5),hasMore:all.length>offset+5};},
 async startRepositoryTakeover(name,stopped){if(!stopped)throw new Error("Upstream publishing must stop");const job={key:"takeover-fixture",kind:"takeover",repositoryName:name,status:"completed",verificationPass:2,checksumVerificationVersion:1,createdAt:new Date(),totalArtifacts:12,completedArtifacts:12,completedFiles:42,skippedFiles:0,completeInventory:true,completePartReflection:true,planned:true};syncJobs.push(job);return {...job};},
 async cancelRepositorySync(key){const job=syncJobs.find(job=>job.key===key)!;job.status="cancelled";return {...job};},
 async deleteRepositorySync(key,includeRetained){const index=syncJobs.findIndex(job=>job.key===key);if(index<0)throw new Error("NotFound");if(syncJobs[index].keepHistory&&!includeRetained)throw new Error("History is protected");if(!["paused","failed","completed","cancelled"].includes(syncJobs[index].status))throw new Error("InvalidArgument: operation active");syncJobs.splice(index,1);return true;},
 async pauseRepositorySync(key){const job=syncJobs.find(job=>job.key===key)!;job.status="paused";return {...job};},
 async resumeRepositorySync(key){const job=syncJobs.find(job=>job.key===key)!;job.status="completed";job.planOnly=false;job.completedArtifacts=12;return {...job};},
 async completeViewDependencies(repository,prefix){(window as any).viewCompletionRepository=repository;return ["dev.views:release#1.0"].filter(value=>value.includes(prefix));},
 async inspectRepositoryView(name,refresh){return {repositoryName:name,fingerprint:"generation",viewArtifacts:["dev.views:release#1.0"],references:[{ownerRepository:"native-base",groupId:"dev.demo",artifactId:"app",version:"1.0",kind:"lock"}]};},
 async repositoryUsage(name){return {repositoryName:name,dependents:["product-view"],viewRepositories:["product-view"]};},
 async proxyAuthentication(name,administration=false){const c=credentials.get(name+(administration?":admin":""));return {username:c?.username??null,passwordConfigured:!!c,externalProfile:null,repositoryRevision:items.find(r=>r.name===name)!.revision};},
 async updateProxyAuthentication(name,revision,change,administration=false){const credentialKey=name+(administration?":admin":"");const r=items.find(r=>r.name===name)!;if(revision!==r.revision)throw new Error("RepositoryRevisionConflict");if(change.remove)credentials.delete(credentialKey);else credentials.set(credentialKey,{username:change.username!,password:change.password??credentials.get(credentialKey)!.password});r.revision+=1n;return this.proxyAuthentication(name,administration);},
  async searchArtifacts(options, offset) {
    const {query,repository} = options;((window as any).searchRules??=[]).push(options.selectionRuleId??null);
    ((window as any).searchOffsets ??= []).push(offset);
    if(query==='reason-known')throw ApiFailure.fromReason({TypeSignature:()=>"example.InternalError",text:"Technical evaluation wrapper",reasons:[{TypeSignature:()=>"dev.hiconic.pocidade.model.reason.RepositoryRevisionConflict",text:"backend revision mismatch"}]});
    if(query==='reason-unknown')throw ApiFailure.fromReason({TypeSignature:()=>"example.vendor.StorageIncident",text:"Artifact storage is temporarily unavailable.",tracebackId:"fixture-traceback-001",reasons:[{TypeSignature:()=>"example.vendor.DiskProblem",text:"A storage volume could not be read."}]});
    if (query === "failure") throw new Error("InternalError: search failed");
    if (query === "slow") await new Promise(resolve => setTimeout(resolve, 300));
    let matches = query === "slow" || query === "fast" ? [{groupId:"dev.hiconic.demo",artifactId:query+"-artifact",versions:["1.0","2.0"]}] : sampleGroups.filter(g => (g.groupId+" "+g.artifactId).includes(query));
    if (repository && !repositoryNameMatches(repository,'demo-releases')) matches=[];
    if(options.selectionRuleId==="groups-id"||options.selectionRuleId==="views-id")matches=[];
    matches = matches.filter(g => (!options.groupId || options.groupId === g.groupId) && (!options.artifactId || options.artifactId === g.artifactId));
    const rows = options.mode === "artifacts" ? matches.map(value => ({kind:"group" as const,value})) : matches.flatMap(group => group.versions.filter(v => !options.version || options.version === v).map(version => ({kind:"version" as const,value:{groupId:group.groupId,artifactId:group.artifactId,version,occurrences:[{address:{...group,repositoryName:"demo-releases",version},state:"published",releaseMarkers:[]}]}})));
    return {items:rows.slice(offset,offset+25),hasMore:rows.length>offset+25};
  },
  async artifactParts(address, repository, offset) {
    if(!address.version || location.search.includes("inspector=1")) {
      const parts=[{fileName:"maven-metadata.xml",literal:true,metadata:true,canPreview:true,classifier:"maven-metadata",type:"xml",resolvedVersion:address.version || "",size:100n,createdAt:null,revision:"metadata",canDownload:true,canDelete:false,checksums:[] as [string,string][]},
      ...(address.version?[{fileName:"LICENSE.txt",literal:true,metadata:false,canPreview:true,classifier:"LICENSE",type:"txt",resolvedVersion:address.version,size:20n,createdAt:null,revision:"license",canDownload:true,canDelete:true,checksums:[] as [string,string][]}]:[])];
      return {items:parts,hasMore:false};
    }
    return {items:[{classifier:"",type:"jar",resolvedVersion:address.version,size:128n,createdAt:new Date("2026-11-16T12:30:45Z"),revision:"main-revision",canDownload:!location.search.includes("partRights=readOnly"),canDelete:!location.search.includes("partRights=readOnly"),checksums:[["sha256","fixture-checksum"]]},{classifier:"sources",type:"jar",resolvedVersion:address.version,size:64n,createdAt:null,revision:"sources-revision",canDownload:true,canDelete:true,checksums:[]}].filter(p=>!deletedParts.has(p.classifier)).slice(offset,offset+25),hasMore:false};
  },
  async downloadArtifactPart(address, repository, part) {
    return {blob:new Blob(["fixture payload"]),name:`${address.artifactId}-${address.version}${part.classifier?"-"+part.classifier:""}.${part.type}`};
  },
  async deleteArtifactPart(address, repository, part) {
    if(location.search.includes("partDelete=conflict"))throw new ApiFailure("request","PartRevisionConflict: changed");
    deletedParts.add(part.classifier);
  },
  async artifactRepositories() { return ["demo-releases"]; },
  async previewArtifactPart(address,repository,part) {
    if(location.search.includes("preview=long"))return {text:"<metadata>\n"+"  <version>1.0</version>\n".repeat(1500)+"</metadata>",language:"xml",truncated:false};
    if(part.metadata && location.search.includes("preview=slow"))await new Promise(resolve=>setTimeout(resolve,500));
    if(location.search.includes("preview=unsafe"))return {text:'<metadata><script>window.previewExecuted=true</script><img src="x" onerror="window.previewExecuted=true"/></metadata>',language:"xml",truncated:false};
    return {text:part.metadata?"<metadata><versioning><versions><version>1.0</version></versions></versioning></metadata>":"License fixture content",language:part.metadata?"xml":"plaintext",truncated:false};
  },
  async inspectArchive(){return {entries:[{name:"META-INF/",directory:true,size:0n,compressedSize:0n,modifiedAt:null,canPreview:false},{name:"META-INF/MANIFEST.MF",directory:false,size:22n,compressedSize:22n,modifiedAt:null,canPreview:true},{name:"README.txt",directory:false,size:15n,compressedSize:15n,modifiedAt:null,canPreview:true}],truncated:false,ignoredEntries:0};},
  async previewArchiveEntry(address,repository,part,name){return {text:name==="README.txt"?"Archive fixture":"Manifest-Version: 1.0",language:"plaintext",truncated:false};},
  async downloadArchiveEntry(address,repository,part,name){return {blob:new Blob(["Archive fixture"]),name:name.split("/").pop()!};},
  async resolveArtifacts(options) {
    ((window as any).resolveRequests??=[]).push(options);
    if(location.search.includes("slowResolve=1"))await new Promise(resolve=>setTimeout(resolve,location.search.includes("longProgress=1")?60000:location.search.includes("cancelResolve=1")?8000:1800));
    const app:ResolutionNode={groupId:"dev.hiconic.demo",artifactId:"library",version:"1.0",dependencies:[]};
    const core:ResolutionNode={groupId:"dev.hiconic.demo",artifactId:"core",version:"2.0",dependencies:[]};
    const edge:ResolutionNode={groupId:core.groupId,artifactId:core.artifactId,version:"[1,3)",scope:"compile",solution:core};
    const denied:ResolutionNode={groupId:"dev.hiconic.demo",artifactId:"secret",version:"1.0",failure:{TypeSignature:()=>"com.braintribe.gm.model.security.reason.Forbidden",text:"Cannot read secret POM"}};
    if(location.search.includes('cleanResolution=1'))denied.failure=undefined;
    edge.depender=app;denied.depender=app;
    const back:ResolutionNode={groupId:app.groupId,artifactId:app.artifactId,version:"1.0",solution:app,depender:core};
    const terminal:ResolutionNode={groupId:app.groupId,artifactId:app.artifactId,version:"1.0",solution:app};
    if(options.terminals[0]?.startsWith("legacy.vendor:")||options.terminals[0]?.startsWith("dev.hiconic.demo:old-library#")){const [group,rest]=options.terminals[0].split(":");terminal.groupId=group;terminal.artifactId=rest.split("#")[0];}
    app.dependencies=[edge,denied];core.dependencies=[back];
    if(location.search.includes('wideTree=1'))app.dependencies=Array.from({length:90},(_,index)=>{const child:ResolutionNode={groupId:'dev.hiconic.demo',artifactId:'wide-'+String(index).padStart(3,'0'),version:'1.0',dependencies:[{groupId:'dev.hiconic.demo',artifactId:'leaf-'+index,version:'1.0',solution:core}]};return {...child,solution:child,depender:app};});app.dependers=[terminal,back];core.dependers=[edge];
    const parent:ResolutionNode={groupId:"dev.hiconic.demo",artifactId:"parent",version:"1.0",dependencies:[]};
    const imported:ResolutionNode={groupId:"dev.hiconic.demo",artifactId:"bom",version:"1.0",dependencies:[]};
    app.parent={...parent,scope:"parent",dependencies:undefined,solution:parent,depender:app};parent.parentDependers=[app.parent];
    app.imports=[{...imported,scope:"import",dependencies:undefined,solution:imported,depender:app}];imported.importers=app.imports;
    if(location.search.includes('duplicateStructural=1')){app.imports[0].declarator=app;app.dependencies=[...app.dependencies!,{...app.imports[0],declarator:undefined}];imported.dependers=[{...app.imports[0],declarator:undefined}];imported.importers=[...app.imports,{...app.imports[0]}];}
    if(location.search.includes('terminalFailure=1')){
      terminal.solution=undefined;
      terminal.failure={TypeSignature:()=> 'example.TerminalFailure',text:'The terminal POM could not be loaded',reasons:[{text:'The upstream rejected the request'}]};
      return {repositoryName:options.repository,elapsedMillis:12n,resolution:{terminals:[terminal],solutions:[],clashes:[],unresolvedDependencies:[],incompleteArtifacts:[],filteredDependencies:[]}};
    }
    return {repositoryName:options.repository,elapsedMillis:12n,resolution:{terminals:location.search.includes('multipleRoots=1')?[terminal,{...core,solution:core}]:[terminal],solutions:[app,core],clashes:[],unresolvedDependencies:[denied],incompleteArtifacts:[],filteredDependencies:[]}};
  },

  async startResolutionOperation(options){
    if(location.search.includes('rejectScope=1')&&options.resolutionScope==='freshness-1')throw ApiFailure.fromReason({TypeSignature:()=> 'dev.hiconic.pocidade.model.reason.FreshnessScopeExpired',text:'Scope no longer valid'});
    const token='fixture-resolution-'+(++nextResolverOperation),entry:any={token,state:'running',revision:1n,startedAt:BigInt(Date.now()),request:{...options,repositoryName:options.repository},result:undefined};resolverOperations.set(token,entry);
    void api.resolveArtifacts(options).then(result=>{if(entry.state!=='cancelling'&&entry.state!=='cancelled'){entry.result=result;entry.state='completed';entry.revision++;}});
    return resolverStatus(entry);
  },
  async resolutionOperation(token,known){
    ((window as any).resolutionPolls??=[]).push({token,time:Date.now()});
    const entry=resolverOperations.get(token);if(!entry)throw new Error('Resolution unavailable');if(location.search.includes('longProgress=1'))entry.revision++;return resolverStatus(entry,known);
  },
  async resolutionOperationResult(token){((window as any).resolutionResults??=[]).push(token);const entry=resolverOperations.get(token);if(!entry?.result)throw new Error('Resolution not ready');return entry.result;},
  async cancelResolutionOperation(token){
    ((window as any).resolutionCancellations??=[]).push(token);const entry=resolverOperations.get(token);entry.state='cancelling';entry.revision++;
    setTimeout(()=>{entry.state='cancelled';entry.revision++;},200);return resolverStatus(entry);
  },
  async releaseResolutionOperation(token){((window as any).resolutionReleases??=[]).push(token);resolverOperations.delete(token);return true;},
  async capabilities() {
    if (location.search.includes("session=nested")) throw ApiFailure.fromReason({TypeSignature: () => "InternalError", Stringify: () => "Authentication required", reasons: [{TypeSignature: () => "MissingCredentials"}]});
    if (location.search.includes("session=expired")) throw new Error("MissingCredentials: No credentials found in http request"); return { authenticated: !location.search.includes("session=missing"), canManage: !location.search.includes("session=denied"), securityActive: true, userName: "Test administrator" }; },
  async list(offset=0,order,descending,query='') { ((window as any).repositoryQueries??=[]).push({offset,query});if(query==='slow')await new Promise(resolve=>setTimeout(resolve,450));const rows=items.filter(r=>!query||(/[?*]/.test(query)?repositoryNameMatches(query,r.name):r.name.toLowerCase().includes(query.toLowerCase()))).sort((a,b)=>a.name.localeCompare(b.name));return {repositories:rows.slice(offset,offset+50),hasMore:rows.length>offset+50}; },
  async get(name) { const found = items.find(x => x.name === name); if (!found) throw new Error("NotFound"); return found; },
  async save(repository, create,initialCredentials) {
    if(initialCredentials)credentials.set(repository.name,{...initialCredentials});
    if (repository.name === "expired") throw new ApiFailure("session", "MissingCredentials: expired");
    if (repository.name === "forbidden") throw new ApiFailure("permission", "Forbidden: missing role");
    if (repository.name === "fail") throw new Error("RepositoryRevisionConflict: Configuration changed; reload");
    if(ViewNature.isInstance(repository.nature)){const view=repository.nature as ViewNature;(window as any).savedView={base:view.base.name,dependencies:Array.from(view.viewDependencies),quality:view.quality?.name(),developmentMode:view.developmentMode,refreshSeconds:String(view.refreshSeconds),mappings:Array.from(view.repositoryMappings.entries())};}
    repository.revision = repository.revision + 1n;
    const index = items.findIndex(x => x.name === repository.name); if (index >= 0) items[index] = repository; else items.push(repository);
    return repository;
  },
  async remove(repository) { items.splice(items.findIndex(x => x.name === repository.name), 1); },
};
render(() => <App api={api} config={{ servicesUrl: "/services",mavenBaseUrl:location.search.includes("browse=1")?"/maven/":undefined }}/>, document.getElementById("root")!);
function repositoryNameMatches(pattern:string,name:string){return new RegExp('^'+Array.from(pattern).map(c=>c==='*'?'.*':c==='?'?'.':c.replace(/[.*+?^${}()|[\]\\]/g,'\\$&')).join('')+'$').test(name);}

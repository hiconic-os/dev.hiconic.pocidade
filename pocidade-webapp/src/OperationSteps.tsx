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
import {createSignal,onMount,onCleanup,For,Show} from "solid-js";
import {Check,LoaderCircle,Pause,TriangleAlert,X} from "lucide-solid";
import {CoordinateText} from "./ArtifactCoordinate";
import {t,localeTag} from "./i18n";
const word=(value:any):string=>typeof value==="string"?value:value?.name?.()??"";
function label(value:any){switch(word(value)){
 case "resolvingDependencies":return t("Resolve dependencies");case "reviewingImport":return t("Review licenses and import selection");case "importingParts":return t("Transfer artifact parts");case "savingInventory":return t("Save discovery inventory");case "restoringInventory":return t("Restore saved inventory");case "indexingPayloadReferences":return t("Index payload references");case "preparingDeletion":return t("Prepare deletion");case "deletingUpstreamVersions":return t("Delete upstream versions");case "repairingUpstreamMetadata":return t("Repair upstream metadata");case "deletingArtifacts":return t("Delete artifact versions");case "releasingPayloads":return t("Release payloads");case "queued":return t("Waiting for worker");case "readingInventory":return t("Load artifact inventory");case "readingPartInventory":return t("Load upstream part inventory");case "evaluatingRule":return t("Prepare selection");case "checkingViews":return t("Find repository views");case "resolvingViewDependencies":return t("Resolve view dependencies");case "savingPlan":return t("Apply selection rule");case "synchronizing":return t("Scan and transfer artifact parts");case "reflectingParts":return t("Reflecting artifact parts");case "downloadingParts":return t("Downloading parts");case "refreshingMetadata":return t("Refreshing metadata");case "verifyingInventory":return t("Verify upstream inventory");default:return word(value);}}
/** A compact account of what each phase attempted and produced; technical selection evidence lives elsewhere. */
export function OperationSteps(props:{steps:any[];job:any;openTarget?:(route:string)=>void}){
 const [now,setNow]=createSignal(Date.now());onMount(()=>{const timer=setInterval(()=>setNow(Date.now()),1000);onCleanup(()=>clearInterval(timer));});
 const running=(step:any)=>word(step.status)==="running";
 const duration=(step:any)=>{const seconds=Math.max(0,Math.floor(((step.finishedAt?new Date(step.finishedAt).getTime():now())-new Date(step.startedAt).getTime())/1000));return Math.floor(seconds/60)+":"+String(seconds%60).padStart(2,"0");};
 const start=()=>{let index=0;props.steps.forEach((step,i)=>{if(word(step.phase)==="queued")index=i;else if(["interrupted","paused","failed"].includes(word(step.status))&&i<props.steps.length-1)index=i+1;});return index;};
 const visible=(steps:any[])=>steps.filter(step=>running(step)||!["queued","evaluatingRule"].includes(word(step.phase)));
 const previous=()=>visible(props.steps.slice(0,start())),current=()=>visible(props.steps.slice(start()));
 const legacyRestore=(step:any)=>props.steps.indexOf(step)>=start()&&previous().some(s=>word(s.phase)==="synchronizing"&&word(s.status)==="interrupted")&&["readingInventory","readingPartInventory"].includes(word(step.phase));
 const summary=(step:any)=>{if(legacyRestore(step))return t("{0} saved inventory entries restored",step.completed);switch(word(step.phase)){
  case "indexingPayloadReferences":return t("{0} content references indexed",step.completed);
  case "preparingDeletion":return t("{0} versions evaluated",step.completed);
  case "deletingUpstreamVersions":case "deletingArtifacts":return t("{0} versions deleted",step.completed);
  case "releasingPayloads":return t("{0} payloads processed",step.completed);
  case "readingInventory":return t("{0} versions found",step.completed);
  case "readingPartInventory":return t("{0} version part lists loaded",step.completed);
  case "checkingViews":return t("{0} view candidates checked",step.completed);
  case "resolvingViewDependencies":return t("{0} descriptors checked",step.completed);
  case "resolvingDependencies":return t("{0} descriptors checked",step.completed);
  case "reviewingImport":return t("{0} versions checked",step.completed);
  case "importingParts":return t("{0} files transferred · {1} entries skipped",props.job.completedFiles??0,props.job.skippedFiles??0);
  case "savingPlan":return !running(step)&&props.job.planned?t("{0} selected · {1} excluded",props.job.totalArtifacts,props.job.excludedArtifacts):t("{0} versions evaluated",step.completed);
  case "synchronizing":return step.completedFiles!=null?t("{0} files transferred · {1} entries skipped",step.completedFiles,step.skippedFiles??0):step===props.steps.at(-1)?t("{0} files transferred · {1} entries skipped",props.job.completedFiles??0,props.job.skippedFiles??0):t("{0} versions checked",step.completed);
  case "verifyingInventory":return t("{0} versions checked",step.completed);
  default:return running(step)?t("Working…"):t(word(step.status));}};
 const artifactRoute=(text:string)=>{const match=text.match(/^([^:#]+):([^#]+)#(.+)$/);return match?`#/maven/artifacts?repo=${encodeURIComponent(props.job.repositoryName)}&group=${encodeURIComponent(match[1])}&artifact=${encodeURIComponent(match[2])}&version=${encodeURIComponent(match[3])}&mode=versions&detail=1`:undefined;};
 const Steps=(p:{steps:any[];historical?:boolean})=><ol class="operation-timeline"><For each={p.steps}>{step=><li class="operation-step" classList={{"step-running":running(step),"step-failed":word(step.status)==="failed"}}>
 <span class="operation-step-icon" aria-label={t(word(step.status))}>{running(step)?<LoaderCircle size={17} class="step-spinner"/>:word(step.status)==="completed"?<Check size={17}/>:word(step.status)==="failed"?<TriangleAlert size={17}/>:word(step.status)==="cancelled"?<X size={17}/>:<Pause size={17}/>}</span>
 <div class="operation-step-content"><div class="operation-step-heading"><strong>{legacyRestore(step)?t("Restore saved inventory"):label(step.phase)}</strong><time>{duration(step)}</time></div><p class="operation-step-result">{p.historical&&word(step.phase)==="savingPlan"?t("Selection prepared"):p.historical&&word(step.phase)==="synchronizing"&&step.completedFiles==null?t("{0} versions checked",step.completed):summary(step)}</p>
 <Show when={step.lastResumedAt}><p class="operation-step-resumed">{t("Continued from checkpoint at {0}",new Date(step.lastResumedAt).toLocaleString(localeTag()))}</p></Show>
 <Show when={running(step)}><div class="operation-step-progress"><Show when={step.total>0} fallback={<progress aria-label={label(step.phase)}/>}><progress aria-label={label(step.phase)} max={step.total} value={step.completed}/><span>{step.completed} / {step.total} · {Math.floor(100*step.completed/step.total)}%</span></Show></div>
 <Show when={step.processedPages!=null}><div class="operation-step-activity">{word(step.activity)==="restoringInventory"?t("{0} saved pages processed",step.processedPages):t("{0} API pages processed",step.processedPages)}</div></Show>
 <Show when={step.activity&&word(step.activity)!==word(step.phase)}><div class="operation-step-activity">{label(step.activity)}</div></Show>
 <Show when={word(step.activity)==="restoringInventory"&&step.activityCompleted!=null}><div class="operation-step-activity">{t("{0} saved inventory entries restored",step.activityCompleted)}</div></Show>
 <Show when={step.currentArtifact}><div class="operation-step-current"><Show when={artifactRoute(step.currentArtifact)} fallback={<CoordinateText text={step.currentArtifact}/>}>{route=><a href={route()} onClick={event=>{if(props.openTarget&&!event.ctrlKey&&!event.metaKey&&!event.shiftKey&&!event.altKey){event.preventDefault();props.openTarget(route());}}}><CoordinateText text={step.currentArtifact}/></a>}</Show></div></Show>
 <Show when={step.currentPath}><div class="operation-step-file" title={step.currentPath}>{step.currentPath.split('/').at(-1)}</div></Show>
 </Show>
 <Show when={!running(step)&&word(step.status)!=="completed"}><span class="operation-step-outcome">{p.historical&&word(step.status)==="interrupted"?t("Interrupted earlier; execution continued"):t(word(step.status))}</span></Show></div></li>}</For></ol>;
 return <section class="operation-steps" aria-label={t("Operation steps")}><Steps steps={current()}/><Show when={previous().length}><details class="operation-previous"><summary>{t("Before continuation ({0} steps)",previous().length)}</summary><Steps steps={previous()} historical/></details></Show></section>;
}

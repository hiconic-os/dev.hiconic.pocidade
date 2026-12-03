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
import {createEffect,createSignal,onMount,onCleanup,For,Show} from 'solid-js';
import {Check,LoaderCircle,Square,TriangleAlert,LockKeyhole,ArrowDownToLine} from 'lucide-solid';
import {ReasonTree} from './ReasonTree';
import {CoordinateText} from './ArtifactCoordinate';
import {t} from './i18n';
import type {ResolutionOperation,ResolutionPhase} from './resolutionOperation';
import {finishedResolution} from './resolutionOperation';
export function ResolutionProgress(props:{operation:ResolutionOperation;scrollLocked?:boolean;onScrollLockChange?:(locked:boolean)=>void;scrollMemory?:{top:number}}){
 let scroll:HTMLDivElement|undefined,alive=true;onCleanup(()=>{alive=false;});
 const [localLocked,setLocalLocked]=createSignal(false),[now,setNow]=createSignal(Date.now());
 const locked=()=>props.scrollLocked??localLocked();
 const setLocked=(value:boolean)=>{setLocalLocked(value);props.onScrollLockChange?.(value);};
 const follow=()=>{if(!locked()&&scroll?.isConnected)scroll.scrollTop=scroll.scrollHeight;};
 onMount(()=>{const timer=setInterval(()=>{if(alive&&!finishedResolution(props.operation.state))setNow(Date.now());},500);const observer=new ResizeObserver(()=>{if(locked()&&scroll&&props.scrollMemory)scroll.scrollTop=props.scrollMemory.top;else follow();});if(scroll)observer.observe(scroll);onCleanup(()=>{clearInterval(timer);observer.disconnect();});});
 const duration=(start:bigint,end?:bigint)=>{const ms=Math.max(0,Number(end||BigInt(now()))-Number(start));return ms<1000?`${ms} ms`:ms<60000?`${(ms/1000).toFixed(1)} s`:`${Math.floor(ms/60000)} min ${Math.floor(ms%60000/1000)} s`;};
 const totalDuration=()=>{const end=finishedResolution(props.operation.state)?props.operation.phases.at(-1)?.finishedAt:undefined;return duration(props.operation.startedAt,end);};
 createEffect(()=>{props.operation.revision;props.operation.phases.length;if(!locked())queueMicrotask(follow);});
 const activePhase=(phase:ResolutionPhase)=>!phase.finishedAt&&!finishedResolution(props.operation.state);
 const phaseDetails=(phase:ResolutionPhase)=>[phaseLabel(phase.name),Number(phase.completed)>0?t('{0} dependencies resolved',String(phase.completed)):'',phase.activity].filter(Boolean).join('\n');
 const phaseLabel=(name:string)=>name==='prepare'?t('Prepare repository'):name==='walk'?t('Resolve dependency graph'):name==='classpath'?t('Select classpath'):name==='result'?t('Prepare result'):name;
 return <section class="resolution-progress" aria-label={t('Resolution progress')}><div class="resolution-progress-heading"><strong>{t('Resolution progress')}</strong><span>{props.operation.state==='cancelling'?t('Cancelling…'):props.operation.state==='queued'?t('Waiting for worker'):t(props.operation.state)}</span><button type="button" class="resolution-scroll-lock" aria-label={t('Scroll lock')} aria-pressed={locked()} title={locked()?t('Resume automatic scrolling'):t('Lock scrolling')} onClick={()=>setLocked(!locked())}>{locked()?<LockKeyhole size={15}/>:<ArrowDownToLine size={15}/>}</button></div><div class="resolution-progress-scroll" ref={scroll} onScroll={()=>{if(props.scrollMemory&&scroll)props.scrollMemory.top=scroll.scrollTop;}}><div class="resolution-progress-total"><span>{t('Total duration')}</span><time>{totalDuration()}</time></div>
 <ol><For each={props.operation.phases}>{phase=><li title={phaseDetails(phase)} aria-description={phaseDetails(phase)} classList={{'phase-active':activePhase(phase)}}><span class="resolution-phase-icon">{phase===props.operation.phases.at(-1)&&props.operation.state==='failed'?<TriangleAlert size={15}/>:phase===props.operation.phases.at(-1)&&props.operation.state==='cancelled'?<Square size={15}/>:phase.finishedAt?<Check size={15}/>:<LoaderCircle size={15} class="step-spinner"/>}</span><div><div class="resolution-phase-heading"><strong>{phaseLabel(phase.name)}</strong><time aria-label={t('Step duration')}>{duration(phase.startedAt,phase.finishedAt||undefined)}</time></div><Show when={activePhase(phase)}><Show when={Number(phase.completed)>0}><span class="resolution-phase-count">{t('{0} dependencies resolved',String(phase.completed))}</span></Show><Show when={phase.activity}><div class="resolution-phase-activity" title={phase.activity}><CoordinateText text={phase.activity}/></div></Show></Show></div></li>}</For></ol>
 <Show when={props.operation.failure}><ReasonTree reason={props.operation.failure}/></Show></div></section>;
}

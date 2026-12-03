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
import {createSignal,createEffect,onCleanup,Show} from "solid-js";
import {SquareMousePointer} from "lucide-solid";
import {HelpButton} from "./help/context";
import {ExpressionEditor,RulePicker,ruleReference,ruleDiagnostic,type RuleDiagnostic} from "./RuleWorkbench";
import {t} from "./i18n";
import type {RepositoryClient} from "./api";
import type {FilterDraft} from "./filters";
/** The same editor/parser as selection rules, validated in the coordinate-only profile. */
export function FilterEditor(props:{value:FilterDraft|null;onChange:(value:FilterDraft|null)=>void;title:string;api:RepositoryClient;repository?:string;onFailure:(error:unknown)=>void;onValidityChange?:(valid:boolean)=>void}){
 const [picker,setPicker]=createSignal(false),[diagnostic,setDiagnostic]=createSignal<RuleDiagnostic>();let root!:HTMLElement,epoch=0,timer:ReturnType<typeof setTimeout>|undefined,disposed=false;
 const source=()=>props.value?.kind==="rule"?props.value.source:"";
 onCleanup(()=>{disposed=true;epoch++;clearTimeout(timer);props.onValidityChange?.(true);});
 createEffect(()=>{const text=source(),repository=props.repository,current=++epoch;clearTimeout(timer);setDiagnostic(undefined);const invalid=(message:string)=>root?.querySelector('textarea')?.setCustomValidity(message);
  if(!text.trim()){invalid("");props.onValidityChange?.(true);return;}props.onValidityChange?.(false);invalid(t("Checking rule…"));
  timer=setTimeout(async()=>{try{await props.api.validateSelectionRule?.({artifactFilter:true,repositoryName:repository??"",source:text,key:"",name:"",description:"",expectedRevision:0n});if(!disposed&&current===epoch){invalid("");props.onValidityChange?.(true);}}catch(error){if(!disposed&&current===epoch){const detail=ruleDiagnostic(error);if(detail){setDiagnostic(detail);invalid(detail.message);}else{invalid(t("Could not validate rule"));props.onFailure(error);}}}},300);
 });
 return <section ref={root} class="filter-editor artifact-rule-editor" data-help="filters#coordinates" aria-label={props.title}><div class="section-heading"><div class="help-heading"><h3>{props.title}</h3><HelpButton target="filters#coordinates"/></div><button type="button" class="icon-button" title={t("Choose rule")} aria-label={t("Choose rule")} onClick={()=>setPicker(true)}><SquareMousePointer size={17}/></button></div><ExpressionEditor artifactFilter value={source()} onChange={source=>props.onChange({kind:"rule",source})} rules={[]} disabled={false} diagnostic={diagnostic()}/><p class="muted">{t("Leave empty for unrestricted responsibility. Use coordinate rules; latest and requiredByViews are not available here.")}</p><Show when={picker()}><RulePicker allowNone api={props.api} repository={props.repository} onClose={()=>setPicker(false)} onFailure={props.onFailure} onChoose={rule=>{props.onChange(rule?{kind:"rule",source:ruleReference(rule)}:null);setPicker(false);}}/></Show></section>;
}

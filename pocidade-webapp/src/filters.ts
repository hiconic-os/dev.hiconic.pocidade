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
import {t} from "./i18n";
import { T } from "@dev.hiconic/tf.js_hc-js-api";
import { ArtifactFilter, RuleArtifactFilter, KnownArtifactFilter, CoordinateArtifactFilter, ArtifactFilterGroup, FilterOperator } from "@dev.hiconic/pocidade_pocidade-data-model";
export const filterFields=["groupIdPattern","artifactIdPattern","versionRange","classifierPattern","typePattern"] as const;
export type FilterField=typeof filterFields[number];
export type FilterDraft={kind:"rule";source:string}|{kind:"known"}|{kind:"coordinate";fields:Partial<Record<FilterField,string|null>>}|{kind:"group";operator:"all"|"any"|"not";operands:FilterDraft[]};
export const coordinate=():FilterDraft=>({kind:"coordinate",fields:{}});
export function filterDraft(filter:ArtifactFilter|null|undefined):FilterDraft|null {
 if(!filter)return null;
 if(RuleArtifactFilter.isInstance(filter))return {kind:"rule",source:(filter as RuleArtifactFilter).source};
 if(KnownArtifactFilter.isInstance(filter))return {kind:"known"};
 if(CoordinateArtifactFilter.isInstance(filter)){const c=filter as CoordinateArtifactFilter;return {kind:"coordinate",fields:Object.fromEntries(filterFields.map(key=>[key,c[key]]))};}
 if(ArtifactFilterGroup.isInstance(filter)){const g=filter as ArtifactFilterGroup;return {kind:"group",operator:g.operator.name() as "all"|"any"|"not",operands:Array.from(g.operands??[]).map(f=>filterDraft(f)!)};}
 throw new Error("Unsupported artifact filter");
}
export function modeledFilter(draft:FilterDraft|null):ArtifactFilter|null {
 if(!draft)return null;
 if(draft.kind==="rule"){if(!draft.source.trim())return null;const filter=RuleArtifactFilter.create();filter.source=draft.source;return filter;}
 if(draft.kind==="known")return KnownArtifactFilter.create();
 if(draft.kind==="coordinate"){const c=CoordinateArtifactFilter.create();for(const key of filterFields)c[key]=draft.fields[key]??null;return c;}
 const group=ArtifactFilterGroup.create();group.operator=FilterOperator[draft.operator];group.operands=new T.Array(ArtifactFilter);draft.operands.forEach(child=>group.operands.push(modeledFilter(child)!));return group;
}
export function filterSummary(draft:FilterDraft|null):string {
 if(!draft)return t("All content");
 if(draft.kind==="rule")return draft.source;
 if(draft.kind==="known")return t("Known artifacts");
 if(draft.kind==="coordinate")return filterFields.filter(key=>draft.fields[key]!=null).map(key=>`${key.replace("Pattern","")}: ${JSON.stringify(draft.fields[key])}`).join(" · ") || t("All content");
 return `${draft.operator.toUpperCase()} (${draft.operands.map(child=>filterSummary(child)).join("; ")})`;
}

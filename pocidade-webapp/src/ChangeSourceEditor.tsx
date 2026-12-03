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
import {HelpButton} from "./help/context";
import {t} from "./i18n";
import {Show} from 'solid-js';
import type {ChangeSourceDraft} from './changeSources';
export function ChangeSourceEditor(props:{value:ChangeSourceDraft;onChange:(value:ChangeSourceDraft)=>void}) {
 const patch=(value:Partial<ChangeSourceDraft>)=>props.onChange({...props.value,...value});
 return <section class="filter-editor" data-help="proxy#freshness" aria-label={t("Repository change source")}><div class="help-heading"><h3>{t("Repository change source")}</h3><HelpButton target="proxy#freshness"/></div><p class="muted">{t("Describe how this repository reports changed artifacts. Native local state needs no external source. Sources let resolutions refresh affected metadata from upstream change information.")}</p>
 <label>{t("Change source")}<select value={props.value.kind} onChange={e=>{const kind=e.currentTarget.value as ChangeSourceDraft['kind'];patch({kind,...(props.value.kind==='none'&&kind==='artifact-index'?{completeInventory:true}:{})});}}><option value="none">{t("None")}</option><option value="artifact-index">artifact-index</option></select></label>
 <Show when={props.value.kind!=='none'}><label class="public-audience"><input type="checkbox" checked={props.value.completeInventory} onChange={e=>patch({completeInventory:e.currentTarget.checked})}/>{t("Complete inventory")}</label><p class="muted">{t("A complete artifact-index automatically supplies repository responsibility. A changes-only index never excludes unknown artifacts.")}</p><label>{t("Freshness window (seconds)")}<input type="number" min="0" max="31536000" required value={props.value.freshnessSeconds} onInput={e=>patch({freshnessSeconds:e.currentTarget.value})}/></label></Show>
 <Show when={props.value.kind==='artifact-index'}><div class="row"><label>{t("Index groupId")}<input required={!props.value.indexPath} value={props.value.groupId} onInput={e=>patch({groupId:e.currentTarget.value})}/></label><label>{t("Index artifactId")}<input required={!props.value.indexPath} value={props.value.artifactId} onInput={e=>patch({artifactId:e.currentTarget.value})}/></label><label>{t("Index version range")}<input required={!props.value.indexPath} value={props.value.versionRange} onInput={e=>patch({versionRange:e.currentTarget.value})}/></label></div><p class="muted">{t("Resolve the index artifact version and read its gz part. A fixed file path is only an optional override.")}</p><label>{t("Artifact-index path (optional)")}<input value={props.value.indexPath} onInput={e=>patch({indexPath:e.currentTarget.value})}/></label><p class="muted">{t("A legacy client using this index as its availability filter requires complete coverage. Verify client configuration before using a changes-only index.")}</p></Show>
 <Show when={props.value.kind==='pocidade-api'}><label>{t("Upstream repository name")}<input value={props.value.repositoryName} placeholder={t("Derived from the upstream Maven URL if empty")} onInput={e=>patch({repositoryName:e.currentTarget.value})}/></label><label>{t("Pocidade API endpoint")}<input type="url" required value={props.value.endpointUrl} onInput={e=>patch({endpointUrl:e.currentTarget.value})}/></label></Show>
 </section>;
}

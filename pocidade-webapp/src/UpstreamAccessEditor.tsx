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
import {t} from './i18n';
import {type UpstreamDraft} from './upstreamAccess';
export function UpstreamAccessEditor(props:{value:UpstreamDraft;onChange:(value:UpstreamDraft)=>void}){
 const patch=(value:Partial<UpstreamDraft>)=>props.onChange({...props.value,...value});
 return <fieldset class="upstream-access"><legend>{t('Upstream access')}</legend>
 <label>{t('Protocol')}<select value={props.value.kind} onChange={e=>patch({kind:e.currentTarget.value as UpstreamDraft['kind']})}><option value="maven">Maven HTTP</option><option value="github">GitHub Packages</option><option value="pocidade">Pocidade API</option></select></label>
 <Show when={props.value.kind==='github'}><label>{t('Owner')}<input required value={props.value.owner} onInput={e=>patch({owner:e.currentTarget.value})}/></label><label>{t('Repository')}<input required value={props.value.repository} onInput={e=>patch({repository:e.currentTarget.value})}/></label></Show>
 <Show when={props.value.kind==='pocidade'}><label>{t('API endpoint')}<input type="url" required value={props.value.endpointUrl} onInput={e=>patch({endpointUrl:e.currentTarget.value})}/></label><label>{t('Repository')}<input required value={props.value.repositoryName} onInput={e=>patch({repositoryName:e.currentTarget.value})}/></label></Show>
 </fieldset>;
}

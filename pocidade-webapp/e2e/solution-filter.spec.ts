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
import {test,expect} from '@playwright/test';
import {solutionFilter} from '../src/solutionFilter';
const artifact={groupId:'com.braintribe.gm',artifactId:'gm-core-api',version:'2.0.139'};
test('solution matching supports Eclipse-style CamelCase and field-qualified patterns',()=>{
 for(const query of ['GCA','GCoA','com.braintribe.*:GCA#2.*',':GCA','#2.*','braintribe core #2.*',"'gm-core-api'",'*core*','gm-?ore-api'])expect(solutionFilter(query)(artifact),query).toBe(true);
 for(const query of ['CA','GCAM','#1.*','other.vendor:GCA',"'core'",'braintribe missing','gm-core-api.jar'])expect(solutionFilter(query)(artifact),query).toBe(false);
 expect(solutionFilter('RMo')({groupId:'x',artifactId:'resource-model',version:'1'})).toBe(true);
 expect(solutionFilter('core')({...artifact,artifactId:'different',groupId:'org.core'})).toBe(true);
 expect(solutionFilter('')({groupId:null,artifactId:null})).toBe(true);
 expect(solutionFilter('[core]')(artifact)).toBe(false);
});

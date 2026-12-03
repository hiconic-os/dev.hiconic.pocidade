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
import assert from 'node:assert/strict';
const origin=process.env.POCIDADE_URL || 'http://127.0.0.1:8097';
let checks=0;
async function get(path,options={}){return fetch(origin+path,{redirect:'manual',...options});}
for(const accept of ['application/json','application/yaml']){
 const r=await get('/maven/?action=help&accept='+encodeURIComponent(accept),{headers:{Accept:'text/html'}});
 assert.equal(r.status,200);assert.ok(r.headers.get('content-type').startsWith(accept));
 const body=await r.text();for(const term of ['GET','HEAD','OPTIONS','405','pageLimit','fetch'])assert.ok(body.includes(term),term);checks++;
}
let r=await get('/maven/?action=help');assert.match(await r.text(),/HTTP methods/);checks++;
r=await get('/maven/?accept=application/json',{headers:{'gm-action':'help'}});assert.equal(r.status,200);assert.ok((await r.json()).methods.GET);checks++;
r=await get('/maven/?endpoint.action=help&endpoint.accept=application/json',{headers:{Accept:'text/html'}});assert.equal(r.status,200);assert.ok((await r.json()).parameters.timeZone);checks++;
r=await get('/maven/?action=help&accept=application/json',{method:'HEAD'});assert.equal(r.status,200);assert.equal((await r.arrayBuffer()).byteLength,0);checks++;
r=await get('/maven/',{method:'OPTIONS'});assert.equal(r.status,204);assert.equal(r.headers.get('allow'),'GET, HEAD, PUT, OPTIONS');checks++;
for(const method of ['POST','DELETE']){
 r=await get('/maven/demo-open/?accept=application/json',{method});assert.equal(r.status,405);assert.equal(r.headers.get('allow'),'GET, HEAD, PUT, OPTIONS');assert.match((await r.json())._type,/UnsupportedOperation$/);checks++;
}
r=await get('/maven/demo-open/?accept=application/json',{method:'PUT'});assert.equal(r.status,400);assert.match((await r.json())._type,/InvalidArgument$/);checks++;
for(const query of ['action=unknown','timeZone=bad-zone','pageLimit=0']){
 r=await get('/maven/demo-open/?accept=application/json&'+query);assert.equal(r.status,400,query);assert.match((await r.json())._type,/InvalidArgument$/);checks++;
}
r=await get('/maven/demo-open/dev?accept=application/yaml&fetch=false');assert.equal(r.status,308);assert.match(r.headers.get('location'),/accept=application%2Fyaml/);assert.match(r.headers.get('location'),/fetch=false/);checks++;
r=await get('/maven/demo-open/dev/hiconic/public/public-library/1.0.0/?timeZone=Europe%2FBerlin');const html=await r.text();assert.match(html,/<svg/);assert.match(html,/\d{2}\.\d{2}\.\d{4} \d{2}:\d{2}:\d{2}/);assert.ok(html.indexOf('public-library-1.0.0.pom')<html.indexOf('public-library-1.0.0.jar'));checks++;
console.log(`Verified ${checks} endpoint controls/help/method/HTML assertions.`);

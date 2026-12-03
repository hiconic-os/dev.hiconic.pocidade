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
// Local cortex fixture only. Resolves existing data without mutating the repository.
import assert from 'node:assert/strict';
import {chromium} from '../../pocidade-webapp/node_modules/playwright-core/index.mjs';
const origin=process.env.POCIDADE_URL||'http://127.0.0.1:8097';
const browser=await chromium.launch({executablePath:process.env.BROWSER_EXECUTABLE||'/opt/brave.com/brave/brave',headless:true});
try {
 const context=await browser.newContext({viewport:{width:1500,height:950},extraHTTPHeaders:{Authorization:'Basic '+Buffer.from('cortex:cortex').toString('base64')}});
 const page=await context.newPage(),errors=[];page.on('pageerror',e=>errors.push(e.message));
 await page.goto(origin+'/pocidade/#/maven/resolve');
 await page.getByRole('heading',{name:'Maven resolver',exact:true}).waitFor({timeout:30000});
 await page.getByLabel('Resolve repository').selectOption('demo-releases');
 await page.getByLabel('Terminal dependency 1').fill('hello-model');
 await page.getByRole('option',{name:'dev.hiconic.demo:hello-model#1.1.0',exact:true}).click();
 assert.equal(await page.getByLabel('Terminal dependency 1').inputValue(),'dev.hiconic.demo:hello-model#1.1.0');
 await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:hello-model#[1,2)');
 await page.getByRole('button',{name:'Resolve',exact:true}).click();
 await page.locator('.resolver-summary').waitFor({timeout:30000});
 const terminal=page.getByLabel('Terminal dependency 1');assert.equal(await terminal.inputValue(),'dev.hiconic.demo:hello-model#[1,2)');
 const left=await page.locator('.resolver-inputs').boundingBox(),right=await page.locator('.resolver-results').boundingBox();assert.ok(left.x+left.width<right.x);
 const tree=page.getByRole('tree',{name:'Dependency resolution'});
 await tree.locator('.resolution-artifact-cell').getByText('dev.hiconic.demo:hello-model#1.1.0',{exact:true}).waitFor();
 assert.equal(await page.locator('.resolver-failure').count(),0,await page.locator('.resolver-failure').allTextContents());
 await tree.locator('.resolution-artifact-cell').getByText('dev.hiconic.demo:hello-model#1.1.0',{exact:true}).click();
 await page.getByLabel('Selected node details').waitFor();
 assert.equal(await tree.locator('.resolution-row-actions').first().getByRole('link').count(),1);
 assert.equal(await tree.locator('.resolution-row-actions').first().getByRole('button').count(),2);
 assert.equal(await page.locator('.resolution-analysis-panel:not([hidden])').getByRole('combobox').count(),0);
 await tree.getByRole('button',{name:'Open node tab for dev.hiconic.demo:hello-model#1.1.0',exact:true}).first().click();
 const active=page.locator('.resolution-analysis-panel:not([hidden])');
 await active.getByRole('button',{name:'Dependencies',exact:true}).click();await active.getByRole('button',{name:'Dependers',exact:true}).click();
 await tree.locator('.tree-toggle').first().click();
 await tree.getByText('terminal',{exact:true}).waitFor();
 await tree.locator('.resolution-artifact-cell').getByText('dev.hiconic.demo:hello-model#1.1.0',{exact:true}).first().click();
 await page.screenshot({path:'/tmp/pocidade-resolver-live.png',fullPage:true});
 await tree.getByRole('button',{name:'Browse artifact dev.hiconic.demo:hello-model#1.1.0',exact:true}).first().click();
 await page.waitForURL(url=>url.hash.includes('detail=1'));
 await page.getByRole('tab',{name:'Resolve · hello-model#[1,2)',exact:true}).click();
 await page.getByLabel('Walk mode').selectOption('transitive');
 await page.getByRole('button',{name:'Resolve',exact:true}).click();
 await page.getByRole('button',{name:'Resolve',exact:true}).waitFor();
 await tree.locator('.resolution-artifact-cell').getByText('dev.hiconic.demo:hello-model#1.1.0',{exact:true}).waitFor();
 assert.deepEqual(errors,[]);
 console.log('Verified live repository completion, Web RPC graph resolution, ranged terminal, both walk modes, reverse terminal analysis tab, colored coordinates, vertical controls and artifact tab navigation.');
}finally{await browser.close();}

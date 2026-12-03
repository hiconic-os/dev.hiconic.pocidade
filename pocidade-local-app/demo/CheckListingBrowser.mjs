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
// Run after assembling/starting the local demo; uses the webapp's Playwright dependency.
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {chromium} from '../../pocidade-webapp/node_modules/playwright-core/index.mjs';
const origin=process.env.POCIDADE_URL || 'http://127.0.0.1:8097';
const browser=await chromium.launch({executablePath:process.env.BROWSER_EXECUTABLE || '/opt/brave.com/brave/brave',headless:true});
const context=await browser.newContext({locale:'de-DE',timezoneId:'Europe/Berlin',viewport:{width:1600,height:800}});
const page=await context.newPage(),errors=[];page.on('pageerror',error=>errors.push(error.message));
const base='/maven/demo-open/';
async function scan(){
 const links=await page.locator('[href]').evaluateAll(nodes=>nodes.map(node=>({url:node.getAttribute('href'),row:!!node.closest('tbody tr')})));
 assert.ok(links.length);assert.ok(links.every(link=>link.row && !link.url.includes('?') && link.url.startsWith('/maven/demo-open/')));
 assert.equal(await page.locator('nav a').count(),0);
}
try{
 await page.goto(origin+base+'dev/hiconic/public/public-library/1.0.0/?fetch=false&pageLimit=50&pageOffset=0');
 await page.waitForURL(url=>url.searchParams.get('timeZone')==='Europe/Berlin');
 await page.waitForFunction(()=>document.querySelector('[data-time-zone]')?.dataset.timeZone==='Europe/Berlin');
 assert.deepEqual(await page.locator('nav button').allTextContents(),['root','dev','hiconic','public','public-library','1.0.0']);await scan();
 assert.equal(await page.locator('nav').textContent(),'root/dev.hiconic.public:public-library#1.0.0');
 assert.equal(await page.locator('nav').evaluate(nav=>{const range=document.createRange();range.setStartBefore(nav.querySelectorAll('button')[1]);range.setEndAfter(nav.lastChild);const selection=window.getSelection();selection.removeAllRanges();selection.addRange(range);const copied=selection.toString();selection.removeAllRanges();return copied;}),'dev.hiconic.public:public-library#1.0.0');

 assert.deepEqual(await page.locator('nav button').evaluateAll(nodes=>nodes.map(node=>node.dataset.directoryUrl)),[base,base+'dev/',base+'dev/hiconic/',base+'dev/hiconic/public/',base+'dev/hiconic/public/public-library/',base+'dev/hiconic/public/public-library/1.0.0/']);
 assert.ok((await page.locator('tbody tr').first().innerText()).includes('.pom'));
 assert.ok(await page.locator('[data-bytes]').first().getAttribute('aria-label'));
 await context.grantPermissions(['clipboard-read','clipboard-write'],{origin});
 const checksum=page.locator('tbody tr').first().locator('[data-checksum]');
 const digest=await checksum.getAttribute('data-checksum');assert.match(digest,/^[a-f0-9]{64}$/);assert.equal(await checksum.textContent(),digest);assert.ok((await checksum.getAttribute('title')).includes(digest));
 const pomResponse=await context.request.get(origin+await page.locator('tbody tr a').first().getAttribute('href'));
 assert.equal(createHash('sha256').update(await pomResponse.body()).digest('hex'),digest);
 await checksum.click();await page.waitForFunction(()=>document.getElementById('copy-status').textContent==='SHA-256 copied.');assert.equal(await page.evaluate(()=>navigator.clipboard.readText()),digest);
 const wide=await page.locator('tbody tr').first().evaluate(row=>{const cells=row.querySelectorAll('td'),hash=row.querySelector('[data-checksum]');return {name:cells[0].getBoundingClientRect().width,hash:hash.getBoundingClientRect().width,full:hash.scrollWidth<=hash.clientWidth};});
 assert.ok(wide.full,'full hash should fit on desktop');
 const bottoms=await page.locator('tbody tr').first().locator('td').evaluateAll(cells=>cells.map(cell=>cell.getBoundingClientRect().bottom));assert.ok(Math.max(...bottoms)-Math.min(...bottoms)<0.1,'native table row borders must align');
 const baselines=await page.locator('tbody tr').first().evaluate(row=>[row.querySelector('a'),row.querySelector('.kind'),row.querySelector('[data-bytes]'),row.querySelector('time'),row.querySelector('[data-checksum]')].map(node=>{const probe=document.createElement('span');probe.style.cssText='display:inline-block;width:0;height:0;vertical-align:baseline';node.append(probe);const top=probe.getBoundingClientRect().top;probe.remove();return top;}));
 assert.ok(Math.max(...baselines)-Math.min(...baselines)<1,'all row text should share one baseline');

 const nameSizing=await page.locator('tbody').evaluate(body=>{const rows=[...body.querySelectorAll('tr')];return {width:rows[0].querySelector('td').getBoundingClientRect().width,content:Math.max(...rows.map(row=>{const range=document.createRange();range.selectNodeContents(row.querySelector('td'));return range.getBoundingClientRect().width;}))};});
 assert.ok(Math.abs(nameSizing.width-nameSizing.content-18)<2,'name column should fit its longest filename plus padding');

 await page.setViewportSize({width:2000,height:800});
 const expanded=await page.locator('tbody tr').first().locator('td').first().boundingBox();assert.ok(Math.abs(expanded.width-wide.name)<1,'filename should stay content-sized when more space is available');
 await page.setViewportSize({width:850,height:800});
 const narrow=await page.locator('tbody tr').first().evaluate(row=>{const cells=row.querySelectorAll('td'),hash=row.querySelector('[data-checksum]');return {name:cells[0].getBoundingClientRect().width,hash:hash.getBoundingClientRect().width,truncated:hash.scrollWidth>hash.clientWidth,overflow:document.documentElement.scrollWidth>innerWidth};});
 assert.ok(narrow.truncated,'hash should truncate when space is tight');assert.ok(narrow.hash<wide.hash);assert.ok(!narrow.overflow,'table should fit the viewport');
 assert.equal(await checksum.getAttribute('data-checksum'),digest);await checksum.click();assert.equal(await page.evaluate(()=>navigator.clipboard.readText()),digest);
 await page.setViewportSize({width:1600,height:800});


 await page.locator('nav button').filter({hasText:/^public-library$/}).click();
 await page.waitForURL(url=>url.pathname.endsWith('/public-library/'));
 assert.equal(new URL(page.url()).searchParams.get('fetch'),'false');assert.equal(new URL(page.url()).searchParams.get('pageLimit'),'50');assert.equal(new URL(page.url()).searchParams.has('pageOffset'),false);await scan();
 await page.goto(origin+base+'dev/hiconic/public/public-library/?timeZone=Asia%2FTokyo&pageLimit=1');
 await page.getByRole('button',{name:'Next',exact:true}).click();await page.waitForURL(url=>url.searchParams.get('pageOffset')==='1');await scan();
 await page.getByRole('button',{name:'Use Europe/Berlin',exact:true}).click();await page.waitForURL(url=>url.searchParams.get('timeZone')==='Europe/Berlin');
 await page.locator('nav button').filter({hasText:/^public$/}).click();await page.waitForURL(url=>url.pathname===base+'dev/hiconic/public/');await scan();
 await page.locator('nav button').filter({hasText:/^hiconic$/}).click();await page.waitForURL(url=>url.pathname===base+'dev/hiconic/');await scan();
 await page.locator('nav button').filter({hasText:/^dev$/}).click();await page.waitForURL(url=>url.pathname===base+'dev/');await scan();
 await page.locator('nav button').filter({hasText:/^root$/}).click();await page.waitForURL(url=>url.pathname===base);await scan();
 await page.getByRole('button',{name:'Help',exact:true}).click();await page.waitForURL(url=>url.searchParams.get('action')==='help');assert.ok((await page.textContent('body')).includes('HTTP methods'));
 await page.goto(origin+base+'dev/?timeZone=');await page.waitForURL(url=>url.searchParams.get('timeZone')==='Europe/Berlin');await scan();
 assert.deepEqual(errors,[]);console.log('Verified semantic breadcrumbs, canonical scanner-only links, browser zone, navigation, pagination, sizes and help in a real browser.');
}finally{await browser.close();}

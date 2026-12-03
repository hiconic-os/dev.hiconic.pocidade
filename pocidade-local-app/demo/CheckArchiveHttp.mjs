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
// Run against the seeded local demo. Archive inspection never changes canonical Maven download links.
import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import {chromium} from '../../pocidade-webapp/node_modules/playwright-core/index.mjs';
const origin=process.env.POCIDADE_URL||'http://127.0.0.1:8097';
const directory='/maven/demo-open/dev/hiconic/public/public-library/1.0.0/';
const filename='public-library-1.0.0.jar',path=directory+filename;
const browser=await chromium.launch({executablePath:process.env.BROWSER_EXECUTABLE||'/opt/brave.com/brave/brave',headless:true});
try {
 const page=await browser.newPage({viewport:{width:1396,height:900}}),errors=[];page.on('pageerror',e=>errors.push(e.message));
 await page.goto(origin+directory+'?timeZone=Europe%2FBerlin');
 const link=page.getByRole('link',{name:filename,exact:true});assert.equal(await link.getAttribute('href'),path);
 const [original]=await Promise.all([page.waitForEvent('download'),link.click()]);assert.equal(original.suggestedFilename(),filename);assert.ok((await readFile(await original.path())).length>0);
 await page.getByRole('button',{name:'Browse archive '+filename,exact:true}).click();await page.waitForURL(u=>u.searchParams.get('action')==='archive');
 await page.getByRole('button',{name:'META-INF/',exact:true}).click();await page.waitForURL(u=>u.searchParams.get('archivePath')==='META-INF/');
 await page.getByRole('button',{name:'MANIFEST.MF',exact:true}).click();await page.waitForURL(u=>u.searchParams.get('archivePath')==='META-INF/MANIFEST.MF');assert.match(await page.locator('pre').innerText(),/Manifest-Version/);
 await page.screenshot({path:'/tmp/pocidade-http-archive.png',fullPage:true});
 const [entry]=await Promise.all([page.waitForEvent('download'),page.getByRole('button',{name:'Download entry',exact:true}).click()]);assert.equal(entry.suggestedFilename(),'MANIFEST.MF');assert.match(await readFile(await entry.path(),'utf8'),/Manifest-Version/);
 await page.getByRole('button',{name:'Repository',exact:true}).click();await page.waitForURL(u=>u.pathname===directory && !u.searchParams.has('action'));
 assert.equal(await page.locator('[href]').evaluateAll(nodes=>nodes.filter(n=>!n.closest('tbody tr')).length),0);
 for(const accept of ['application/json','application/yaml']) {
  const r=await fetch(origin+path+'?action=archive&archivePath=META-INF%2FMANIFEST.MF&accept='+encodeURIComponent(accept));assert.equal(r.status,200);assert.ok(r.headers.get('content-type').startsWith(accept));const text=await r.text();assert.match(text,/ArchivePathInventory/);assert.match(text,/Manifest-Version/);
 }
 let r=await fetch(origin+path+'?action=archive&accept=application/json&pageLimit=1');assert.equal(r.status,200);const root=await r.json();assert.equal(root.entries.length,1);assert.equal(root.hasMore,true);
 r=await fetch(origin+path+'?action=archive&archivePath=..%2Fbad&accept=application/json');assert.equal(r.status,400);assert.match((await r.json())._type,/InvalidArgument$/);
 r=await fetch(origin+path+'?action=archive&archivePath=absent.txt&accept=application/json');assert.equal(r.status,404);
 r=await fetch(origin+path+'?action=archiveDownload&archivePath=META-INF%2FMANIFEST.MF');assert.equal(r.status,200);assert.equal(r.headers.get('x-checksum-sha256'),null);assert.match(r.headers.get('content-disposition'),/MANIFEST.MF/);assert.match(await r.text(),/Manifest-Version/);
 r=await fetch(origin+path+'?action=archive&accept=application/unsupported');assert.equal(r.status,406);assert.match((await r.json())._type,/InvalidArgument$/);
 r=await fetch(origin+path+'?action=archive',{method:'HEAD'});assert.equal(r.status,200);assert.ok(Number(r.headers.get('content-length'))>0);assert.equal((await r.arrayBuffer()).byteLength,0);assert.match(r.headers.get('cache-control'),/no-store/);
 assert.deepEqual(errors,[]);console.log('Verified normal archive downloads, explicit Browse navigation, directory/entry preview, entry downloads, JSON/YAML, pagination, HEAD, safe paths and unchanged Maven hrefs.');
}finally{await browser.close();}

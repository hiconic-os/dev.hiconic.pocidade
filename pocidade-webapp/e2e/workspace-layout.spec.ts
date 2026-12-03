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

test('import shares resolver colors, aligned controls and viewport allocation',async({page})=>{
 await page.setViewportSize({width:1600,height:1000});await page.goto('/e2e.html?imports=1#/maven/resolve');const skin=await page.locator('.resolver-inputs').evaluate(el=>{const s=getComputedStyle(el);return [s.backgroundColor,s.padding,s.borderColor,s.borderRadius];});await page.goto('/e2e.html?imports=1#/imports');const controls=page.locator('.dependency-import-workspace .workspace-controls');expect(await controls.evaluate(el=>{const s=getComputedStyle(el);return [s.backgroundColor,s.padding,s.borderColor,s.borderRadius];})).toEqual(skin);await expect(page.locator('.workspace-heading:visible')).toHaveCount(0);const tabs=(await page.locator('.workspace-tabs').boundingBox())!,box=(await controls.boundingBox())!;expect(Math.abs(box.y-tabs.y-tabs.height)).toBeLessThan(2);const fields=controls.locator('.import-repository-field>div,fieldset>label>select,fieldset>label>input');const positions=await fields.evaluateAll(els=>els.map(e=>e.getBoundingClientRect().left));expect(Math.max(...positions)-Math.min(...positions)).toBeLessThan(2);await expect(controls.getByRole('button',{name:'Prepare import',exact:true})).toBeVisible();const splitter=page.getByRole('separator',{name:'Resize import controls'});await splitter.focus();await splitter.press('ArrowRight');await expect(splitter).toHaveAttribute('aria-valuenow','31');await page.screenshot({path:'/tmp/pocidade-import-layout.png',fullPage:true});
});

test('search filters align, results scroll independently and controls collapse without replacing the table',async({page})=>{
 const errors:string[]=[];page.on('pageerror',error=>errors.push(error.message));await page.setViewportSize({width:1600,height:900});await page.goto('/e2e.html#/maven/artifacts');await expect.poll(()=>page.locator('.artifact-row').count()).toBeGreaterThanOrEqual(25);await expect(page.locator('.workspace-heading:visible')).toHaveCount(0);const controls=page.locator('.artifact-search-layout .workspace-controls');const inputs=controls.locator('input,select');const positions=await inputs.evaluateAll(els=>els.map(e=>e.getBoundingClientRect().left));expect(Math.max(...positions)-Math.min(...positions)).toBeLessThan(2);const scroll=page.locator('.search-results-scroll');await scroll.evaluate(el=>el.scrollTop=el.scrollHeight);await expect.poll(()=>page.locator('.artifact-row').count()).toBeGreaterThanOrEqual(50);expect((await page.locator('.artifact-row').first().boundingBox())!.height).toBeLessThan(42);await page.locator('.artifact-table').first().evaluate(el=>(window as any).layoutTable=el);await controls.getByRole('button',{name:'Hide controls',exact:true}).click();await expect(controls).not.toBeVisible();expect(await page.locator('.artifact-table').first().evaluate(el=>el===(window as any).layoutTable)).toBe(true);await page.getByRole('button',{name:'Show controls',exact:true}).click();await expect(controls).toBeVisible();await controls.getByLabel('Search artifacts',{exact:true}).fill('artifact-00');await controls.getByRole('button',{name:'Search',exact:true}).click();await expect(page).toHaveURL(/q=artifact-00/);await expect(page.locator('.artifact-row')).toHaveCount(10);expect(await page.evaluate(()=>document.documentElement.scrollHeight-window.innerHeight)).toBeLessThanOrEqual(2);expect(errors).toEqual([]);await page.screenshot({path:'/tmp/pocidade-search-layout.png',fullPage:true});
});

test('repositories use one compact toolbar and keep pagination outside the scrolling table',async({page})=>{
 await page.setViewportSize({width:1500,height:700});await page.goto('/e2e.html?picker=1#/maven');await expect(page.locator('.repository-list tbody tr')).toHaveCount(50);await expect(page.locator('.workspace-heading:visible')).toHaveCount(0);await expect(page.locator('.repository-list h1,.repository-list h2')).toHaveCount(0);const toolbar=(await page.locator('.repository-toolbar').boundingBox())!,tabs=(await page.locator('.workspace-tabs').boundingBox())!;expect(toolbar.y-tabs.y-tabs.height).toBeLessThan(2);const footer=(await page.locator('.repository-list>.pagination').boundingBox())!;await page.locator('.repository-list>.table-wrap').evaluate(el=>el.scrollTop=el.scrollHeight);expect((await page.locator('.repository-list>.pagination').boundingBox())!.y).toBe(footer.y);expect(await page.evaluate(()=>document.documentElement.scrollHeight-window.innerHeight)).toBeLessThanOrEqual(2);await page.screenshot({path:'/tmp/pocidade-repositories-layout.png',fullPage:true});
});

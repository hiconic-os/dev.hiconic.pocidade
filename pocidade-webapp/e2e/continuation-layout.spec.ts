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
const route='/e2e.html?progress=1&continuation=1#/syncs?repo=progress-repo&job=progress-fixture';
test('resumed histories show one chronological timeline and keep phase counters frozen',async({page})=>{
 await page.setViewportSize({width:1440,height:650});await page.goto(route);const run=page.locator('.deletions-panel:not([hidden])'),log=run.getByRole('region',{name:'Operation steps',exact:true});await expect(run.locator('.operation-detail>.section-heading .operation-status')).toHaveText('completed');await expect(page.locator('nav a[href="#/maven"]')).not.toHaveClass(/active/);await expect(log.getByText('Restore saved inventory',{exact:true})).toBeVisible();await expect(log.getByText('100 files transferred · 3 entries skipped',{exact:true})).toBeVisible();await expect(log.locator('ol.operation-timeline')).toHaveCount(1);await expect(log.locator('li.operation-step')).toHaveCount(33);
 await expect(log.locator('.operation-previous')).toHaveCount(0);await expect(log.getByText('Interrupted earlier; execution continued',{exact:true})).toBeVisible();await expect(log.getByText('20 files transferred · 1 entries skipped',{exact:true})).toBeVisible();const body=run.getByRole('tabpanel',{name:'Activity',exact:true});expect(await body.evaluate(el=>el.scrollHeight>el.clientHeight)).toBe(true);await body.evaluate(el=>el.scrollTop=el.scrollHeight);expect(await body.evaluate(el=>el.scrollTop)).toBeGreaterThan(300);await expect(run.getByRole('button',{name:'Run again',exact:true}).locator('svg')).toHaveCount(1);await page.screenshot({path:'/tmp/pocidade-continuation-layout.png',fullPage:true});
});
test('short and narrow viewports bound the frame, retain sidebar actions and switch run panes',async({page})=>{
 await page.goto(route);await page.locator('details[data-package="administration"]>summary').click();for(const [width,height] of [[1440,650],[1000,600],[720,650],[700,500]]){await page.setViewportSize({width,height});const run=page.locator('.deletions-panel:not([hidden])'),body=run.getByRole('tabpanel',{name:'Activity',exact:true});await expect(body).toBeVisible();const box=await body.boundingBox();expect(box!.y+box!.height).toBeLessThanOrEqual(height);if(box!.height<80)await page.screenshot({path:"/tmp/pocidade-layout-small-debug.png",fullPage:true});expect(box!.height,JSON.stringify({width,height,box})).toBeGreaterThan(40);expect(await page.locator('body').evaluate(el=>el.scrollHeight)).toBeLessThanOrEqual(height);const aside=page.locator('aside');await aside.locator('nav').evaluate(el=>el.scrollTop=el.scrollHeight);await expect(aside.getByRole('button',{name:'Check connection',exact:true})).toBeVisible();const bottom=(await aside.getByRole('button',{name:'Check connection',exact:true}).boundingBox())!;expect(bottom.y+bottom.height).toBeLessThanOrEqual((await aside.boundingBox())!.y+(await aside.boundingBox())!.height);if(width<=850){await run.getByRole('button',{name:'Show inputs',exact:true}).click();await expect(run.getByRole('textbox',{name:'Rule expression',exact:true})).toBeVisible();await expect(body).toBeHidden();await run.getByRole('button',{name:'Show progress',exact:true}).click();await expect(body).toBeVisible();}}
 await page.screenshot({path:'/tmp/pocidade-continuation-narrow.png',fullPage:true});
});
test('checkpoint restoration stays inside the active transfer phase with its own counters',async({page})=>{
 await page.goto('/e2e.html?progress=1&restoring=1#/syncs?repo=progress-repo&job=progress-fixture');const log=page.getByRole('region',{name:'Operation steps',exact:true});await expect(log.locator('li')).toHaveCount(1);await expect(log.getByText('Scan and transfer artifact parts',{exact:true})).toBeVisible();await expect(log.getByText('Restore saved inventory',{exact:true})).toBeVisible();await expect(log).toContainText('20 saved pages processed');await expect(log).toContainText('5000 saved inventory entries restored');await expect(log).toContainText('Continued from checkpoint at');await expect(log.locator('progress')).toHaveAttribute('max','10');await expect(log.locator('progress')).toHaveAttribute('value','8');
});

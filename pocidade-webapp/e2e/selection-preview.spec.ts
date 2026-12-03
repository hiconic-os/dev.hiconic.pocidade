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
test('frozen selection uses compact rows, infinite paging and a bounded explanation dialog',async({page})=>{
 await page.setViewportSize({width:1450,height:800});await page.goto('/e2e.html?progress=1&planned=1&selectionMany=1#/syncs?repo=progress-repo&job=progress-fixture');await page.getByRole('tab',{name:'Selection',exact:true}).click();const selection=page.getByRole('tabpanel',{name:'Selection',exact:true}),rows=selection.locator('tbody tr'),list=selection.locator('.sync-plan-rows');await expect.poll(()=>rows.count()).toBeGreaterThan(5);expect(await rows.count()).toBeLessThan(220);expect((await rows.first().boundingBox())!.height).toBeLessThan(45);await expect(selection.locator('tbody details,tbody pre')).toHaveCount(0);const initial=await rows.count(),footer=(await selection.locator('.sync-plan-footer').boundingBox())!;await list.evaluate(el=>el.scrollTop=el.scrollHeight);await expect.poll(()=>rows.count()).toBeGreaterThan(initial);expect((await selection.locator('.sync-plan-footer').boundingBox())!.y).toBe(footer.y);
 await selection.getByRole('textbox',{name:'Filter',exact:true}).fill('library-219');await expect(rows).toHaveCount(1);const button=selection.getByRole('button',{name:'Selection reason for dev.example:library-219#1.0',exact:true});await button.click();const dialog=page.getByRole('dialog',{name:'Selection reason',exact:true});await expect(dialog).toContainText('dev.example:library-219#1.0');await expect(dialog.locator('.selection-evidence>li')).toHaveCount(2);await expect(dialog.locator('details')).not.toHaveAttribute('open');await page.screenshot({path:'/tmp/pocidade-selection-reason-dialog.png',fullPage:true});await page.keyboard.press('Escape');await expect(dialog).toHaveCount(0);await expect(button).toBeFocused();await expect(selection.getByRole('textbox',{name:'Filter',exact:true})).toHaveValue('library-219');await expect.poll(()=>page.evaluate(()=>(window as any).planRequests.at(-1).offset)).toBe(0);await expect(selection.locator('a[href*="artifact=library-219"]')).toBeVisible();await page.screenshot({path:'/tmp/pocidade-selection-compact.png',fullPage:true});
});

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
test('navigation groups are independent from tabs, compact and remembered',async({page})=>{
 const errors:string[]=[];page.on('pageerror',e=>errors.push(e.message));await page.goto('/e2e.html#/maven');
 const nav=page.getByRole('navigation',{name:'Workspace navigation'}),npm=nav.locator('details[data-package="npm"]'),admin=nav.locator('details[data-package="administration"]');
 await expect(npm).not.toHaveAttribute('open','');await expect(admin).not.toHaveAttribute('open','');await expect(nav.getByRole('link',{name:'Repositories',exact:true})).toBeVisible();await expect(page.locator('.brand small')).toHaveCount(0);await expect(page.locator('.sidebar-global .nav-label')).toHaveCount(0);
 await npm.locator('summary').click();await nav.getByRole('link',{name:'Search NPM packages',exact:true}).click();await expect(page.getByRole('heading',{name:'NPM support is planned'})).toBeVisible();await npm.locator('summary').click();await expect(npm).not.toHaveAttribute('open','');
 await page.getByRole('tab',{name:'Repositories',exact:true}).click();await expect(npm).not.toHaveAttribute('open','');await expect(nav.locator('a.active')).toHaveCount(0);
 await admin.locator('summary').focus();await admin.locator('summary').press('Enter');await expect(admin).toHaveAttribute('open','');await expect(admin.getByRole('button',{name:'Activity log',exact:true})).toBeVisible();
 await page.reload();await expect(admin).toHaveAttribute('open','');await expect(npm).not.toHaveAttribute('open','');
 const language=await page.locator('.sidebar-global').getByRole('combobox',{name:'Language',exact:true}).boundingBox(),help=await page.locator('.sidebar-global').getByRole('button',{name:'Help',exact:true}).boundingBox();expect(Math.abs(language!.y+language!.height/2-help!.y-help!.height/2)).toBeLessThan(1);
 const maven=nav.locator('details[data-package="maven"]');await maven.locator('summary').click();await expect(nav.getByRole('link',{name:'Repositories',exact:true})).toBeHidden();await page.reload();await expect(maven).not.toHaveAttribute('open','');await maven.locator('summary').focus();await maven.locator('summary').press('Enter');await expect(nav.getByRole('link',{name:'Repositories',exact:true})).toBeVisible();
 await admin.locator('summary').click();expect(await nav.evaluate(el=>el.scrollHeight<=el.clientHeight)).toBe(true);await expect(page.getByLabel('Global status')).toContainText('Pocidade Repository');expect(errors).toEqual([]);
 await page.screenshot({path:'test-results/navigation-compact.png',fullPage:true});
});
test('navigation scrollbar reaches the splitter while utilities stay in view',async({page})=>{
 await page.setViewportSize({width:1100,height:530});await page.goto('/e2e.html#/maven');const aside=page.locator('.shell>aside'),nav=aside.locator('nav');await nav.locator('details[data-package="administration"]>summary').click();await nav.locator('details[data-package="npm"]>summary').click();expect(await nav.evaluate(el=>el.scrollHeight>el.clientHeight)).toBe(true);
 const box=(await nav.boundingBox())!,divider=(await page.getByRole('separator',{name:'Resize navigation',exact:true}).boundingBox())!;expect(Math.abs(box.x+box.width-divider.x)).toBeLessThanOrEqual(1);await expect(aside.getByRole('combobox',{name:'Language',exact:true})).toBeInViewport();await expect(aside.getByRole('button',{name:'Help',exact:true})).toBeInViewport();await nav.evaluate(el=>el.scrollTop=el.scrollHeight);await expect(nav.getByRole('button',{name:'Check connection',exact:true})).toBeInViewport();
});

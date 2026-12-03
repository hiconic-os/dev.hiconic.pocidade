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
test('saved rule selection is a URL-backed search filter and can be cleared in the shared chooser',async({page})=>{
 await page.goto('/e2e.html?rules=1#/maven/artifacts');const filter=page.getByRole('group',{name:'Search rule',exact:true});await page.getByRole('button',{name:'Choose search rule',exact:true}).click();const picker=page.getByRole('dialog',{name:'Choose selection rule',exact:true});await picker.getByRole('button',{name:'Shared groups',exact:false}).click();await picker.getByRole('button',{name:'Use selected rule',exact:true}).click();await expect(filter).toContainText('Shared groups');await expect(page).not.toHaveURL(/rule=groups-id/);await page.getByRole('button',{name:'Search',exact:true}).click();await expect(page).toHaveURL(/rule=groups-id/);await expect.poll(()=>page.evaluate(()=>(window as any).searchRules.at(-1))).toBe('groups-id');await expect(page.getByText('Try another search or repository filter.',{exact:true})).toBeVisible();await page.getByRole('combobox',{name:'Show',exact:true}).selectOption('versions');await expect(page).toHaveURL(/rule=groups-id/);await expect(filter).toContainText('Shared groups');await page.reload();await expect(filter).toContainText('Shared groups');await page.getByRole('button',{name:'Choose search rule',exact:true}).click();await picker.getByRole('button',{name:'No rule — all eligible artifacts',exact:true}).click();await page.getByRole('button',{name:'Search',exact:true}).click();await expect(page).not.toHaveURL(/rule=/);await expect.poll(()=>page.evaluate(()=>(window as any).searchRules.at(-1))).toBe(null);await expect(page.getByRole('alert')).toHaveCount(0);await page.screenshot({path:'/tmp/pocidade-search-rule-filter.png',fullPage:true});
});

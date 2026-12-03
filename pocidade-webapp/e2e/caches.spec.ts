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
import {test,expect} from "@playwright/test";
import {answerConfirmation} from "./confirmation";
test("cache administration owns a stable tab and purges only after application confirmation",async({page})=>{
 await page.goto("/e2e.html#/caches");await expect(page.getByRole("heading",{name:"Memory caches",exact:true}).first()).toBeVisible();await expect(page.locator(".cache-statistics")).toContainText("125");
 await expect(page.getByRole("checkbox",{name:"Across all replicas",exact:true})).toBeChecked();await expect(page.getByRole("checkbox",{name:"Rebuild shared parsed documents",exact:true})).not.toBeChecked();
 await page.getByRole("button",{name:"Clear caches",exact:true}).click();await expect(page.getByRole("dialog")).toBeVisible();expect(await page.evaluate(()=>(window as any).cachePurges??[])).toEqual([]);await answerConfirmation(page);
 await expect.poll(()=>page.evaluate(()=>(window as any).cachePurges)).toEqual([{documents:false,cluster:true}]);await expect(page.getByRole("status")).toContainText("Cached information discarded");
 await page.getByRole("link",{name:"Repositories",exact:true}).click();await page.getByRole("tab",{name:/Memory caches/}).click();await expect(page.locator(".cache-statistics")).toBeVisible();
 await page.screenshot({path:"test-results/cache-administration.png",fullPage:true});
});

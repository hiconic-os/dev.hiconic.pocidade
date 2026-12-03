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
test("cleanup keeps controls fixed, pages its snapshot and opens artifact links in separate tabs",async({page})=>{
 await page.setViewportSize({width:1440,height:1000});await page.goto("/e2e.html?cleanup=1#/cleanup?preview=fixture-preview&policy=development-retention");
 const panel=page.locator('.cleanup-panel:not([hidden])');await expect(panel.getByRole("table",{name:"Cleanup preview"})).toBeVisible();await expect(panel.getByRole("row")).toHaveCount(51);
 await expect(panel.getByText("Protected by repository view production-release",{exact:true})).toBeVisible();
 await panel.getByRole("button",{name:"Load more",exact:true}).click();await expect.poll(()=>page.evaluate(()=>(window as any).cleanupEntryRequests.some((r:any)=>r.offset===50))).toBe(true);
 await panel.getByRole("button",{name:"Candidates 40",exact:true}).click();await expect(panel.locator("tbody tr")).toHaveCount(40);
 await panel.getByRole("textbox",{name:"Search preview"}).fill("library-010");await expect(panel.locator("tbody tr")).toHaveCount(1);
 await panel.getByRole("textbox",{name:"Search preview"}).clear();await panel.getByRole("button",{name:"All 120",exact:true}).click();
 await panel.getByRole("tab",{name:"Protection sources",exact:true}).click();await panel.getByRole("button",{name:"Add view artifact",exact:true}).click();
 const scroll=panel.locator(".cleanup-editor-scroll");await scroll.evaluate(e=>e.scrollTop=e.scrollHeight);await expect(panel.getByRole("button",{name:"Save and preview"})).toBeInViewport();await expect(panel.getByRole("tab",{name:"Rule",exact:true})).toBeInViewport();
 await panel.getByRole("tab",{name:"Rule",exact:true}).click();
 const separator=panel.getByRole("separator",{name:"Resize column"}).first();await separator.focus();await separator.press("ArrowRight");
 await page.screenshot({path:"/tmp/pocidade-cleanup-workspace.png",fullPage:true});
 await panel.locator("tbody tr").first().getByRole("link").first().click();await expect(page.locator('.search-tab[role="presentation"]')).toHaveCount(2);
});
test("cleanup saves policies, keeps preview runs in tabs and opens contextual help",async({page})=>{
 await page.goto("/e2e.html?cleanup=1#/cleanup");const panel=()=>page.locator('.cleanup-panel:not([hidden])');
 await panel().getByRole("button",{name:"development-retention demo-releases"}).click();await panel().getByRole("button",{name:"Preview",exact:true}).click();
 await expect(panel().getByRole("table",{name:"Cleanup preview"})).toBeVisible();await expect(page.locator('.search-tab[role="presentation"]')).toHaveCount(2);
 await panel().getByRole("tab",{name:"Rule",exact:true}).click();await panel().getByRole("spinbutton").fill("30");await panel().getByRole("button",{name:"Save and preview"}).click();await expect(page.locator('.search-tab[role="presentation"]')).toHaveCount(3);
 await expect.poll(()=>page.evaluate(()=>(window as any).savedCleanupPolicy?.minimumAgeDays)).toBe(30);
 await panel().getByRole("textbox",{name:"Search preview"}).focus();await page.keyboard.press("F1");await expect(page.getByRole("heading",{name:"Cleanup preview",exact:true})).toBeVisible();
});

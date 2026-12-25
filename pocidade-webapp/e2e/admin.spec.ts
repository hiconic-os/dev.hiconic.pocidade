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
import {beginAccessRule,insertAccessRule,addRole} from './access-policy-navigation';
import {tableAction} from './row-actions';
import {saveAndShowRepositories} from "./repository-navigation";
import {answerConfirmation} from "./confirmation";
import { readFile } from "node:fs/promises";
import { test, expect } from "@playwright/test";
test("creates a repository and exposes a distinct NPM section", async ({ page }) => {
  const errors: string[] = []; page.on("pageerror", e => errors.push(e.message));
  await page.goto("/e2e.html#/maven"); await page.getByRole("button", { name: "Create repository" }).click();
  await page.getByLabel("Name", { exact: true }).fill("releases");
  await page.getByLabel("Description", { exact: true }).fill("Published artifacts");
  await saveAndShowRepositories(page);
  await expect(page.getByRole("cell", { name: "releases", exact: true })).toBeVisible();
  await page.screenshot({ path: "test-results/repo-admin.png", fullPage: true });
  await page.locator('details[data-package="npm"]>summary').click();await page.getByRole("link", { name: "Search NPM packages", exact:true }).click();
  await expect(page.getByRole("heading", { name: "NPM support is planned" })).toBeVisible();
  expect(errors).toEqual([]);
});
test("keeps repository rules explicit without a global access-rule editor", async ({ page }) => {
  await page.goto("/e2e.html#/maven");await page.locator('details[data-package="administration"]>summary').click();await expect(page.getByRole('link',{name:'Global access rules',exact:true})).toHaveCount(0);
  await page.getByRole('button',{name:'Create repository',exact:true}).click();await page.getByLabel('Name',{exact:true}).fill('explicit-readers');await page.getByRole('tab',{name:'Access rules',exact:false}).click();await expect(page.locator('.access-recovery-note')).toContainText('Content access and operations still require matching repository rules.');
  const rule=await beginAccessRule(page);await rule.getByLabel('Name',{exact:true}).fill('Readers');await addRole(rule,'developer');await addRole(rule,'ci');await insertAccessRule(page);await saveAndShowRepositories(page);
  await page.getByRole('row').filter({has:page.getByRole('cell',{name:'explicit-readers',exact:true})}).getByRole('button',{name:'Manage',exact:true}).click();await page.getByRole('tab',{name:'Access rules',exact:false}).click();await expect(page.locator('.access-rule-fields .role-token')).toHaveText(['developer','ci']);
});
test("keeps the form and displays a reason after save failure", async ({ page }) => {
  await page.goto("/e2e.html#/maven"); await page.getByRole("button", { name: "Create repository" }).click();
  await page.getByLabel("Name", { exact: true }).fill("fail");
  await page.getByRole("button", { name: "Save repository", exact: true }).click();
  await expect(page.getByRole("alert")).toContainText("This configuration changed");
  await page.getByRole("button", { name: "Dismiss notification" }).click();
  await expect(page.getByRole("alert")).toHaveCount(0);
  await page.locator('details[data-package="administration"]>summary').click();await page.getByRole("button", { name: "Activity log", exact: true }).click();
  await page.getByText("Technical details", { exact: true }).click();
  await expect(page.getByRole("dialog", { name: "Activity log" })).toContainText("RepositoryRevisionConflict");
  await page.getByRole("button", { name: "Close activity log" }).click();
  await expect(page.getByLabel("Name", { exact: true })).toHaveValue("fail");
});

test("offers login when no session exists", async ({ page }) => {
  await page.goto("/e2e.html?session=missing");
  await expect(page.getByRole("heading", { name: "Sign in to Pocidade" })).toBeVisible();
  await expect(page.locator(".access-card").getByRole("link", { name: "Sign in" })).toBeVisible();
  await expect(page.getByRole("button", { name: "Create repository" })).toHaveCount(0);
});

test("offers login when the transport rejects an expired session", async ({ page }) => {
  await page.goto("/e2e.html?session=expired");
  await expect(page.getByRole("heading", { name: "Sign in to Pocidade" })).toBeVisible();
  await expect(page.locator(".access-card").getByRole("link", { name: "Sign in" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Connection unavailable" })).toHaveCount(0);
});

test("starts with repositories and supports browser back and forward", async ({ page }) => {
  await page.goto("/e2e.html");
  await expect(page.locator(".repository-view:not([hidden]) .repository-toolbar")).toBeVisible();
  await page.getByRole("link",{name:"Search",exact:true}).click();
  await expect(page).toHaveURL(/#\/maven\/artifacts\?/);
  await expect(page.locator(".artifact-search-layout:visible .workspace-controls-heading")).toBeVisible();
  await page.locator('details[data-package="npm"]>summary').click();await page.getByRole("link", { name: "Search NPM packages", exact:true }).click();
  await expect(page.getByRole("heading", { name: "NPM support is planned" })).toBeVisible();
  await page.goBack();
  await expect(page.locator(".artifact-search-layout:visible .workspace-controls-heading")).toBeVisible();
  await page.goBack();
  await expect(page.locator(".repository-view:not([hidden]) .repository-toolbar")).toBeVisible();
  await page.goForward();
  await expect(page.locator(".artifact-search-layout:visible .workspace-controls-heading")).toBeVisible();
  await page.reload();
  await expect(page.locator(".artifact-search-layout:visible .workspace-controls-heading")).toBeVisible();
});

test("hides the entire application and uses logout before switching accounts", async ({ page }) => {
  await page.goto("/e2e.html?session=denied#/maven");
  const dialog = page.getByRole("dialog");
  await expect(dialog).toContainText("Use an administrator account");
  await expect(page.locator("aside")).toHaveCount(0);
  await expect(page.getByRole("heading", { name: "Repositories" })).toHaveCount(0);
  const href = await dialog.getByRole("link").getAttribute("href");
  const target = new URL(href!);
  expect(target.pathname).toBe("/services/logout");
  expect(target.searchParams.get("continue")).toBe("/e2e.html?session=denied#/maven");
});

test("recognizes a nested security reason without showing a request failure", async ({ page }) => {
  await page.goto("/e2e.html?session=nested#/maven");
  await expect(page.getByRole("heading", { name: "Sign in to Pocidade" })).toBeVisible();
  await expect(page.getByRole("alert")).toHaveCount(0);
  await expect(page.locator("aside")).toHaveCount(0);
  const target = new URL((await page.getByRole("link", { name: "Sign in", exact: true }).getAttribute("href"))!);
  expect(target.pathname).toBe("/services/login");
  expect(target.searchParams.get("continue")).toContain("#/maven");
});

for (const [name, heading] of [["expired", "Sign in to Pocidade"]]) {
  test(`replaces loaded administration with the sign-in dialog on ${name}`, async ({ page }) => {
    await page.goto("/e2e.html#/maven");
    await page.getByRole("button", { name: "Create repository" }).click();
    await page.getByLabel("Name", { exact: true }).fill(name);
    await page.getByRole("button", { name: "Save repository", exact: true }).click();
    await expect(page.getByRole("heading", { name: heading })).toBeVisible();
    await expect(page.locator("aside")).toHaveCount(0);
    await expect(page.getByRole("alert")).toHaveCount(0);
  });
}

test("loads artifact groups by infinite scroll and navigates versions and parts", async ({ page }) => {
  await page.goto("/e2e.html#/maven/artifacts");
  await expect.poll(()=>page.locator(".artifact-row:visible").count()).toBeGreaterThanOrEqual(25);
  await page.locator(".scroll-sentinel").scrollIntoViewIfNeeded();
  await expect.poll(()=>page.locator(".artifact-row:visible").count()).toBeGreaterThanOrEqual(50);
  await page.locator(".scroll-sentinel").scrollIntoViewIfNeeded();
  await expect(page.locator(".artifact-row:visible")).toHaveCount(60);
  await expect(page.getByText("All visible artifacts loaded.")).toBeVisible();
  expect(await page.evaluate(() => (window as any).searchOffsets)).toEqual([0,25,50]);
  await page.getByRole("link", { name: "artifact-000", exact: true }).click();
  await expect(page.getByRole("heading", { name:"Versions", exact:true })).toBeVisible();
  await page.getByRole("link", { name:"1.0", exact:true }).click();
  await expect(page.getByRole("heading", { name:"Files", exact:true })).toBeVisible();
  await expect(page.getByRole("cell", {name:"sources",exact:true})).toBeVisible();
  await page.goBack();
  await expect(page.getByRole("heading", { name:"Versions", exact:true })).toBeVisible();
  await page.goBack();
  await expect(page.getByRole("heading", { name:"Artifacts", exact:true })).toBeVisible();
});

test("keeps search and repository scope in a reloadable URL", async ({ page }) => {
  await page.goto("/e2e.html#/maven/artifacts");
  await page.getByLabel("Search artifacts", {exact:true}).fill("artifact-00");
  await page.getByLabel("Repository filter").fill("demo-releases");
  await page.getByRole("button", {name:"Search",exact:true}).click();
  await expect(page.locator(".artifact-row:visible")).toHaveCount(10);
  await page.reload();
  await expect(page.locator(".artifact-row:visible")).toHaveCount(10);
  await expect(page.getByLabel("Repository filter")).toHaveValue("demo-releases");
  await page.getByLabel("Repository filter").fill("unavailable");
  await page.getByRole("button", {name:"Search",exact:true}).click();
  await expect(page.getByRole("heading", {name:"No artifacts to show"})).toBeVisible();
});

test("discards late responses from a previous search", async ({ page }) => {
  await page.goto("/e2e.html#/maven/artifacts?q=slow");
  await page.getByLabel("Search artifacts", {exact:true}).fill("fast");
  await page.getByRole("button", {name:"Search",exact:true}).click();
  await expect(page.getByRole("link", {name:"fast-artifact",exact:true})).toBeVisible();
  await page.waitForTimeout(400);
  await expect(page.getByRole("link", {name:"slow-artifact",exact:true})).toHaveCount(0);
});

test("keeps search results and scroll when opening and revisiting tabs", async ({page}) => {
  await page.goto("/e2e.html#/maven/artifacts");
  await expect.poll(()=>page.locator(".artifact-row:visible").count()).toBeGreaterThanOrEqual(25);
  await page.locator(".scroll-sentinel:visible").scrollIntoViewIfNeeded();
  await expect.poll(()=>page.locator(".artifact-row:visible").count()).toBeGreaterThanOrEqual(50);
  const original = page.getByRole("tab", {name:"Maven search",exact:true});
  const callsBefore = await page.evaluate(() => (window as any).searchOffsets.length);
  await page.getByRole("link", {name:"artifact-030",exact:true}).click();
  await expect(page.getByRole("heading",{name:"Versions",exact:true})).toBeVisible();
  await expect(page.getByRole("tab")).toHaveCount(2);
  await original.click();
  await expect.poll(()=>page.locator(".artifact-row:visible").count()).toBeGreaterThanOrEqual(50);
  expect(await page.evaluate(() => (window as any).searchOffsets.length)).toBe(callsBefore + 1);
  await expect.poll(()=>page.locator(".search-panel:not([hidden]) .search-results-scroll").evaluate(el=>el.scrollTop)).toBeGreaterThan(500);
});

test("switches result form in the same tab and retains search filters", async ({page}) => {
  await page.goto("/e2e.html#/maven/artifacts?q=artifact-00&repo=demo-releases");
  await expect(page.locator(".artifact-row:visible")).toHaveCount(10);
  await page.getByRole("combobox", {name:"Show",exact:true}).selectOption("versions");
  await expect(page.getByRole("heading",{name:"Versions",exact:true})).toBeVisible();
  await expect(page.locator(".artifact-row:visible")).toHaveCount(20);
  await expect(page.getByRole("tab")).toHaveCount(1);
  await expect(page.getByLabel("Repository filter")).toHaveValue("demo-releases");
  await expect(page.getByLabel("Search artifacts",{exact:true})).toHaveValue("artifact-00");
  await page.getByRole("combobox", {name:"Show",exact:true}).selectOption("artifacts");
  await expect(page.locator(".artifact-row:visible")).toHaveCount(10);
});

test("uses one workspace for management and NPM while keeping an unfinished form", async ({page}) => {
  await page.goto("/e2e.html#/maven");
  await page.getByRole("button",{name:"Create repository"}).click();
  await page.getByLabel("Name",{exact:true}).fill("keep-this-draft");
  await page.locator('details[data-package="npm"]>summary').click();await page.getByRole("link",{name:"Search NPM packages",exact:true}).click();
  await expect(page.getByRole("heading",{name:"NPM support is planned"})).toBeVisible();
  await page.getByRole("tab",{name:"Create repository",exact:true}).click();
  await expect(page.locator(".workspace-tabs").getByRole("tab")).toHaveCount(3);
  await expect(page.getByLabel("Name",{exact:true})).toHaveValue("keep-this-draft");
});

test("keeps workspace rulers fixed across views and overflowing tabs", async ({page}) => {
  await page.goto("/e2e.html#/maven/artifacts");
  await expect.poll(()=>page.locator(".artifact-row:visible").count()).toBeGreaterThanOrEqual(25);
  const geometry = async () => page.evaluate(() => {
    const read=(selector:string)=>{const r=document.querySelector(selector)!.getBoundingClientRect();return {x:r.x,y:r.y,width:r.width,height:r.height};};
    return {tabs:read(".workspace-tabs"),sidebar:read("aside")};
  });
  const initial=await geometry();
  const toolbar=await page.locator(".search-form").boundingBox();
  await page.getByRole("link",{name:"artifact-000",exact:true}).click();
  await expect(page.getByRole("heading",{name:"Versions",exact:true})).toBeVisible();
  await expect(page.locator(".search-form:visible")).toHaveCount(0);
  await expect.poll(geometry).toEqual(initial);
  for(const menu of ["Search NPM packages","Repositories","Reusable access policies"]) {
    if(menu==="Search NPM packages")await page.locator('details[data-package="npm"]>summary').click();
    if(menu==="Reusable access policies")await page.locator('details[data-package="administration"]>summary').click();
    await page.getByRole("link",{name:menu,exact:true}).click();
    await expect.poll(geometry).toEqual(initial);
  }
  for(let i=0;i<10;i++) {
    await page.getByRole("button",{name:"New Maven search",exact:true}).click();
    await expect(page.locator(".search-tabs").getByRole("tab",{selected:true})).toHaveText("Maven search");
  }
  await expect.poll(geometry).toEqual(initial);
  const overflow=await page.locator(".search-tabs").evaluate(e=>e.scrollWidth>e.clientWidth);
  expect(overflow).toBe(true);
  await expect(page.locator(".workspace-tabs").getByRole("button",{name:/New search/})).toHaveCount(0);
  await page.screenshot({path:"test-results/stable-workspace.png",fullPage:true});
});

const partRoute="/e2e.html#/maven/artifacts?group=dev.hiconic.demo&artifact=artifact-000&version=1.0&mode=versions&detail=1";
test("shows compact parts with identity, dates, checksums and working downloads",async({page})=>{
  await page.goto(partRoute);
  await expect(page.getByRole("region",{name:"Artifact identity"})).toContainText("dev.hiconic.demo");
  await expect(page.getByRole("heading",{name:"artifact-000",exact:true})).toBeVisible();
  await expect(page.locator(".identity-version")).toHaveText("1.0");
  await expect(page.locator(".breadcrumbs")).toHaveCount(0);
  await expect(page.locator(".search-form:visible")).toHaveCount(0);
  const table=page.locator(".parts-table:visible");
  await expect(table.getByRole("columnheader")).toHaveText(["◇","Classifier","Type","Size","Upload datetime","Actions"]);
  await expect(table.getByText("1.0",{exact:true})).toHaveCount(0);
  await expect(table.locator("time")).toHaveAttribute("datetime","2026-11-16T12:30:45.000Z");
  await table.locator("tbody tr").filter({has:page.getByRole("button",{name:"Download main jar",exact:true})}).click();
  await page.locator(".checksum-details:visible").getByText(/Checksums/).click();
  await expect(page.getByRole("region",{name:"Part checksums"})).toContainText("fixture-checksum");

  const [download]=await Promise.all([page.waitForEvent("download"),page.getByRole("button",{name:"Download main jar",exact:true}).click()]);
  expect(download.suggestedFilename()).toBe("artifact-000-1.0.jar");
  expect(await readFile((await download.path())!,"utf8")).toBe("fixture payload");
});
test("deletes only the confirmed part and respects row permissions",async({page})=>{
  await page.goto(partRoute);
  await expect(page.locator(".part-row:visible")).toHaveCount(2);
  await page.getByRole("button",{name:"Delete main jar",exact:true}).click();await answerConfirmation(page,false);
  await expect(page.locator(".part-row:visible")).toHaveCount(2);
  await page.getByRole("button",{name:"Delete main jar",exact:true}).click();await answerConfirmation(page,true);
  await expect(page.locator(".part-row:visible")).toHaveCount(1);
  await expect(page.getByRole("status")).toContainText("Part deleted");
  await page.goto(partRoute.replace("/e2e.html#","/e2e.html?partRights=readOnly#"));
  await expect(page.getByRole("button",{name:"Download main jar",exact:true})).toBeDisabled();
  await expect(page.getByRole("button",{name:"Delete main jar",exact:true})).toBeDisabled();
});
test("keeps the part table on a concurrent-delete conflict",async({page})=>{
  await page.goto(partRoute.replace("/e2e.html#","/e2e.html?partDelete=conflict#"));
  await page.getByRole("button",{name:"Delete main jar",exact:true}).click();await answerConfirmation(page,true);
  await expect(page.getByRole("alert")).toContainText("This part changed");
  await expect(page.locator(".part-row:visible")).toHaveCount(2);
});

test("inspects artifact metadata without replacing search and opens a reusable overview",async({page})=>{
  await page.goto("/e2e.html#/maven/artifacts?q=artifact");
  await page.locator(".artifact-row").first().getByRole("cell",{name:"dev.hiconic.demo",exact:true}).click();
  const details=page.getByRole("region",{name:"Artifact details"});
  await expect(details).toBeVisible();
  await expect(details.locator(".literal-name")).toHaveText("maven-metadata");
  await expect(details.locator(".content-preview")).toContainText("<metadata>");
  await expect(details.locator(".content-preview .hljs-name").first()).toHaveText("metadata");
  await expect.poll(()=>page.locator(".artifact-row:visible").count()).toBeGreaterThanOrEqual(25);
  await details.getByRole("link",{name:"Open in tab"}).click();
  await expect(page.getByRole("tab",{name:"artifact-000 · overview"})).toHaveAttribute("aria-selected","true");
  await expect(page.getByRole("region",{name:"Artifact details"}).filter({visible:true})).toContainText("maven-metadata");
  await page.getByRole("tab",{name:"artifact",exact:true}).click();
  await expect.poll(()=>page.locator(".artifact-row:visible").count()).toBeGreaterThanOrEqual(25);
  await expect(page.getByRole("region",{name:"Artifact details"}).filter({visible:true})).toBeVisible();
  await page.getByRole("link",{name:"artifact-000",exact:true}).filter({visible:true}).click();
  await expect(page.getByRole("tab",{name:"artifact-000 · overview"})).toHaveCount(1);
});

test("renders literal version files in classifier and type columns with XML preview",async({page})=>{
  await page.goto(partRoute.replace("/e2e.html#","/e2e.html?inspector=1#"));
  const table=page.locator(".parts-table:visible");
  await expect(table.locator(".literal-name")).toHaveText(["maven-metadata","LICENSE"]);
  await expect(table.getByRole("columnheader")).toHaveText(["◇","Classifier","Type","Size","Upload datetime","Actions"]);
  await expect(page.locator(".file-detail:visible")).toContainText("maven-metadata.xml");
  await expect(page.locator(".content-preview:visible")).toContainText("<metadata>");
  await table.getByRole("cell",{name:"LICENSE",exact:true}).click();
  await expect(page.locator(".file-detail:visible")).toContainText("LICENSE.txt");
  await expect(page.locator(".literal-name:visible").filter({hasText:"LICENSE"})).toBeVisible();
});


test("escapes XML preview content instead of creating executable markup",async({page})=>{
  await page.goto(partRoute.replace("/e2e.html#","/e2e.html?inspector=1&preview=unsafe#"));
  const preview=page.locator(".content-preview:visible");
  await expect(preview).toContainText("<script>window.previewExecuted=true</script>");
  await expect(preview.locator("script,img")).toHaveCount(0);
  expect(await page.evaluate(()=>(window as any).previewExecuted)).toBeUndefined();
});

test("discards a late preview after selecting another file",async({page})=>{
  await page.goto(partRoute.replace("/e2e.html#","/e2e.html?inspector=1&preview=slow#"));
  await page.getByRole("cell",{name:"LICENSE",exact:true}).click();
  await expect(page.locator(".content-preview:visible")).toHaveText("License fixture content");
  await page.waitForTimeout(650);
  await expect(page.locator(".content-preview:visible")).toHaveText("License fixture content");
});

test("persists an explicit public audience without requiring a role",async({page})=>{
  await page.goto('/e2e.html#/maven');await page.getByRole('button',{name:'Create repository',exact:true}).click();await page.getByLabel('Name',{exact:true}).fill('public-downloads');await page.getByRole('tab',{name:'Access rules',exact:false}).click();
  const rule=await beginAccessRule(page);await rule.getByLabel('Name',{exact:true}).fill('Public downloads');await rule.getByLabel('Everyone, including anonymous callers').check();await expect(rule.locator('.role-badges')).toHaveAttribute('aria-disabled','true');await insertAccessRule(page);await saveAndShowRepositories(page);
  await page.getByRole('row').filter({has:page.getByRole('cell',{name:'public-downloads',exact:true})}).getByRole('button',{name:'Manage',exact:true}).click();await page.getByRole('tab',{name:'Access rules',exact:false}).click();await expect(page.getByLabel('Everyone, including anonymous callers')).toBeChecked();
});


test("keeps long file previews bounded and resizes master/detail with keyboard and pointer",async({page})=>{
 await page.goto(partRoute.replace("/e2e.html#","/e2e.html?inspector=1&preview=long#"));
 const splitter=page.getByRole("separator",{name:"Resize file inventory and preview"});
 await expect(page.locator(".content-preview:visible")).toContainText("<metadata>");
 const box=await page.locator(".file-browser:visible").boundingBox();expect(box!.height).toBeLessThan(720);
 await splitter.focus();const before=Number(await splitter.getAttribute("aria-valuenow"));await page.keyboard.press("ArrowRight");await expect(splitter).toHaveAttribute("aria-valuenow",String(before+2));
 const handle=await splitter.boundingBox();await page.mouse.move(handle!.x+handle!.width/2,handle!.y+handle!.height/2);await page.mouse.down();await page.mouse.move(handle!.x+70,handle!.y+handle!.height/2);await page.mouse.up();
 expect(Number(await splitter.getAttribute("aria-valuenow"))).toBeGreaterThan(before+2);
 await page.getByRole("cell",{name:"LICENSE",exact:true}).click();expect((await page.locator(".file-browser:visible").boundingBox())!.height).toBe(box!.height);
});


test("inspects an archive tree and previews or downloads an entry without checksum row actions",async({page})=>{
 await page.goto(partRoute);
 await page.getByRole("button",{name:"Download main jar",exact:true}).locator("..").locator("..").click();
 await expect(page.getByRole("button",{name:/Show checksums/})).toHaveCount(0);
 await expect(page.getByText("Conventional Maven name",{exact:true})).toHaveCount(0);
 const archive=page.getByRole("region",{name:"Archive contents"});await expect(archive).toBeVisible();
 await archive.getByRole("button",{name:"README.txt",exact:true}).click();
 await expect(archive.locator(".content-preview")).toHaveText("Archive fixture");
 await archive.locator("summary").filter({hasText:"META-INF"}).click();
 await archive.getByRole("button",{name:"MANIFEST.MF",exact:true}).click();
 await expect(archive.locator(".content-preview")).toContainText("Manifest-Version");
 const [download]=await Promise.all([page.waitForEvent("download"),archive.getByRole("button",{name:"Download archive entry META-INF/MANIFEST.MF",exact:true}).click()]);expect(download.suggestedFilename()).toBe("MANIFEST.MF");
});

test("persists rule responsibility and explicit delegate exclusivity",async({page})=>{
 await page.goto('/e2e.html?delegateChoices=1#/maven');await page.getByRole('button',{name:'Create repository'}).click();await page.getByLabel('Name',{exact:true}).fill('company');await page.getByRole('combobox',{name:'Kind',exact:true}).selectOption('proxy');await page.getByLabel('Upstream URL',{exact:true}).fill('https://example.invalid/maven/');const filter=page.getByRole('region',{name:'Artifact filter',exact:true});await filter.getByLabel('Rule expression',{exact:true}).fill('groupId matches "dev.company.**" and version in "[1.0,2.0)"');await saveAndShowRepositories(page);await page.getByRole('row').filter({hasText:'company'}).getByRole('button',{name:'Manage',exact:true}).click();await expect(filter.getByLabel('Rule expression',{exact:true})).toHaveValue('groupId matches "dev.company.**" and version in "[1.0,2.0)"');await page.getByRole('button',{name:'Close',exact:true}).click();await page.getByRole('button',{name:'Create repository'}).click();await page.getByLabel('Name',{exact:true}).fill('curated');await page.getByRole('combobox',{name:'Kind',exact:true}).selectOption('virtual');for(const name of ['company','central']){await page.getByRole('button',{name:'Add delegate',exact:true}).click();const dialog=page.getByRole('dialog',{name:'Add delegate',exact:true});await dialog.getByLabel('Repository name',{exact:true}).fill(name);await expect(dialog.getByRole('checkbox',{name:'Exclusive on finding',exact:true})).toBeChecked();await dialog.getByRole('button',{name:'Apply',exact:true}).click();}await tableAction(page,page.getByRole('table',{name:'Ordered delegates'}).locator('tbody tr').nth(1),'Move delegate up');await saveAndShowRepositories(page);await page.getByRole('row').filter({hasText:'curated'}).getByRole('button',{name:'Manage',exact:true}).click();await expect(page.getByRole('table',{name:'Ordered delegates'}).locator('.delegate-name-button')).toHaveText(['central','company']);
});


test("round-trips typed change source definitions without changing content filters",async({page})=>{
 await page.goto('/e2e.html#/maven');await page.getByRole('button',{name:'Create repository',exact:true}).click();await page.getByLabel('Name',{exact:true}).fill('indexed');await page.getByRole('combobox',{name:'Kind',exact:true}).selectOption('proxy');await page.getByLabel('Upstream URL',{exact:true}).fill('https://example.invalid/maven/');
 const source=page.getByRole('region',{name:'Repository change source'});await source.getByRole('combobox',{name:'Change source',exact:true}).selectOption('artifact-index');await expect(source.getByRole('checkbox',{name:'Complete inventory',exact:true})).toBeChecked();await source.getByLabel('Freshness window (seconds)',{exact:true}).fill('120');await expect(source.getByLabel('Index groupId',{exact:true})).toHaveValue('meta');await expect(source.getByLabel('Index artifactId',{exact:true})).toHaveValue('artifact-index');await expect(source.getByLabel('Index version range',{exact:true})).toHaveValue('[1,)');
 await saveAndShowRepositories(page);await page.getByRole('row').filter({has:page.getByRole('cell',{name:'indexed',exact:true})}).getByRole('button',{name:'Manage',exact:true}).click();await expect(source.getByRole('combobox',{name:'Change source',exact:true})).toHaveValue('artifact-index');await expect(source.getByRole('checkbox',{name:'Complete inventory',exact:true})).toBeChecked();await expect(source.getByLabel('Freshness window (seconds)',{exact:true})).toHaveValue('120');
 await source.getByRole('checkbox',{name:'Complete inventory',exact:true}).uncheck();await saveAndShowRepositories(page);await page.getByRole('row').filter({has:page.getByRole('cell',{name:'indexed',exact:true})}).getByRole('button',{name:'Manage',exact:true}).click();await expect(source.getByRole('checkbox',{name:'Complete inventory',exact:true})).not.toBeChecked();
 await page.getByRole('combobox',{name:'Protocol',exact:true}).selectOption('pocidade');await page.getByLabel('API endpoint',{exact:true}).fill('https://repo.example/api/v1/pocidade/');await page.locator('.upstream-access').getByLabel('Repository',{exact:true}).fill('upstream');await expect(source).toHaveCount(0);await expect(page.getByText('Pocidade upstream changes are tracked automatically through its API.',{exact:true})).toBeVisible();await saveAndShowRepositories(page);await page.getByRole('row').filter({has:page.getByRole('cell',{name:'indexed',exact:true})}).getByRole('button',{name:'Manage',exact:true}).click();await expect(page.getByRole('combobox',{name:'Protocol',exact:true})).toHaveValue('pocidade');await expect(source).toHaveCount(0);
});


test("preserves delete permission when saving and reopening an access rule",async({page})=>{
 await page.goto('/e2e.html#/maven');await page.getByRole('button',{name:'Create repository',exact:true}).click();await page.getByLabel('Name',{exact:true}).fill('delete-permission');await page.getByRole('tab',{name:'Access rules',exact:false}).click();const draft=await beginAccessRule(page);const rule=page.locator('.access-rule-fields');await draft.getByLabel('Name',{exact:true}).fill('administrators');await addRole(draft,'repo-admin');await draft.getByRole('checkbox',{name:'delete',exact:true}).check();await insertAccessRule(page);await saveAndShowRepositories(page);await page.getByRole('row').filter({has:page.getByRole('cell',{name:'delete-permission',exact:true})}).getByRole('button',{name:'Manage',exact:true}).click();await page.getByRole('tab',{name:'Access rules',exact:false}).click();await expect(rule.getByRole('checkbox',{name:'delete',exact:true})).toBeChecked();
});


test("separates repository settings and reorders named rules without losing the selection",async({page})=>{
 await page.goto('/e2e.html#/maven');await page.getByRole('button',{name:'Create repository',exact:true}).click();
 await page.getByLabel('Name',{exact:true}).fill('ordered-rules');
 await page.getByRole('tab',{name:'Access rules'}).click();
 for(const name of ['Readers','Publishers','Administrators']){
  const draft=await beginAccessRule(page);
  await draft.getByLabel('Name',{exact:true}).fill(name);
  await addRole(draft,'repo-admin');
  await insertAccessRule(page);
 }
 const names=page.locator('.access-tree-row[draggable=true] .access-tree-label > span:first-of-type');
 await page.getByRole('button',{name:'Move rule up',exact:true}).click();
 await expect(names).toHaveText(['Readers','Administrators','Publishers']);
 await expect(page.locator('.access-rule-fields').getByLabel('Name',{exact:true})).toHaveValue('Administrators');
 await page.locator('.access-tree-row[draggable=true]').nth(1).dragTo(page.locator('.access-tree-row[draggable=true]').first());
 await expect(names).toHaveText(['Administrators','Readers','Publishers']);
 await expect(page.locator('.access-rule-fields').getByLabel('Name',{exact:true})).toHaveValue('Administrators');
 await page.getByRole('tab',{name:'Configuration',exact:true}).click();await expect(page.locator('[data-repository-tab=configuration]:not([hidden])').getByLabel('Name',{exact:true})).toHaveValue('ordered-rules');
 await saveAndShowRepositories(page);
 await page.getByRole('row').filter({has:page.getByRole('cell',{name:'ordered-rules',exact:true})}).getByRole('button',{name:'Manage',exact:true}).click();
 await page.getByRole('tab',{name:'Access rules'}).click();await expect(names).toHaveText(['Administrators','Readers','Publishers']);
 await page.getByRole('button',{name:'Remove rule',exact:true}).click();await expect(page.locator('.access-rule-fields').getByLabel('Name',{exact:true})).toHaveValue('Readers');
});

test("bounds repository tabs and independently scrolls rules and configuration",async({page})=>{
 await page.setViewportSize({width:1280,height:700});await page.goto('/e2e.html?delegateChoices=1#/maven');await page.getByRole('button',{name:'Create repository',exact:true}).click();
 await page.getByLabel('Name',{exact:true}).fill('scroll-layout');await page.getByRole('combobox',{name:'Kind',exact:true}).selectOption('virtual');
 for(let i=0;i<8;i++){await page.getByRole('button',{name:'Add delegate',exact:true}).click();await page.getByLabel('Repository name',{exact:true}).fill('delegate-'+i);await page.getByRole('dialog',{name:'Add delegate',exact:true}).getByRole('button',{name:'Apply',exact:true}).click();}
 const tabs=page.locator('.repository-edit-tabs'),save=page.getByRole('button',{name:'Save repository',exact:true});const initial=await tabs.boundingBox();
 const config=page.locator('[data-repository-tab=configuration]:not([hidden])');await config.evaluate(el=>el.scrollTop=el.scrollHeight);
 expect(await config.evaluate(el=>el.scrollTop>0)).toBe(true);await expect(save).toBeInViewport();expect((await tabs.boundingBox())!.y).toBe(initial!.y);
 await page.getByRole('tab',{name:'Access rules'}).click();
 for(let i=0;i<14;i++){const draft=await beginAccessRule(page);await draft.getByLabel('Name',{exact:true}).fill('Rule '+i);await addRole(draft,'reader');await insertAccessRule(page);}
 const detail=page.locator('.access-rule-fields'),list=page.locator('.access-policy-tree');
 expect(await detail.evaluate(el=>el.scrollHeight>el.clientHeight)).toBe(true);expect(await list.evaluate(el=>el.scrollHeight>el.clientHeight)).toBe(true);
 await detail.evaluate(el=>el.scrollTop=el.scrollHeight);await list.evaluate(el=>el.scrollTop=el.scrollHeight);
 await expect(page.getByRole('button',{name:'Remove rule',exact:true})).toBeInViewport();await expect(save).toBeInViewport();await expect(page.getByRole('button',{name:'Move rule up',exact:true})).toBeInViewport();
 expect((await tabs.boundingBox())!.y).toBe(initial!.y);expect(await page.evaluate(()=>document.documentElement.scrollHeight<=innerHeight)).toBe(true);
 await page.setViewportSize({width:600,height:850});await expect(save).toBeInViewport();await expect(page.getByRole('tab',{name:'Configuration',exact:true})).toBeInViewport();expect(await page.evaluate(()=>document.documentElement.scrollHeight<=innerHeight)).toBe(true);
});

test("manages upstream credentials in a confidential dialog without putting passwords in repository drafts",async({page})=>{
 await page.goto('/e2e.html#/maven');await page.getByRole('button',{name:'Create repository',exact:true}).click();
 await page.getByLabel('Name',{exact:true}).fill('private-proxy');await page.getByRole('combobox',{name:'Kind',exact:true}).selectOption('proxy');await page.getByLabel('Upstream URL',{exact:true}).fill('https://repo.example/maven/');
 await expect(page.getByRole('checkbox',{name:'Set credentials',exact:true})).toBeVisible();await saveAndShowRepositories(page);
 const row=page.getByRole('row').filter({has:page.getByRole('cell',{name:'private-proxy',exact:true})});await row.getByRole('button',{name:'Manage',exact:true}).click();
 await page.getByRole('button',{name:'Set credentials',exact:true}).click();let dialog=page.getByRole('dialog',{name:'Upstream credentials',exact:true});
 await dialog.getByLabel('Username',{exact:true}).fill('proxy-user');await dialog.getByLabel('Password',{exact:true}).fill('fixture-secret');await expect(dialog.getByLabel('Password',{exact:true})).toHaveAttribute('type','password');await dialog.getByRole('button',{name:'Save credentials',exact:true}).click();await expect(dialog).toHaveCount(0);
 await expect(page.getByText('Password stored',{exact:false})).toBeVisible();await expect(page.locator('body')).not.toContainText('fixture-secret');
 await page.getByRole('button',{name:'Change credentials',exact:true}).click();await expect(dialog.getByLabel('Password',{exact:true})).toHaveValue('');await expect(dialog.getByLabel('Username',{exact:true})).toHaveValue('proxy-user');await dialog.getByLabel('Username',{exact:true}).fill('changed-user');await dialog.getByRole('button',{name:'Save credentials',exact:true}).click();
 await expect(page.getByRole('button',{name:'Save repository',exact:true})).toBeDisabled();await page.getByRole('button',{name:'Close',exact:true}).click();await row.getByRole('button',{name:'Manage',exact:true}).click();await expect(page.getByText('changed-user',{exact:true})).toBeVisible();
 await page.getByRole('button',{name:'Change credentials',exact:true}).click();await dialog.getByLabel('Password',{exact:true}).fill('discarded-secret');await dialog.getByRole('button',{name:'Cancel',exact:true}).click();await page.getByRole('button',{name:'Change credentials',exact:true}).click();await expect(dialog.getByLabel('Password',{exact:true})).toHaveValue('');await dialog.press('Escape');
 await page.getByRole('button',{name:'Remove credentials',exact:true}).click();await page.getByRole('dialog',{name:'Remove upstream credentials',exact:true}).getByRole('button',{name:'Remove authentication',exact:true}).click();await expect(page.getByRole('button',{name:'Set credentials',exact:true})).toBeVisible();await page.getByRole('button',{name:'Close',exact:true}).click();await tableAction(page,row,'Delete');await answerConfirmation(page,true);await expect(row).toHaveCount(0);
});

test("creates and inspects a typed view with view-only coordinate completion",async({page})=>{
 await page.goto("/e2e.html#/maven");await page.getByRole("button",{name:"Create repository"}).click();await page.getByRole("textbox",{name:"Name",exact:true}).fill("native-base");await saveAndShowRepositories(page);
 await page.getByRole("button",{name:"Create repository"}).click();await page.getByRole("textbox",{name:"Name",exact:true}).fill("product-view");await page.getByRole("combobox",{name:"Kind",exact:true}).selectOption("view");await page.getByRole("combobox",{name:"Base repository",exact:true}).fill("native-base");await page.getByRole("combobox",{name:"Expected view quality",exact:true}).selectOption("release");await page.getByLabel("View dependency 1",{exact:true}).fill("dev.views:rel");await page.getByRole("option",{name:"dev.views:release#1.0",exact:true}).click();await page.getByLabel("Repository mappings",{exact:true}).fill("published=native-base");await saveAndShowRepositories(page);
 expect(await page.evaluate(()=>(window as any).savedView)).toEqual({base:"native-base",dependencies:["dev.views:release#1.0"],quality:"release",developmentMode:false,refreshSeconds:"60",mappings:[["published","native-base"]]});
 await page.getByRole("row").filter({has:page.getByRole("cell",{name:"product-view",exact:true})}).getByRole("button",{name:"Manage",exact:true}).click();await page.getByRole("button",{name:"Refresh and inspect view"}).click();await expect(page.getByText("1 view artifacts · 1 protection references",{exact:true})).toBeVisible();await expect(page.getByRole("cell",{name:"lock",exact:true})).toBeVisible();
});

test("changes a stored repository nature without opening credentials before it is saved",async({page})=>{
 await page.goto("/e2e.html#/maven");await page.getByRole("button",{name:"Create repository"}).click();await page.getByLabel("Name",{exact:true}).fill("nature-transition");await saveAndShowRepositories(page);await expect(page.getByRole("cell",{name:"nature-transition",exact:true})).toBeVisible();await page.getByRole("row").filter({has:page.getByRole("cell",{name:"nature-transition",exact:true})}).getByRole("button",{name:"Manage",exact:true}).click();await page.getByRole("combobox",{name:"Kind",exact:true}).selectOption("proxy");await page.getByLabel("Upstream URL",{exact:true}).fill("https://source.example/maven/");await expect(page.getByText("Save the repository first to configure upstream authentication.",{exact:true})).toBeVisible();await saveAndShowRepositories(page);await expect(page.getByRole("row").filter({has:page.getByRole("cell",{name:"nature-transition",exact:true})}).getByRole("cell",{name:"proxy",exact:true})).toBeVisible();
});

test("keeps durable synchronization controls in their own repository tab",async({page})=>{
 await page.goto("/e2e.html#/maven");await page.getByRole("button",{name:"Create repository"}).click();await page.getByLabel("Name",{exact:true}).fill("sync-demo");await page.getByRole("combobox",{name:"Kind",exact:true}).selectOption("proxy");await page.getByLabel("Upstream URL",{exact:true}).fill("https://source.example/maven/");await saveAndShowRepositories(page);
 const row=page.getByRole("row").filter({has:page.getByRole("cell",{name:"sync-demo",exact:true})});await row.getByRole("button",{name:"Manage",exact:true}).click();await page.getByRole("tab",{name:"Synchronization",exact:true}).click();await expect(page.getByRole("button",{name:"Save repository",exact:true})).toHaveCount(0);
 await page.getByRole("button",{name:"Execute sync",exact:true}).click();await expect(page.getByText("3 of 12 artifacts",{exact:false})).toBeVisible();await page.getByRole("tab",{name:"Diagnostics",exact:true}).click();await expect(page.getByText("limited; additional files may exist",{exact:false})).toBeVisible();await page.getByRole("tab",{name:"Activity",exact:true}).click();await page.getByRole("button",{name:"Pause",exact:true}).click();await page.getByRole("button",{name:"Resume",exact:true}).click();await expect(page.getByText("12 of 12 artifacts",{exact:false})).toBeVisible();await page.getByRole("tab",{name:"Diagnostics",exact:true}).click();await expect(page.getByText("Checksum verification: completed for imported upstream content.",{exact:true})).toBeVisible();
 await page.getByRole("tab",{name:"Manage repository · sync-demo",exact:true}).click();await page.getByRole("tab",{name:"Configuration",exact:true}).click();await expect(page.getByLabel("Upstream URL",{exact:true})).toHaveValue("https://source.example/maven/");await page.getByRole("tab",{name:"Synchronization",exact:true}).click();await expect(page.getByRole("table",{name:"Repository operations"})).toBeVisible();
});


test("keeps shared operations in a workspace tab and requires the upstream cutover acknowledgement",async({page})=>{
 await page.goto("/e2e.html#/maven");await page.getByRole("button",{name:"Create repository"}).click();await page.getByLabel("Name",{exact:true}).fill("takeover-demo");await page.getByRole("combobox",{name:"Kind",exact:true}).selectOption("proxy");await page.getByLabel("Upstream URL",{exact:true}).fill("https://source.example/maven/");await saveAndShowRepositories(page);
 await page.getByRole("row").filter({has:page.getByRole("cell",{name:"takeover-demo",exact:true})}).getByRole("button",{name:"Manage",exact:true}).click();await page.getByRole("tab",{name:"Synchronization",exact:true}).click();await page.getByRole("button",{name:"Take over repository",exact:true}).click();
 const confirmation=page.getByRole("region",{name:"Confirm repository takeover"});await expect(confirmation.getByRole("button",{name:"Start takeover",exact:true})).toBeDisabled();await confirmation.getByRole("checkbox").check();await confirmation.getByRole("button",{name:"Start takeover",exact:true}).click();await page.getByRole("tab",{name:"Diagnostics",exact:true}).click();await expect(page.getByText("Repository taken over — upstream is no longer used.",{exact:false})).toBeVisible();
 await page.getByRole("tab",{name:"Repositories",exact:true}).click();await page.locator('details[data-package="administration"]>summary').click();await page.getByRole("navigation",{name:"Workspace navigation"}).getByRole("link",{name:"Operations",exact:true}).click();await expect(page.getByRole("button",{name:"Take over repository",exact:true})).toHaveCount(0);
 const geometry=await page.locator('.operations-panel:not([hidden])').evaluate(el=>({height:el.getBoundingClientRect().height,scroll:el.scrollHeight,client:el.clientHeight}));expect(geometry.height).toBeGreaterThan(200);expect(geometry.scroll).toBeLessThanOrEqual(geometry.client+1);await page.getByRole("button",{name:"Open operation",exact:true}).click();await page.getByRole("tab",{name:"Diagnostics",exact:true}).click();await expect(page.locator(".deletions-panel:not([hidden])").getByText("Verification passes: 2.",{exact:false})).toBeVisible();
});

 test("an individual forbidden action toasts and preserves the open administration",async({page})=>{await page.goto("/e2e.html#/maven");await page.getByRole("button",{name:"Create repository"}).click();await page.getByLabel("Name",{exact:true}).fill("forbidden");await page.getByRole("button",{name:"Save repository",exact:true}).click();await expect(page.locator("aside")).toBeVisible();await expect(page.getByLabel("Name",{exact:true})).toHaveValue("forbidden");await expect(page.getByRole("heading",{name:"Use an administrator account",exact:true})).toHaveCount(0);await expect(page.getByRole("alert")).toBeVisible();await page.getByRole("button",{name:"Cancel",exact:true}).click();await answerConfirmation(page,true);await expect(page.locator(".repository-view:not([hidden]) .repository-toolbar")).toBeVisible();});

test("creates a private proxy with credentials in one save",async({page})=>{await page.goto("/e2e.html#/maven");await page.getByRole("button",{name:"Create repository"}).click();await page.getByLabel("Name",{exact:true}).fill("private-proxy");await page.getByRole("combobox",{name:"Kind",exact:true}).selectOption("proxy");await page.getByLabel("Upstream URL",{exact:true}).fill("https://example.invalid/maven/");await page.getByRole("checkbox",{name:"Set credentials",exact:true}).check();await page.getByLabel("Username",{exact:true}).fill("publisher");await page.getByLabel("Password",{exact:true}).fill("fixture-secret");await saveAndShowRepositories(page);await page.getByRole("row").filter({has:page.getByRole("cell",{name:"private-proxy",exact:true})}).getByRole("button",{name:"Manage",exact:true}).click();await expect(page.getByText("publisher",{exact:true})).toBeVisible();await expect(page.getByText("Password stored",{exact:false})).toBeVisible();await page.getByRole("button",{name:"Change credentials",exact:true}).click();await expect(page.getByRole("dialog").getByLabel("Password",{exact:true})).toHaveValue("");});


test('the status strip offers sign out with a return to the current application',async({page})=>{
 await page.goto('/e2e.html#/maven');const link=page.getByLabel('Global status').getByRole('link',{name:'Sign out',exact:true});await expect(link).toBeVisible();const target=new URL((await link.getAttribute('href'))!);expect(target.pathname).toBe('/services/logout');expect(target.searchParams.get('continue')).toContain('/e2e.html');expect(target.searchParams.get('continue')).toContain('#/maven');
});

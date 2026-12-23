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
import {test,expect,type Page} from "@playwright/test";
import {treeAction} from './row-actions';
import {saveAndShowRepositories} from "./repository-navigation";
async function setup(page:Page,query=""){
 await page.goto("/e2e.html"+query+"#/maven");await page.getByRole("button",{name:"Create repository"}).click();
 await page.getByLabel("Name",{exact:true}).fill("demo-releases");await saveAndShowRepositories(page);
 await expect(page.getByRole("cell",{name:"demo-releases",exact:true})).toBeVisible();
 const dismiss=page.getByRole("button",{name:"Dismiss notification",exact:true});if(await dismiss.isVisible())await dismiss.click();
 await page.getByRole("link",{name:"Resolve",exact:true}).click();
}
// Existing graph-detail scenarios explicitly opt into the optional detail columns.
async function resolved(page:Page){await setup(page);await page.getByLabel("Terminal dependency 1").fill("dev.hiconic.demo:library#1.0");await page.getByRole("button",{name:"Resolve",exact:true}).click();await expect(page.getByRole("tree")).toBeVisible();await flag(panel(page),"groupId",true);await flag(panel(page),"Dependency",true);await flag(panel(page),"Scope",true);}
async function expandEntry(page:Page){const root=page.getByRole('treeitem').first();if(await root.getAttribute('aria-expanded')==='false')await root.locator('.tree-toggle').click();}
async function flag(target:import('@playwright/test').Locator,name:string,value:boolean){const button=target.getByRole('button',{name,exact:true});if(await button.getAttribute('aria-pressed')!==String(value))await button.click();}
const panel=(page:Page)=>page.locator('.resolution-analysis-panel:not([hidden])');
const row=(page:Page,name:string)=>page.getByRole('treeitem').filter({has:page.locator('.coordinate').filter({hasText:name})}).first();

test("node details open explicitly in a modal without taking space from the progress log",async({page})=>{
 await resolved(page);const tree=page.getByRole("tree");
 await tree.locator('.resolution-artifact-cell').getByText("dev.hiconic.demo:secret#1.0",{exact:true}).click();
 await expect(page.getByRole('dialog')).toHaveCount(0);await expect(page.locator('.resolver-inputs .resolver-node-details')).toHaveCount(0);
 const action=tree.getByRole('button',{name:'Actions · dev.hiconic.demo:secret#1.0',exact:true});await action.focus();await action.press('Enter');await page.getByRole('menuitem',{name:'Show details for dev.hiconic.demo:secret#1.0',exact:true}).click();
 const details=page.getByRole('dialog',{name:'Selected node details',exact:true});await expect(details.locator('.reason-message')).toContainText('You do not have permission for this action.');await expect(details.getByText('Cannot read secret POM',{exact:true})).not.toBeVisible();await details.getByText('Technical details',{exact:true}).click();await expect(details.getByText('Cannot read secret POM',{exact:true})).toBeVisible();
 const left=await page.locator('.resolver-inputs').boundingBox(),right=await page.locator('.resolver-results').boundingBox();expect(left!.x+left!.width).toBeLessThan(right!.x);
 await details.press('Escape');await expect(details).toHaveCount(0);await expect(action).toBeFocused();await treeAction(page,'Show details for dev.hiconic.demo:secret#1.0');await details.getByRole('button',{name:'Close',exact:true}).click();await expect(details).toHaveCount(0);
 await tree.getByRole('button',{name:'Browse artifact dev.hiconic.demo:core#2.0',exact:true}).click();await expect(page).toHaveURL(/artifact=core/);
 await page.getByRole('tab',{name:'Resolve · library#1.0',exact:true}).click();await expect(tree).toBeVisible();
});

test("all four node links are independent, parents/imports default off and scopes do not duplicate labels",async({page})=>{
 await resolved(page);const p=panel(page),tree=page.getByRole('tree');
 await expect(p.getByRole('button',{name:'Dependencies',exact:true})).toHaveAttribute('aria-pressed','true');await expect(p.getByRole('button',{name:'Parents',exact:true})).toHaveAttribute('aria-pressed','false');await expect(p.getByRole('button',{name:'Imports',exact:true})).toHaveAttribute('aria-pressed','false');
 await expect(tree.locator('.resolution-artifact-cell').getByText('dev.hiconic.demo:parent#1.0',{exact:true})).toHaveCount(0);
 await flag(p,'Parents',true);await expect(tree.locator('.resolution-artifact-cell').getByText('dev.hiconic.demo:parent#1.0',{exact:true})).toBeVisible();
 const parentRow=row(page,'dev.hiconic.demo:parent#1.0');await expect(parentRow.locator('.badge').filter({hasText:/^parent$/})).toHaveCount(1);
 await flag(p,'Imports',true);const importRow=row(page,'dev.hiconic.demo:bom#1.0');await expect(importRow.locator('.badge').filter({hasText:/^import$/})).toHaveCount(1);
 await flag(p,'Dependers',true);await tree.getByRole('button',{name:'Toggle dev.hiconic.demo:core#[1,3)',exact:true}).click();await expect(tree.getByText('cycle',{exact:true}).first()).toBeVisible();
 await flag(p,'Dependencies',false);await expandEntry(page);await expect(tree.locator('.resolution-artifact-cell').getByText('dev.hiconic.demo:core#2.0',{exact:true})).toHaveCount(0);await expect(tree.locator('.resolution-artifact-cell').getByText('dev.hiconic.demo:parent#1.0',{exact:true})).toBeVisible();
});

test("a depender includes parent usage even with outgoing parents switched off",async({page})=>{
 await resolved(page);await flag(panel(page),'Parents',true);
 await treeAction(page,'Open node tab for dev.hiconic.demo:parent#1.0');
 const p=panel(page);await flag(p,'Parents',false);await flag(p,'Dependencies',false);await flag(p,'Dependers',true);
 await expandEntry(page);await expect(page.getByRole('tree').locator('.resolution-artifact-cell').getByText('dev.hiconic.demo:library#1.0',{exact:true})).toBeVisible();
 await expect(page.getByRole('tree').getByText('parent depender',{exact:true})).toBeVisible();
 expect(await page.evaluate(()=>(window as any).resolveRequests.length)).toBe(1);
});

test("independent analysis tabs retain flags and expansion without new resolve requests",async({page})=>{
 await resolved(page);await treeAction(page,'Open node tab for dev.hiconic.demo:core#2.0');
 const first=page.getByRole('tab',{name:'Node · core#2.0',exact:true});const p=()=>panel(page);
 await flag(p(),'Dependencies',false);await flag(p(),'Dependers',true);await flag(p(),'groupId',false);
 await expandEntry(page);await expect(page.getByRole('tree').locator('.resolution-artifact-cell').getByText('library#1.0',{exact:true})).toBeVisible();
 await page.getByRole('tree').getByRole('button',{name:'Toggle dev.hiconic.demo:library#1.0',exact:true}).click();await expect(page.getByRole('tree').getByText('terminal',{exact:true})).toBeVisible();
 await page.getByRole('tree').locator('.resolution-artifact-cell').getByText('library#1.0',{exact:true}).first().click();
 await treeAction(page,'Open node tab for dev.hiconic.demo:library#1.0');
 await flag(p(),'Dependencies',true);await first.click();await expect(p().getByRole('button',{name:'Dependencies',exact:true})).toHaveAttribute('aria-pressed','false');await expect(p().getByRole('button',{name:'groupId',exact:true})).toHaveAttribute('aria-pressed','false');await expect(page.getByRole('tree').getByText('terminal',{exact:true})).toBeVisible();
 expect(await page.evaluate(()=>(window as any).resolveRequests.length)).toBe(1);
});

test("dependency column abbreviates matching identities and always shows requested and solution versions",async({page})=>{
 await resolved(page);const p=panel(page),tree=page.getByRole('tree');
 await expect(p.getByRole('combobox')).toHaveCount(0);await expect(p.getByRole('button',{name:'groupId',exact:true})).toBeVisible();
 const core=page.getByRole('treeitem').filter({has:page.getByRole('button',{name:'Toggle dev.hiconic.demo:core#[1,3)',exact:true})});await expect(core.locator('.resolution-dependency-cell')).toContainText('[1,3)');await expect(core.locator('.resolution-dependency-cell')).not.toContainText('core');
 await expect(core.getByRole('img',{name:'Dependency resolves to this artifact'})).toBeVisible();
 await expect(p.getByRole('button',{name:'Version',exact:true})).toHaveCount(0);await expect(core.locator('.resolution-artifact-cell')).toContainText('#2.0');await expect(core.locator('.resolution-dependency-cell')).toContainText('[1,3)');
 await expect(p.getByRole('button',{name:'Requested version',exact:true})).toHaveCount(0);await expect(core.locator('.resolution-artifact-cell')).toContainText('#2.0');
 await flag(p,'Dependency',false);await expect(tree.locator('.resolution-dependency-cell')).toHaveCount(0);await expect(tree.locator('.resolution-row-actions').first().getByRole('button')).toHaveCount(2);await expect(tree.locator('.resolution-row-actions').first().getByRole('link')).toHaveCount(0);
 await page.getByRole('tab',{name:/^Unresolved/}).click();const problem=panel(page);await flag(problem,'groupId',true);await flag(problem,'Dependency',true);await flag(problem,'Scope',true);await problem.getByRole('button',{name:'Toggle dev.hiconic.demo:secret#1.0',exact:true}).click();await expect(page.getByRole('tree').locator('.resolution-artifact-cell').getByText('dev.hiconic.demo:library#1.0',{exact:true})).toBeVisible();await expect(page.getByRole('tree').getByRole('img',{name:'Depender requires this artifact'})).toBeVisible();
});

test("new workspaces and coordinate completion preserve independent input values",async({page})=>{
 await resolved(page);await page.getByRole('button',{name:'New Maven resolver',exact:true}).click();const active=page.locator('.resolver-panel:not([hidden])');
 const input=active.getByLabel('Terminal dependency 1');await expect(input).toHaveValue('');await input.fill('dev.hiconic.demo:artifact-00');await page.getByRole('option',{name:'dev.hiconic.demo:artifact-000#1.0',exact:true}).waitFor();await input.press('ArrowDown');await input.press('Enter');await expect(input).toHaveValue('dev.hiconic.demo:artifact-000#1.0');
 await page.getByRole('tab',{name:'Resolve · library#1.0',exact:true}).click();await expect(page.locator('.resolver-panel:not([hidden])').getByLabel('Terminal dependency 1')).toHaveValue('dev.hiconic.demo:library#1.0');
});

test("exact resolution links work from grouped versions, version tables and artifact pages",async({page})=>{
 await setup(page);await page.getByRole('link',{name:'Search',exact:true}).click();
 await page.getByRole('link',{name:'Resolve dev.hiconic.demo:artifact-000#1.0',exact:true}).first().click();await expect(page.getByLabel('Terminal dependency 1').filter({visible:true})).toHaveValue('dev.hiconic.demo:artifact-000#1.0');await expect(page.getByLabel('Resolve repository').filter({visible:true})).toHaveValue('demo-releases');
 await page.getByRole('link',{name:'Search',exact:true}).click();await page.getByRole('combobox',{name:'Show',exact:true}).selectOption('versions');await page.getByRole('link',{name:'Resolve dev.hiconic.demo:artifact-000#2.0',exact:true}).first().click();await expect(page.getByLabel('Terminal dependency 1').filter({visible:true})).toHaveValue('dev.hiconic.demo:artifact-000#2.0');
 await page.getByRole('link',{name:'Search',exact:true}).click();await page.getByRole('link',{name:'1.0',exact:true}).first().click();await expect(page.getByLabel('Artifact identity').getByRole('link',{name:'Resolve dev.hiconic.demo:artifact-000#1.0',exact:true})).toBeVisible();
});

test("coordinate colors have contrast on white and the request pane remains bounded",async({page})=>{
 await setup(page);const input=page.getByLabel('Terminal dependency 1'),text='dev.hiconic.demo:library#[1,2)';await input.fill(text);await expect(input).toHaveValue(text);await expect(page.locator('.coordinate-input-highlight')).toHaveText(text);
 const colors=await page.locator('.coordinate-input-highlight').evaluate(el=>['group','artifact','version'].map(key=>getComputedStyle(el.querySelector('.coordinate-'+key)!).color));expect(new Set(colors).size).toBe(3);
 const contrast=(color:string)=>{const rgb=color.match(/\d+/g)!.slice(0,3).map(v=>Number(v)/255).map(v=>v<=.04045?v/12.92:((v+.055)/1.055)**2.4);return 1.05/(rgb[0]*.2126+rgb[1]*.7152+rgb[2]*.0722+.05);};for(const c of colors)expect(contrast(c)).toBeGreaterThanOrEqual(4.5);
 await page.getByRole('button',{name:'Resolve',exact:true}).click();const flags=panel(page).locator('.resolution-flags'),tree=page.getByRole('tree');const a=await flags.boundingBox(),b=await tree.boundingBox();expect(a!.y+a!.height).toBeLessThanOrEqual(b!.y+1);
 await page.screenshot({path:'test-results/resolver-iteration-three.png',fullPage:true});
});

test("display changes retain tree nodes and added links preserve expansion; removed links collapse roots",async({page})=>{
 await resolved(page);const p=panel(page),root=page.getByRole('treeitem').first();
 await root.click();await root.evaluate(el=>(window as any).originalTreeNode=el);
 await flag(p,'groupId',false);await flag(p,'Dependency',false);
 expect(await root.evaluate(el=>el===(window as any).originalTreeNode)).toBe(true);await expect(root).toHaveAttribute('aria-expanded','true');await expect(root).toHaveAttribute('aria-selected','true');
 await flag(p,'Parents',true);await expect(root).toHaveAttribute('aria-expanded','true');await expect(page.getByRole('tree').locator('.resolution-artifact-cell').getByText('dev.hiconic.demo:parent#1.0',{exact:true})).toHaveCount(0);
 await expect(page.getByRole('treeitem').filter({hasText:'parent#1.0'})).toHaveCount(1);
 await flag(p,'Parents',false);await expect(page.getByRole('treeitem')).toHaveCount(1);await expect(root).toHaveAttribute('aria-expanded','false');
});

test("compact request controls reserve focus space and terminal header owns the add action",async({page})=>{
 await setup(page);const form=page.locator('.resolver-options'),select=page.getByLabel('Resolve repository');await select.focus();
 const bounds=await select.boundingBox(),parent=await form.boundingBox();expect(bounds!.x-parent!.x).toBeGreaterThan(3);expect(parent!.x+parent!.width-bounds!.x-bounds!.width).toBeGreaterThanOrEqual(3);
 const label=await page.locator('.resolver-controls>label').first().boundingBox();expect(bounds!.x-label!.x).toBeGreaterThan(70);expect(bounds!.height).toBeGreaterThan(label!.height-3);
 await expect(page.locator('.resolver-terminals-heading')).toContainText('Terminal dependencies');await page.getByRole('button',{name:'Add terminal dependency',exact:true}).click();await expect(page.getByLabel('Terminal dependency 2')).toBeVisible();
 await page.getByLabel('Terminal dependency 1').focus();await page.screenshot({path:'test-results/resolver-columns-input-focus.png',fullPage:true});
});

test("a relocated request retains its differing artifact identity in the dependency column",async({page})=>{
 await setup(page);await page.getByLabel('Terminal dependency 1').fill('legacy.vendor:old-library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();
 await flag(panel(page),'Dependency',true);const root=page.getByRole('treeitem').first();await expect(root.locator('.resolution-artifact-cell')).toContainText('dev.hiconic.demo:library#1.0');await expect(root.locator('.resolution-dependency-cell')).toContainText('legacy.vendor:old-library#1.0');
 await flag(panel(page),'groupId',false);await expect(root.locator('.resolution-dependency-cell')).toContainText('old-library#1.0');await expect(root.locator('.resolution-dependency-cell')).toContainText('legacy.vendor');await expect(root.locator('.resolution-artifact-cell')).toContainText('dev.hiconic.demo');
});

test("dependency identity deltas override optional artifact groups and omit shared groups",async({page})=>{
 await setup(page);const terminal=page.getByLabel('Terminal dependency 1');await terminal.fill('legacy.vendor:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();
 await flag(panel(page),'Dependency',true);let root=page.getByRole('treeitem').first();await flag(panel(page),'groupId',false);await expect(root.locator('.resolution-artifact-cell')).toContainText('dev.hiconic.demo:library#1.0');await expect(root.locator('.resolution-dependency-cell')).toContainText('legacy.vendor:library#1.0');
 await terminal.fill('dev.hiconic.demo:old-library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();await flag(panel(page),'Dependency',true);await expect(root.locator('.resolution-dependency-cell')).toContainText('old-library#1.0');await expect(root.locator('.resolution-dependency-cell')).not.toContainText('dev.hiconic.demo');
 await flag(panel(page),'groupId',false);await expect(root.locator('.resolution-artifact-cell')).toHaveText(/library#1.0/);await expect(root.locator('.resolution-artifact-cell')).not.toContainText('dev.hiconic.demo');
 await flag(panel(page),'groupId',true);await expect(root.locator('.resolution-dependency-cell')).not.toContainText('dev.hiconic.demo');await expect(panel(page).getByRole('checkbox')).toHaveCount(0);
});

test("repository completion accepts artifact names, version prefixes and keyboard selection outside scroll containers",async({page})=>{
 await setup(page);const input=page.getByLabel('Terminal dependency 1');await input.fill('artifact-000');
 await expect(page.getByRole('option',{name:'dev.hiconic.demo:artifact-000#2.0',exact:true})).toBeVisible();
 await expect(page.locator('.resolver-options [role=listbox]')).toHaveCount(0);
 const popup=await page.getByRole('listbox',{name:'Known repository artifacts'}).boundingBox();expect(popup!.y).toBeGreaterThan(0);expect(popup!.y+popup!.height).toBeLessThanOrEqual(page.viewportSize()!.height);
 await input.press('ArrowUp');await input.press('Enter');await expect(input).toHaveValue('dev.hiconic.demo:artifact-000#2.0');
 await input.fill('dev.hiconic.demo:artifact-000#1');await expect(page.getByRole('option',{name:'dev.hiconic.demo:artifact-000#1.0',exact:true})).toBeVisible();await expect(page.getByRole('option',{name:'dev.hiconic.demo:artifact-000#2.0',exact:true})).toHaveCount(0);
 await input.press('ArrowDown');await input.press('Tab');await expect(input).toHaveValue('dev.hiconic.demo:artifact-000#1.0');
 await input.fill('');await input.press('Control+Space');await expect(page.getByRole('listbox')).toBeVisible();await input.press('Escape');await expect(page.getByRole('listbox')).toHaveCount(0);
 await input.fill('other.vendor:unknown#[1,2)');await expect(input).toHaveValue('other.vendor:unknown#[1,2)');
});

test("completion discards stale queries and clears proposals when repository selection changes",async({page})=>{
 await setup(page);const input=page.getByLabel('Terminal dependency 1');await input.fill('slow');await page.waitForTimeout(220);await input.fill('fast');
 await expect(page.getByRole('option',{name:'dev.hiconic.demo:fast-artifact#1.0',exact:true})).toBeVisible();await page.waitForTimeout(400);await expect(page.getByRole('option',{name:/slow-artifact/})).toHaveCount(0);
 await page.getByLabel('Resolve repository').fill('');await input.focus();await expect(page.getByRole('listbox')).toHaveCount(0);
});


test("Tab completes only the common prefix and then a unique version",async({page})=>{
 await setup(page);const input=page.getByLabel('Terminal dependency 1');await input.fill('dev.hiconic.demo:artifact');await expect(page.getByRole('listbox',{name:'Known repository artifacts'})).toBeVisible();await input.press('Tab');await expect(input).toHaveValue('dev.hiconic.demo:artifact-0');await expect(input).toBeFocused();await expect(page.getByRole('listbox',{name:'Known repository artifacts'})).toBeVisible();
 await input.fill('dev.hiconic.demo:artifact-000');await expect(page.getByRole('option',{name:'dev.hiconic.demo:artifact-000#2.0',exact:true})).toBeVisible();await input.press('Tab');await expect(input).toHaveValue('dev.hiconic.demo:artifact-000#');await expect(page.getByRole('listbox')).toBeVisible();await input.press('Tab');await expect(input).toHaveValue('dev.hiconic.demo:artifact-000#');await input.fill('dev.hiconic.demo:artifact-000#1');await expect(page.getByRole('option',{name:'dev.hiconic.demo:artifact-000#1.0',exact:true})).toBeVisible();await input.press('Tab');await expect(input).toHaveValue('dev.hiconic.demo:artifact-000#1.0');await expect(page.getByRole('listbox')).toHaveCount(0);
});

test("a truncated completion result cannot claim a unique common prefix",async({page})=>{
 await setup(page,'?wideCompletion=1');const input=page.getByLabel('Terminal dependency 1');await input.fill('dev.hiconic.demo:artifact-');await expect(page.getByRole('listbox')).toBeVisible();await input.press('Tab');await expect(input).toHaveValue('dev.hiconic.demo:artifact-');await expect(input).toBeFocused();await input.press('Escape');await input.press('Tab');await expect(input).not.toBeFocused();
});

test("expanding and collapsing a scrolled resolution preserves rows and scroll position",async({page})=>{
 await setup(page,'?wideTree=1');await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();const panel=page.locator('.resolution-analysis-panel:not([hidden])'),scroll=panel.locator('.resolution-tree-scroll');await expect(panel.getByRole('treeitem')).toHaveCount(91);await scroll.evaluate(el=>el.scrollTop=500);const row=panel.getByRole('treeitem').filter({hasText:'wide-020'});await row.scrollIntoViewIfNeeded();const before=await scroll.evaluate(el=>el.scrollTop);expect(before).toBeGreaterThan(0);await row.evaluate(el=>(window as any).savedTreeRow=el);await panel.locator('[role=tree]').evaluate(el=>(window as any).originalRows=Array.from(el.querySelectorAll('[role=treeitem]')).map(row=>({row,coordinate:row.querySelector('.coordinate'),nodes:Array.from(row.querySelectorAll('*'))})));await row.getByRole('button',{name:'Toggle dev.hiconic.demo:wide-020#1.0',exact:true}).click();await expect(panel.getByRole('treeitem')).toHaveCount(92);expect(await row.evaluate(el=>el===(window as any).savedTreeRow)).toBe(true);expect(await panel.locator('[role=tree]').evaluate(el=>(window as any).originalRows.every((entry:any)=>el.contains(entry.row)&&entry.row.querySelector('.coordinate')===entry.coordinate&&(entry.row===(window as any).savedTreeRow||entry.nodes.every((node:Element)=>node.isConnected))))).toBe(true);expect(Math.abs(await scroll.evaluate(el=>el.scrollTop)-before)).toBeLessThan(2);await row.getByRole('button',{name:'Toggle dev.hiconic.demo:wide-020#1.0',exact:true}).click();await expect(panel.getByRole('treeitem')).toHaveCount(91);expect(Math.abs(await scroll.evaluate(el=>el.scrollTop)-before)).toBeLessThan(2);
});


test("resolution masks interactions immediately and delays the visible loading indicator",async({page})=>{
 await setup(page,'?slowResolve=1');await page.clock.install({time:new Date('2026-01-01T00:00:00Z')});await page.clock.pauseAt(new Date('2026-01-01T00:00:01Z'));await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();const mask=page.locator('.async-mask');await expect(mask).toBeAttached();await expect(page.locator('.async-content')).toHaveAttribute('inert','');await expect(mask.getByRole('status')).toHaveCount(0);await page.clock.runFor(999);await expect(mask.getByRole('status')).toHaveCount(0);await page.clock.runFor(1);await expect(mask.getByRole('status')).toBeVisible();await page.clock.runFor(1500);await expect(page.getByRole('tree')).toBeVisible();await expect(mask).toHaveCount(0);await expect(page.locator('.async-content')).not.toHaveAttribute('inert','');expect(await page.evaluate(()=>(window as any).resolveRequests.length)).toBe(1);
});

test('interactive resolution acknowledges a decoded graph exactly once',async({page})=>{
 await resolved(page);await expect(page).toHaveURL(/operation=fixture-resolution-/);
 expect(await page.evaluate(()=>(window as any).resolutionResults.length)).toBe(1);
 expect(await page.evaluate(()=>(window as any).resolutionReleases.length)).toBe(1);
 expect(await page.evaluate(()=>(window as any).resolveRequests.length)).toBe(1);
 await expect(page.locator('.resolution-progress')).toContainText('completed');
});

test('cancellation shows progress, waits for acknowledgement and never fetches a result',async({page})=>{
 await setup(page,'?slowResolve=1&cancelResolve=1');await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();
 const mask=page.locator('.async-mask');await expect(mask.getByRole('button',{name:'Cancel resolution',exact:true})).toBeVisible();
 await expect(mask.getByLabel('Resolution progress')).toContainText('Resolve dependency graph');
 await page.screenshot({path:'test-results/resolution-progress.png',fullPage:true});
 await mask.getByRole('button',{name:'Cancel resolution',exact:true}).click();await expect(mask.getByRole('button',{name:'Cancelling…',exact:true})).toBeDisabled();
 await expect(mask).toHaveCount(0);await expect(page.locator('.resolution-progress')).toContainText('cancelled');await expect(page.getByRole('tree')).toHaveCount(0);
 expect(await page.evaluate(()=>(window as any).resolutionCancellations.length)).toBe(1);
 expect(await page.evaluate(()=>(window as any).resolutionResults?.length??0)).toBe(0);
 const count=await page.evaluate(()=>(window as any).resolutionPolls.length);await page.waitForTimeout(1000);expect(await page.evaluate(()=>(window as any).resolutionPolls.length)).toBe(count);
 await page.screenshot({path:'test-results/resolution-cancelled.png',fullPage:true});
});

test('inactive resolver tabs pause their polls and resume without restarting resolution',async({page})=>{
 await setup(page,'?slowResolve=1&cancelResolve=1');await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();
 await expect(page).toHaveURL(/operation=fixture-resolution-/);const tab=new URL(page.url()).hash.split("tab=")[1].split("&")[0];
 await page.getByRole('button',{name:'New Maven resolver',exact:true}).click();await page.waitForTimeout(300);
 const count=await page.evaluate(()=>(window as any).resolutionPolls.length);await page.waitForTimeout(1200);expect(await page.evaluate(()=>(window as any).resolutionPolls.length)).toBe(count);
 await page.locator("#tab-"+tab).click();await expect(page.getByRole('tree')).toBeVisible({timeout:15000});
 expect(await page.evaluate(()=>(window as any).resolveRequests?.length??0)).toBe(1);
});


test('progress history keeps its size and follows new entries unless scroll lock is enabled',async({page})=>{
 await setup(page,'?slowResolve=1&longProgress=1');await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();
 const progress=page.locator('.async-mask .resolution-progress'),scroll=progress.locator('.resolution-progress-scroll');
 await expect(progress).toBeVisible();await expect(progress.locator('li')).toHaveCount(12);
 const height=(await progress.boundingBox())!.height;
 const atBottom=()=>scroll.evaluate(el=>el.scrollHeight-el.clientHeight-el.scrollTop<2);
 await expect.poll(atBottom).toBe(true);
 await progress.getByRole('button',{name:'Scroll lock',exact:true}).click();await scroll.evaluate(el=>el.scrollTop=0);
 await page.evaluate(()=>(window as any).progressPhaseCount=18);await expect(progress.locator('li')).toHaveCount(18);
 expect(await scroll.evaluate(el=>el.scrollTop)).toBe(0);expect((await progress.boundingBox())!.height).toBeCloseTo(height,0);
 await progress.getByRole('button',{name:'Scroll lock',exact:true}).click();await expect.poll(atBottom).toBe(true);
 await page.evaluate(()=>(window as any).progressPhaseCount=22);await expect(progress.locator('li')).toHaveCount(22);await expect.poll(atBottom).toBe(true);
 expect((await progress.boundingBox())!.height).toBeCloseTo(height,0);
 await page.screenshot({path:'test-results/resolution-progress-scroll.png',fullPage:true});
});

test('multi-entry views offer a local filter and retains complete expanded dependers',async({page})=>{
 await resolved(page);await expect(panel(page).getByLabel('Filter entries')).toHaveCount(0);
 await page.getByRole('tab',{name:'Solutions',exact:false}).click();const p=panel(page),input=p.getByLabel('Filter entries');await expect(input).toBeVisible();await expect(p.getByRole('treeitem')).toHaveCount(2);
 await input.fill('C');await expect(p.getByRole('treeitem')).toHaveCount(1);await expect(p.getByRole('treeitem')).toContainText('core');
 await p.getByRole('button',{name:'Toggle dev.hiconic.demo:core#2.0',exact:true}).click();await expect(p.getByRole('treeitem')).toHaveCount(2);await expect(p.getByRole('treeitem').last()).toContainText('library');
 await input.fill('#9.*');await expect(p.getByRole('treeitem')).toHaveCount(0);await input.press('Escape');await expect(input).toHaveValue('');await expect(p.getByRole('treeitem')).toHaveCount(3);
 expect(await page.evaluate(()=>(window as any).resolveRequests.length)).toBe(1);
});

test('early Tab waits for lookup and extends structural coordinate prefixes without choosing a version',async({page})=>{
 await setup(page);const input=page.getByLabel('Terminal dependency 1');await input.fill('slow');await input.press('Tab');await expect(input).toHaveValue('dev.hiconic.demo:slow-artifact#');await expect(input).toBeFocused();
 await input.fill('dev.hiconic.');await page.getByRole('listbox').waitFor();await input.press('Tab');await expect(input).toHaveValue('dev.hiconic.demo:artifact-0');
 await input.fill('slow');await input.press('Tab');await input.press('Escape');await page.waitForTimeout(650);await expect(input).toHaveValue('slow');await expect(page.getByRole('listbox')).toHaveCount(0);
});


test('progress durations advance while running and remain fixed after completion',async({page})=>{
 await setup(page,'?slowResolve=1');await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();
 const progress=page.locator('.async-mask .resolution-progress');await expect(progress).toBeVisible();await expect(progress.locator('.resolution-progress-total time')).toHaveText(/s$/);await expect(progress.getByLabel('Step duration')).toHaveText(/s$/);
 await progress.getByRole('button',{name:'Scroll lock',exact:true}).click();await expect(page.getByRole('tree')).toBeVisible();
 const final=page.locator('.resolver-inputs>.resolution-progress');await expect(final.getByRole('button',{name:'Scroll lock',exact:true})).toHaveAttribute('aria-pressed','true');
 const total=await final.locator('.resolution-progress-total time').innerText(),step=await final.getByLabel('Step duration').innerText();await page.waitForTimeout(1100);await expect(final.locator('.resolution-progress-total time')).toHaveText(total);await expect(final.getByLabel('Step duration')).toHaveText(step);
});

test('a resolver tab reuses freshness until explicitly refreshed or its repository changes',async({page})=>{
 await resolved(page);const input=page.getByLabel('Terminal dependency 1');await input.fill('dev.hiconic.demo:core#2.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();await expect.poll(()=>page.evaluate(()=>(window as any).resolutionReleases.length)).toBe(2);
 expect(await page.evaluate(()=>(window as any).freshnessOpens.length)).toBe(1);expect(await page.evaluate(()=>(window as any).resolveRequests.map((r:any)=>r.resolutionScope))).toEqual(['freshness-1','freshness-1']);
 await page.getByRole('button',{name:'Refresh repository state',exact:true}).click();await expect.poll(()=>page.evaluate(()=>(window as any).resolutionReleases.length)).toBe(3);expect(await page.evaluate(()=>(window as any).resolveRequests[2].resolutionScope)).toBe('freshness-2');
 await page.getByLabel('Resolve repository').fill('');await page.getByLabel('Resolve repository').fill('demo-releases');await expect(page.locator('.resolver-freshness')).toContainText('State opens on first resolve');await page.getByRole('button',{name:'Resolve',exact:true}).click();await expect.poll(()=>page.evaluate(()=>(window as any).resolutionReleases.length)).toBe(4);expect(await page.evaluate(()=>(window as any).resolveRequests[3].resolutionScope)).toBe('freshness-3');
});

test('an expired scope is refreshed automatically on the next resolve without blocking the action',async({page})=>{
 await setup(page,'?shortScope=1&noHeartbeat=1');await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();await expect(page.getByRole('tree')).toBeVisible();
 await page.waitForTimeout(3000);await expect(page.getByRole('button',{name:'Resolve',exact:true})).toBeEnabled();expect(await page.evaluate(()=>(window as any).freshnessOpens.length)).toBe(1);
 await page.getByRole('button',{name:'Resolve',exact:true}).click();await expect.poll(()=>page.evaluate(()=>(window as any).resolutionReleases.length)).toBe(2);expect(await page.evaluate(()=>(window as any).resolveRequests.map((r:any)=>r.resolutionScope))).toEqual(['freshness-1','freshness-2']);
});

test('structural completion traverses group, artifact and version ambiguities with Tab',async({page})=>{
 await setup(page,'?structuralCompletion=1');const input=page.getByLabel('Terminal dependency 1');await input.fill('com');await input.press('Tab');await expect(input).toHaveValue('com.braintribe.');await expect(page.getByRole('option',{name:'com.braintribe.gm:',exact:true})).toBeVisible();
 await page.getByRole('option',{name:'com.braintribe.gm:',exact:true}).click();await expect(input).toHaveValue('com.braintribe.gm:');await input.press('Tab');await expect(input).toHaveValue('com.braintribe.gm:gm-core-');
 await input.fill('com.braintribe.gm:gm-core-api');await input.press('Tab');await expect(input).toHaveValue('com.braintribe.gm:gm-core-api'); // api and api-test are still ambiguous
 await input.fill('com.braintribe.gm:gm-core-api#');await input.press('Tab');await expect(input).toHaveValue('com.braintribe.gm:gm-core-api#2.0.13');await input.press('Tab');await expect(input).toHaveValue('com.braintribe.gm:gm-core-api#2.0.13');
 await input.fill('com.braintribe.gm:gm-core-api#2.0.139');await input.press('Tab');await expect(page.getByRole('listbox')).toHaveCount(0);await expect(input).toHaveValue('com.braintribe.gm:gm-core-api#2.0.139');
});


test('independent resolver tabs acquire independent freshness scopes',async({page})=>{
 await resolved(page);await page.getByRole('button',{name:'New Maven resolver',exact:true}).click();
 // Hash navigation is asynchronous: the previous tab has the same repository value.
 await expect(page.getByRole('tab',{name:'Maven resolver',exact:true})).toHaveAttribute('aria-selected','true');
 const active=page.locator('.resolver-panel:not([hidden])');await expect(active.getByLabel('Resolve repository')).toHaveValue('demo-releases');
 const input=active.getByLabel('Terminal dependency 1');await input.fill('dev.hiconic.demo:core#2.0');await expect(input).toHaveValue('dev.hiconic.demo:core#2.0');await active.getByRole('button',{name:'Resolve',exact:true}).click();
 await expect.poll(()=>page.evaluate(()=>(window as any).resolutionReleases.length)).toBe(2);expect(await page.evaluate(()=>(window as any).resolveRequests.map((r:any)=>r.resolutionScope))).toEqual(['freshness-1','freshness-2']);
});


test('one Tab crosses unique levels and stops only at a real name or version ambiguity',async({page})=>{
 await setup(page,'?structuralCompletion=1');const input=page.getByLabel('Terminal dependency 1');
 await input.fill('org.uni');await input.press('Tab');await expect(input).toHaveValue('org.unique:only-artifact#1.2.3');await expect(page.getByRole('listbox')).toHaveCount(0);
 await input.fill('org.ver');await input.press('Tab');await expect(input).toHaveValue('org.versions:only-artifact#1.2.3');await expect(page.getByRole('option',{name:'org.versions:only-artifact#1.2.30',exact:true})).toBeVisible();
 await input.press('Tab');await expect(input).toHaveValue('org.versions:only-artifact#1.2.3');await input.fill('org.versions:only-artifact#1.2.31');await input.press('Tab');await expect(page.getByRole('listbox')).toHaveCount(0);
});

test('analysis tabs are built on first use and preserve their existing tree on return',async({page})=>{
 await resolved(page);await expect(page.locator('.resolution-browser')).toHaveCount(1);
 await page.getByRole('tab',{name:/^Solutions/}).click();await expect(page.locator('.resolution-browser')).toHaveCount(2);const p=panel(page);await p.getByRole('button',{name:'Toggle dev.hiconic.demo:core#2.0',exact:true}).click();await p.locator('[role=tree]').evaluate(el=>(window as any).retainedSolutionsTree=el);
 await page.getByRole('tab',{name:/^Terminals/}).click();await page.getByRole('tab',{name:/^Solutions/}).click();expect(await panel(page).locator('[role=tree]').evaluate(el=>el===(window as any).retainedSolutionsTree)).toBe(true);await expect(panel(page).getByRole('treeitem')).toHaveCount(3);expect(await page.evaluate(()=>(window as any).resolveRequests.length)).toBe(1);
});

test('finished progress steps expose their details through tooltips while active progress stays inline',async({page})=>{
 await setup(page,'?slowResolve=1&cancelResolve=1');await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();
 const active=page.locator('.async-mask .resolution-progress');await expect(active.locator('.resolution-phase-count')).toBeVisible();await expect(active.locator('.resolution-phase-activity')).toBeVisible();await page.getByRole('button',{name:'Cancel resolution',exact:true}).click();await expect(page.locator('.async-mask')).toHaveCount(0);
 const log=page.locator('.resolver-inputs>.resolution-progress');await expect(log.locator('.resolution-phase-count')).toHaveCount(0);await expect(log.locator('.resolution-phase-activity')).toHaveCount(0);await expect(log.locator('li')).toHaveAttribute('title',/dependencies resolved[\s\S]*dev.hiconic.demo:core#2.0/);
});


test('visible-tab heartbeats preserve acquisition age and stop when the tab is hidden',async({page})=>{
 await setup(page,'?shortScope=1');await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();await expect(page.getByRole('tree')).toBeVisible();
 const stamp=await page.locator('.resolver-freshness time').getAttribute('title');await expect.poll(()=>page.evaluate(()=>(window as any).freshnessHeartbeats?.length??0)).toBeGreaterThan(0);expect(await page.locator('.resolver-freshness time').getAttribute('title')).toBe(stamp);expect(await page.evaluate(()=>(window as any).freshnessOpens.length)).toBe(1);
 await page.getByRole('button',{name:'New Maven resolver',exact:true}).click();await expect(page.getByRole('tab',{name:'Maven resolver',exact:true})).toHaveAttribute('aria-selected','true');const count=await page.evaluate(()=>(window as any).freshnessHeartbeats.length);await page.waitForTimeout(3000);expect(await page.evaluate(()=>(window as any).freshnessHeartbeats.length)).toBe(count);
 await page.getByRole('tab',{name:'Resolve · library#1.0',exact:true}).click();await expect(page.getByRole('tab',{name:'Resolve · library#1.0',exact:true})).toHaveAttribute('aria-selected','true');const active=page.locator('.resolver-panel:not([hidden])');await active.getByRole('button',{name:'Resolve',exact:true}).click();await expect.poll(()=>page.evaluate(()=>(window as any).resolutionReleases.length)).toBe(2);expect(await page.evaluate(()=>(window as any).freshnessOpens.length)).toBe(2);
});

test('staleness changes color and remains readable while resolving stays available',async({page})=>{
 await resolved(page);await page.clock.install();await page.clock.setSystemTime(new Date(Date.now()+16*60000));await page.clock.runFor(1000);await expect(page.locator('.state-age')).toHaveClass(/freshness-red/);await expect(page.locator('.state-age')).toContainText('16 minutes ago');await expect(page.getByRole('button',{name:'Resolve',exact:true})).toBeEnabled();
});


test('a server-rejected scope is replaced once without requiring another click',async({page})=>{
 await setup(page,'?rejectScope=1');await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();await expect(page.getByRole('tree')).toBeVisible();expect(await page.evaluate(()=>(window as any).freshnessOpens.length)).toBe(2);expect(await page.evaluate(()=>(window as any).resolveRequests.length)).toBe(1);expect(await page.evaluate(()=>(window as any).resolveRequests[0].resolutionScope)).toBe('freshness-2');
});


test('blurred terminal fields keep artifact and version visible without changing the full coordinate',async({page})=>{
 await setup(page);const input=page.getByLabel('Terminal dependency 1'),coordinate='org.example.a.very.long.namespace.with.additional.segments:visible-artifact#1.0';await input.fill(coordinate);await page.getByLabel('Resolve scope').focus();
 await expect.poll(()=>input.evaluate(el=>el.scrollLeft)).toBeGreaterThan(0);await expect(input).toHaveValue(coordinate);await expect(input).toHaveAttribute('title',coordinate);
 const bounds=await input.boundingBox(),artifact=await input.locator('..').locator('.coordinate-artifact').boundingBox();expect(artifact!.x).toBeGreaterThan(bounds!.x);expect(artifact!.x+artifact!.width).toBeLessThan(bounds!.x+bounds!.width);
 await input.focus();await input.press('Home');await expect.poll(()=>input.evaluate(el=>el.scrollLeft)).toBe(0);await input.press('End');await input.press('x');await expect(input).toHaveValue(coordinate+'x');await input.press('Backspace');await input.press('Escape');await page.getByLabel('Resolve scope').focus();await expect.poll(()=>input.evaluate(el=>el.scrollLeft)).toBeGreaterThan(0);await expect(input).toHaveValue(coordinate);
});


test('multi-terminal analysis shares the local filter while retaining its own query',async({page})=>{
 await setup(page,'?multipleRoots=1');await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();await expect(page.getByRole('tree')).toBeVisible();
 const terminals=panel(page);await terminals.getByLabel('Filter entries').fill('library');await expect(terminals.getByLabel('Filter entries')).toHaveValue('library');await page.getByRole('tab',{name:/^Solutions/}).click();await expect(panel(page).getByLabel('Filter entries')).toHaveValue('');await panel(page).getByLabel('Filter entries').fill('core');await page.getByRole('tab',{name:/^Terminals/}).click();await expect(panel(page).getByLabel('Filter entries')).toHaveValue('library');expect(await page.evaluate(()=>(window as any).resolveRequests.length)).toBe(1);
});

test('resolver panels share balanced insets and progress duration edges',async({page})=>{
 await resolved(page);const form=page.locator('.resolver-options'),controls=page.locator('.resolver-controls');const style=await form.evaluate(el=>{const s=getComputedStyle(el);return [s.paddingTop,s.paddingRight,s.paddingBottom,s.paddingLeft]});expect(new Set(style).size).toBe(1);
 const positions=await controls.locator('select').evaluateAll(els=>els.map(el=>el.getBoundingClientRect().left));expect(new Set(positions).size).toBe(1);const button=form.getByRole('button',{name:'Add terminal dependency',exact:true});await expect(button.locator('svg')).toBeVisible();expect(await button.innerText()).toBe('');
 const log=page.locator('.resolver-inputs>.resolution-progress'),total=await log.locator('.resolution-progress-total time').boundingBox(),step=await log.getByLabel('Step duration').first().boundingBox();expect(Math.abs(total!.x+total!.width-step!.x-step!.width)).toBeLessThan(1);
 await page.screenshot({path:'test-results/resolver-balanced-layout.png',fullPage:true});
});


test('resolver uses a full controls frame and a persistent accessible splitter without a duplicate page heading',async({page})=>{
 await setup(page);await expect(page.locator('.workspace-heading')).toHaveCount(0);await expect(page.locator('.resolver-controls-heading').getByRole('heading',{name:'Maven resolver',exact:true})).toBeVisible();await expect(page.locator('.resolver-controls-heading').getByRole('button',{name:'Help: Dependency resolution',exact:true})).toBeVisible();
 const controls=page.locator('.resolver-inputs'),borders=await controls.evaluate(el=>{const s=getComputedStyle(el);return [s.borderTopWidth,s.borderRightWidth,s.borderBottomWidth,s.borderLeftWidth]});expect(new Set(borders)).toEqual(new Set(['1px']));
 const input=page.getByLabel('Terminal dependency 1');await input.fill('dev.hiconic.demo:library#1.0');const divider=page.getByRole('separator',{name:'Resize resolver controls',exact:true}),before=(await controls.boundingBox())!.width;await divider.focus();await divider.press('ArrowRight');await divider.press('ArrowRight');expect((await controls.boundingBox())!.width).toBeGreaterThan(before+20);
 const box=(await divider.boundingBox())!;await page.mouse.move(box.x+box.width/2,box.y+box.height/2);await page.mouse.down();await page.mouse.move(box.x+70,box.y+box.height/2);await page.mouse.up();const width=(await controls.boundingBox())!.width;expect(width).toBeGreaterThan(before+60);await expect(input).toHaveValue('dev.hiconic.demo:library#1.0');
 const workspaceTabs=page.getByRole('tablist',{name:'Workspace',exact:true}).getByRole('tab'),previousCount=await workspaceTabs.count();await page.getByRole('button',{name:'New Maven resolver',exact:true}).click();await expect(workspaceTabs).toHaveCount(previousCount+1);await expect(page.getByRole('tab',{name:'Maven resolver',exact:true}).last()).toHaveAttribute('aria-selected','true');const active=page.locator('.resolver-panel:not([hidden])');await expect.poll(async()=>Math.abs((await active.locator('.resolver-inputs').boundingBox())!.width-width)).toBeLessThan(2);await page.screenshot({path:'test-results/resolver-controls-frame.png',fullPage:true});
});


test('resolver workspace fills its tab with no outer padding',async({page})=>{
 await setup(page);const surface=page.locator('.workspace-surface');const padding=await surface.evaluate(el=>{const s=getComputedStyle(el);return [s.paddingTop,s.paddingRight,s.paddingBottom,s.paddingLeft]});expect(padding).toEqual(['0px','0px','0px','0px']);
 const parent=(await surface.boundingBox())!,frame=(await page.locator('.resolver-inputs').boundingBox())!;expect(Math.abs(frame.x-parent.x)).toBeLessThan(1);expect(Math.abs(frame.y-parent.y)).toBeLessThan(1);expect(Math.abs(parent.y+parent.height-frame.y-frame.height)).toBeLessThan(1);
 await page.screenshot({path:'test-results/resolver-no-insets.png',fullPage:true});
});


test('navigation splitter resizes without remounting the resolver and persists after reload',async({page})=>{
 await setup(page);const input=page.getByLabel('Terminal dependency 1');await input.fill('dev.hiconic.demo:library#1.0');
 const divider=page.getByRole('separator',{name:'Resize navigation',exact:true}),sidebar=page.locator('.shell>aside');const before=(await sidebar.boundingBox())!.width;
 await divider.focus();await divider.press('ArrowRight');expect((await sidebar.boundingBox())!.width).toBe(before+16);
 const box=(await divider.boundingBox())!;await page.mouse.move(box.x+4,box.y+100);await page.mouse.down();await page.mouse.move(box.x+44,box.y+100);await page.mouse.up();
 const width=(await sidebar.boundingBox())!.width;expect(width).toBeGreaterThan(before+40);await expect(input).toHaveValue('dev.hiconic.demo:library#1.0');
 const footer=(await page.locator('.status-strip').boundingBox())!,main=(await page.locator('.shell>main').boundingBox())!;expect(footer.x).toBe(main.x+await page.locator('.shell>main').evaluate(el=>el.clientLeft));
 await page.reload();await expect(sidebar).toBeVisible();await expect.poll(async()=>(await sidebar.boundingBox())!.width).toBe(width);
 await page.setViewportSize({width:700,height:850});await expect(divider).not.toBeVisible();expect(await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth)).toBe(true);
});

test('resolver controls collapse without rebuilding the graph or losing inputs and progress',async({page})=>{
 await resolved(page);const tree=page.getByRole('tree');await tree.evaluate(el=>(el as HTMLElement).dataset.retained='yes');const input=page.getByLabel('Terminal dependency 1'),value=await input.inputValue(),before=(await page.locator('.resolver-results').boundingBox())!.width;
 await page.getByRole('button',{name:'Hide resolver controls',exact:true}).click();await expect(page.locator('.resolver-inputs')).toBeHidden();await expect(page.getByRole('separator',{name:'Resize resolver controls',exact:true})).toBeHidden();expect((await page.locator('.resolver-results').boundingBox())!.width).toBeGreaterThan(before+200);await expect(tree).toHaveAttribute('data-retained','yes');await expect(page.getByRole('button',{name:'Show resolver controls',exact:true})).toBeFocused();
 await page.getByRole('button',{name:'Show resolver controls',exact:true}).press('Enter');await expect(input).toHaveValue(value);await expect(page.getByRole('button',{name:'Hide resolver controls',exact:true})).toBeFocused();await expect(tree).toHaveAttribute('data-retained','yes');await expect(page.locator('.resolver-inputs>.resolution-progress')).toBeVisible();expect(await page.evaluate(()=>(window as any).resolveRequests.length)).toBe(1);
});

 test('stale metadata can be refreshed without terminal dependencies',async({page})=>{
 await resolved(page);await page.getByLabel('Terminal dependency 1').fill('');
 await page.clock.install();await page.clock.setSystemTime(new Date(Date.now()+16*60000));await page.clock.runFor(1000);
 await expect(page.locator('.state-age')).toHaveClass(/freshness-red/);
 const refresh=page.getByRole('button',{name:'Refresh repository state',exact:true});await expect(refresh).toBeEnabled();
 await refresh.click();await expect.poll(()=>page.evaluate(()=>(window as any).freshnessOpens.length)).toBe(2);
 await expect(page.locator('.state-age')).toHaveClass(/freshness-fresh/);await expect(refresh).toBeEnabled();
 expect(await page.evaluate(()=>(window as any).resolveRequests.length)).toBe(1);
 await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();
 await expect.poll(()=>page.evaluate(()=>(window as any).resolutionReleases.length)).toBe(2);
 expect(await page.evaluate(()=>(window as any).resolveRequests[1].resolutionScope)).toBe('freshness-2');
 });

test('structural links exposed through multiple MC associations render once per direction',async({page})=>{
 await setup(page,'?duplicateStructural=1');await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();await expect(page.getByRole('tree')).toBeVisible();
 await flag(panel(page),'Imports',true);await flag(panel(page),'Dependers',true);await expandEntry(page);
 const tree=page.getByRole('tree');await expect(tree.locator('.resolution-artifact-cell .coordinate').filter({hasText:'bom#1.0'})).toHaveCount(1);
 await tree.getByRole('button',{name:'Toggle dev.hiconic.demo:bom#1.0',exact:true}).click();
 await expect(tree.getByText('import depender',{exact:true})).toHaveCount(1);
 const reverse=tree.getByRole('treeitem').filter({has:page.getByText('import depender',{exact:true})});await expect(reverse.locator('.resolution-dependency-cell .badge').filter({hasText:/^import$/})).toHaveCount(0);
});

test('terminal dependencies mark their solution without adding a reverse leaf',async({page})=>{
 await resolved(page);await page.getByRole('tab',{name:/^Solutions/}).click();const p=panel(page);
 const library=p.getByRole('treeitem').filter({has:page.getByRole('button',{name:'Toggle dev.hiconic.demo:library#1.0',exact:true})});await expect(library.getByText('terminal',{exact:true})).toBeVisible();
 await library.locator('.tree-toggle').click();await expect(p.getByRole('treeitem')).toHaveCount(3);await expect(p.getByText('terminal',{exact:true})).toHaveCount(1);
 await page.getByRole('tab',{name:/^Terminals/}).click();await expect(panel(page).locator('.resolution-dependency-cell').first()).toContainText('1.0');
});

test('structural consolidation retains different requests, provenance and failures',async({page})=>{
 await page.goto('/e2e.html#/maven');
 const result=await page.evaluate(async()=>{
  const modulePath='/src/resolution.ts';const {uniqueStructuralEdges}=await import(modulePath);
  const artifact=(id:string)=>({groupId:'example',artifactId:id,version:'1.0'}),owner=artifact('owner'),solution=artifact('bom');
  const via={...solution,scope:'import',solution,depender:owner},declared={...via,declarator:owner};
  const edge=(value:any)=>({node:owner,via:value,relation:'import depender'});
  const kept=uniqueStructuralEdges([edge(via),edge(declared),edge({...declared}),edge({...declared,version:'[1,2)'}),edge({...declared,declarator:artifact('parent')}),edge({...declared,failure:{text:'Failed import'}})]);
  return {count:kept.length,retainedDeclarator:kept[0].via===declared,requests:kept.map((e:any)=>e.via.version)};
 });
 expect(result.count).toBe(4);expect(result.retainedDeclarator).toBe(true);expect(result.requests).toContain('[1,2)');
});

test('new graph views default to compact identities and no dependency column',async({page})=>{
 await setup(page);const terminal=page.getByLabel('Terminal dependency 1');await terminal.fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();
 await expect(page.getByRole('tree')).toBeVisible();const p=()=>panel(page);
 await expect(p().getByRole('button',{name:'groupId',exact:true})).toHaveAttribute('aria-pressed','false');await expect(p().getByRole('button',{name:'Dependency',exact:true})).toHaveAttribute('aria-pressed','false');await expect(p().getByRole('button',{name:'Scope',exact:true})).toHaveAttribute('aria-pressed','false');await expect(p().locator('.resolution-dependency-cell')).toHaveCount(0);
 await expect(p().locator('.resolution-artifact-cell').first()).toContainText('library#1.0');await expect(p().locator('.resolution-artifact-cell').first()).not.toContainText('dev.hiconic.demo');
 await treeAction(page,'Open node tab for dev.hiconic.demo:core#2.0');await expect(p().getByRole('button',{name:'groupId',exact:true})).toHaveAttribute('aria-pressed','false');await expect(p().locator('.resolution-dependency-cell')).toHaveCount(0);
 await terminal.fill('legacy.vendor:old-library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();await expect(p().locator('.resolution-artifact-cell').first()).toContainText('dev.hiconic.demo:library#1.0');await expect(p().locator('.resolution-dependency-cell')).toHaveCount(0);
 await flag(p(),'Dependency',true);await expect(p().locator('.resolution-dependency-cell').first()).toContainText('legacy.vendor:old-library#1.0');
});


test('terminal failures remain visible without aggregate failure or unresolved set entries',async({page})=>{
 await setup(page,'?terminalFailure=1');
 await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');
 await page.getByRole('button',{name:'Resolve',exact:true}).click();
 const failure=page.locator('.resolver-failure');
 await expect(failure).toBeVisible();await expect(page.getByRole('tab',{name:/Errors/})).toHaveAttribute('aria-selected','true');await expect(panel(page).locator('.resolution-errors')).toContainText('The terminal POM could not be loaded');await expect(panel(page).locator('.resolution-errors')).toContainText('The upstream rejected the request');
 await expect(page.getByRole('tab',{name:/Unresolved/})).toBeVisible();
 await expect(page.locator('.resolver-summary')).toContainText('1 unresolved');
 await page.getByRole('tab',{name:/Terminals/}).click();await page.getByRole('tree').getByRole('button',{name:'Show details for dev.hiconic.demo:library#1.0',exact:true}).click();
 const dialog=page.getByRole('dialog',{name:'Selected node details',exact:true});
 await expect(dialog.locator('.reason-message')).toContainText('The terminal POM could not be loaded');
 await dialog.getByText('Technical details',{exact:true}).click();
 await expect(dialog.getByText('The upstream rejected the request',{exact:true})).toBeVisible();
});

test('partial results retain the graph and provide a separate error hierarchy',async({page})=>{
 await resolved(page);await expect(page.getByRole('tab',{name:/Terminals/})).toHaveAttribute('aria-selected','true');
 await page.getByRole('tab',{name:/Errors/}).click();await expect(panel(page).locator('.resolution-errors')).toContainText('You do not have permission for this action.');
 await page.getByRole('tab',{name:/Terminals/}).click();await expect(page.getByRole('tree')).toBeVisible();
});
test('a resolution without reasons has no error tab or warning banner',async({page})=>{
 await setup(page,'?cleanResolution=1');await page.getByLabel('Terminal dependency 1').fill('dev.hiconic.demo:library#1.0');await page.getByRole('button',{name:'Resolve',exact:true}).click();
 await expect(page.locator('.resolver-summary')).toBeVisible();await expect(page.getByRole('tab',{name:/Errors/})).toHaveCount(0);await expect(page.locator('.resolver-failure')).toHaveCount(0);
});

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
import {saveAndShowRepositories} from "./repository-navigation";
import {test,expect} from '@playwright/test';
import {readFileSync} from 'node:fs';
const messages=JSON.parse(readFileSync(new URL('../src/locales/messages.json',import.meta.url),'utf8'));
const columns=['de','pt','ru','it','fr','sk','es'];
const text=(key:string,lang:string)=>lang==='en'?key:(messages as Record<string,string[]>)[key][columns.indexOf(lang)];
for(const lang of ['en','de','pt','ru','it','fr','sk','es'])test(`help and interface share ${lang} without losing drafts or enum values`,async({page})=>{
 const errors:string[]=[];page.on('pageerror',e=>errors.push(e.message));
 await page.goto('/e2e.html#/maven');
 await page.getByRole('button',{name:'Create repository',exact:true}).click();
 await page.getByLabel('Name',{exact:true}).fill('unsaved-draft');
 await page.locator('aside .language-picker select').selectOption(lang);await expect(page.locator('html')).toHaveAttribute('lang',lang);
 await page.getByRole('combobox',{name:text('Kind',lang),exact:true}).selectOption('proxy');
 await page.getByLabel(text('Upstream URL',lang),{exact:true}).fill('https://example.org/maven/');
 await page.getByLabel(text('Upstream URL',lang),{exact:true}).press('F1');
 const article=page.getByRole('article');await expect(article.getByRole('heading',{name:text('Proxy repositories',lang),exact:true})).toBeVisible();
 await expect(page).toHaveURL(/topic=proxy/);await expect(page).toHaveURL(/section=upstream/);
 await expect(article.locator('h2')).toHaveCount(3);
 await expect(article).toContainText('Maven');
 await page.getByRole('tab',{name:text('Create repository',lang),exact:true}).click();
 await expect(page.getByLabel(text('Name',lang),{exact:true})).toHaveValue('unsaved-draft');
 await expect(page.getByRole('combobox',{name:text('Kind',lang),exact:true})).toHaveValue('proxy');
 await expect(page.getByLabel(text('Upstream URL',lang),{exact:true})).toHaveValue('https://example.org/maven/');
 await page.getByRole('button',{name:text('Save repository',lang),exact:true}).click();await expect(page.getByRole('status').filter({hasText:text('Repository saved.',lang)}).last()).toBeVisible();await page.getByRole('link',{name:text('Repositories',lang),exact:true}).click();
 await expect(page.getByRole('row').filter({hasText:'unsaved-draft'})).toContainText(text('proxy',lang));
 await page.reload();await expect(page.locator('aside .language-picker select')).toHaveValue(lang);
 expect(errors).toEqual([]);
});
test('help supports contextual icons, links, back/forward, search, anchors and bounded scrolling',async({page})=>{
 await page.goto('/e2e.html#/security');
 await page.getByRole('button',{name:'Help: Access rules',exact:true}).first().click();
 const article=page.getByRole('article');await expect(article.getByRole('heading',{name:'Access rules',exact:true})).toBeVisible();
 await page.locator('.help-navigation').getByRole('link',{name:'Rule evaluation',exact:true}).click();await expect(page).toHaveURL(/section=evaluation/);
 await page.locator('.help-navigation').getByRole('link',{name:'Repository operations',exact:true}).click();await expect(article.getByRole('heading',{name:'Repository operations',exact:true})).toBeVisible();
 await page.goBack();await expect(article.getByRole('heading',{name:'Access rules',exact:true})).toBeVisible();
 await page.goForward();await expect(article.getByRole('heading',{name:'Repository operations',exact:true})).toBeVisible();
 await page.locator('aside .language-picker select').selectOption('de');await expect(article.getByRole('heading',{name:'Repository-Vorgänge',exact:true})).toBeVisible();
 const search=page.getByLabel('Hilfe durchsuchen');await search.pressSequentially('Prüfsummen',{delay:15});await expect(search).toBeFocused();await expect(search).toHaveValue('Prüfsummen');await expect(page.locator('.help-navigation ul')).toContainText('Dateien und Metadaten');
 const bounds=await page.locator('.help-article').evaluate(e=>({scroll:getComputedStyle(e).overflowY,height:e.clientHeight,bottom:e.getBoundingClientRect().bottom}));expect(bounds.scroll).toBe('auto');expect(bounds.height).toBeGreaterThan(150);expect(bounds.bottom).toBeLessThanOrEqual(1000);
});
test('F1 in a confidential dialog preserves its inputs and opens the precise help in a browser tab',async({page,context})=>{
 await page.goto('/e2e.html#/maven');await page.getByRole('button',{name:'Create repository'}).click();await page.getByLabel('Name',{exact:true}).fill('dialog-proxy');await page.getByRole('combobox',{name:'Kind',exact:true}).selectOption('proxy');await page.getByLabel('Upstream URL',{exact:true}).fill('https://example.org/maven/');await saveAndShowRepositories(page);await page.getByRole('row').filter({hasText:'dialog-proxy'}).getByRole('button',{name:'Manage',exact:true}).click();await page.getByRole('button',{name:'Set credentials',exact:true}).click();
 const dialog=page.getByRole('dialog',{name:'Upstream credentials',exact:true});await dialog.getByLabel('Password',{exact:true}).fill('not-a-real-secret');
 const opened=context.waitForEvent('page');await dialog.getByLabel('Password',{exact:true}).press('F1');const help=await opened;
 await expect(help).toHaveURL(/topic=proxy.*section=credentials/);await expect(help.getByRole('article').getByRole('heading',{name:'Proxy repositories',exact:true})).toBeVisible();await expect(dialog).toBeVisible();await expect(dialog.getByLabel('Password',{exact:true})).toHaveValue('not-a-real-secret');await help.close();
});
test('public help works without login and invalid routes or languages have a readable fallback',async({page})=>{
 await page.goto('/e2e.html?session=missing#/help?topic=parts&lang=sk&section=checksums');await expect(page.getByRole('article').getByRole('heading',{name:'Súbory a metadáta',exact:true})).toBeVisible();await expect(page.getByRole('navigation',{name:'Workspace navigation'})).toHaveCount(0);await expect(page.getByRole('img',{name:'Pocidade',exact:true})).toBeVisible();
 await page.goto('/e2e.html?session=missing#/help?topic=bogus&lang=xx');await expect(page.getByRole('article').getByRole('heading',{name:'Prvé kroky',exact:true})).toBeVisible();
 await page.goto('/e2e.html?session=missing#/help?topic=bogus&lang=sk');await expect(page.getByRole('article')).toContainText('Téma sa nenašla.');
});
test('help Markdown rejects active HTML and unsafe links but preserves modeled navigation',async({page})=>{
 await page.goto('/e2e.html#/');const result=await page.evaluate(async()=>{
  const {renderHelp}=await import('/src/help/render.ts');return renderHelp('<script>window.helpExecuted=true</script>\n\n<img src=x onerror="window.helpExecuted=true">\n\n[bad](javascript:alert(1))\n\n[credentials](proxy.md#credentials)\n\n## Credentials {#credentials}','proxy','test',(topic:string,section?:string)=>`#/help?topic=${topic}&section=${section??''}`);
 });expect(result).not.toMatch(/<script|<img|onerror|javascript:/);expect(result).toContain('#/help?topic=proxy&amp;section=credentials');expect(result).toContain('data-help-section="credentials"');
});

test('a failed help language chunk shows recovery without hiding the application',async({page})=>{
 await page.goto('/e2e.html#/help?topic=start&lang=en');await expect(page.getByRole('article').getByRole('heading',{name:'Getting started',exact:true})).toBeVisible();
 await page.route('**/src/help/bundles/de.ts*',route=>route.abort());await page.locator('aside .language-picker select').selectOption('de');await expect(page.getByRole('article')).toContainText('Die Hilfe konnte nicht geladen werden.');await expect(page.getByRole('article').getByRole('button',{name:'Erneut versuchen',exact:true})).toBeVisible();await expect(page.locator('aside .language-picker select')).toBeVisible();
 await page.locator('aside .language-picker select').selectOption('en');await expect(page.getByRole('article').getByRole('heading',{name:'Getting started',exact:true})).toBeVisible();
});

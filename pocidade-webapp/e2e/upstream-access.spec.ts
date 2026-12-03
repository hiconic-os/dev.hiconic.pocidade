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
import {saveAndShowRepositories} from './repository-navigation';
test.beforeEach(async({page})=>{page.on('pageerror',error=>{throw error;});});

test('suggests GitHub capabilities and preserves an explicit Maven override',async({page})=>{
 await page.goto('/e2e.html#/maven');await page.getByRole('button',{name:'Create repository',exact:true}).click();await page.getByLabel('Name',{exact:true}).fill('github-capabilities');await page.getByRole('combobox',{name:'Kind',exact:true}).selectOption('proxy');await page.getByLabel('Upstream URL',{exact:true}).fill('https://maven.pkg.github.com/hiconic-os/maven-repo-dev');
 await expect(page.getByRole('combobox',{name:'Protocol',exact:true})).toHaveValue('github');await expect(page.getByLabel('Owner',{exact:true})).toHaveValue('hiconic-os');await expect(page.getByLabel('Repository',{exact:true})).toHaveValue('maven-repo-dev');await saveAndShowRepositories(page);
 const row=page.getByRole('row').filter({has:page.getByRole('cell',{name:'github-capabilities',exact:true})});await row.getByRole('button',{name:'Manage',exact:true}).click();await expect(page.getByRole('combobox',{name:'Protocol',exact:true})).toHaveValue('github');await page.getByRole('combobox',{name:'Protocol',exact:true}).selectOption('maven');await saveAndShowRepositories(page);await row.getByRole('button',{name:'Manage',exact:true}).click();await expect(page.getByRole('combobox',{name:'Protocol',exact:true})).toHaveValue('maven');await expect(page.getByLabel('Owner',{exact:true})).toHaveCount(0);
});

test('stores Pocidade API capabilities independently of a change feed',async({page})=>{
 await page.goto('/e2e.html#/maven');await page.getByRole('button',{name:'Create repository',exact:true}).click();await page.getByLabel('Name',{exact:true}).fill('pocidade-capabilities');await page.getByRole('combobox',{name:'Kind',exact:true}).selectOption('proxy');await expect(page.getByLabel('Name',{exact:true})).toHaveValue('pocidade-capabilities');await expect(page.getByRole('combobox',{name:'Kind',exact:true})).toHaveValue('proxy');await page.getByLabel('Upstream URL',{exact:true}).fill('https://repo.example/maven/library');await expect(page.getByRole('combobox',{name:'Kind',exact:true})).toHaveValue('proxy');await page.getByRole('combobox',{name:'Protocol',exact:true}).selectOption('pocidade');await page.getByLabel('API endpoint',{exact:true}).fill('https://repo.example/services/web-rpc');await page.getByLabel('Repository',{exact:true}).fill('library');await saveAndShowRepositories(page);
 await page.getByRole('row').filter({has:page.getByRole('cell',{name:'pocidade-capabilities',exact:true})}).getByRole('button',{name:'Manage',exact:true}).click();await expect(page.getByRole('combobox',{name:'Protocol',exact:true})).toHaveValue('pocidade');await expect(page.getByLabel('API endpoint',{exact:true})).toHaveValue('https://repo.example/services/web-rpc');await expect(page.getByLabel('Repository',{exact:true})).toHaveValue('library');
});

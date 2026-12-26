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
test('known nested reasons have a useful message while their technical tree stays collapsed',async({page})=>{
 await page.goto('/e2e.html#/maven/artifacts');await page.getByLabel('Search artifacts',{exact:true}).fill('reason-known');await page.getByRole('button',{name:'Search',exact:true}).click();await expect(page.getByRole('alert')).toContainText('This configuration changed. Reload it before saving again.');await expect(page.getByRole('alert')).not.toContainText('InternalError');await page.getByRole('button',{name:'View log',exact:true}).click();const log=page.getByRole('dialog',{name:'Activity log'});await expect(log.getByText('backend revision mismatch',{exact:true})).not.toBeVisible();await log.getByText('Technical details',{exact:true}).click();await expect(log.getByText('backend revision mismatch',{exact:true})).toBeVisible();await expect(log.getByText('RepositoryRevisionConflict',{exact:true})).toBeVisible();
});
test('unknown reasons show their first message and reveal the complete cause tree on demand',async({page})=>{
 await page.goto('/e2e.html#/maven/artifacts');await page.getByLabel('Search artifacts',{exact:true}).fill('reason-unknown');await page.getByRole('button',{name:'Search',exact:true}).click();await expect(page.getByRole('alert')).toContainText('Artifact storage is temporarily unavailable.');await expect(page.getByRole('alert')).not.toContainText('StorageIncident');await expect(page.getByRole('alert').getByRole('textbox',{name:'Reference'})).toHaveValue('fixture-traceback-001');await page.getByRole('button',{name:'View log',exact:true}).click();const log=page.getByRole('dialog',{name:'Activity log'});await expect(log.getByText('A storage volume could not be read.',{exact:true})).not.toBeVisible();await log.getByText('Technical details',{exact:true}).click();await expect(log.getByText('A storage volume could not be read.',{exact:true})).toBeVisible();await expect(log.getByText('StorageIncident',{exact:true})).toBeVisible();
});
test('equivalent errors remain expanded through operation polling',async({page})=>{
 await page.goto('/e2e.html?progress=1&planned=1&syncFailure=1#/syncs?repo=progress-repo&job=progress-fixture');await page.getByRole('tab',{name:'Diagnostics',exact:true}).click();const details=page.locator('.operation-detail .reason-technical');await details.locator('summary').click();await expect(details).toHaveAttribute('open','');const before=await page.evaluate(()=>(window as any).failurePolls??0);await expect.poll(()=>page.evaluate(()=>(window as any).failurePolls??0),{timeout:10000}).toBeGreaterThan(before);await expect(details).toHaveAttribute('open','');await expect(details).toContainText('No payload files');await expect(page.getByRole('heading',{name:'Transfer diagnostics',exact:true})).toBeVisible();
});

test('completed sync warnings remain retryable and expose typed causes only in selection details',async({page})=>{
 await page.goto('/e2e.html?progress=1&planned=1&syncTransferWarnings=1#/syncs?repo=progress-repo&job=progress-fixture');await expect(page.getByRole('button',{name:'Resume',exact:true})).toBeVisible();await page.getByRole('tab',{name:/^Warnings/}).click();await expect(page.getByRole('tabpanel',{name:'Warnings',exact:true})).toContainText('library-0-1.0.jar');await expect(page.getByText('Metadata identity mismatch',{exact:true})).toHaveCount(0);await page.getByRole('button',{name:'Warning details for dev.example:library-0#1.0',exact:true}).click();const dialog=page.getByRole('dialog',{name:'Warning details',exact:true});await expect(dialog).toContainText('Could not import library-1.0.jar');await dialog.getByText('Technical details',{exact:true}).click();await expect(dialog).toContainText('Metadata identity mismatch');await expect(dialog.getByRole('textbox',{name:'Reference'}).first()).toHaveValue('transfer-fixture-reference');
});

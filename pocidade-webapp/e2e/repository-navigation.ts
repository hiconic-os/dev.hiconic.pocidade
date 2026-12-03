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
import {expect,type Page} from '@playwright/test';
export async function saveAndShowRepositories(page:Page){
 await page.getByRole('button',{name:'Save repository',exact:true}).click();
 await expect(page.getByRole('status').filter({hasText:'Repository saved.'}).last()).toBeVisible();
 await page.getByRole('link',{name:'Repositories',exact:true}).click();
}

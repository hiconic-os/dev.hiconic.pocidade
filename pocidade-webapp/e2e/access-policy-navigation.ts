// SPDX-License-Identifier: Apache-2.0
import type {Page} from '@playwright/test';
export const activeAccessPage=(page:Page)=>page.locator('.access-stack-page:not([hidden])');
export async function beginAccessRule(page:Page){await page.getByRole('button',{name:'Add rule',exact:true}).click();await activeAccessPage(page).getByRole('button',{name:'New rule',exact:true}).click();return activeAccessPage(page).locator('.access-rule-fields');}
export async function insertAccessRule(page:Page){await activeAccessPage(page).getByRole('button',{name:'Insert',exact:true}).click();}

export async function addRole(scope:any,name:string){
 const page=scope.page();await scope.getByRole('button',{name:'Add role',exact:true}).click();const picker=page.locator('.access-stack-page:not([hidden]) .role-picker');await picker.getByRole('searchbox',{name:'Search roles'}).fill(name);await picker.getByRole('option',{name,exact:true}).click();await picker.getByRole('button',{name:'Add role',exact:true}).click();
}

// SPDX-License-Identifier: Apache-2.0
import type {Page} from '@playwright/test';
export const activeAccessPage=(page:Page)=>page.locator('.access-stack-page:not([hidden])');
export async function beginAccessRule(page:Page){await page.getByRole('button',{name:'Add rule',exact:true}).click();await activeAccessPage(page).getByRole('button',{name:'New rule',exact:true}).click();return activeAccessPage(page).locator('.access-rule-fields');}
export async function insertAccessRule(page:Page){await activeAccessPage(page).getByRole('button',{name:'Insert',exact:true}).click();}

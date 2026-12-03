import {expect,type Page,type Locator} from '@playwright/test';
export async function treeAction(page:Page,label:string){
 const subject=label.replace(/^(Open node tab for |Show details for |Exclude subtree |Resolve )/,'');
 await page.getByRole('button',{name:'Actions · '+subject,exact:true}).first().click();
 await page.getByRole('menuitem',{name:label,exact:true}).click();
}
export async function tableAction(page:Page,row:Locator,label:string){
 const direct=row.getByRole('button',{name:label,exact:true});if(await direct.isVisible()){await direct.click();return;}
 await row.getByRole('button',{name:/^Actions · /}).click();await page.getByRole('menuitem',{name:label,exact:true}).click();
}

// SPDX-License-Identifier: Apache-2.0
import {NamedAccessPolicy} from '@dev.hiconic/pocidade_pocidade-data-model';
import {newPolicy,modeledPolicy} from '../src/accessPolicies';
export function accessPoliciesFixture(){
 let counter=0;const policies=new Map<string,any>();
 const seed=NamedAccessPolicy.create();seed.policyId='readers';seed.key='readers';seed.name='Shared readers';seed.revision=1n;seed.policy=modeledPolicy({...newPolicy('rule'),name:'Reader permission',roles:['reader']});policies.set(seed.policyId,seed);
 return {
  async repositoryRoles(options:any){const names=['admin','ci','developer','reader','repo-admin',...Array.from({length:220},(_,i)=>'team-'+String(i).padStart(3,'0'))];const matches=names.filter(name=>options.names?.length?options.names.includes(name):name.includes(options.query??''));const offset=options.offset??0;return {available:true,roles:matches.slice(offset,offset+200).map(name=>({name,roleId:'role:'+name})),hasMore:matches.length>offset+200};},
  async accessPolicies(options:any,offset=0){const items=options.templates?['public-read','allow-all','deny-all'].map(key=>{const value=NamedAccessPolicy.create();value.policyId='template:'+key;value.key=key;value.name=key==='allow-all'?'Allow everything':key;value.policy=modeledPolicy({...newPolicy('rule'),name:key,everyone:key!=='allow-all',effect:key==='deny-all'?'deny':'allow',actions:key==='public-read'?['browse','download']:['browse','download','publish','delete','manage']});return value;}):[...policies.values()].filter(p=>!options.query||(p.key+' '+p.name).includes(options.query));return {items:items.slice(offset,offset+50),hasMore:items.length>offset+50};},
  async accessPolicy(id:string){return {policy:policies.get(id),usedBy:[]};},
  async saveAccessPolicy(value:any){if(!value.policyId)value.policyId='new-policy-'+(++counter);value.revision+=1n;policies.set(value.policyId,value);return {policy:value,usedBy:[]};},
  async deleteAccessPolicy(value:any){policies.delete(value.policyId);return true;},
  async inspectAccessPolicy(){return {allowed:false,decided:false,terminal:false,entries:[{path:'repository/0',name:'Reader permission',kind:'rule',result:'abstain',explanation:'Audience does not match'}]};}
 };
}

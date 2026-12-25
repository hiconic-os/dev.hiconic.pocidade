// SPDX-License-Identifier: Apache-2.0
import {hc} from '@dev.hiconic/tf.js_hc-js-api';
import {AccessRule,AccessPolicySequence,AccessPolicyReference,RepositoryAction,RuleEffect,ContentSelector} from '@dev.hiconic/pocidade_pocidade-data-model';
export interface PolicyDraft {kind:'rule'|'sequence'|'reference';name:string;everyone:boolean;roles:string[];manualRoles:string[];actions:string[];effect:'allow'|'deny';terminal:boolean;source:string;policies:PolicyDraft[];policyId:string;legacy?:Record<string,string|null>;}
export const newPolicy=(kind:PolicyDraft['kind']='sequence'):PolicyDraft=>({kind,name:'',everyone:false,roles:[],manualRoles:[],actions:['browse','download'],effect:'allow',terminal:false,source:'',policies:[],policyId:''});
export function policyDraft(node:any):PolicyDraft {
 if(!node)return newPolicy();const value=newPolicy();value.name=node.name??'';
 if(AccessPolicySequence.isInstance(node)){value.kind='sequence';value.policies=Array.from(node.policies??[]).map(policyDraft);}
 else if(AccessPolicyReference.isInstance(node)){value.kind='reference';value.policyId=node.policyId??'';}
 else{value.kind='rule';value.everyone=!!node.everyone;value.roles=Array.from(node.roles??[]) as string[];value.manualRoles=Array.from(node.manualRoles??[]) as string[];value.actions=Array.from(node.actions??[]).map((action:any)=>typeof action==='string'?action:action.name());value.effect=(typeof node.effect==='string'?node.effect:node.effect?.name())==='deny'?'deny':'allow';value.terminal=!!node.terminal;value.source=node.conditionSource??'';const selector=node.legacySelector??node.selector;if(selector)value.legacy=Object.fromEntries(['name','groupIdPattern','artifactIdPattern','versionPattern','classifierPattern','typePattern'].map(key=>[key,selector[key]??null]));}
 return value;
}
export const repositoryPolicy=(repository:any)=>repository.accessPolicy?policyDraft(repository.accessPolicy):{...newPolicy(),policies:Array.from(repository.rules??[]).map(policyDraft)};
export const clonePolicy=(value:PolicyDraft):PolicyDraft=>({...value,roles:[...value.roles],manualRoles:[...value.manualRoles],actions:[...value.actions],legacy:value.legacy?{...value.legacy}:undefined,policies:value.policies.map(clonePolicy)});
export function modeledPolicy(draft:PolicyDraft):any {
 const node=draft.kind==='sequence'?AccessPolicySequence.create():draft.kind==='reference'?AccessPolicyReference.create():AccessRule.create();node.name=draft.name||null;
 if(AccessPolicySequence.isInstance(node))for(const child of draft.policies)node.policies.push(modeledPolicy(child));
 else if(AccessPolicyReference.isInstance(node))node.policyId=draft.policyId;
 else{node.everyone=draft.everyone;node.effect=draft.effect==='deny'?RuleEffect.deny:RuleEffect.allow;node.terminal=draft.terminal;node.conditionSource=draft.source.trim()||null;for(const role of draft.roles)node.roles.add(role);for(const role of draft.manualRoles)node.manualRoles.add(role);for(const action of draft.actions)node.actions.add(RepositoryAction[hc.Symbol.enumType].getConstant(action));if(draft.legacy){const selector=ContentSelector.create();for(const [key,value]of Object.entries(draft.legacy))(selector as any)[key]=value;node.legacySelector=selector;}}
 return node;
}
export function atPolicy(root:PolicyDraft,path:number[]):PolicyDraft|undefined{let node:PolicyDraft|undefined=root;for(const index of path)node=node?.policies[index];return node;}
export function replacePolicy(root:PolicyDraft,path:number[],value:PolicyDraft):PolicyDraft{if(!path.length)return value;return {...root,policies:root.policies.map((child,index)=>index===path[0]?replacePolicy(child,path.slice(1),value):child)};}
export const policyCount=(node:PolicyDraft):number=>node.kind==='sequence'?node.policies.reduce((n,child)=>n+policyCount(child),0):1;

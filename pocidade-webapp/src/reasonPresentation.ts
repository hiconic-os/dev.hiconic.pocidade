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
import {t} from './i18n';
/** Presentation uses modeled identity, never arbitrary words in an error's prose. */
export function reasonType(reason:any):string {
 try{return typeof reason?.TypeSignature==='function'?reason.TypeSignature():typeof reason?.typeSignature==='string'?reason.typeSignature:'';}catch{return '';}
}
export const reasonName=(reason:any)=>reasonType(reason).split('.').pop()??'';
export function reasonNodes(reason:any):any[]{
 const result:any[]=[],seen=new Set<any>(),pending=[reason];
 while(pending.length&&result.length<2048){const node=pending.pop();if(!node||seen.has(node))continue;seen.add(node);result.push(node);pending.push(...Array.from(node.reasons??[]).reverse());}return result;
}
function knownMessage(reason:any):string|undefined {
 switch(reasonName(reason)){
  case 'InvalidResolutionOperationToken':case 'ResolutionOperationUnavailable':return t('This resolution is no longer available. Start a new resolution.');
  case 'ResolutionOperationCapacityExceeded':return t('Too many resolutions are running. Wait for one to finish.');
  case 'MissingCredentials':case 'MissingSession':case 'SessionExpired':case 'InvalidSession':case 'SessionNotFound':return t('Your session is no longer available. Please sign in again.');
  case 'Forbidden':case 'AccessDenied':case 'AuthorizationFailure':return t('You do not have permission for this action.');
  case 'PartRevisionConflict':return t('This part changed. Reload it before trying again.');
  case 'RepositoryRevisionConflict':return t('This configuration changed. Reload it before saving again.');
  case 'RepositoryInUse':return t('This repository still contains content or is referenced by another repository.');
  case 'InvalidRepositoryRule':return t('An access rule is invalid. Check its roles, actions and patterns.');
  case 'AlreadyExists':return t('An item with this name already exists.');
  case 'RepositoryNotFound':return t('The requested repository could not be found.');
  case 'NotFound':return t('The requested item could not be found.');
  case 'InvalidSelectionRule':return t('Invalid rule: {0}',reason.text??'')+(reason.line>0?t(' (line {0}, column {1})',reason.line,reason.column):'');
  case 'FreshnessScopeExpired':return t('This resolution scope has expired. Start a new resolution.');
  case 'RepositoryCursorInvalid':return t('The repository changed. Refresh the data and try again.');
 }
}
export function reasonMessage(reason:any):string {
 if(!reason)return t('The request could not be completed.');
 const known=knownMessage(reason);if(known)return known;
 // Interpret known causes only through generic technical wrappers, not through domain failures
 // such as an incomplete resolution which intentionally describes several independent causes.
 if(['InternalError','UnexpectedError','ServiceEvaluationFailed'].includes(reasonName(reason))){for(const cause of reasonNodes(reason).slice(1)){const message=knownMessage(cause);if(message)return message;}}
 const text=typeof reason.text==='string'?reason.text.trim():'';
 return text?text.replace(/^Reason:\s*/,''):reasonName(reason)||t('The request could not be completed.');
}
export function reasonDiagnosticText(reason:any):string {
 const lines:string[]=[];const visit=(node:any,depth:number,ancestors:Set<any>)=>{if(!node||depth>32)return;lines.push('  '.repeat(depth)+(reasonType(node)||'Reason')+': '+(node.text??'')+(node.tracebackId&&!node.text?.includes(node.tracebackId)?' (tracebackId='+node.tracebackId+')':''));if(ancestors.has(node)){lines.push('  '.repeat(depth+1)+'↩');return;}const next=new Set([...ancestors,node]);for(const cause of node.reasons??[])visit(cause,depth+1,next);};visit(reason,0,new Set());return lines.join('\n');
}

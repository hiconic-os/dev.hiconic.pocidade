// SPDX-License-Identifier: Apache-2.0
import {For,Show,createMemo} from 'solid-js';
import {t} from './i18n';
/** Durable aggregate counters only. No individual URLs, credentials or payloads. */
export function TransferDiagnostics(props:{value?:string}){
 const values=createMemo<Record<string,number>>(()=>{try{return JSON.parse(props.value??'{}');}catch{return {};}});
 const time=(n:number)=>n>=1e9?(n/1e9).toFixed(1)+' s':(n/1e6).toFixed(0)+' ms';
 const phases=[['upstream.part.headers','Upstream response'],['upstream.payload.body','Download payload'],['upstream.checksum.headers','Checksum requests'],['upstream.checksum.verify','Checksum verification'],['storage.payload','Store payload'],['storage.commit','Commit'],['storage.transaction','Storage transaction'],['sync.path','Process file path']];
 return <Show when={Object.keys(values()).length}><section class="transfer-diagnostics"><h3>{t('Transfer diagnostics')}</h3><p class="muted">{t('Cumulative measurements since instrumentation. Parallel and nested times overlap; they are not total duration.')}</p><div class="table-wrap"><table><thead><tr><th>{t('Phase')}</th><th>{t('Count')}</th><th>{t('Work time')}</th><th>{t('Average')}</th></tr></thead><tbody><For each={phases.filter(([key])=>values()[key+'.count'])}>{([key,label])=><tr><td>{t(label)}</td><td>{values()[key+'.count']}</td><td>{time(values()[key+'.nanos']??0)}</td><td>{time((values()[key+'.nanos']??0)/values()[key+'.count'])}</td></tr>}</For></tbody></table></div><p>{t('Downloaded payload')}: {((values()['upstream.payload.bytes']??0)/1048576).toFixed(1)} MiB · {t('Storage lock wait')}: {time(values()['storage.lock.wait.nanos']??0)}</p><details><summary>{t('HTTP and checksum counters')}</summary><dl><For each={Object.entries(values()).filter(([k])=>k.includes('.http.')||k.startsWith('checksum.')||k==='http.retryAfter').sort(([a],[b])=>a.localeCompare(b))}>{([key,value])=><><dt>{key}</dt><dd>{value}</dd></>}</For></dl></details></section></Show>;
}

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
import {HelpButton} from "./help/context";
import {t} from "./i18n";
import { createSignal, Show, onMount, onCleanup } from "solid-js";
import { Portal } from "solid-js/web";
import type { RepositoryClient, ProxyAuthenticationInfo } from "./api";

/** Secrets only live in the open dialog, never in a repository draft or local storage. */
export function ProxyAuthenticationEditor(props:{api:RepositoryClient;administration?:boolean;name:string;revision:bigint;onUpdated:(status:ProxyAuthenticationInfo)=>void;onFailure:(error:unknown)=>void;onSuccess:(message:string)=>void}) {
 const [status,setStatus]=createSignal<ProxyAuthenticationInfo>();
 const [loading,setLoading]=createSignal(true),[saving,setSaving]=createSignal(false);
 const [mode,setMode]=createSignal<"edit"|"remove">();
 const [username,setUsername]=createSignal(""),[password,setPassword]=createSignal("");
 let disposed=false;
 onCleanup(()=>{disposed=true;setPassword("");});
 async function load(){setLoading(true);try{const result=await props.api.proxyAuthentication(props.name,props.administration);if(!disposed)setStatus(result);}catch(error){if(!disposed)props.onFailure(error);}finally{if(!disposed)setLoading(false);}}
 onMount(()=>void load());
 const configured=()=>!!status()?.passwordConfigured || !!status()?.externalProfile;
 function close(){if(saving())return;setMode(undefined);setPassword("");setUsername("");}
 function open(value:"edit"|"remove"){setUsername(status()?.username??"");setPassword("");setMode(value);}
 async function submit(event:Event){event.preventDefault();setSaving(true);try{
   const result=await props.api.updateProxyAuthentication(props.name,props.revision,mode()==="remove"?{remove:true}:{username:username(),...(password()!==""?{password:password()}:{})},props.administration);
   if(!disposed){setStatus(result);props.onUpdated(result);props.onSuccess(mode()==="remove" ? t("Upstream authentication removed.") : t("Upstream authentication saved."));setMode(undefined);setUsername("");}
 }catch(error){if(!disposed)props.onFailure(error);}finally{setPassword("");if(!disposed)setSaving(false);}}
 return <section class="proxy-authentication" data-help="proxy#credentials" aria-label={t(props.administration?"Upstream administration credentials":"Upstream authentication")}><div class="help-heading"><h3>{t(props.administration?"Upstream administration credentials":"Upstream authentication")}</h3><HelpButton target="proxy#credentials"/></div>
 <Show when={!loading()} fallback={<p class="muted">{t("Loading authentication status…")}</p>}>
 <Show when={status()} fallback={<button type="button" onClick={()=>void load()}>{t("Retry authentication status")}</button>}>
 <p class="muted"><Show when={status()?.passwordConfigured} fallback={status()?.externalProfile ? t("Configured with server profile {0}.", status()!.externalProfile) : t(props.administration?"Administrative credentials are required for upstream cleanup.":"No authentication. Requests to the upstream are anonymous.")}>{t("User ")}<strong>{status()?.username}</strong> {t(" · Password stored")}</Show></p>
 <div class="buttons"><button type="button" onClick={()=>open("edit")}>{configured() ? t("Change credentials") : t("Set credentials")}</button><Show when={configured()}><button type="button" onClick={()=>open("remove")}>{t("Remove credentials")}</button></Show></div>
 </Show></Show>
 <Show when={mode()}><Portal><AuthenticationDialog mode={mode()!} saving={saving()} onCancel={close} onSubmit={submit}>
  <p>{t("Repository ")}<strong>{props.name}</strong>{t(". Changes here are saved immediately, independently of the repository form.")}</p>
  <Show when={mode()==="edit"} fallback={<p>{t(props.administration?"Remove administrative credentials? Upstream cleanup will be disabled.":"Remove upstream authentication? Future upstream requests will be anonymous.")}</p>}>
    <label>{t("Username")}<input required maxlength={512} autocomplete="username" value={username()} onInput={e=>setUsername(e.currentTarget.value)}/></label>
    <label>{t("Password")}<input type="password" maxlength={8192} required={!status()?.passwordConfigured} autocomplete="new-password" value={password()} onInput={e=>setPassword(e.currentTarget.value)}/></label>
    <p class="muted">{status()?.passwordConfigured ? t("Leave the password empty to keep the stored password. Enter a new password to replace it.") : t("Enter the upstream password or a token used as the Basic authentication password.")} {t(" Passwords are never returned by the API.")}</p>
  </Show>
 </AuthenticationDialog></Portal></Show>
 </section>;
}
function AuthenticationDialog(props:{mode:"edit"|"remove";saving:boolean;onCancel:()=>void;onSubmit:(event:Event)=>void;children:any}) {
 let dialog!:HTMLDialogElement;
 onMount(()=>dialog.showModal());onCleanup(()=>dialog.close());
 return <dialog ref={dialog} class="authentication-dialog" data-help="proxy#credentials" aria-labelledby="authentication-title" onCancel={e=>{e.preventDefault();props.onCancel();}}>
 <form onSubmit={props.onSubmit}><h2 id="authentication-title">{props.mode==="remove" ? t("Remove upstream credentials") : t("Upstream credentials")}</h2><fieldset disabled={props.saving}>{props.children}<div class="buttons"><button class="primary" type="submit">{props.saving ? t("Saving…") : props.mode==="remove" ? t("Remove authentication") : t("Save credentials")}</button><button type="button" onClick={props.onCancel}>{t("Cancel")}</button></div></fieldset></form></dialog>;
}

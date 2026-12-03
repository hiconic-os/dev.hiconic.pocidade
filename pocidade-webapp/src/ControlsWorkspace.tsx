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
import {createSignal,Show,type JSX} from "solid-js";
import {PanelLeftClose,PanelLeftOpen} from "lucide-solid";
import {SplitPane} from "./SplitPane";
import {HelpButton} from "./help/context";
import {t} from "./i18n";

/** Resolver-style workspace: stable controls, independent scrolling, persistent splitter. */
export function ControlsWorkspace(props:{title:string;help:string;storageKey:string;label:string;class?:string;minimumControlsWidth?:number;controls:JSX.Element;footer?:JSX.Element;children:JSX.Element}){
 const [collapsed,setCollapsed]=createSignal(false);let hide:HTMLButtonElement|undefined,show:HTMLButtonElement|undefined;
 function toggle(value:boolean){setCollapsed(value);queueMicrotask(()=>(value?show:hide)?.focus());}
 return <section class={"controls-workspace "+(props.class??"")} classList={{"controls-collapsed":collapsed()}} data-help={props.help}><SplitPane class="controls-split" storageKey={props.storageKey} label={props.label} initialRatio={29} minimumMasterWidth={props.minimumControlsWidth} minimumRatio={22} maximumRatio={55} master={<aside class="workspace-controls"><div class="workspace-controls-heading"><h1>{t(props.title)}</h1><HelpButton target={props.help}/><button type="button" ref={hide} class="resolver-toggle-controls" aria-label={t("Hide controls")} title={t("Hide controls")} onClick={()=>toggle(true)}><PanelLeftClose size={17}/></button></div><div class="workspace-controls-body">{props.controls}</div><Show when={props.footer}><footer class="workspace-controls-footer">{props.footer}</footer></Show></aside>} detail={<div class="workspace-results"><Show when={collapsed()}><div class="workspace-show-controls"><button type="button" ref={show} class="resolver-toggle-controls" aria-label={t("Show controls")} title={t("Show controls")} onClick={()=>toggle(false)}><PanelLeftOpen size={17}/></button><span>{t(props.title)}</span></div></Show>{props.children}</div>}/></section>;
}

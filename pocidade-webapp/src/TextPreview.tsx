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
import {t} from "./i18n";
import { Show } from "solid-js";
import hljs from "highlight.js/lib/core";
import xml from "highlight.js/lib/languages/xml";
import json from "highlight.js/lib/languages/json";
import yaml from "highlight.js/lib/languages/yaml";
import properties from "highlight.js/lib/languages/properties";
hljs.registerLanguage("yaml",yaml);hljs.registerLanguage("xml",xml);hljs.registerLanguage("json",json);hljs.registerLanguage("properties",properties);
export function TextPreview(props:{value:{text:string;language:string;truncated:boolean}}) {
 const highlighted=()=>props.value.language!=="plaintext" && hljs.getLanguage(props.value.language)?hljs.highlight(props.value.text,{language:props.value.language}).value:undefined;
 return <><pre class="content-preview"><Show when={highlighted()} fallback={<code>{props.value.text}</code>}>{markup=><code class="hljs" innerHTML={markup()}/>}</Show></pre><Show when={props.value.truncated}><p class="muted">{t("Preview truncated. Download for the complete content.")}</p></Show></>;
}

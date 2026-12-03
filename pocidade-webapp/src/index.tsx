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
import "@dev.hiconic/gm_gm-core-api";
import "@dev.hiconic/gm_security-reason-model";
import { render } from "solid-js/web";
import { PocidadeApi } from "./api";
import "./styles.css";
const { App } = await import("./App");
try {
  const response = await fetch("./runtime-config.json", { cache: "no-store" });
  if (!response.ok) throw new Error(`Runtime configuration unavailable (${response.status})`);
  const config = await response.json();
  render(() => <App api={new PocidadeApi(config)} config={config}/>, document.getElementById("root")!);
} catch (error) { document.getElementById("root")!.textContent = `Pocidade could not start: ${String(error)}`; }

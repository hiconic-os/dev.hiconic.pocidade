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
import { defineConfig } from "@playwright/test";
export default defineConfig({
  expect:{timeout:10000},
  testDir: "./e2e", testMatch: "*.spec.ts", workers: 1,
  use: { baseURL: "http://127.0.0.1:5186", launchOptions: process.env.BROWSER_EXECUTABLE ? { executablePath: process.env.BROWSER_EXECUTABLE } : {} },
  webServer: { command: "npm run dev", url: "http://127.0.0.1:5186/e2e.html", reuseExistingServer: false }
});

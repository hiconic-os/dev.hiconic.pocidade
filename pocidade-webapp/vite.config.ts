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
import path from "node:path";
import { fileURLToPath } from "node:url";
import { defineConfig, normalizePath } from "vite";
import solid from "vite-plugin-solid";
import { viteStaticCopy } from "vite-plugin-static-copy";

const here = fileURLToPath(new URL(".", import.meta.url));
const fromHere = (relative: string) => path.resolve(here, relative);

export default defineConfig(({ command }) => {
  const development = command === "serve";
  const runtimePackage = development ? "@dev.hiconic/runtime-dev" : "@dev.hiconic/runtime";
  const runtimeFile = normalizePath(fromHere(`node_modules/${runtimePackage}/dist/tf-js.js`));

  return {
    base: "./",
    plugins: [
      solid(),
      viteStaticCopy({ targets: [{ src: runtimeFile, dest: "assets" }] })
    ],
    resolve: {
      preserveSymlinks: true,
      alias: {
        "@dev.hiconic/runtime": runtimeFile,
        "@dev.hiconic/runtime-dev": runtimeFile,
        "@dev.hiconic/hc-js-base": fromHere("node_modules/@dev.hiconic/hc-js-base/dist/hc-js-base.js"),
        "@dev.hiconic/gm_gm-core-api": fromHere("node_modules/@dev.hiconic/gm_gm-core-api/dist/gm-core-api.js"),
        "@dev.hiconic/gm_root-model": fromHere("node_modules/@dev.hiconic/gm_root-model/dist/root-model.js"),
        "@dev.hiconic/gm_service-api-model": fromHere("node_modules/@dev.hiconic/gm_service-api-model/dist/service-api-model.js"),

        "@dev.hiconic/gm_resource-model": fromHere("node_modules/@dev.hiconic/gm_resource-model/dist/resource-model.js"),
        "@dev.hiconic/gm_security-reason-model": fromHere("node_modules/@dev.hiconic/gm_security-reason-model/dist/security-reason-model.js"),
        "@dev.hiconic/gm_transient-resource-model": fromHere("node_modules/@dev.hiconic/gm_transient-resource-model/dist/transient-resource-model.js")
      }
    },
    server: {
      port: 5186,
      strictPort: true
    },
    build: {
      outDir: "build/web",
      emptyOutDir: true,
      target: "esnext",
      modulePreload: { polyfill: false },
      rollupOptions: {
        external: ["@dev.hiconic/runtime", "@dev.hiconic/runtime-dev"],
        output: {
          paths: {
            // The importing entry chunk itself lives in assets/, so this path is relative to that directory.
            "@dev.hiconic/runtime": "./tf-js.js",
            "@dev.hiconic/runtime-dev": "./tf-js.js"
          }
        }
      }
    },
    optimizeDeps: {
      exclude: ["@dev.hiconic/runtime", "@dev.hiconic/runtime-dev",
        "@dev.hiconic/pocidade_pocidade-api-model",
        "@dev.hiconic/pocidade_pocidade-data-model",
        "@dev.hiconic/pocidade_pocidade-reason-model"]
    }
  };
});

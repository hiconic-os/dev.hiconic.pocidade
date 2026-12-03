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
import { T, hc } from "@dev.hiconic/tf.js_hc-js-api";
import { RepositoryRule, RepositoryAction, RuleEffect, ContentSelector } from "@dev.hiconic/pocidade_pocidade-data-model";
export const actions = ["browse", "download", "publish", "delete", "deleteUpstream", "manage"] as const;
export const patterns = ["groupIdPattern", "artifactIdPattern", "versionPattern", "classifierPattern", "typePattern"] as const;
export interface RuleDraft { original?: RepositoryRule; name: string; everyone?:boolean; roles: string; actions: string[]; effect: "allow" | "deny"; selectorName: string; patterns: Record<string, string | null>; }
export const emptyRule = (): RuleDraft => ({ name: "", roles: "", actions: ["download"], effect: "allow", selectorName: "", patterns: {} });
export function drafts(rules: Iterable<RepositoryRule> | null | undefined): RuleDraft[] {
  return Array.from(rules ?? []).map(rule => ({ original: rule, name: rule.name ?? "", everyone:rule.everyone, roles: Array.from(rule.roles ?? []).join(", "),
    actions: Array.from(rule.actions ?? []).map((x: any) => x.name()), effect: rule.effect?.name() === "deny" ? "deny" : "allow",
    selectorName: rule.selector?.name ?? "", patterns: Object.fromEntries(patterns.map(p => [p, rule.selector?.[p] ?? null])) }));
}
export function modeledRules(drafts: RuleDraft[]) {
  const list = new T.Array(RepositoryRule);
  for (const draft of drafts) {
    const rule = RepositoryRule.create(); rule.id = draft.original?.id ?? null; rule.name = draft.name; rule.effect = draft.effect === "deny" ? RuleEffect.deny : RuleEffect.allow;
    rule.everyone=!!draft.everyone;
    rule.roles = new T.Set(hc.reflection.STRING); draft.roles.split(",").map(x => x.trim()).filter(Boolean).forEach(x => rule.roles.add(x));
    rule.actions = new T.Set(RepositoryAction[hc.Symbol.enumType]);
    draft.actions.forEach(x => rule.actions.add(RepositoryAction[hc.Symbol.enumType].getConstant(x)));
    if (draft.selectorName || patterns.some(p => draft.patterns[p] !== undefined && draft.patterns[p] !== null)) {
      const selector = ContentSelector.create(); selector.id = draft.original?.selector?.id ?? null; selector.name = draft.selectorName;
      patterns.forEach(p => { selector[p] = draft.patterns[p] ?? null; }); rule.selector = selector;
    }
    list.push(rule);
  }
  return list;
}

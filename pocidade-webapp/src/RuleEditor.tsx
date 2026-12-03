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
import { For, Show, createSignal } from "solid-js";
import { actions, patterns, emptyRule, type RuleDraft } from "./rules";
export function RuleEditor(props: { value: RuleDraft[]; onChange(value: RuleDraft[]): void; disabled?: boolean }) {
  const change = (index: number, patch: Partial<RuleDraft>) => props.onChange(props.value.map((r, i) => i === index ? { ...r, ...patch } : r));
  const [selected, select] = createSignal(0);
  const [dragged, setDragged] = createSignal<number>();
  const moveTo = (from: number, to: number) => {
    if (props.disabled || from === to || to < 0 || to >= props.value.length) return;
    const next = [...props.value]; const [item] = next.splice(from, 1); next.splice(to, 0, item);
    const current = selected();
    select(current === from ? to : from < current && to >= current ? current - 1 : from > current && to <= current ? current + 1 : current);
    props.onChange(next);
  };
  const rule = () => props.value[selected()];
  const index = () => selected();
  return <section class="rules" data-help="security#evaluation"><div class="section-heading"><div><div class="help-heading"><h3>{t("Access rules")}</h3><HelpButton target="security#evaluation"/></div><p>{t("Evaluated top to bottom. The last matching rule decides.")}</p></div>
    <button type="button" disabled={props.disabled} onClick={() => { select(props.value.length); props.onChange([...props.value, emptyRule()]); }}>{t("Add rule")}</button></div>
    <div class="rule-workspace"><div class="rule-master"><ol class="rule-list" aria-label={t("Access rule order")}>
      <For each={props.value}>{(item, position) => <li classList={{selected:selected()===position(),dragging:dragged()===position()}}
        onDragOver={e=>{if(dragged()!==undefined){e.preventDefault();e.dataTransfer!.dropEffect="move";}}}
        onDrop={e=>{e.preventDefault();const from=dragged();setDragged(undefined);if(from!==undefined)moveTo(from,position());}}>
        <span class="rule-drag" draggable={!props.disabled} title={t("Drag to reorder")} aria-label={t("Drag to reorder")}
          onDragStart={e=>{setDragged(position());e.dataTransfer!.setData("text/plain",String(position()));e.dataTransfer!.effectAllowed="move";}}
          onDragEnd={()=>setDragged(undefined)}>⠿</span>
        <button type="button" class="rule-select" aria-pressed={selected()===position()} onClick={()=>select(position())}>
          <span class="rule-name"><span class="rule-number">{position()+1}.</span> {item.name || "Unnamed rule"}</span>
          <span class="rule-summary">{item.effect} · {item.everyone ? t("Everyone") : item.roles || "No roles"}</span>
        </button>
      </li>}</For>
    </ol><Show when={props.value.length} fallback={<p class="muted">{t("No repository rules yet. Add a rule to define access.")}</p>}>
      <div class="rule-order-buttons"><button type="button" aria-label={t("Move rule up")} disabled={props.disabled || selected()===0} onClick={()=>moveTo(selected(),selected()-1)}>{t("↑ Up")}</button>
      <button type="button" aria-label={t("Move rule down")} disabled={props.disabled || selected()===props.value.length-1} onClick={()=>moveTo(selected(),selected()+1)}>{t("↓ Down")}</button></div>
    </Show></div>
    <Show when={rule()} fallback={<div class="rule-placeholder">{t("Select a rule to edit its audience, actions and content selection.")}</div>}>
    <fieldset disabled={props.disabled} class="rule"><legend>{t("Rule ")}{selected()+1} · {rule()?.name || t("Unnamed rule")}</legend>
      <div class="row"><label>{t("Name")}<input value={rule().name} onInput={e => change(index(), { name: e.currentTarget.value })}/></label>
      <label>{t("Effect")}<select value={rule().effect} onChange={e => change(index(), { effect: e.currentTarget.value as "allow" | "deny" })}><option value="allow">{t("allow")}</option><option value="deny">{t("deny")}</option></select></label></div>
      <label class="public-audience"><input type="checkbox" checked={!!rule().everyone} onChange={e=>change(index(),{everyone:e.currentTarget.checked})}/>{t("Everyone, including anonymous callers")}</label>
      <label>{t("Roles, separated by commas")}<input value={rule().roles} disabled={rule().everyone} required={!rule().everyone} onInput={e => change(index(), { roles: e.currentTarget.value })}/></label>
      <div class="checks"><For each={actions}>{action => <label><input type="checkbox" checked={rule().actions.includes(action)} onChange={e => change(index(), { actions: e.currentTarget.checked ? [...rule().actions, action] : rule().actions.filter(x => x !== action) })}/>{t(action)}</label>}</For></div>
      <details><summary>{t("Content selection")}</summary><label>{t("Selector name")}<input value={rule().selectorName} onInput={e => change(index(), { selectorName: e.currentTarget.value })}/></label>
      <p>{t("Enable a field to require a full regular-expression match. An enabled empty classifier matches the main part.")}</p>
      <For each={patterns}>{pattern => <div class="pattern"><label><input type="checkbox" checked={rule().patterns[pattern] != null} onChange={e => change(index(), { patterns: { ...rule().patterns, [pattern]: e.currentTarget.checked ? "" : null } })}/>{t(pattern.replace("Pattern", ""))}</label>
      <input aria-label={pattern} disabled={rule().patterns[pattern] == null} value={rule().patterns[pattern] ?? ""} onInput={e => change(index(), { patterns: { ...rule().patterns, [pattern]: e.currentTarget.value } })}/></div>}</For></details>
      <div class="buttons"><button type="button" onClick={() => { const next=props.value.filter((_,i)=>i!==selected());select(Math.max(0,Math.min(selected(),next.length-1)));props.onChange(next); }}>{t("Remove rule")}</button></div>
    </fieldset></Show></div><p class="muted">{t("No matching rule means access is denied. Repository rules follow the global rules.")}</p></section>;
}

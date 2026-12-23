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
import {ReasonDisclosure,TracebackReferences} from "./ReasonTree";
import {t,localeTag} from "./i18n";
import { createSignal, For, Show, onCleanup } from "solid-js";
export function createNotifications() {
  type Entry = { id: number; time: string; level: "error" | "success"; message: string; details?: string; reason?:any };
  const [entries, setEntries] = createSignal<Entry[]>([]);
  const [visible, setVisible] = createSignal<number[]>([]);
  const [open, setOpen] = createSignal(false);
  const timers = new Set<ReturnType<typeof setTimeout>>();
  let nextId = 0;
  let returnFocus: HTMLElement | null = null;
  const openLog = () => { returnFocus = document.activeElement as HTMLElement; setOpen(true); };
  const closeLog = () => { setOpen(false); if (returnFocus?.isConnected) returnFocus.focus(); };
  const dismiss = (id: number) => setVisible(ids => ids.filter(x => x !== id));
  function push(level: Entry["level"], message: string, details?: string, reason?:any) {
    const entry = { id: ++nextId, time: new Date().toLocaleTimeString(localeTag()), level, message, details, reason };
    setEntries(values => [entry, ...values].slice(0, 100));
    setVisible(ids => [...ids.slice(-3), entry.id]);
    const timer = setTimeout(() => { dismiss(entry.id); timers.delete(timer); }, level === "error" ? 10000 : 5000);
    timers.add(timer);
  }
  onCleanup(() => timers.forEach(clearTimeout));
  const View = () => <>
    <div class="toast-stack" aria-label={t("Notifications")}><For each={entries().filter(e => visible().includes(e.id)).slice().reverse()}>{entry =>
      <div class={`toast ${entry.level}`} role={entry.level === "error" ? "alert" : "status"}>
        <div><strong>{entry.level === "error" ? t("Request unsuccessful") : t("Done")}</strong><p>{entry.message}</p><Show when={entry.reason}><TracebackReferences reason={entry.reason} deep/></Show>
        <button class="text-button" onClick={() => { openLog(); dismiss(entry.id); }}>{t("View log")}</button></div>
        <button class="icon-button" aria-label={t("Dismiss notification")} onClick={() => dismiss(entry.id)}>×</button>
      </div>}</For></div>
    <Show when={open()}><div class="log-backdrop" onClick={e => { if (e.target === e.currentTarget) closeLog(); }}>
      <section class="activity-log" role="dialog" aria-modal="true" data-help="diagnostics#reasons" aria-label={t("Activity log")} tabindex="-1" ref={element => queueMicrotask(() => element.focus())} onKeyDown={e => {
          if (e.key === "Escape") { e.preventDefault(); closeLog(); }
          if (e.key === "Tab") {
            const controls = Array.from(e.currentTarget.querySelectorAll<HTMLElement>("button:not(:disabled),input:not(:disabled),summary,a[href],[tabindex='0']"));
            const first = controls[0], last = controls[controls.length - 1];
            if (e.shiftKey && (document.activeElement === first || document.activeElement === e.currentTarget)) { e.preventDefault(); last?.focus(); }
            else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first?.focus(); }
          }
        }}>
        <div class="section-heading"><h2>{t("Activity log")}</h2><button aria-label={t("Close activity log")} onClick={closeLog}>{t("Close")}</button></div>
        <p class="muted">{t("The latest 100 notifications from this visit.")}</p>
        <Show when={entries().length} fallback={<p>{t("No notifications yet.")}</p>}><ol class="log-list"><For each={entries()}>{entry =>
          <li class={entry.level}><time>{entry.time}</time><strong>{entry.message}</strong><Show when={entry.reason} fallback={<Show when={entry.details}><details><summary>{t("Technical details")}</summary><pre>{entry.details}</pre></details></Show>}><TracebackReferences reason={entry.reason} deep/><ReasonDisclosure reason={entry.reason}/></Show></li>
        }</For></ol></Show>
        <button disabled={!entries().length} onClick={() => { setEntries([]); setVisible([]); }}>{t("Clear log")}</button>
      </section></div></Show>
  </>;
  return { push, View, open: openLog, clearToasts: () => { setVisible([]); setOpen(false); } };
}

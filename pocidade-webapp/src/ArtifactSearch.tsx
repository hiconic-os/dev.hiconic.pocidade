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
import {RowActions,type RowAction} from './RowActions';
import {t} from "./i18n";
import {RulePicker} from "./RuleWorkbench";
import {RepositoryChoice} from './RepositoryChoice';
import {ControlsWorkspace} from "./ControlsWorkspace";
import {SquareMousePointer,FolderOpen,Workflow,Info} from 'lucide-solid';
import {resolverRoute,ResolveArtifactLink} from "./ResolveArtifactLink";
import { SplitPane } from "./SplitPane";
import { SortHeader } from "./SortHeader";
import { ArtifactFiles } from "./ArtifactFiles";
import { ArtifactDetails } from "./ArtifactDetails";
import { createUniqueId, createSignal, createMemo, createEffect, untrack, onMount, onCleanup, For, Show } from "solid-js";
import type { RepositoryClient, ArtifactGroupItem, ArtifactVersionItem, ArtifactPartItem, ArtifactOccurrenceItem } from "./api";
type Row = {kind:"group";value:ArtifactGroupItem} | {kind:"version";value:ArtifactVersionItem} | {kind:"part";value:ArtifactPartItem};
export function ArtifactSearch(props: { api: RepositoryClient; route: string; active: boolean; openTarget:(route:string)=>void; onFailure: (error: unknown) => void; onSuccess: (message:string) => void }) {
  const filterFormId=createUniqueId();
  const params = createMemo(() => new URLSearchParams(props.route.split("?")[1] || ""));
  const [groupFilter, setGroupFilter] = createSignal(""); const [artifactFilter, setArtifactFilter] = createSignal(""); const [versionFilter, setVersionFilter] = createSignal("");
  const [text, setText] = createSignal(""); const [repository, setRepository] = createSignal("");
  const [pickRule,setPickRule]=createSignal(false),[ruleId,setRuleId]=createSignal(""),[searchRule,setSearchRule]=createSignal<any>();
  function changeRepository(value:string){setRepository(value);if(searchRule()?.repositoryName&&searchRule().repositoryName!==value.trim()){setRuleId("");setSearchRule(undefined);}}
  const [rows, setRows] = createSignal<Row[]>([]); const [loading, setLoading] = createSignal(false);
  const [more, setMore] = createSignal(true); const [failed, setFailed] = createSignal(false);
  const [occurrences, setOccurrences] = createSignal<ArtifactOccurrenceItem[]>([]);
  const selectedOwner = () => params().get("owner") || occurrences()[0]?.address.repositoryName || "";
  const [revision, setRevision] = createSignal(0);
  const mode = () => params().get("detail") === "1" && params().get("version") && params().get("group") && params().get("artifact") ? "parts" : params().get("mode") === "versions" ? "versions" : "groups";
  const [inspected,setInspected]=createSignal<ArtifactGroupItem>();
  let generation = 0, offset = 0, sentinel: HTMLDivElement | undefined, observer: IntersectionObserver | undefined;
  function href(changes: Record<string, string | null>) {
    const next = new URLSearchParams(params());
    for (const [key, value] of Object.entries(changes)) { if (value) next.set(key,value); else next.delete(key); }
    return "#/maven/artifacts" + (next.size ? "?" + next.toString() : "");
  }
  function go(changes: Record<string, string | null>) {
    const target = href(changes);
    if (window.location.hash === target) setRevision(n => n + 1); else window.location.hash = target;
  }
  const resultHref = (changes:Record<string,string|null>) => href({...changes,tab:null,q:null,order:null,desc:null});
  function openResult(event: MouseEvent) {
    event.stopPropagation();
    if (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    event.preventDefault(); props.openTarget((event.currentTarget as HTMLAnchorElement).getAttribute("href")!);
  }
  const SearchHeader=(p:{column:string;label:string})=><SortHeader label={p.label} column={p.column} order={params().get("order") || "groupId"} descending={params().get("desc")==="1"} onSort={column=>go({order:column,desc:(params().get("order") || "groupId")===column && params().get("desc")!=="1"?"1":null})} title={p.column==="version" ? t("Sort versions as text; grouped rows use the first listed version") : undefined}/>;
  async function loadNext() {
    if (!props.active || loading() || !more()) return;
    const current = generation, scope = params().get("repo") || "", currentMode = mode();
    setLoading(true); setFailed(false);
    try {
      let result: {items:Row[];hasMore:boolean};
      const group = {groupId:params().get("group") || "",artifactId:params().get("artifact") || ""};
      const options = {selectionRuleId:params().get("rule")||undefined,orderBy:params().get("order") || "groupId",descending:params().get("desc")==="1",query:params().get("q") || "",repository:scope,groupId:group.groupId || undefined,artifactId:group.artifactId || undefined,version:params().get("version") || undefined};
      if (currentMode !== "parts") {
        const page = await props.api.searchArtifacts({...options,mode:currentMode === "versions" ? "versionedArtifacts" : "artifacts"},offset);
        result = {items:page.items,hasMore:page.hasMore};
      } else {
        let locations = occurrences();
        if (!locations.length) {
          const page = await props.api.searchArtifacts({...options,mode:"versionedArtifacts"},0);
          if (current !== generation) return;
          locations = page.items[0]?.kind === "version" ? page.items[0].value.occurrences : []; setOccurrences(locations);
        }
        const owner = params().get("owner") || locations[0]?.address.repositoryName;
        if (!owner || !locations.some(o => o.address.repositoryName === owner)) result = {items:[],hasMore:false};
        else {
          result = {items:[],hasMore:false};
        }
      }
      if (current !== generation) return;
      offset += result.items.length; setRows(values => [...values,...result.items]); setMore(result.hasMore);
    } catch (error) {
      if (current !== generation) return;
      setFailed(true); props.onFailure(error);
    } finally {
      if (current === generation) {
        setLoading(false);
        requestAnimationFrame(() => { if (current === generation && props.active && !inspected() && !failed() && more() && sentinel && sentinel.getBoundingClientRect().top < innerHeight + 250) void loadNext(); });
      }
    }
  }
  createEffect(() => {
    const p = params(); revision();
    untrack(() => {
      generation++; offset = 0;
      setInspected(undefined);
      setOccurrences([]); setGroupFilter(p.get("group") || ""); setArtifactFilter(p.get("artifact") || ""); setVersionFilter(p.get("version") || "");
      setText(p.get("q") || ""); setRepository(p.get("repo") || "");setRuleId(p.get("rule")||"");setSearchRule(undefined);const selected=p.get("rule"),ticket=generation;if(selected&&props.api.selectionRule)void props.api.selectionRule(selected).then(details=>{if(ticket===generation&&ruleId()===selected)setSearchRule(details.rule);}).catch(error=>{if(ticket===generation)props.onFailure(error);}); setRows([]); setMore(true); setFailed(false); setLoading(false);
      void loadNext();
    });
  });
  createEffect(() => {
    if (props.active) untrack(() => { if (!rows().length && more() && !failed()) void loadNext(); });
  });
  onMount(() => {
    observer = new IntersectionObserver(entries => { if (entries.some(e => e.isIntersecting) && !inspected() && !failed()) void loadNext(); }, {rootMargin:"250px"});
    if (sentinel) observer.observe(sentinel);
  });
  onCleanup(() => { generation++; observer?.disconnect(); });
  const SearchFilters=()=> (    <form id={filterFormId} class="search-form workspace-control-grid" onSubmit={e => { e.preventDefault(); go({q:text().trim(),repo:repository().trim(),rule:ruleId()||null,group:groupFilter().trim(),artifact:artifactFilter().trim(),version:versionFilter().trim(),detail:null,owner:null}); }}>
      <label>{t("Filter")}<input aria-label={t("Search artifacts")} type="search" placeholder={t("Group, artifact or version")} value={text()} onInput={e => setText(e.currentTarget.value)}/></label>
      <label class="repository-filter-field">{t("Repository")}<RepositoryChoice api={props.api} label={t("Repository filter")} value={repository()} pattern onChange={changeRepository} onFailure={props.onFailure}/></label>
      <label>{t("Show")}<select value={params().get("mode") || "artifacts"} onChange={e => go({mode:e.currentTarget.value === "versions" ? "versions" : null,detail:null,owner:null})}><option value="artifacts">{t("Artifacts")}</option><option value="versions">{t("Versioned artifacts")}</option></select></label>
      <Show when={props.api.selectionRules}><div class="search-rule-filter" role="group" aria-label={t("Search rule")}><strong>{t("Selection rule")}</strong><span>{searchRule()?.name||searchRule()?.key||ruleId()||t("No rule — all eligible artifacts")}</span><button type="button" class="icon-button" title={t("Choose search rule")} aria-label={t("Choose search rule")} onClick={()=>setPickRule(true)}><SquareMousePointer size={16}/></button></div></Show>
      <section class="search-exact-filters"><h2>{t("Coordinate filters")}</h2><div class="coordinate-filters"><label>groupId<input value={groupFilter()} onInput={e => setGroupFilter(e.currentTarget.value)}/></label><label>{t("artifact")}<input value={artifactFilter()} onInput={e => setArtifactFilter(e.currentTarget.value)}/></label><label>{t("version")}<input value={versionFilter()} onInput={e => setVersionFilter(e.currentTarget.value)}/></label></div></section>
    </form>);
  const VersionRows=()=> (    <Show when={mode() === "versions" && rows().length}><div class="table-wrap"><table class="artifact-table"><thead><tr><SearchHeader column="groupId" label="groupId"/><SearchHeader column="artifactId" label={t("artifact")}/><SearchHeader column="version" label={t("version")}/></tr></thead><tbody><For each={rows()}>{row => row.kind === "version" && <tr class="artifact-row"><td>{row.value.groupId}</td><td>{row.value.artifactId}</td><td><a onClick={openResult} href={resultHref({group:row.value.groupId,artifact:row.value.artifactId,mode:"versions",version:row.value.version,detail:"1",owner:null})}>{row.value.version}</a><ResolveArtifactLink group={row.value.groupId} artifact={row.value.artifactId} version={row.value.version} repository={params().get("repo")||row.value.occurrences[0]?.address.repositoryName} api={props.api} openTarget={props.openTarget} onFailure={props.onFailure}/><RowActions contextOnly label={row.value.groupId+':'+row.value.artifactId+'#'+row.value.version} items={[
 {id:'browse',label:t('Browse artifact and parts'),icon:FolderOpen,href:resultHref({group:row.value.groupId,artifact:row.value.artifactId,mode:'versions',version:row.value.version,detail:'1',owner:null}),run:()=>props.openTarget(resultHref({group:row.value.groupId,artifact:row.value.artifactId,mode:'versions',version:row.value.version,detail:'1',owner:null}))},
 {id:'resolve',label:t('Resolve'),icon:Workflow,href:resolverRoute(row.value.groupId,row.value.artifactId,row.value.version,(params().get('repo')&&!/[?*]/.test(params().get('repo')!)?params().get('repo')!:row.value.occurrences[0]?.address.repositoryName)),run:()=>props.openTarget(resolverRoute(row.value.groupId,row.value.artifactId,row.value.version,(params().get('repo')&&!/[?*]/.test(params().get('repo')!)?params().get('repo')!:row.value.occurrences[0]?.address.repositoryName)))}]}/><small class="repository-count">{row.value.occurrences.length} {row.value.occurrences.length === 1 ? t("repository") : t("repositories")}</small></td></tr>}</For></tbody></table></div></Show>);
  const ScrollStatus=()=> (    <div class="scroll-sentinel" ref={element=>{if(sentinel&&sentinel!==element)observer?.unobserve(sentinel);sentinel=element;observer?.observe(element);}}>
      <Show when={loading()}><p role="status">{t("Loading ")}{mode()}…</p></Show>
      <Show when={!loading() && more()}><button onClick={() => loadNext()}>{failed() ? t("Try again") : t("Load more")}</button></Show>
      <Show when={!loading() && !more() && rows().length}><span class="muted">{t("All visible ")}{mode() === "groups" ? t("artifacts") : mode()} {t(" loaded.")}</span></Show>
    </div>
);
  const SearchResults=()=> <section class="search-results"><div class="search-results-heading"><h2>{t(mode()==="groups"?"Artifacts":"Versions")}</h2><span class="muted">{rows().length} {t(" loaded")}</span></div><div class="search-results-scroll">    <Show when={mode()!=="parts" && !rows().length && !loading() && !failed()}><div class="empty"><h3>{t("No ")}{mode() === "groups" ? t("artifacts") : mode()} {t(" to show")}</h3><p>{mode() === "parts" ? t("Choose another repository or refresh this artifact.") : t("Try another search or repository filter.")}</p></div></Show>
    <Show when={mode()==="groups"}>
      <SplitPane class="artifact-results" onMasterEnd={()=>{if(inspected())void loadNext();}} storageKey="artifact-search" label={t("Resize search results and artifact details")} master={    <Show when={mode() === "groups" && rows().length}><div class="table-wrap"><table class="artifact-table"><thead><tr><SearchHeader column="groupId" label="groupId"/><SearchHeader column="artifactId" label={t("artifact")}/><SearchHeader column="version" label={t("versions")}/></tr></thead><tbody><For each={rows()}>{row => row.kind === "group" && <tr class="artifact-row" classList={{selected:inspected()?.groupId===row.value.groupId && inspected()?.artifactId===row.value.artifactId}} tabindex="0" onClick={()=>setInspected(row.value)} onKeyDown={e=>{if(e.target===e.currentTarget && (e.key==="Enter"||e.key===" ")){e.preventDefault();setInspected(row.value);}}}><td>{row.value.groupId}</td><td><a onClick={openResult} href={resultHref({group:row.value.groupId,artifact:row.value.artifactId,mode:"versions",version:null,detail:"artifact",owner:null})}>{row.value.artifactId}</a><RowActions contextOnly label={row.value.groupId+':'+row.value.artifactId} items={[
 {id:'versions',label:t('Versions'),icon:FolderOpen,run:()=>props.openTarget(resultHref({group:row.value.groupId,artifact:row.value.artifactId,mode:'versions',version:null,detail:'artifact',owner:null}))},
 {id:'metadata',label:t('Metadata'),icon:Info,run:()=>setInspected(row.value)}]}/></td><td><div class="version-badges"><For each={row.value.versions || []}>{version => <span class="version-with-resolve"><a class="badge" onClick={openResult} href={resultHref({group:row.value.groupId,artifact:row.value.artifactId,mode:"versions",version,detail:"1",owner:null})}>{version}</a><ResolveArtifactLink group={row.value.groupId} artifact={row.value.artifactId} version={version} repository={params().get("repo")||undefined} api={props.api} openTarget={props.openTarget} onFailure={props.onFailure}/></span>}</For></div></td></tr>}</For></tbody></table></div></Show>} detail={    <Show when={mode()==="groups" && inspected()}>{artifact=><ArtifactDetails api={props.api} artifact={artifact()} repository={params().get("repo") || ""} openTarget={props.openTarget} onFailure={props.onFailure} onSuccess={props.onSuccess} embedded onClose={()=>setInspected(undefined)}/>}</Show>}/>
    </Show>
    <VersionRows/>
    <ScrollStatus/>
</div></section>;
  return <section class="artifact-search"><Show when={mode()!=="parts"&&params().get("detail")!=="artifact"} fallback={<div class="artifact-detail-workspace">    <Show when={params().get("detail")!=="artifact" && params().get("group") && params().get("artifact")}><section class="artifact-identity" aria-label={t("Artifact identity")}><div class="artifact-coordinate"><div class="identity-group">{params().get("group")}</div><div class="identity-name"><h2>{params().get("artifact")}</h2><Show when={params().get("version")}><span class="identity-version">{params().get("version")}</span><ResolveArtifactLink group={params().get("group")!} artifact={params().get("artifact")!} version={params().get("version")!} repository={params().get("repo")||selectedOwner()} api={props.api} openTarget={props.openTarget} onFailure={props.onFailure}/></Show></div></div>
    <Show when={mode() === "parts" && occurrences().length}><div class="identity-location"><label>{t("Repository")}<RepositoryChoice api={props.api} label={t("Repository")} value={selectedOwner()} names={occurrences().map(location=>location.address.repositoryName)} onChange={owner=>{if(owner)go({owner});}} onFailure={props.onFailure}/></label><For each={occurrences().filter(o => o.address.repositoryName === selectedOwner())}>{location => <div class="result-tags"><span class="badge">{location.state}</span><For each={location.releaseMarkers}>{marker => <span class="badge">{marker}</span>}</For></div>}</For></div></Show>
    </section></Show>
    <Show when={params().get("detail")==="artifact"}><SplitPane class="artifact-overview-split" storageKey="artifact-overview" label={t("Resize search results and artifact details")} master={<section class="search-results"><div class="search-results-heading"><h2>{t("Versions")}</h2><span class="muted">{rows().length} {t(" loaded")}</span></div><div class="search-results-scroll"><VersionRows/><ScrollStatus/></div></section>} detail={<ArtifactDetails api={props.api} artifact={{groupId:params().get("group")!,artifactId:params().get("artifact")!}} repository={params().get("repo") || ""} openTarget={props.openTarget} onFailure={props.onFailure} onSuccess={props.onSuccess}/>}/></Show>
    <Show when={mode()==="parts" && selectedOwner()}><ArtifactFiles api={props.api} address={{groupId:params().get("group")!,artifactId:params().get("artifact")!,version:params().get("version")!,repositoryName:selectedOwner()}} repository={params().get("repo") || ""} onFailure={props.onFailure} onSuccess={props.onSuccess}/></Show>

</div>}><ControlsWorkspace class="artifact-search-layout" title="Search" help="search#query" storageKey="artifact-search-controls" label={t("Resize search filters")} controls={<SearchFilters/>} footer={<button class="primary" type="submit" form={filterFormId}>{t("Search")}</button>}><SearchResults/></ControlsWorkspace></Show>
    <Show when={pickRule()}><RulePicker api={props.api} repository={repository().trim()&&!/[?*]/.test(repository())?repository().trim():undefined} selected={ruleId()||undefined} allowNone onClose={()=>setPickRule(false)} onFailure={props.onFailure} onSuccess={props.onSuccess} openTarget={props.openTarget} onChoose={rule=>{setSearchRule(rule);setRuleId(rule?.ruleId||"");if(rule?.repositoryName)setRepository(rule.repositoryName);setPickRule(false);}}/></Show>
  </section>;
}

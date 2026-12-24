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
import {NavigationSection} from "./NavigationSection";
import {PaneSplitter} from "./SplitPane";
import {CacheManagement} from "./CacheManagement";
import {RepositoryManager} from "./RepositoryManager";
import {DependencyImportWorkspace} from "./DependencyImportWorkspace";
import {DeletionWorkspace} from "./DeletionWorkspace";
import {ConfirmationContext,createConfirmation} from "./Confirmation";
import {Package as PackageIcon,Boxes,FolderOpen,Settings2,Trash2,Plus,Search,Workflow,ListChecks,Activity,Shield,Database,LogOut,Link as LinkIcon,CircleHelp,PlugZap} from "lucide-solid";
import {RuleWorkbench} from "./RuleWorkbench";
import {CleanupWorkspace} from "./CleanupWorkspace";
import {Brand} from "./Brand";
import {t,language,languages,changeLanguage} from "./i18n";
import HelpViewer from "./HelpViewer";
import {HelpButton,helpEvent} from "./help/context";
import {helpRoute,parseHelpTarget} from "./help/catalog";
import {RepositorySync} from "./RepositorySync";
import {isProxy,isView,isComposite,isRemote} from "./repositoryNatures";
import {ArtifactResolver} from "./ArtifactResolver";
import { SortHeader } from "./SortHeader";
import { createSignal, createEffect, onMount, onCleanup, For, Show } from "solid-js";
import {Repository,RepositorySecurity} from "@dev.hiconic/pocidade_pocidade-data-model";
import {AccessPolicyEditor,AccessPolicyWorkbench} from "./AccessPolicies";
import {policyCount,repositoryPolicy,newPolicy,modeledPolicy,type PolicyDraft} from "./accessPolicies";
import { drafts, modeledRules, type RuleDraft } from "./rules";
import { ApiFailure, failureKind, failureMessage, type RepositoryClient, type RuntimeConfig } from "./api";
import { createNotifications } from "./Notifications";
import { createWorkspace } from "./workspace";
import { ArtifactSearch } from "./ArtifactSearch";

export function App(props: { api: RepositoryClient; config: RuntimeConfig }) {
  const confirmation=createConfirmation(),confirm=confirmation.ask;
  let shell:HTMLDivElement|undefined;
  const [navigationWidth,setNavigationWidth]=createSignal(window.innerWidth<=1000?220:244);
  createEffect(()=>{const width=navigationWidth();shell?.style.setProperty("--sidebar-width",`${width}px`);});
  const navigationMaximum=()=>Math.min(420,Math.max(180,window.innerWidth-329));
  const saveNavigationWidth=()=>{try{localStorage.setItem("pocidade.navigation-width",String(navigationWidth()));}catch{}};
  onMount(()=>{try{const saved=localStorage.getItem("pocidade.navigation-width");if(saved!==null&&Number.isFinite(Number(saved)))setNavigationWidth(Math.max(180,Math.min(navigationMaximum(),Number(saved))));}catch{}});
  createEffect(()=>{document.documentElement.lang=language();});
  const [access, setAccess] = createSignal<"checking" | "ready" | "login" | "denied" | "offline">("checking");
  const [userName, setUserName] = createSignal("");
  const notifications = createNotifications();
  const readRoute = () => {
    const route = window.location.hash.split("?")[0].replace(/^#\/?/, "").replace(/\/$/, "");
    return ["", "maven", "maven/artifacts", "maven/resolve", "maven/repository", "syncs", "imports", "npm", "npm/artifacts", "npm/repositories", "security", "access-policies", "operations", "deletions", "cleanup", "rules", "caches", "help"].includes(route) ? route || "maven" : "missing";
  };
  const [section, setSection] = createSignal(readRoute());
  const [routeHash, setRouteHash] = createSignal(window.location.hash);
  const [repositoryOrder,setRepositoryOrder]=createSignal("name"),[repositoryDescending,setRepositoryDescending]=createSignal(false);
  const [repositories, setRepositories] = createSignal<Repository[]>([]);
  const [global, setGlobal] = createSignal<RepositorySecurity>();
  const [globalRules, setGlobalRules] = createSignal<PolicyDraft>(newPolicy());
  const [busyCount, setBusyCount] = createSignal(0);
  const busy = () => busyCount() > 0;
  let refreshing: Promise<void> | undefined;
  let routeGeneration = 0, repositoriesLoaded = false;
  const [repositoryContexts,setRepositoryContexts]=createSignal<Record<string,string>>({});
  const [operationRevision,setOperationRevision]=createSignal(0);
  const dirtyRuleTabs=new Set<string>(),dirtyRepositoryTabs=new Set<string>();
  const workspace = createWorkspace({route:routeHash,enabled:()=>access()==="ready",
    beforeClose:async tab=>(dirtyRuleTabs.has(tab.id)||dirtyRepositoryTabs.has(tab.id))?await confirm(t("Discard unsaved changes?")):true,
    afterClose:tab=>{if(["#/syncs","#/deletions"].includes(tab.route.split("?")[0]))setOperationRevision(value=>value+1);dirtyRuleTabs.delete(tab.id);dirtyRepositoryTabs.delete(tab.id);if(tab.route.startsWith("#/maven/repository"))repositoriesLoaded=false;if(tab.route.startsWith("#/security"))setGlobal(undefined);}
  });
  const executionIntents=new Set<string>();
  function openTarget(route:string,force=false){const params=new URLSearchParams(route.split('?')[1]??'');if(params.get('start')==='1'&&params.get('run'))executionIntents.add(params.get('run')!);workspace.open(route,force);}
  function consumeExecutionIntent(route:string){const key=new URLSearchParams(route.split('?')[1]??'').get('run');if(!key||!executionIntents.has(key))return false;executionIntents.delete(key);return true;}
  function operationStarted(tabId:string,job:any){const kind=typeof job.kind==='string'?job.kind:job.kind?.name?.();workspace.replace(tabId,(kind==='dependencyImport'?'#/imports':kind==='deletion'?'#/deletions':'#/syncs')+'?repo='+encodeURIComponent(job.repositoryName)+'&job='+encodeURIComponent(job.key)+(job.upstreamDeletion?'&upstream=1':''));}
  function lockScreen(state: "login" | "denied" | "offline") {
    routeGeneration++;executionIntents.clear();
    setAccess(state); setRepositories([]);  setGlobal(undefined); setGlobalRules(newPolicy());
    notifications.clearToasts(); workspace.reset(); repositoriesLoaded=false;
  }
  function handleFailure(error: unknown) {
    const kind = failureKind(error);
    if (kind === "session") { lockScreen("login"); return; }
    notifications.push("error", failureMessage(error), error instanceof Error ? error.message : String(error), error instanceof ApiFailure?error.reason:undefined);
  }
  async function work(job: () => Promise<void>) {
    setBusyCount(n => n + 1);
    try { await job(); } catch (error) { handleFailure(error); }
    finally { setBusyCount(n => n - 1); }
  }
  async function load(page = offset()) {
    const generation = routeGeneration;
    const result = await props.api.list(page,repositoryOrder(),repositoryDescending());
    if (generation !== routeGeneration || access() !== "ready") return;
    repositoriesLoaded=true; setRepositories(result.repositories); setMore(result.hasMore); setOffset(page);
  }
  const RepositoryHeader=(p:{column:string;label:string})=><SortHeader label={p.label} column={p.column} order={repositoryOrder()} descending={repositoryDescending()} onSort={column=>{setRepositoryDescending(repositoryOrder()===column?!repositoryDescending():false);setRepositoryOrder(column);routeGeneration++;void work(()=>load(0));}}/>;
  async function loadRoute() {
    const generation = ++routeGeneration;
    if (access() !== "ready") return;
    if (section() === "maven" && !repositoriesLoaded) await load(0);
    if (section() === "security" && !global()) {
      const result = await props.api.security();
      if (generation !== routeGeneration || access() !== "ready") return;
      setGlobal(result); setGlobalRules(repositoryPolicy(result));
    }
  }
  function checkAccess(): Promise<void> {
    if (refreshing) return refreshing;
    refreshing = (async () => {
      try {
        const capabilities = await props.api.capabilities();
        if (!capabilities.authenticated) { lockScreen("login"); return; }
        if (!capabilities.canManage) { lockScreen("denied"); return; }
        const entering = access() !== "ready";
        setUserName(capabilities.userName || (capabilities.securityActive ? t("Signed in") : t("Local session")));
        setAccess("ready");
        if (entering) await work(loadRoute);
      } catch (error) {
        const kind=failureKind(error);
        lockScreen(kind==="session"?"login":kind==="permission"?"denied":"offline");
        if(kind==="request")handleFailure(error);
      }
    })().finally(() => { refreshing = undefined; });
    return refreshing;
  }
  const signInUrl = () => {
    const services = props.config.servicesUrl.replace(/\/$/, "");
    const target = access() === "denied" ? props.config.logoutUrl || `${services}/logout` : props.config.loginUrl || `${services}/login`;
    const url = new URL(target, window.location.origin);
    url.searchParams.set("continue", window.location.pathname + window.location.search + window.location.hash);
    return url.toString();
  };
  const signOutUrl=()=>{const services=props.config.servicesUrl.replace(/\/$/,"");const url=new URL(props.config.logoutUrl||`${services}/logout`,window.location.origin);url.searchParams.set("continue",window.location.pathname+window.location.search+routeHash());return url.toString();};
  const [offset, setOffset] = createSignal(0); const [more, setMore] = createSignal(false);
  onMount(() => {
    void checkAccess();
    const changeRoute = () => {
      setSection(readRoute()); setRouteHash(window.location.hash);
      if (access() === "ready") void work(loadRoute);
    };
    const timer = window.setInterval(() => { if (document.visibilityState === "visible") void checkAccess(); }, 60_000);
    const refresh = () => { if (document.visibilityState === "visible") void checkAccess(); };
    window.addEventListener("hashchange", changeRoute);
    document.addEventListener("visibilitychange", refresh);
    onCleanup(() => { window.clearInterval(timer); window.removeEventListener("hashchange", changeRoute); document.removeEventListener("visibilitychange", refresh); });
  });
  function contextTarget() {
    if(access()!=="ready")return "start#access";
    if(section()==="security")return "security#evaluation";
    if(section()==="caches")return "repositories#caches";
    if(section()==="rules")return "selection-rules#manage";
    if(section()==="cleanup")return "cleanup#rules";
    if(section()==="deletions")return "operations#delete";
    if(section()==="operations")return "operations#control";
    if(section()==="maven/resolve")return "resolver#inputs";
    if(section()==="maven/artifacts"){const detail=new URLSearchParams(routeHash().split("?")[1]??"").get("detail");return detail==="1"?"parts#files":detail==="artifact"?"parts#metadata":"search#query";}
    if(section()==="maven/repository")return repositoryContexts()[workspace.active()]??"repositories#configure";
    if(section()==="imports")return "operations#dependency-import";
    if(section()==="syncs")return "operations#sync";
    if(section()==="maven")return "repositories#types";
    return "start#workspace";
  }
  function openHelp(target=contextTarget()) {
    const parsed=parseHelpTarget(target)??{topic:"start",section:undefined};
    const route=helpRoute(parsed.topic,parsed.section);
    if(access()!=="ready"||document.querySelector('dialog[open], [role="dialog"][aria-modal="true"]'))window.open(window.location.pathname+window.location.search+route,"_blank","noopener");
    else workspace.open(route);
  }
  onMount(()=>{
    const key=(event:KeyboardEvent)=>{if(event.key!=="F1")return;event.preventDefault();if(!event.repeat)openHelp((event.target as Element)?.closest?.("[data-help]")?.getAttribute("data-help")??contextTarget());};
    const help=(event:Event)=>openHelp((event as CustomEvent<string>).detail);
    window.addEventListener("keydown",key,true);window.addEventListener(helpEvent,help);
    onCleanup(()=>{window.removeEventListener("keydown",key,true);window.removeEventListener(helpEvent,help);});
  });
  const LanguagePicker=(props:{compact?:boolean})=> <label class="language-picker"><span classList={{"sr-only":props.compact}}>{t("Language")}</span><select aria-label={t("Language")} value={language()} onChange={e=>changeLanguage(e.currentTarget.value)}><For each={languages}>{entry=><option value={entry.code} lang={entry.code}>{entry.name}</option>}</For></select></label>;
  function navigate(value: string) { workspace.open(value === "home" ? "#/" : `#/${value}`); }
  function edit(repository:Repository){workspace.open("#/maven/repository?repo="+encodeURIComponent(repository.name));}
  async function remove(r: Repository) { if (!await confirm(t("Delete repository “{0}”? Repositories with content or references cannot be deleted.", r.name),{danger:true})) return;
    await work(async () => { await props.api.remove(r);  await load(); notifications.push("success", t("Repository deleted.")); }); }
  return <ConfirmationContext.Provider value={confirm}><div class="app-root" lang={language()}>
    <Show when={section()==="help" && access()!=="ready"} fallback={<>
    <Show when={access() === "ready"} fallback={<main class="access-screen"><section class="access-card" role="dialog" aria-modal="true" aria-labelledby="access-title">
      <div class="access-brand"><Brand logoUrl={props.config.brandingLogoUrl} name={props.config.brandingName}/></div><div class="access-message"><h1 id="access-title">{access() === "checking" ? t("Connecting…") : access() === "denied" ? t("Use an administrator account") : access() === "offline" ? t("Connection unavailable") : t("Sign in to Pocidade")}</h1>
      <p>{access() === "denied" ? t("This account cannot manage repositories. Sign in with an account that has repo-admin or Reflex administrator rights.") : access() === "offline" ? t("We could not reach the repository server. Please try again.") : access() === "checking" ? t("Checking your session.") : t("Sign in to choose the packages you want to manage.")}</p></div>
      <div class="buttons access-actions"><Show when={access() === "login" || access() === "denied"}><a class="primary button-link" href={signInUrl()}>{access() === "denied" ? t("Sign in with another account") : t("Sign in")}</a></Show>
      <Show when={access() === "offline"}><button onClick={() => checkAccess()}>{t("Try again")}</button><button onClick={notifications.open}>{t("Activity log")}</button></Show></div>
      <div class="access-utilities"><LanguagePicker/><HelpButton target="start#access"/></div>
    </section></main>}>
    <div class="shell" ref={element=>{shell=element;element.style.setProperty("--sidebar-width",`${navigationWidth()}px`);}}><aside><a class="brand" href="#/" onClick={e => { e.preventDefault(); void navigate("home"); }}><Brand logoUrl={props.config.brandingLogoUrl} name={props.config.brandingName}/></a>
    <nav aria-label={t("Workspace navigation")}>
    <NavigationSection name="maven" title="MAVEN" initiallyOpen icon={<PackageIcon size={19}/>}><div class="nav-search-row"><a href="#/maven/artifacts" onClick={e=>{if(e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return;e.preventDefault();navigate("maven/artifacts");}}><Search size={16}/>{t("Search")}</a><button class="nav-add" aria-label={t("New Maven search")} title={t("New Maven search")} onClick={()=>workspace.open("#/maven/artifacts",true)}>+</button></div><a href="#/maven" onClick={e=>{if(e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return;e.preventDefault();navigate("maven");}}><FolderOpen size={16}/>{t("Repositories")}</a>
    <div class="nav-search-row"><a href="#/maven/resolve"><Workflow size={16}/>{t("Resolve")}</a><button class="nav-add" aria-label={t("New Maven resolver")} title={t("New Maven resolver")} onClick={()=>workspace.open("#/maven/resolve",true)}>+</button></div>

    <a href="#/imports"><Workflow size={16}/>{t("Dependency import")}</a>
    </NavigationSection>
    <NavigationSection name="npm" title="NPM" icon={<Boxes size={19}/>}>
    <div class="nav-search-row"><a href="#/npm/artifacts" onClick={e=>{if(e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return;e.preventDefault();navigate("npm/artifacts");}}>{t("Search NPM packages")}</a><button class="nav-add" aria-label={t("New NPM search")} title={t("New NPM search")} onClick={()=>workspace.open("#/npm/artifacts",true)}>+</button></div><a href="#/npm/repositories" onClick={e=>{if(e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return;e.preventDefault();navigate("npm/repositories");}}>{t("Manage NPM repositories")}</a>

    </NavigationSection>
    <NavigationSection name="administration" title={t("ADMINISTRATION")} icon={<Settings2 size={19}/>}>
    <a href="#/rules" onClick={e=>{if(e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return;e.preventDefault();navigate("rules");}}><ListChecks size={16}/>{t("Selection rules")}</a><a href="#/cleanup" onClick={e=>{if(e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return;e.preventDefault();navigate("cleanup");}}><Trash2 size={16}/>{t("Cleanup")}</a><a href="#/operations" onClick={e=>{if(e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return;e.preventDefault();navigate("operations");}}><Activity size={16}/>{t("Operations")}</a><a href="#/caches" onClick={e=>{if(e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return;e.preventDefault();navigate("caches");}}><Database size={16}/>{t("Memory caches")}</a><a href="#/access-policies" onClick={e=>{if(e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return;e.preventDefault();navigate("access-policies");}}><Shield size={16}/>{t("Reusable access policies")}</a><a href="#/security" onClick={e=>{if(e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return;e.preventDefault();navigate("security");}}><Shield size={16}/>{t("Global access rules")}</a>
    <button class="nav-action" onClick={notifications.open}><Activity size={16}/>{t("Activity log")}</button><button class="nav-action" onClick={()=>checkAccess()}><PlugZap size={16}/>{t("Check connection")}</button>
    </NavigationSection>
    <Show when={props.config.swaggerUrl||props.config.explorerUrl||props.config.logReflectionUrl}><NavigationSection name="links" title={t("Links")} icon={<LinkIcon size={19}/>}>
    <Show when={props.config.swaggerUrl}><a class="external" href={props.config.swaggerUrl} target="_blank" rel="noopener noreferrer">{t("API Explorer ↗")}</a></Show>
    <Show when={props.config.explorerUrl}><a class="external" href={props.config.explorerUrl} target="_blank" rel="noopener noreferrer">{t("Open Explorer ↗")}</a></Show>
    <Show when={props.config.logReflectionUrl}><a class="external" href={props.config.logReflectionUrl} target="_blank" rel="noopener noreferrer">{t("Log Reflection ↗")}</a></Show>
    </NavigationSection></Show>
    </nav>
    <div class="sidebar-global"><LanguagePicker compact/><button class="help-entry" title={t("Help")+" (F1)"} onClick={()=>openHelp()}><CircleHelp size={16}/>{t("Help")}</button></div></aside>
    <PaneSplitter label={t("Resize navigation")} value={navigationWidth()} minimum={180} maximum={navigationMaximum()} step={16} position={event=>event.clientX} onChange={setNavigationWidth} onCommit={saveNavigationWidth}/>
    <main aria-busy={busy()}>
    <workspace.TabBar/>
    <div class="workspace-surface">
    <Show when={!["maven/resolve","maven/artifacts","imports","maven"].includes(section())}><div class="workspace-heading"><h1>{section() === "help" ? t("Help") : section() === "home" ? t("Your packages") : section() === "maven/artifacts" ? t("Maven artifacts") : section() === "maven/resolve" ? t("Maven resolver") : section() === "maven/repository" ? (new URLSearchParams(routeHash().split("?")[1]??"").get("repo")??t("Create repository")) : section() === "imports" ? t("Dependency import") : section() === "syncs" ? t("Synchronization") : section() === "maven" ? t("Repositories") : section().startsWith("npm") ? (section() === "npm/repositories" ? t("NPM repositories") : t("NPM packages")) : section() === "access-policies" ? t("Reusable access policies") : section() === "rules" ? t("Selection rules") : section() === "deletions" ? t(new URLSearchParams(routeHash().split("?")[1]??"").get("upstream")==="1"?"Upstream cleanup":"Delete artifacts") : section() === "cleanup" ? t("Cleanup") : section() === "operations" ? t("Operations") : section() === "caches" ? t("Memory caches") : section() === "security" ? t("Global access rules") : t("Page not found")}</h1><HelpButton target={contextTarget()}/></div></Show>
    <For each={workspace.tabs()}>{tab=>tab.route.split("?")[0]==="#/help" && <div class="help-panel" id={"panel-"+tab.id} role="tabpanel" aria-labelledby={"tab-"+tab.id} hidden={workspace.active()!==tab.id}><HelpViewer route={tab.route} active={workspace.active()===tab.id}/></div>}</For>
    <For each={workspace.tabs()}>{tab=>tab.route.split("?")[0]==="#/maven/artifacts" && <div class="search-panel" id={"panel-"+tab.id} role="tabpanel" aria-labelledby={"tab-"+tab.id} hidden={workspace.active()!==tab.id}><ArtifactSearch api={props.api} route={tab.route} active={workspace.active()===tab.id} onFailure={handleFailure} onSuccess={message=>notifications.push("success",message)} openTarget={openTarget}/></div>}</For>
    <For each={workspace.tabs().filter(tab=>tab.route.split("?")[0]==="#/maven/resolve").map(tab=>tab.id)}>{id=><div class="resolver-panel" id={"panel-"+id} role="tabpanel" aria-labelledby={"tab-"+id} hidden={workspace.active()!==id}><ArtifactResolver active={workspace.active()===id} onOperation={(token,options)=>{const tab=workspace.tabs().find(tab=>tab.id===id)!;const params=new URLSearchParams(tab.route.split('?')[1]??'');params.set('repo',options.repository);params.set('walk',options.mode);params.set('scope',options.scope);params.set('parents',options.includeParents?'1':'0');params.set('imports',options.includeImports?'1':'0');params.set('exclusions',options.respectExclusions?'1':'0');params.delete('terminal');options.terminals.forEach(value=>params.append('terminal',value));params.set('operation',token);workspace.replace(id,'#/maven/resolve?'+params);}} onTitle={title=>workspace.rename(id,title)} api={props.api} route={workspace.tabs().find(tab=>tab.id===id)!.route} onFailure={handleFailure} openTarget={openTarget}/></div>}</For>
    <For each={workspace.tabs()}>{tab=>tab.route.split("?")[0]==="#/access-policies" && <div class="access-policies-panel" id={"panel-"+tab.id} role="tabpanel" aria-labelledby={"tab-"+tab.id} hidden={workspace.active()!==tab.id}><AccessPolicyWorkbench api={props.api} route={tab.route} onFailure={handleFailure} onSuccess={message=>notifications.push("success",message)} openTarget={openTarget} onDirty={dirty=>{if(dirty)dirtyRuleTabs.add(tab.id);else dirtyRuleTabs.delete(tab.id);}}/></div>}</For>
    <For each={workspace.tabs()}>{tab=>tab.route.split("?")[0]==="#/rules" && <div class="rules-panel" id={"panel-"+tab.id} role="tabpanel" aria-labelledby={"tab-"+tab.id} hidden={workspace.active()!==tab.id}><RuleWorkbench onDirty={dirty=>{if(dirty)dirtyRuleTabs.add(tab.id);else dirtyRuleTabs.delete(tab.id);}} onTitle={title=>workspace.rename(tab.id,title)} api={props.api} route={tab.route} onFailure={handleFailure} onSuccess={message=>notifications.push("success",message)} openTarget={openTarget}/></div>}</For>
    <For each={workspace.tabs()}>{tab=>tab.route.split("?")[0]==="#/maven/repository" && <div class="repository-manager-panel" id={"panel-"+tab.id} role="tabpanel" aria-labelledby={"tab-"+tab.id} hidden={workspace.active()!==tab.id}><RepositoryManager api={props.api} route={tab.route} onFailure={handleFailure} onSuccess={message=>{notifications.push("success",message);repositoriesLoaded=false;void work(()=>load(0));}} openTarget={openTarget} onClose={()=>workspace.close(tab)} onContext={target=>setRepositoryContexts(values=>({...values,[tab.id]:target}))} onDirty={dirty=>{if(dirty)dirtyRepositoryTabs.add(tab.id);else dirtyRepositoryTabs.delete(tab.id);}}/></div>}</For>
    <For each={workspace.tabs()}>{tab=>tab.route.split("?")[0]==="#/imports" && <div class="deletions-panel" id={"panel-"+tab.id} role="tabpanel" aria-labelledby={"tab-"+tab.id} hidden={workspace.active()!==tab.id}><DependencyImportWorkspace api={props.api} route={tab.route} onFailure={handleFailure} openTarget={openTarget} onStarted={job=>operationStarted(tab.id,job)} onClose={()=>void workspace.close(tab)}/></div>}</For>
    <For each={workspace.tabs()}>{tab=>tab.route.split("?")[0]==="#/syncs" && <div class="deletions-panel" id={"panel-"+tab.id} role="tabpanel" aria-labelledby={"tab-"+tab.id} hidden={workspace.active()!==tab.id}><DeletionWorkspace autoStartAllowed={()=>consumeExecutionIntent(tab.route)} onStarted={job=>operationStarted(tab.id,job)} onClose={()=>void workspace.close(tab)} operation="sync" api={props.api} route={tab.route} onFailure={handleFailure} openTarget={openTarget}/></div>}</For>
    <For each={workspace.tabs()}>{tab=>tab.route.split("?")[0]==="#/deletions" && <div class="deletions-panel" id={"panel-"+tab.id} role="tabpanel" aria-labelledby={"tab-"+tab.id} hidden={workspace.active()!==tab.id}><DeletionWorkspace autoStartAllowed={()=>consumeExecutionIntent(tab.route)} onStarted={job=>operationStarted(tab.id,job)} onClose={()=>void workspace.close(tab)} api={props.api} route={tab.route} onFailure={handleFailure} openTarget={openTarget}/></div>}</For>
    <For each={workspace.tabs()}>{tab=>tab.route.split("?")[0]==="#/cleanup" && <div class="cleanup-panel" id={"panel-"+tab.id} role="tabpanel" aria-labelledby={"tab-"+tab.id} hidden={workspace.active()!==tab.id}><CleanupWorkspace onTitle={title=>workspace.rename(tab.id,title)} api={props.api} route={tab.route} onFailure={handleFailure} onSuccess={message=>notifications.push("success",message)} openTarget={openTarget}/></div>}</For>
    <For each={workspace.tabs()}>{tab=>tab.route.split("?")[0]==="#/operations" && <div class="operations-panel" id={"panel-"+tab.id} role="tabpanel" aria-labelledby={"tab-"+tab.id} hidden={workspace.active()!==tab.id}><RepositorySync api={props.api} refreshToken={operationRevision()} onFailure={handleFailure} openTarget={openTarget}/></div>}</For>

    <Show when={section().startsWith("npm")}><section class="empty"><span class="empty-icon">npm</span><h2>{t("NPM support is planned")}</h2><p>{t("This section will hold NPM repositories and package operations. Maven management is available now.")}</p><button onClick={() => navigate("maven")}>{t("Go to Maven")}</button></section></Show>
    <div class="repository-view" hidden={section() !== "maven"}><section class="panel repository-list"><div class="section-heading repository-toolbar"><div class="buttons"><button class="primary" disabled={busy()} onClick={()=>workspace.open("#/maven/repository",true)}><Plus size={15}/>{t("Create repository")}</button><button disabled={busy()} onClick={() => work(() => load())}>{t("Refresh")}</button></div><HelpButton target="repositories#configure"/></div>
      <Show when={repositories().length} fallback={<div class="empty"><h3>{busy() ? t("Loading repositories…") : t("No repositories to show")}</h3><p>{t("Create a native repository or configure an upstream proxy.")}</p></div>}>
      <div class="table-wrap"><table><thead><tr><RepositoryHeader column="name" label={t("Name")}/><RepositoryHeader column="kind" label={t("Kind")}/><RepositoryHeader column="description" label={t("Description")}/><RepositoryHeader column="ruleCount" label={t("Rules")}/><th><span class="sr-only">{t("Actions")}</span></th></tr></thead><tbody><For each={repositories()}>{r => <tr><td><strong>{r.name}</strong></td><td><span class="badge">{t(kind(r)==="virtual"?"composite":kind(r))}</span></td><td>{r.description || "—"}</td><td>{policyCount(repositoryPolicy(r))}</td><td><RowActions label={r.name} primary="manage" items={[
 ...(props.config.mavenBaseUrl&&!isRemote(r)?[{id:'browse',label:t('Browse ↗'),icon:FolderOpen,href:props.config.mavenBaseUrl+encodeURIComponent(r.name)+'/',target:'_blank'}]:[]),
 {id:'manage',label:t('Manage'),icon:Settings2,disabled:busy(),run:()=>edit(r)},
 {id:'search',label:t('Search artifacts'),icon:Search,href:'#/maven/artifacts?'+new URLSearchParams({repo:r.name}),disabled:busy(),run:()=>openTarget('#/maven/artifacts?'+new URLSearchParams({repo:r.name}),true)},
 {id:'delete',label:t('Delete'),icon:Trash2,danger:true,disabled:busy(),run:()=>remove(r)}]}/></td></tr>}</For></tbody></table></div></Show>
      <div class="pagination"><button disabled={busy() || offset() === 0} onClick={() => work(() => load(Math.max(0, offset() - 50)))}>{t("Previous")}</button><span>{t("Page ")}{Math.floor(offset() / 50) + 1}</span><button disabled={busy() || !more()} onClick={() => work(() => load(offset() + 50))}>{t("Next")}</button></div></section>
</div>

    <For each={workspace.tabs()}>{tab=>tab.route.split("?")[0]==="#/caches" && <div class="cache-panel" id={"panel-"+tab.id} role="tabpanel" aria-labelledby={"tab-"+tab.id} hidden={workspace.active()!==tab.id}><CacheManagement api={props.api} active={workspace.active()===tab.id} onFailure={handleFailure} onSuccess={message=>notifications.push("success",message)}/></div>}</For>
    <div class="security-view" hidden={section() !== "security"}><Show when={global()}><section class="panel security-editor"><AccessPolicyEditor usage="global" api={props.api} value={globalRules()} onChange={value=>{setGlobalRules(value);dirtyRuleTabs.add(workspace.active());}} disabled={busy()} onFailure={handleFailure} openTarget={openTarget}/><button class="primary" disabled={busy()} onClick={() => work(async () => { const security = RepositorySecurity.create(); security.revision = global()!.revision; security.accessPolicy = modeledPolicy(globalRules()); const result = await props.api.saveSecurity(security); setGlobal(result); setGlobalRules(repositoryPolicy(result)); dirtyRuleTabs.delete(workspace.active());notifications.push("success", t("Global rules saved.")); })}>{t("Save global rules")}</button></section></Show></div>
    </div>
    <footer class="status-strip" aria-label={t("Global status")}><div class="status-account"><span class="session-state connected">{userName()}</span><a class="status-logout" href={signOutUrl()}><LogOut size={13}/>{t("Sign out")}</a></div><span>Pocidade Repository · Hiconic Reflex</span></footer>
    </main></div></Show>
    <notifications.View/>
    </>}><HelpViewer route={routeHash()} active public/></Show>
  </div><confirmation.View/></ConfirmationContext.Provider>;
}
function kind(r: Repository) { return isRemote(r)?"remote":isView(r)?"view":isProxy(r)?"proxy":isComposite(r)?"virtual":"native"; }

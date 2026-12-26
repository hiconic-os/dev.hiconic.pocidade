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
import {RepositoryAction} from "@dev.hiconic/pocidade_pocidade-data-model";
import {ListRepositoryRoles,ListAccessPolicies,GetAccessPolicy,SaveAccessPolicy,DeleteAccessPolicy,InspectAccessPolicy} from "@dev.hiconic/pocidade_pocidade-api-model";
import {ImportLicenseExpectation} from "@dev.hiconic/pocidade_pocidade-data-model";
import {UpdateDependencyImportSelection,StartDependencyImport,ConfirmDependencyImport,GetDependencyImportAnalysis} from "@dev.hiconic/pocidade_pocidade-api-model";
import {CompleteArtifactCoordinates} from "@dev.hiconic/pocidade_pocidade-api-model";
import {RenewResolutionScope,OpenResolutionScope} from "@dev.hiconic/devrock_extended-maven-api-model";
import {StartResolutionOperation,GetResolutionOperation,GetResolutionOperationResult,CancelResolutionOperation,ReleaseResolutionOperation} from "@dev.hiconic/pocidade_pocidade-api-model";
import type {ResolutionOperation} from "./resolutionOperation";
import {reasonMessage,reasonNodes,reasonType,reasonDiagnosticText} from "./reasonPresentation";
import {GetRepositoryMemoryStatus,ClearRepositoryCaches} from "@dev.hiconic/pocidade_pocidade-api-model";
import {GetRepositoryOperationSchedule,SaveRepositoryOperationSchedule,KeepRepositoryOperation} from "@dev.hiconic/pocidade_pocidade-api-model";
import {RepositoryOperationSchedule,RepositoryOperationKind} from "@dev.hiconic/pocidade_pocidade-data-model";
import {GetRepositorySync,PlanRepositoryDeletion,ConfirmRepositoryDeletion} from "@dev.hiconic/pocidade_pocidade-api-model";
import {ListSelectionRules,GetSelectionRule,SaveSelectionRule,DeleteSelectionRule,ValidateSelectionRule,PreviewSelectionRule} from "@dev.hiconic/pocidade_pocidade-api-model";
import {ListCleanupPolicies,SaveCleanupPolicy,DeleteCleanupPolicy,PreviewCleanup,GetCleanupPreview,ListCleanupPreviews,ListCleanupPreviewEntries} from "@dev.hiconic/pocidade_pocidade-api-model";
import {CleanupPolicy,CleanupViewRoot,CleanupLatestStrategy,CleanupDecision,ViewQuality} from "@dev.hiconic/pocidade_pocidade-data-model";
import {t} from "./i18n";
import {DeleteRepositorySync,GetRepositorySyncPlan,StartRepositoryTakeover,CancelRepositorySync,StartRepositorySync,ListRepositorySyncs,PauseRepositorySync,ResumeRepositorySync} from "@dev.hiconic/pocidade_pocidade-api-model";
import {InspectRepositoryView,GetRepositoryUsage,CompleteViewDependencies} from "@dev.hiconic/pocidade_pocidade-api-model";
import {ResolveArtifacts,ResolutionMode} from "@dev.hiconic/pocidade_pocidade-api-model";
import {ResolutionScope} from "@dev.hiconic/devrock_extended-maven-api-model";
import type {ResolveOptions,ResolveResult} from "./resolution";
import { remote, T, hc } from "@dev.hiconic/tf.js_hc-js-api";
import {ListRepositories,GetRepository,CreateRepository,UpdateRepository,DeleteRepository,GetProxyAuthentication,UpdateProxyAuthentication,GetPocidadeCapabilities,SearchArtifacts,ArtifactSearchMode,ArtifactGroup,ArtifactVersionInfo,ListArtifactParts,DownloadArtifactPart,DeleteArtifactPart,PreviewArtifactPart,GetArtifactOverview,PartOrder,ArtifactOrder,RepositoryOrder,InspectArtifactArchive,PreviewArchiveEntry,DownloadArchiveEntry} from "@dev.hiconic/pocidade_pocidade-api-model";
import {ArtifactAddress,ArtifactPartAddress} from "@dev.hiconic/devrock_extended-maven-api-model";
import { Resource } from "@dev.hiconic/gm_resource-model";
import { TransientSource } from "@dev.hiconic/gm_transient-resource-model";
import { Repository, PackageFormat } from "@dev.hiconic/pocidade_pocidade-data-model";

export interface ResolverFreshness {token:string;expiresAt:Date;openedAt:Date;repository:string;}
export interface CoordinateSuggestions {suggestions:string[];commonPrefix:string;unique:boolean;hasMore:boolean;}
export interface RuntimeConfig { servicesUrl: string; brandingLogoUrl?:string; brandingName?:string; logReflectionUrl?:string; loginUrl?: string; logoutUrl?: string; explorerUrl?: string; swaggerUrl?:string; mavenBaseUrl?:string; }
export interface Capabilities { authenticated: boolean; canManage: boolean; securityActive: boolean; userName?: string; }
export interface ArtifactGroupItem { groupId: string; artifactId: string; versions?: string[]; }
export interface ArtifactAddressItem extends ArtifactGroupItem { repositoryName: string; version: string | null; }
export interface ArtifactOccurrenceItem { address: ArtifactAddressItem; state: string; releaseMarkers: string[]; }
export interface ArtifactVersionItem extends ArtifactGroupItem { version: string; occurrences: ArtifactOccurrenceItem[]; }
export interface ArtifactPartItem { potential?: boolean; fileName?: string; literal?: boolean; metadata?: boolean; canPreview?: boolean; classifier: string; type: string; resolvedVersion: string; size: bigint | null; createdAt: Date | null; revision: string | null; canDownload: boolean; canDelete: boolean; checksums: [string, string][]; }
export interface ArchiveEntryItem {name:string;directory:boolean;size:bigint;compressedSize:bigint;modifiedAt:Date|null;canPreview:boolean;}
export interface ArchiveInventoryItem {entries:ArchiveEntryItem[];truncated:boolean;ignoredEntries:number;}
export interface Page<T> { items: T[]; hasMore: boolean; }
export interface ArtifactSearchOptions { selectionRuleId?:string; query: string; repository: string; mode:"artifacts"|"versionedArtifacts"; groupId?:string; artifactId?:string; version?:string; orderBy?:string; descending?:boolean; }
export type ArtifactSearchItem = {kind:"group";value:ArtifactGroupItem} | {kind:"version";value:ArtifactVersionItem};
export interface ProxyAuthenticationInfo {username:string|null;passwordConfigured:boolean;externalProfile:string|null;repositoryRevision:bigint;}
export interface ProxyAuthenticationChange {username?:string;password?:string;remove?:boolean;}
export interface CleanupRootDraft {label:string;baseRepositoryName:string;dependencies:string[];repositoryMappings:Record<string,string>;quality:string;}
export interface CleanupDraft {name:string;revision:bigint;targetRepositoryName:string;groupIdPattern:string;artifactIdPattern:string;versionRange:string;minimumAgeDays:number;latestStrategy:string;protectReleaseMarkers:boolean;protectRelatedViews:boolean;relatedViewQuality:string;selectedViewRepositories:string[];additionalViewRoots:CleanupRootDraft[];}
export interface SelectionRuleDraft {accessCondition?:boolean;artifactFilter?:boolean;ruleId?:string;repositoryName:string;key:string;name:string;description:string;expectedRevision:bigint;source:string;}
export interface DependencyImportDraft {scopes?:Array<"compile"|"runtime"|"test">;includeOptional?:boolean;licenseExpectation?:"any"|"openSource"|"permissive";sourceRepositoryName:string;targetRepositoryName:string;terminals:string[];mode:"classpath"|"transitive";scope:"compile"|"runtime"|"test";parts:string[];mandatoryParts:string[];}
export interface RepositoryClient {
 accessPolicies?(options:{repository?:string;query?:string;allScopes?:boolean;templates?:boolean},offset?:number):Promise<any>;
 accessPolicy?(id:string):Promise<any>;
 saveAccessPolicy?(policy:any):Promise<any>;
 deleteAccessPolicy?(policy:any):Promise<boolean>;
 repositoryRoles?(options:{repository?:string;query?:string;names?:string[];offset?:number}):Promise<{roles:{name:string;roleId?:string}[];available:boolean;hasMore:boolean}>;
 inspectAccessPolicy?(options:{repository?:string;policy?:any;roles:string[];action:string;groupId?:string;artifactId?:string;version?:string;classifier?:string;type?:string}):Promise<any>;

  startDependencyImport?(options:DependencyImportDraft):Promise<any>;
  confirmDependencyImport?(key:string,revision:string,acknowledgeWarnings?:boolean):Promise<any>;
  dependencyImportAnalysis?(key:string):Promise<ResolveResult>;
  updateDependencyImportSelection?(key:string,revision:string,artifacts:string[],parts:string[]):Promise<any>;
  memoryStatus?():Promise<any>;
  clearCaches?(options:{repository?:string;documents:boolean;cluster:boolean}):Promise<boolean>;
  getRepositorySync?(key:string):Promise<any>;
  operationSchedule?(repository:string,kind:"sync"|"deletion",upstream?:boolean):Promise<any>;
  saveOperationSchedule?(schedule:any):Promise<any>;
  keepOperation?(key:string,keep:boolean):Promise<any>;
  planRepositoryDeletion?(repository:string,options:{ruleId?:string;source?:string;upstream?:boolean;cleanupPolicyName?:string}):Promise<any>;
  confirmRepositoryDeletion?(key:string,revision:string):Promise<any>;
  selectionRules?(options:{repository?:string;allScopes?:boolean;includeGlobal?:boolean;query?:string},offset?:number):Promise<Page<any>>;
  selectionRule?(id:string):Promise<any>;
  saveSelectionRule?(draft:SelectionRuleDraft):Promise<any>;
  deleteSelectionRule?(id:string,revision:bigint):Promise<boolean>;
  validateSelectionRule?(draft:SelectionRuleDraft):Promise<any>;
  previewSelectionRule?(repository:string,source:string,offset?:number,expression?:any):Promise<any>;
  planCleanup?(repository:string,policyName:string):Promise<any>;
  cleanupPolicies?(offset?:number):Promise<Page<any>>;
  saveCleanupPolicy?(draft:CleanupDraft,create:boolean):Promise<any>;
  deleteCleanupPolicy?(name:string,revision:bigint):Promise<boolean>;
  previewCleanup?(name:string):Promise<any>;
  cleanupPreview?(key:string):Promise<any>;
  cleanupHistory?(policy?:string,offset?:number):Promise<Page<any>>;
  cleanupEntries?(key:string,offset:number,decision?:string,query?:string,order?:string,descending?:boolean):Promise<Page<any>>;
  startRepositorySync?(name:string,options?:{selectionRuleId?:string;selectionSource?:string;planOnly?:boolean}):Promise<any>;
  repositorySyncPlan?(key:string,offset?:number,query?:string,detailsCoordinate?:string,warningsOnly?:boolean):Promise<any>;
  listRepositorySyncs?(name?:string,offset?:number):Promise<any[]>;
  startRepositoryTakeover?(name:string,upstreamWritesStopped:boolean):Promise<any>;
  deleteRepositorySync?(key:string,includeRetained?:boolean):Promise<boolean>;
  cancelRepositorySync?(key:string):Promise<any>;
  pauseRepositorySync?(key:string):Promise<any>;
  resumeRepositorySync?(key:string):Promise<any>;
  inspectRepositoryView?(name:string,refresh:boolean):Promise<any>;
  repositoryUsage?(name:string):Promise<any>;
  completeViewDependencies?(repository:string,prefix:string):Promise<string[]>;
  resolveArtifacts(options:ResolveOptions):Promise<ResolveResult>;
  openResolutionScope(repository:string):Promise<ResolverFreshness>;
  renewResolutionScope?(repository:string,token:string):Promise<{token:string;expiresAt:Date}>;
  completeArtifactCoordinates?(repository:string,prefix:string):Promise<CoordinateSuggestions>;
  startResolutionOperation(options:ResolveOptions):Promise<ResolutionOperation>;
  resolutionOperation(token:string,revision?:bigint):Promise<ResolutionOperation>;
  resolutionOperationResult(token:string):Promise<ResolveResult>;
  releaseResolutionOperation(token:string):Promise<boolean>;
  cancelResolutionOperation(token:string):Promise<ResolutionOperation>;
  proxyAuthentication(name:string,administration?:boolean):Promise<ProxyAuthenticationInfo>;
  updateProxyAuthentication(name:string,revision:bigint,change:ProxyAuthenticationChange,administration?:boolean):Promise<ProxyAuthenticationInfo>;
  searchArtifacts(options: ArtifactSearchOptions, offset: number): Promise<Page<ArtifactSearchItem>>;
  artifactParts(address: ArtifactAddressItem, repository: string, offset: number, order?: string, descending?: boolean): Promise<Page<ArtifactPartItem>>;
  downloadArtifactPart(address: ArtifactAddressItem, repository: string, part: ArtifactPartItem): Promise<{blob: Blob; name: string}>;
  deleteArtifactPart(address: ArtifactAddressItem, repository: string, part: ArtifactPartItem): Promise<void>;
  artifactRepositories(groupId:string,artifactId:string,repository:string):Promise<string[]>;
  previewArtifactPart(address:ArtifactAddressItem,repository:string,part:ArtifactPartItem):Promise<{text:string;language:string;truncated:boolean}>;
  inspectArchive(address:ArtifactAddressItem,repository:string,part:ArtifactPartItem):Promise<ArchiveInventoryItem>;
  previewArchiveEntry(address:ArtifactAddressItem,repository:string,part:ArtifactPartItem,entryName:string):Promise<{text:string;language:string;truncated:boolean}>;
  downloadArchiveEntry(address:ArtifactAddressItem,repository:string,part:ArtifactPartItem,entryName:string):Promise<{blob:Blob;name:string}>;
  capabilities(): Promise<Capabilities>;
  list(offset: number, order?:string, descending?:boolean,query?:string): Promise<{ repositories: Repository[]; hasMore: boolean }>;
  get(name: string): Promise<Repository>;
  save(repository: Repository, create: boolean,credentials?:{username:string;password:string}): Promise<Repository>;
  remove(repository: Repository): Promise<void>;
}
export class PocidadeApi implements RepositoryClient {
 async repositoryRoles(options:{repository?:string;query?:string;names?:string[];offset?:number}){const r=ListRepositoryRoles.create();r.repositoryName=options.repository||null;r.query=options.query||null;r.offset=options.offset??0;r.limit=200;for(const name of options.names??[])r.names.add(name);const result=await this.evaluate<any>(r);return {roles:Array.from(result.roles??[]) as {name:string;roleId?:string}[],available:!!result.available,hasMore:!!result.hasMore};}
 async accessPolicies(options:{repository?:string;query?:string;allScopes?:boolean;templates?:boolean},offset=0){const r=ListAccessPolicies.create();r.repositoryName=options.repository||null;r.query=options.query||null;r.allScopes=!!options.allScopes;r.templates=!!options.templates;r.offset=offset;r.limit=50;return this.evaluate<any>(r);}
 async accessPolicy(id:string){const r=GetAccessPolicy.create();r.policyId=id;return this.evaluate<any>(r);}
 async saveAccessPolicy(policy:any){const r=SaveAccessPolicy.create();r.policy=policy;return this.evaluate<any>(r);}
 async deleteAccessPolicy(policy:any){const r=DeleteAccessPolicy.create();r.policyId=policy.policyId;r.expectedRevision=policy.revision;return this.evaluate<boolean>(r);}
 async inspectAccessPolicy(options:{repository?:string;policy?:any;roles:string[];action:string;groupId?:string;artifactId?:string;version?:string;classifier?:string;type?:string}){const r=InspectAccessPolicy.create();r.repositoryName=options.repository||null;r.policy=options.policy??null;for(const role of options.roles)r.roles.add(role);r.action=(RepositoryAction as any)[options.action];r.groupId=options.groupId??null;r.artifactId=options.artifactId??null;r.version=options.version??null;r.classifier=options.classifier??null;r.type=options.type??null;return this.evaluate<any>(r);}

  async startDependencyImport(options:DependencyImportDraft){const r=StartDependencyImport.create();r.licenseExpectation=ImportLicenseExpectation[options.licenseExpectation??"any"];r.sourceRepositoryName=options.sourceRepositoryName;r.targetRepositoryName=options.targetRepositoryName;r.terminals.push(...options.terminals);r.scopes.clear();for(const scope of options.scopes??["runtime"])r.scopes.add(ResolutionScope[scope]);r.includeOptional=!!options.includeOptional;r.mode=options.mode==="classpath"?ResolutionMode.classpath:ResolutionMode.transitive;r.scope=ResolutionScope[options.scope];r.parts.push(...options.parts);r.mandatoryParts.push(...options.mandatoryParts);return this.evaluate<any>(r);}
  async confirmDependencyImport(key:string,revision:string,acknowledgeWarnings=false){const r=ConfirmDependencyImport.create();r.key=key;r.expectedPlanRevision=revision;r.acknowledgeWarnings=acknowledgeWarnings;return this.evaluate<any>(r);}
  async updateDependencyImportSelection(key:string,revision:string,artifacts:string[],parts:string[]){const r=UpdateDependencyImportSelection.create();r.key=key;r.expectedPlanRevision=revision;for(const value of artifacts)r.excludedArtifacts.add(value);for(const value of parts)r.excludedParts.add(value);return this.evaluate<any>(r);}
  async dependencyImportAnalysis(key:string){const r=GetDependencyImportAnalysis.create();r.key=key;return this.evaluate<ResolveResult>(r);}
  async memoryStatus(){return this.evaluate<any>(GetRepositoryMemoryStatus.create());}
  async clearCaches(options:{repository?:string;documents:boolean;cluster:boolean}){const request=ClearRepositoryCaches.create();request.repositoryName=options.repository??null;request.includeDocuments=options.documents;request.cluster=options.cluster;return this.evaluate<boolean>(request);}

  private evaluator;
  constructor(config: RuntimeConfig) {
    const url = new URL(config.servicesUrl, window.location.origin).toString().replace(/\/$/, "");
    this.evaluator = remote.connect(url).evaluatorBuilder().setDefaultDomain("pocidade").build();
  }
  private async evaluate<R>(request: { EvalAndGetReasoned(evaluator: any): Promise<any> }): Promise<R> {
    const result = await request.EvalAndGetReasoned(this.evaluator);
    if (result.isUnsatisfied()) {
      const reason = result.whyUnsatisfied();
      throw ApiFailure.fromReason(reason);
    }
    return result.get() as R;
  }
  async selectionRules(options:{repository?:string;allScopes?:boolean;includeGlobal?:boolean;query?:string},offset=0){const r=ListSelectionRules.create();r.repositoryName=options.repository||null;r.allScopes=!!options.allScopes;r.includeGlobal=options.includeGlobal!==false;r.query=options.query||null;r.offset=offset;r.limit=50;const page=await this.evaluate<any>(r);return {items:Array.from(page.items??[]),hasMore:page.hasMore};}
  async operationSchedule(repository:string,kind:"sync"|"deletion",upstream?:boolean){const r=GetRepositoryOperationSchedule.create();r.repositoryName=repository;r.upstream=!!upstream;r.kind=kind==="sync"?RepositoryOperationKind.sync:RepositoryOperationKind.deletion;return this.evaluate<any>(r);}
  async saveOperationSchedule(schedule:any){const r=SaveRepositoryOperationSchedule.create();r.schedule=schedule;return this.evaluate<any>(r);}
  async keepOperation(key:string,keep:boolean){const r=KeepRepositoryOperation.create();r.key=key;r.keep=keep;return this.evaluate<any>(r);}
  async getRepositorySync(key:string){const r=GetRepositorySync.create();r.key=key;return this.evaluate<any>(r);}
  async planRepositoryDeletion(repository:string,options:{ruleId?:string;source?:string;upstream?:boolean;cleanupPolicyName?:string}){const r=PlanRepositoryDeletion.create();r.repositoryName=repository;r.upstream=!!options.upstream;r.cleanupPolicyName=options.cleanupPolicyName??null;r.selectionRuleId=options.ruleId??null;r.selectionSource=options.ruleId?null:options.source??null;return this.evaluate<any>(r);}
  async confirmRepositoryDeletion(key:string,revision:string){const r=ConfirmRepositoryDeletion.create();r.key=key;r.expectedPlanRevision=revision;return this.evaluate<any>(r);}
  async selectionRule(id:string){const r=GetSelectionRule.create();r.ruleId=id;return this.evaluate<any>(r);}
  async saveSelectionRule(draft:SelectionRuleDraft){const r=SaveSelectionRule.create();r.ruleId=draft.ruleId||null;r.repositoryName=draft.repositoryName||null;r.key=draft.key;r.name=draft.name||null;r.description=draft.description||null;r.expectedRevision=draft.expectedRevision;r.source=draft.source;return this.evaluate<any>(r);}
  async deleteSelectionRule(id:string,revision:bigint){const r=DeleteSelectionRule.create();r.ruleId=id;r.expectedRevision=revision;return this.evaluate<boolean>(r);}
  async validateSelectionRule(draft:SelectionRuleDraft){const r=ValidateSelectionRule.create();r.artifactFilter=!!draft.artifactFilter;r.accessCondition=!!draft.accessCondition;r.ruleId=draft.ruleId||null;r.repositoryName=draft.repositoryName||null;r.source=draft.source;return this.evaluate<any>(r);}
  async previewSelectionRule(repository:string,source:string,offset=0,expression?:any){const r=PreviewSelectionRule.create();r.repositoryName=repository;r.source=expression?null:source;r.expression=expression??null;r.offset=offset;r.limit=50;return this.evaluate<any>(r);}
  async planCleanup(repository:string,policyName:string){return this.planRepositoryDeletion(repository,{cleanupPolicyName:policyName});}
  async cleanupPolicies(offset=0){const r=ListCleanupPolicies.create();r.offset=offset;r.limit=100;const page=await this.evaluate<any>(r);return {items:Array.from(page.items??[]),hasMore:page.hasMore};}
  async saveCleanupPolicy(draft:CleanupDraft,create:boolean){const p=CleanupPolicy.create();p.name=draft.name;p.revision=draft.revision;p.targetRepositoryName=draft.targetRepositoryName;p.groupIdPattern=draft.groupIdPattern||null;p.artifactIdPattern=draft.artifactIdPattern||null;p.versionRange=draft.versionRange||null;p.minimumAgeDays=draft.minimumAgeDays;p.latestStrategy=(CleanupLatestStrategy as any)[draft.latestStrategy];p.protectReleaseMarkers=draft.protectReleaseMarkers;p.protectRelatedViews=draft.protectRelatedViews;p.relatedViewQuality=(ViewQuality as any)[draft.relatedViewQuality];for(const name of draft.selectedViewRepositories)p.selectedViewRepositories.add(name);for(const d of draft.additionalViewRoots){const root=CleanupViewRoot.create();root.label=d.label;root.baseRepositoryName=d.baseRepositoryName;root.quality=(ViewQuality as any)[d.quality];root.dependencies.push(...d.dependencies);for(const [key,value] of Object.entries(d.repositoryMappings))root.repositoryMappings.set(key,value);p.additionalViewRoots.push(root);}const r=SaveCleanupPolicy.create();r.policy=p;r.create=create;return this.evaluate<any>(r);}
  async deleteCleanupPolicy(name:string,revision:bigint){const r=DeleteCleanupPolicy.create();r.name=name;r.expectedRevision=revision;return this.evaluate<boolean>(r);}
  async previewCleanup(name:string){const r=PreviewCleanup.create();r.policyName=name;return this.evaluate<any>(r);}
  async cleanupPreview(key:string){const r=GetCleanupPreview.create();r.key=key;return this.evaluate<any>(r);}
  async cleanupHistory(policy?:string,offset=0){const r=ListCleanupPreviews.create();r.policyName=policy||null;r.offset=offset;r.limit=50;const page=await this.evaluate<any>(r);return {items:Array.from(page.items??[]),hasMore:page.hasMore};}
  async cleanupEntries(key:string,offset:number,decision?:string,query?:string,order="artifact",descending=false){const r=ListCleanupPreviewEntries.create();r.key=key;r.offset=offset;r.limit=50;r.decision=decision?(CleanupDecision as any)[decision]:null;r.query=query||null;r.orderBy=order;r.descending=descending;const page=await this.evaluate<any>(r);return {items:Array.from(page.items??[]),hasMore:page.hasMore};}
  async inspectRepositoryView(name:string,refresh:boolean){const r=InspectRepositoryView.create();r.name=name;r.refresh=refresh;return this.evaluate<any>(r);}
  async repositoryUsage(name:string){const r=GetRepositoryUsage.create();r.name=name;return this.evaluate<any>(r);}
  async completeViewDependencies(repository:string,prefix:string){const r=CompleteViewDependencies.create();r.repositoryName=repository;r.prefix=prefix;const result=await this.evaluate<any>(r);return Array.from(result.coordinates??[]) as string[];}
  async searchArtifacts(options: ArtifactSearchOptions, offset: number): Promise<Page<ArtifactSearchItem>> {
    const r = SearchArtifacts.create(); r.query = options.query; r.repositoryName = options.repository || null;
    r.groupId = options.groupId || null; r.artifactId = options.artifactId || null; r.version = options.version || null;r.selectionRuleId=options.selectionRuleId||null;
    r.mode = options.mode === "versionedArtifacts" ? ArtifactSearchMode.versionedArtifacts : ArtifactSearchMode.artifacts;
    r.pageOffset = offset; r.pageLimit = 25; r.orderBy=(ArtifactOrder as any)[options.orderBy || "groupId"];r.descending=!!options.descending;
    const result = await this.evaluate<any>(r);
    return {items:Array.from(result.rows ?? []).map((row:any):ArtifactSearchItem => {
      if (ArtifactGroup.isInstance(row)) return {kind:"group",value:{groupId:row.groupId,artifactId:row.artifactId,versions:Array.from(row.versions ?? [])}};
      if (ArtifactVersionInfo.isInstance(row)) return {kind:"version",value:{groupId:row.groupId,artifactId:row.artifactId,version:row.version,
        occurrences:Array.from(row.occurrences ?? []).map((o:any) => ({address:{groupId:o.address.groupId,artifactId:o.address.artifactId,repositoryName:o.address.repositoryName,version:o.address.version},state:o.state?.name() || "",releaseMarkers:Array.from(o.releaseMarkers ?? []) as string[]}))}};
      throw new Error("Unsupported artifact search row");
    }),hasMore:result.hasMore};
  }
  async artifactParts(address: ArtifactAddressItem, repository: string, offset: number, order?: string, descending?: boolean): Promise<Page<ArtifactPartItem>> {
    const r = ListArtifactParts.create(); const a = ArtifactAddress.create(); a.groupId = address.groupId; a.artifactId = address.artifactId; a.version = address.version; a.repositoryName = address.repositoryName; r.artifact = a;
    r.repositoryName = repository || null; r.pageOffset = offset; r.pageLimit = 25; r.orderBy=(PartOrder as any)[order || "natural"];r.descending=!!descending;
    const result = await this.evaluate<any>(r);
    return { items:Array.from(result.parts ?? []).map((p: any) => ({fileName:p.fileName,literal:p.literal,metadata:p.metadata,potential:p.potential,canPreview:p.canPreview,classifier:p.classifier,type:p.type,resolvedVersion:p.resolvedVersion,size:p.size,createdAt:p.createdAt,revision:p.revision,canDownload:p.canDownload,canDelete:p.canDelete,checksums:Array.from(p.checksums?.entries() ?? []) as [string,string][]})),hasMore:result.hasMore };
  }
  private partAddress(address: ArtifactAddressItem, part: ArtifactPartItem) {
    const a=ArtifactAddress.create(); a.groupId=address.groupId; a.artifactId=address.artifactId; a.version=address.version??null; a.repositoryName=address.repositoryName;
    const selector=ArtifactPartAddress.create(); selector.artifact=a; selector.fileName=part.literal?(part.fileName??null):null; selector.classifier=part.classifier; selector.type=part.type; selector.resolvedVersion=part.resolvedVersion; return selector;
  }
  async downloadArtifactPart(address: ArtifactAddressItem, repository: string, part: ArtifactPartItem) {
    const request=DownloadArtifactPart.create(); request.part=this.partAddress(address,part); request.repositoryName=repository || null;
    const resource=await this.evaluate<Resource>(request);
    if(!resource.resourceSource || !TransientSource.isInstance(resource.resourceSource)) throw new Error("Download did not return a resource payload");
    return {blob:hc.resources.hasBlob(resource.resourceSource as TransientSource),name:resource.name || "artifact-part"};
  }
  async deleteArtifactPart(address: ArtifactAddressItem, repository: string, part: ArtifactPartItem) {
    const request=DeleteArtifactPart.create(); request.part=this.partAddress(address,part); request.repositoryName=repository || null; request.expectedRevision=part.revision;
    await this.evaluate(request);
  }
  async artifactRepositories(groupId:string,artifactId:string,repository:string) {
    const r=GetArtifactOverview.create();r.groupId=groupId;r.artifactId=artifactId;r.repositoryName=repository || null;
    const result=await this.evaluate<any>(r);return Array.from(result.repositories ?? []) as string[];
  }
  async previewArtifactPart(address:ArtifactAddressItem,repository:string,part:ArtifactPartItem) {
    const r=PreviewArtifactPart.create();r.maxBytes=65536;r.part=this.partAddress(address,part);r.repositoryName=repository || null;
    return this.evaluate<{text:string;language:string;truncated:boolean}>(r);
  }
  async inspectArchive(address:ArtifactAddressItem,repository:string,part:ArtifactPartItem):Promise<ArchiveInventoryItem> {
    const r=InspectArtifactArchive.create();r.part=this.partAddress(address,part);r.repositoryName=repository || null;r.expectedRevision=part.revision;
    const result=await this.evaluate<any>(r);return {entries:Array.from(result.entries ?? []).map((e:any)=>({name:e.name,directory:e.directory,size:e.size,compressedSize:e.compressedSize,modifiedAt:e.modifiedAt,canPreview:e.canPreview})),truncated:result.truncated,ignoredEntries:result.ignoredEntries};
  }
  async previewArchiveEntry(address:ArtifactAddressItem,repository:string,part:ArtifactPartItem,entryName:string) {
    const r=PreviewArchiveEntry.create();r.part=this.partAddress(address,part);r.repositoryName=repository || null;r.expectedRevision=part.revision;r.entryName=entryName;r.maxBytes=65536;
    return this.evaluate<{text:string;language:string;truncated:boolean}>(r);
  }
  async downloadArchiveEntry(address:ArtifactAddressItem,repository:string,part:ArtifactPartItem,entryName:string) {
    const r=DownloadArchiveEntry.create();r.part=this.partAddress(address,part);r.repositoryName=repository || null;r.expectedRevision=part.revision;r.entryName=entryName;
    const resource=await this.evaluate<Resource>(r);
    if(!resource.resourceSource || !TransientSource.isInstance(resource.resourceSource))throw new Error("Entry download did not return a payload");
    return {blob:hc.resources.hasBlob(resource.resourceSource as TransientSource),name:resource.name || "archive-entry"};
  }
  async openResolutionScope(repository:string):Promise<ResolverFreshness>{const r=OpenResolutionScope.create();r.repositoryName=repository;r.limit=200;r.transitive=true;r.depth=0;r.startAtHead=true;const value=await this.evaluate<any>(r);return {token:value.token,expiresAt:new Date(value.expiresAt),openedAt:new Date(),repository};}
  async renewResolutionScope(repository:string,token:string){const r=RenewResolutionScope.create();r.repositoryName=repository;r.resolutionScope=token;const value=await this.evaluate<any>(r);return {token:value.token,expiresAt:new Date(value.expiresAt)};}
  async completeArtifactCoordinates(repository:string,prefix:string):Promise<CoordinateSuggestions>{const r=CompleteArtifactCoordinates.create();r.repositoryName=repository;r.prefix=prefix;const value=await this.evaluate<any>(r);return {suggestions:Array.from(value.suggestions??[]),commonPrefix:value.commonPrefix??'',unique:value.unique,hasMore:value.hasMore};}
  private resolutionRequest(options:ResolveOptions) {
    const r=ResolveArtifacts.create();r.repositoryName=options.repository;r.terminals.push(...options.terminals);
    r.mode=options.mode==="classpath"?ResolutionMode.classpath:ResolutionMode.transitive;r.scope=ResolutionScope[options.scope];
    r.resolutionScope=options.resolutionScope??null;r.respectExclusions=options.respectExclusions;r.includeParents=options.includeParents;r.includeImports=options.includeImports;
    return r;
  }
  async resolveArtifacts(options:ResolveOptions):Promise<ResolveResult> {return this.evaluate<ResolveResult>(this.resolutionRequest(options));}
  private operationStatus(value:any):ResolutionOperation {
    return {token:value.token,state:typeof value.state==='string'?value.state:value.state.name(),revision:value.revision,unchanged:value.unchanged,startedAt:value.startedAt,expiresAt:value.expiresAt,request:value.request,phases:Array.from(value.phases??[]),failure:value.failure};
  }
  async startResolutionOperation(options:ResolveOptions){const r=StartResolutionOperation.create();r.request=this.resolutionRequest(options);return this.operationStatus(await this.evaluate<any>(r));}
  async resolutionOperation(token:string,revision=0n){const r=GetResolutionOperation.create();r.token=token;r.knownRevision=revision;return this.operationStatus(await this.evaluate<any>(r));}
  async resolutionOperationResult(token:string){const r=GetResolutionOperationResult.create();r.token=token;return this.evaluate<ResolveResult>(r);}
  async releaseResolutionOperation(token:string){const r=ReleaseResolutionOperation.create();r.token=token;return this.evaluate<boolean>(r);}
  async cancelResolutionOperation(token:string){const r=CancelResolutionOperation.create();r.token=token;return this.operationStatus(await this.evaluate<any>(r));}
  async startRepositorySync(name:string,options?:{selectionRuleId?:string;selectionSource?:string;planOnly?:boolean}){const r=StartRepositorySync.create();r.repositoryName=name;r.selectionRuleId=options?.selectionRuleId??null;r.selectionSource=options?.selectionSource??null;r.planOnly=options?.planOnly??false;return this.evaluate<any>(r);}
  async repositorySyncPlan(key:string,offset=0,query="",detailsCoordinate?:string,warningsOnly=false){const r=GetRepositorySyncPlan.create();r.key=key;r.offset=offset;r.limit=50;r.query=query;r.detailsCoordinate=detailsCoordinate??null;r.warningsOnly=warningsOnly;return this.evaluate<any>(r);}
  async listRepositorySyncs(name?:string,offset=0){const r=ListRepositorySyncs.create();r.repositoryName=name??null;r.offset=offset;r.limit=50;const page=await this.evaluate<any>(r);return Array.from(page.jobs??[]);}
  async startRepositoryTakeover(name:string,upstreamWritesStopped:boolean){const r=StartRepositoryTakeover.create();r.repositoryName=name;r.upstreamWritesStopped=upstreamWritesStopped;return this.evaluate<any>(r);}
  async deleteRepositorySync(key:string,includeRetained=false){const r=DeleteRepositorySync.create();r.key=key;r.includeRetained=includeRetained;return this.evaluate<boolean>(r);}
  async cancelRepositorySync(key:string){const r=CancelRepositorySync.create();r.key=key;return this.evaluate<any>(r);}
  async pauseRepositorySync(key:string){const r=PauseRepositorySync.create();r.key=key;return this.evaluate<any>(r);}
  async resumeRepositorySync(key:string){const r=ResumeRepositorySync.create();r.key=key;return this.evaluate<any>(r);}
  async capabilities() { return this.evaluate<Capabilities>(GetPocidadeCapabilities.create()); }
  async list(offset: number, order?:string, descending?:boolean,query?:string) {
    const request = ListRepositories.create(); request.format = PackageFormat.maven; request.offset = offset; request.limit = 50;request.orderBy=(RepositoryOrder as any)[order || "name"];request.descending=!!descending;
    request.query=query||null;
    const page = await this.evaluate<any>(request);
    return { repositories: Array.from(page.repositories ?? []) as Repository[], hasMore: Boolean(page.hasMore) };
  }
  async get(name: string) { const r = GetRepository.create(); r.name = name; return this.evaluate<Repository>(r); }
  async save(repository: Repository, create: boolean,credentials?:{username:string;password:string}) {
    const r = create ? CreateRepository.create() : UpdateRepository.create(); r.repository = repository;
    if(credentials){if(!create)throw new Error("Initial credentials require creation");const initial=r as any;initial.username=credentials.username;initial.password=credentials.password;}
    try{return await this.evaluate<Repository>(r);}finally{if(create)(r as any).password=null;}
  }
  async remove(repository: Repository) {
    const r = DeleteRepository.create(); r.name = repository.name; r.expectedRevision = repository.revision;
    await this.evaluate(r);
  }
  async proxyAuthentication(name:string,administration=false) {const r=GetProxyAuthentication.create();r.name=name;r.administration=administration;return this.evaluate<ProxyAuthenticationInfo>(r);}
  async updateProxyAuthentication(name:string,revision:bigint,change:ProxyAuthenticationChange,administration=false) {const r=UpdateProxyAuthentication.create();r.name=name;r.administration=administration;r.expectedRevision=revision;r.username=change.username??null;r.password=change.password??null;r.remove=!!change.remove;try{return await this.evaluate<ProxyAuthenticationInfo>(r);}finally{r.password=null;}}
}

export type FailureKind = "session" | "permission" | "request";
export class ApiFailure extends Error {
  constructor(public readonly kind: FailureKind, public readonly details: string, public readonly reason?:any) { super(details); }
  static fromReason(reason: any): ApiFailure {
    const types=reasonNodes(reason).map(reasonType);
    const details=reasonDiagnosticText(reason);
    return new ApiFailure(classify(types.join(" ")), details,reason);
  }
}
function classify(text: string): FailureKind {
  if (/MissingSession|MissingCredentials|InvalidCredentials|SessionNotFound|SessionExpired|InvalidSession|Unauthorized|\b401\b/i.test(text)) return "session";
  if (/Forbidden|AccessDenied|AuthorizationFailure|\b403\b/i.test(text)) return "permission";
  if (/AuthenticationFailure|SecondFactorRequired|ApprovalRequired|ApprovalPending|BrowserContextRejected|BrowserContextExpired|BrowserContextRevoked/i.test(text)) return "session";
  return "request";
}
export function failureKind(error: unknown): FailureKind {
  return error instanceof ApiFailure ? error.kind : classify(error instanceof Error ? error.message : String(error));
}
export function failureMessage(error: unknown): string {
  if(failureKind(error)==="permission")return t("You do not have permission for this action. Your session remains active.");
  const detail = (error instanceof Error ? error.message : String(error)).split(/\r?\n/)[0].trim();
  if(error instanceof ApiFailure&&error.reason)return reasonMessage(error.reason);
  if (/PartRevisionConflict/.test(detail)) return t("This part changed. Reload it before trying again.");
  if (/RepositoryRevisionConflict/.test(detail)) return t("This configuration changed. Reload it before saving again.");
  if (/RepositoryInUse/.test(detail)) return t("This repository still contains content or is referenced by another repository.");
  if (/InvalidRepositoryRule/.test(detail)) return t("An access rule is invalid. Check its roles, actions and patterns.");
  if (/AlreadyExists/.test(detail)) return t("A repository with this name already exists.");
  if (/NotFound/.test(detail)) return t("The requested item could not be found.");
  if (/Failed to fetch|NetworkError|fetch failed/i.test(detail)) return t("The server could not be reached. Please try again.");
  const text=detail.replace(/^(?:[\w$]+\.)*[A-Z][\w$]*:\s*(?:Reason:\s*)?/, "").trim();
  return text||t("The request could not be completed.");
}

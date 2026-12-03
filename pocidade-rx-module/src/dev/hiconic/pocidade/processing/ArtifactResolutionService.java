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
package dev.hiconic.pocidade.processing;
import java.util.*;
import com.braintribe.devrock.mc.api.context.OperationContext;
import com.braintribe.devrock.mc.api.context.OperationControl;
import com.braintribe.devrock.mc.api.resolver.CompiledArtifactIdentificationAssocResolver;
import com.braintribe.devrock.mc.api.resolver.DependencyResolver;
import com.braintribe.model.artifact.compiled.CompiledArtifact;
import com.braintribe.model.artifact.compiled.CompiledArtifactIdentification;
import com.braintribe.model.artifact.declared.DeclaredArtifact;
import com.braintribe.devrock.mc.api.classpath.*;
import com.braintribe.devrock.mc.api.transitive.TransitiveResolutionContext;
import com.braintribe.devrock.mc.core.compiled.*;
import com.braintribe.devrock.mc.core.resolver.*;
import com.braintribe.devrock.mc.core.resolver.classpath.BasicClasspathDependencyResolver;
import com.braintribe.devrock.mc.core.resolver.transitive.BasicTransitiveDependencyResolver;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.InvalidArgument;
import com.braintribe.model.artifact.analysis.AnalysisArtifactResolution;
import com.braintribe.model.artifact.analysis.AnalysisArtifact;
import com.braintribe.model.artifact.compiled.CompiledDependencyIdentification;
import com.braintribe.model.generic.reflection.ConfigurableCloningContext;
import com.braintribe.model.processing.service.api.ServiceRequestContext;
import com.braintribe.model.processing.service.common.context.UserSessionAspect;
import com.braintribe.model.resource.Resource;
import dev.hiconic.pocidade.model.api.*;
/** Request-local resolver graph over browser-owned content and validated scope model caches. */
public final class ArtifactResolutionService {
 private final ArtifactBrowser browser;
 public ArtifactResolutionService(ArtifactBrowser browser){this.browser=browser;}
 public Maybe<ArtifactResolutionResult> resolve(ServiceRequestContext context,ResolveArtifacts request) {
  var user=context==null?null:context.findOrNull(UserSessionAspect.class);
  return resolve(request,user==null?Set.of():user.getEffectiveRoles());
 }
 public Maybe<ArtifactResolutionResult> resolve(ResolveArtifacts request,Set<String> roles) {return resolve(request,roles,backend->{});}
 Maybe<ArtifactResolutionResult> resolve(ResolveArtifacts request,Set<String> roles,java.util.function.Consumer<PocidadeArtifactDataResolver> observer) {
  return resolve(request,roles,observer,false);
 }
 Maybe<ArtifactResolutionResult> resolveForImport(ResolveArtifacts request,DependencyImportSpecification spec,Set<String> roles,java.util.function.Consumer<PocidadeArtifactDataResolver> observer,OperationControl control){return resolve(request,roles,observer,false,backend->backend.importSource(browser.importSource(request.getRepositoryName(),roles)),control,spec);}
 Maybe<ArtifactResolutionResult> resolveDefinitions(ResolveArtifacts request,Set<String> roles,java.util.function.Consumer<PocidadeArtifactDataResolver> observer){return resolve(request,roles,observer,true);}
 Maybe<ArtifactResolutionResult> resolveDefinitions(ResolveArtifacts request,Set<String> roles,java.util.function.Consumer<PocidadeArtifactDataResolver> observer,java.util.function.Consumer<PocidadeArtifactDataResolver> initialize){return resolve(request,roles,observer,true,initialize);}
 private Maybe<ArtifactResolutionResult> resolve(ResolveArtifacts request,Set<String> roles,java.util.function.Consumer<PocidadeArtifactDataResolver> observer,boolean definition) {return resolve(request,roles,observer,definition,backend->{});}
 public Maybe<ArtifactResolutionResult> resolve(ResolveArtifacts request,Set<String> roles,OperationControl control) {
  return resolve(request,roles,backend->{},false,backend->{},control);
 }
 private Maybe<ArtifactResolutionResult> resolve(ResolveArtifacts request,Set<String> roles,java.util.function.Consumer<PocidadeArtifactDataResolver> observer,boolean definition,java.util.function.Consumer<PocidadeArtifactDataResolver> initialize) {
  return resolve(request,roles,observer,definition,initialize,null);
 }
 private Maybe<ArtifactResolutionResult> resolve(ResolveArtifacts request,Set<String> roles,java.util.function.Consumer<PocidadeArtifactDataResolver> observer,boolean definition,java.util.function.Consumer<PocidadeArtifactDataResolver> initialize,OperationControl control) {
  return resolve(request,roles,observer,definition,initialize,control,null);
 }
 Maybe<ArtifactResolutionResult> resolveForPreparation(ResolveArtifacts request,Set<String> roles,java.util.function.Consumer<PocidadeArtifactDataResolver> observer){
  return resolve(request,roles,observer,false,backend->{},null,null,false);
 }
 private Maybe<ArtifactResolutionResult> resolve(ResolveArtifacts request,Set<String> roles,java.util.function.Consumer<PocidadeArtifactDataResolver> observer,boolean definition,java.util.function.Consumer<PocidadeArtifactDataResolver> initialize,OperationControl control,DependencyImportSpecification importSpec) {
  return resolve(request,roles,observer,definition,initialize,control,importSpec,true);
 }
 private Maybe<ArtifactResolutionResult> resolve(ResolveArtifacts request,Set<String> roles,java.util.function.Consumer<PocidadeArtifactDataResolver> observer,boolean definition,java.util.function.Consumer<PocidadeArtifactDataResolver> initialize,OperationControl control,DependencyImportSpecification importSpec,boolean fullResult) {
  if(control!=null)control.phase("prepare");
  var operation=OperationContext.create().derive(a->a.set(OperationControl.Attribute.class,control));
  if(request.getRepositoryName()==null || request.getRepositoryName().isBlank() || request.getTerminals()==null || request.getTerminals().isEmpty()
   || request.getTerminals().size()>100 || request.getMode()==null || request.getScope()==null)
   return Reasons.build(InvalidArgument.T).text("A Maven repository, 1–100 terminals, mode and scope are required").toMaybe();
  List<CompiledDependencyIdentification> terminals=new ArrayList<>();
  try {for(String text:request.getTerminals()){
   if(text==null || text.length()>2048 || !text.matches("[^\\s:/#]+:[^\\s:/#]+#[^\\s/#]+"))throw new IllegalArgumentException();
   terminals.add(CompiledDependencyIdentification.parse(text));
  }}catch(Exception e){return Reasons.build(InvalidArgument.T).text("Terminals must use groupId:artifactId#version or #versionRange").toMaybe();}
  try(var resolutionTrace=ResolutionTrace.phase("resolve",request.getRepositoryName(),"")) {
   String scopeToken=request.getResolutionScope();browser.validateResolutionRepository(request.getRepositoryName());if(!definition && scopeToken==null){var open=OpenResolutionScope.T.create();open.setRepositoryName(request.getRepositoryName());scopeToken=browser.freshness().open(open,roles).getToken();}else if(!definition)browser.freshness().validateScope(request.getResolutionScope(),request.getRepositoryName(),roles);long start=System.nanoTime();
   var wiring=compilation(request.getRepositoryName(),scopeToken,roles,definition,initialize,control);
   var backend=wiring.backend();var dependencies=wiring.dependencies();var compiled=wiring.compiled();var redirect=wiring.redirect();
   var transitive=new BasicTransitiveDependencyResolver();transitive.setDirectArtifactResolver(compiled);transitive.setRedirectAwareArtifactResolver(redirect);
   transitive.setDependencyResolver(dependencies);transitive.setArtifactDataResolver(backend);transitive.setThreadPoolSize(4);transitive.postConstruct();
   if(control!=null)control.phase("walk");
   AnalysisArtifactResolution graph;
   try(var walkTrace=ResolutionTrace.phase("walk",request.getRepositoryName(),"")) {
    if(importSpec!=null)graph=transitive.resolve(DependencyImportWalk.context(importSpec),terminals,operation);
    else if(request.getMode()==ResolutionMode.classpath){
     var cp=new BasicClasspathDependencyResolver();cp.setTransitiveDependencyResolver(transitive);
     graph=cp.resolve(ClasspathResolutionContext.build().scope(ClasspathResolutionScope.valueOf(request.getScope().name()))
      .enrichJar(false).enrichJavadoc(false).enrichSources(false).lenient(true).done(),terminals,operation);
    }else graph=transitive.resolve(TransitiveResolutionContext.build().lenient(true).respectExclusions(request.getRespectExclusions())
     .includeParentDependencies(request.getIncludeParents()).includeImportDependencies(request.getIncludeImports()).done(),terminals,operation);
   }finally{
    transitive.preDestroy();
    if(control!=null){boolean interrupted=false;while(true)try{if(transitive.awaitTermination(1,java.util.concurrent.TimeUnit.SECONDS))break;}catch(InterruptedException e){interrupted=true;control.cancel();}
     if(interrupted)Thread.currentThread().interrupt();control.check();}
   }
   if(control!=null)control.phase("result");
   observer.accept(backend);
   // POM origins can contain Resources. Do not transfer storage locators or stream providers.
   if(fullResult)try(var cloneTrace=ResolutionTrace.phase("graph.clone",request.getRepositoryName(),"")){
   graph=graph.clone(ConfigurableCloningContext.build().withCanTransferPropertyTest((type,property,origin,clone,ai)->!(property.get(origin) instanceof Resource) && !(origin instanceof AnalysisArtifact && property.getName().equals("parts"))).done());
   }
   var result=ArtifactResolutionResult.T.create();result.setRepositoryName(request.getRepositoryName());result.setResolution(graph);if(fullResult)result.setInspections(LicenseObservations.inspect(graph));
   var settings=ResolveArtifacts.T.create();settings.setRepositoryName(request.getRepositoryName());settings.setTerminals(new ArrayList<>(request.getTerminals()));
   settings.setResolutionScope(scopeToken);settings.setMode(request.getMode());settings.setScope(request.getScope());settings.setRespectExclusions(request.getRespectExclusions());
   settings.setIncludeParents(request.getIncludeParents());settings.setIncludeImports(request.getIncludeImports());result.setRequest(settings);
   if(control!=null)control.check();
   result.setElapsedMillis((System.nanoTime()-start)/1_000_000);return Maybe.complete(result);
  }catch(UnsatisfiedMaybeTunneling e){return e.getMaybe();}
 }

 private record Compilation(PocidadeArtifactDataResolver backend,CachingDependencyResolver dependencies,CachingCompiledArtifactResolver compiled,RedirectAwareCompilingArtifactResolver redirect) {}
 private Compilation compilation(String repository,String scopeToken,Set<String> roles,boolean definition,java.util.function.Consumer<PocidadeArtifactDataResolver> initialize,OperationControl control){
   var backend=new PocidadeArtifactDataResolver(browser,repository,roles,scopeToken,definition);initialize.accept(backend);
   if(control!=null){control.check();backend.observeFiles((path,count)->control.activity(path));}
   var models=browser.resolutionModels();
   // A scope is validated above, including caller roles, policy and view fingerprints.
   // Journal changes (publish/delete/metadata invalidation) also split its model generation.
   long generation=definition?0:browser.freshness().watermark();
   if(!definition && scopeToken!=null)backend.reuseSelections(browser.freshness().modelBinding(scopeToken,repository,roles),generation);
   String cacheScope=definition||scopeToken==null?scopeToken:browser.freshness().modelScope(scopeToken,repository);
   var directDependencies=new BasicDependencyResolver(backend);
   DependencyResolver scopedDependencies=new DependencyResolver(){
    public Maybe<CompiledArtifactIdentification> resolveDependency(CompiledDependencyIdentification id){return resolveDependency(id,OperationContext.create());}
    public Maybe<CompiledArtifactIdentification> resolveDependency(CompiledDependencyIdentification id,OperationContext operation){
     return definition||scopeToken==null||backend.statelessSource()?directDependencies.resolveDependency(id,operation):models.dependency(cacheScope,generation,id,backend,()->directDependencies.resolveDependency(id,operation));
    }
   };
   var dependencies=new CachingDependencyResolver(scopedDependencies);
   CompiledArtifactIdentificationAssocResolver<DeclaredArtifact> declared=id->backend.declared(id,models);
   var declaredCache=new CachingCompiledArtifactAssocResolver<DeclaredArtifact>();declaredCache.setDelegate(declared);declaredCache.postConstruct();
   var compiler=new ArtifactCompiler();compiler.setDeclaredArtifactResolver(declaredCache);compiler.setDependencyResolver(dependencies);
   var compiled=new CachingCompiledArtifactResolver();
   compiled.setDelegate(new CompiledArtifactIdentificationAssocResolver<CompiledArtifact>(){
    public Maybe<CompiledArtifact> resolve(CompiledArtifactIdentification id){return resolve(id,OperationContext.create());}
    public Maybe<CompiledArtifact> resolve(CompiledArtifactIdentification id,OperationContext operation){
     var result=definition||scopeToken==null||backend.statelessSource()?compiler.resolve(id,operation):models.compiled(cacheScope,generation,id,backend,()->compiler.resolve(id,operation));
     backend.recordWalkCompilation(id,result,operation);return result;
    }
   });compiled.postConstruct();
   var redirect=new RedirectAwareCompilingArtifactResolver();redirect.setDelegate(compiled);compiler.setCompiledArtifactResolver(redirect);
  return new Compilation(backend,dependencies,compiled,redirect);
 }

 Maybe<CompiledArtifact> compile(String repository,String group,String artifact,String version,String token,Set<String> roles){
  return compile(repository,group,artifact,version,token,roles,b->{});
 }
 Maybe<CompiledArtifact> compile(String repository,String group,String artifact,String version,String token,Set<String> roles,java.util.function.Consumer<PocidadeArtifactDataResolver> observer){
  try {
   browser.validateResolutionRepository(repository);
   // Descriptor reads inherit the caller freshness policy. An unscoped browse must not open a fresh transitive scope.
   if(token!=null)browser.freshness().validateScope(token,repository,roles);
   var wiring=compilation(repository,token,roles,false,observer,null);
   return wiring.compiled().resolve(CompiledArtifactIdentification.parse(group+":"+artifact+"#"+version),OperationContext.create());
  }catch(UnsatisfiedMaybeTunneling e){return e.getMaybe();}
 }
}

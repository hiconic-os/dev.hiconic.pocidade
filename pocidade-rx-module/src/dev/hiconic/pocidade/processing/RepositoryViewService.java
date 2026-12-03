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

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.Lock;
import java.util.function.Supplier;
import com.braintribe.codec.marshaller.yaml.YamlMarshaller;
import com.braintribe.devrock.mc.core.view.BasicRepositoryViewResolver;
import com.braintribe.devrock.model.repository.RepositoryConfiguration;
import com.braintribe.devrock.model.repository.filters.LockArtifactFilter;
import com.braintribe.devrock.model.repositoryview.RepositoryView;
import com.braintribe.gm.model.reason.*;
import com.braintribe.model.artifact.analysis.AnalysisArtifact;
import com.braintribe.model.artifact.analysis.AnalysisArtifactResolution;
import com.braintribe.model.artifact.compiled.CompiledDependencyIdentification;
import com.braintribe.model.artifact.essential.VersionedArtifactIdentification;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.resource.Resource;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.reason.InvalidRepositoryView;

/** Resolves definitions separately from the repository overlay. Never grants content privileges.
 * Compiled results are cached by input hash. Definitions and their fresh dependency analysis remain authoritative. */
public final class RepositoryViewService {
 private record Cached(String configuration,long until,long completed,CompiledRepositoryView value) {}
 private record Evaluation(List<ViewConstraint> constraints,List<ViewReference> references,List<String> artifacts,String fingerprint) {}
 private final ArtifactBrowser browser;
 private final Supplier<PersistenceGmSession> sessions;
 private final Lock mutation;
 private final RepositoryViewCompilationCache persistent;
 private final Object[] locks=new Object[64];
 {Arrays.setAll(locks,index->new Object());}
 private final Map<String,Cached> cached=new ConcurrentHashMap<>();
 private final Map<String,CompiledRepositoryView> compilations=new ConcurrentHashMap<>();
 private record Inputs(Map<String,InventoryPart> definitions,Map<String,InventoryPart> descriptors,String hash) {}
 RepositoryViewService(ArtifactBrowser browser,Supplier<PersistenceGmSession> sessions,Lock mutation){this.browser=browser;this.sessions=sessions;this.mutation=mutation;this.persistent=new RepositoryViewCompilationCache(sessions,mutation);}
 static String key(String name,Set<String> roles,boolean unrestricted){return name+":"+hash(unrestricted+":"+new TreeSet<>(roles));}
 static void invalid(String repository,String dependency,String text){var reason=InvalidRepositoryView.T.create();reason.setRepositoryName(repository);reason.setDependency(dependency);reason.setText(text+(dependency==null?"":" ("+dependency+")"));throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}
 private Repository repository(String name){return sessions.get().query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq(name).done()).first();}
 Map<String,CompiledRepositoryView> ensure(String name,Set<String> roles,boolean force){
  var results=new LinkedHashMap<String,CompiledRepositoryView>();
  if(RepositoryNamePatterns.wildcard(name)){var matches=RepositoryNamePatterns.scope(name);for(Repository root:sessions.get().query().entities(EntityQueryBuilder.from(Repository.T).done()).<Repository>list())if(root.getFormat()==PackageFormat.maven&&matches.test(root.getName()))ensure(root,roles,force,new LinkedHashSet<>(),results);}
  else if(name!=null&&!name.isBlank()){Repository root=repository(name);if(root!=null)ensure(root,roles,force,new LinkedHashSet<>(),results);}
  return Map.copyOf(results);
 }
 /** Existing scopes retain their own results; newly compiled differing generations invalidate them. */
 boolean compatible(Map<String,CompiledRepositoryView> results,Set<String> roles){
  for(var entry:results.entrySet()){var latest=cached.get(key(entry.getKey(),roles,browser.unrestricted()));if(latest!=null&&!latest.value.getFingerprint().equals(entry.getValue().getFingerprint()))return false;}return true;
 }
 private void ensure(Repository repository,Set<String> roles,boolean force,Set<String> path,Map<String,CompiledRepositoryView> results){
  if(!path.add(repository.getName())){var reason=dev.hiconic.pocidade.model.reason.RepositoryCycle.T.create();reason.setRepositoryName(path.iterator().next());reason.setMemberName(repository.getName());reason.setText("Repository cycle: "+String.join(" -> ",path)+" -> "+repository.getName());throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}
  if(RepositoryNatures.view(repository)!=null){ensure(RepositoryNatures.view(repository).getBase(),roles,force,path,results);results.put(repository.getName(),refresh(repository,roles,force));}
  else if(RepositoryNatures.get(repository) instanceof CompositeNature composite)for(var delegate:composite.getDelegates())ensure(delegate.getRepository(),roles,force,path,results);
  path.remove(repository.getName());
 }
 private CompiledRepositoryView refresh(Repository view,Set<String> roles,boolean force){
  String key=key(view.getName(),roles,browser.unrestricted());long requested=System.nanoTime();
  synchronized(locks[Math.floorMod(key.hashCode(),locks.length)]){
   var scope=new ArtifactBrowser.Scope(sessions.get(),RepositoryNatures.view(view).getBase().getName(),roles,browser.unrestricted(),true);
   String configuration=hash(MetadataFingerprint.of("$view",scope,List.of(),List.of())+view.getId()+":"+view.getRevision()+RepositoryNatures.view(view).getViewDependencies()+new TreeMap<>(RepositoryNatures.view(view).getRepositoryMappings())+RepositoryNatures.view(view).getQuality()+RepositoryNatures.view(view).getDevelopmentMode());
   Cached previous=cached.get(key);if(previous!=null&&previous.configuration.equals(configuration)&&((!force&&previous.until>System.currentTimeMillis())||(force&&previous.completed>=requested)))return previous.value;
   cached.remove(key);var value=evaluate(view,roles,scope,true);
   mutation.lock();try{
    var current=repository(view.getName());
    if(current==null||current.getRevision()!=view.getRevision())invalid(view.getName(),null,"View configuration changed during resolution; retry");
    var currentBase=new ArtifactBrowser.Scope(sessions.get(),RepositoryNatures.view(current).getBase().getName(),roles,browser.unrestricted(),true);
    if(!MetadataFingerprint.of("$base",scope,List.of(),List.of()).equals(MetadataFingerprint.of("$base",currentBase,List.of(),List.of())))invalid(view.getName(),null,"Base repository configuration changed during resolution; retry");
    // No session create/commit: the compiled graph is a transient, immutable-by-ownership value.
    long seconds=Objects.requireNonNullElse(RepositoryNatures.view(view).getRefreshSeconds(),60L);
    if(cached.size()>=1024){long now=System.currentTimeMillis();cached.entrySet().removeIf(e->e.getValue().until<=now);if(cached.size()>=1024)cached.keySet().stream().findFirst().ifPresent(cached::remove);}
    cached.put(key,new Cached(configuration,System.currentTimeMillis()+seconds*1000,System.nanoTime(),value));return value;
   }finally{mutation.unlock();}
  }
 }
 /** Validate an unsaved configuration using exactly the same definition path as a saved repository. */
 void validate(Repository view,Set<String> roles){
  var base=repository(RepositoryNatures.view(view).getBase().getName());if(base==null)invalid(view.getName(),null,"Base repository does not exist");
  evaluate(view,roles,new ArtifactBrowser.Scope(sessions.get(),base.getName(),roles,browser.unrestricted(),true),false);
 }
 private CompiledRepositoryView evaluate(Repository view,Set<String> roles,ArtifactBrowser.Scope base,boolean cache){return evaluate(view,roles,base,cache,backend->{});}
 private CompiledRepositoryView evaluate(Repository view,Set<String> roles,ArtifactBrowser.Scope base,boolean cache,java.util.function.Consumer<PocidadeArtifactDataResolver> observer){
  try{
   var request=ResolveArtifacts.T.create();request.setRepositoryName(RepositoryNatures.view(view).getBase().getName());request.setTerminals(new ArrayList<>(RepositoryNatures.view(view).getViewDependencies()));request.setMode(ResolutionMode.transitive);request.setIncludeParents(true);request.setIncludeImports(true);
   PocidadeArtifactDataResolver[] backend={null};var resolved=new ArtifactResolutionService(browser).resolveDefinitions(request,roles,value->backend[0]=value,observer);
   if(resolved.isUnsatisfied())throw new ReasonException(resolved.whyUnsatisfied());var graph=resolved.get().getResolution();if(graph.hasFailed())throw new ReasonException(graph.getFailure());
   var inputs=inputs(view,roles,base,graph,backend[0].descriptorStamps());
   // Fresh analysis, stable compiler inputs: skip YAML decoding and composition completely.
   var existing=cache?compilations.get(inputs.hash):null;if(existing!=null)return existing;
   var value=cache?persistent.load(inputs.hash,view.getName()):null;
   if(value==null){value=value(view.getName(),compile(view,roles,base,graph,inputs));if(cache)persistent.store(inputs.hash,value);}
   if(!cache)return value;
   if(compilations.size()>=1024)compilations.keySet().stream().findFirst().ifPresent(compilations::remove);
   compilations.put(inputs.hash,value);return value;
  }catch(UnsatisfiedMaybeTunneling e){throw e;}catch(Exception e){throw failure(view,e);}
 }
 private static RepositoryInventory inventory(InventoryPart file){var result=RepositoryInventory.T.create();result.setFile(file);return result;}
 private Inputs inputs(Repository view,Set<String> roles,ArtifactBrowser.Scope base,AnalysisArtifactResolution graph,Map<String,InventoryPart> stamps){
  if(graph==null||graph.hasFailed())invalid(view.getName(),null,"A successful definition analysis is required");
  var definitions=new TreeMap<String,InventoryPart>();var descriptors=new TreeMap<String,InventoryPart>(stamps);var signatures=new TreeMap<String,String>();
  for(var solution:graph.getSolutions()){
   String id=solution.asString(),prefix=solution.getGroupId().replace('.','/')+"/"+solution.getArtifactId()+"/"+solution.getVersion()+"/"+solution.getArtifactId()+"-"+solution.getVersion();
   var inspect=ListRepositoryPath.T.create();inspect.setRepositoryName(RepositoryNatures.view(view).getBase().getName());inspect.setPath(prefix+"-repositoryview.yaml");inspect.setFetch(true);inspect.setFile(true);inspect.setVerifyChecksum(true);
   try{var found=((RepositoryInventory)browser.browseDefinition(inspect,roles)).getFile();definitions.put(id,found);signatures.put("view:"+id,found.getPart().getArtifact().getRepositoryName()+":"+found.getRevision());}
   catch(UnsatisfiedMaybeTunneling missing){if(!missing.getMaybe().isUnsatisfiedBy(com.braintribe.gm.model.reason.essential.NotFound.T))throw missing;signatures.put("view:"+id,"absent");}
   if(!descriptors.containsKey(prefix+".pom")){inspect.setPath(prefix+".pom");descriptors.put(inspect.getPath(),((RepositoryInventory)browser.browseDefinition(inspect,roles)).getFile());}
  }
  descriptors.forEach((path,file)->{if(path.endsWith(".pom"))signatures.put("pom:"+path,file.getPart().getArtifact().getRepositoryName()+":"+file.getRevision());});
  var nature=RepositoryNatures.view(view);
  String key=hash(RepositoryViewCompilationCache.FORMAT+":"+view.getName()+":"+view.getId()+":"+view.getRevision()+":"+MetadataFingerprint.of("$compiler-base",base,List.of(),List.of())+":"+new TreeMap<>(nature.getRepositoryMappings())+":"+nature.getQuality()+":"+nature.getDevelopmentMode()+":"+graph.getTerminals().stream().map(t->t.asString()).sorted().toList()+":"+signatures);
  return new Inputs(definitions,descriptors,key);
 }
 private Evaluation compile(Repository view,Set<String> roles,ArtifactBrowser.Scope base,AnalysisArtifactResolution graph,Inputs inputs){
  try{
   if(graph==null||graph.hasFailed())invalid(view.getName(),null,"A successful definition analysis is required");
   var requested=graph.getTerminals().stream().map(t->t.asString()).sorted().toList();
   if(!requested.equals(RepositoryNatures.view(view).getViewDependencies().stream().map(text->CompiledDependencyIdentification.parse(text).asString()).sorted().toList()))invalid(view.getName(),null,"Analysis terminals do not match the repository view dependencies");
   var definitions=new LinkedHashMap<RepositoryView,AnalysisArtifact>();var byId=new HashMap<String,RepositoryView>();var references=new ArrayList<ViewReference>();var signatures=new TreeSet<String>();
   for(var solution:graph.getSolutions()){
    String id=solution.asString(),prefix=solution.getGroupId().replace('.','/')+"/"+solution.getArtifactId()+"/"+solution.getVersion()+"/"+solution.getArtifactId()+"-"+solution.getVersion();
    RepositoryInventory inventory=inputs.definitions.get(id)==null?null:inventory(inputs.definitions.get(id));if(inventory==null)continue;
    var download=DownloadRepositoryFile.T.create();download.setRepositoryName(RepositoryNatures.view(view).getBase().getName());download.setPath(inventory.getFile().getPath());download.setExpectedRevision(inventory.getFile().getRevision());download.setFile(true);
    byte[] bytes;try(var stream=((Resource)browser.browseDefinition(download,roles)).openStream()){bytes=stream.readNBytes(16777217);if(bytes.length>16777216)throw new IllegalArgumentException("View definition exceeds 16 MiB");}
    Object data=new YamlMarshaller().unmarshall(new ByteArrayInputStream(bytes));if(!(data instanceof RepositoryView))invalid(view.getName(),id,"Part is not a RepositoryView");
    RepositoryView definition=(RepositoryView)data;definitions.put(definition,solution);byId.put(id,definition);signatures.add(id+":"+hash(new String(bytes,StandardCharsets.UTF_8)));
    var definitionReference=reference(inventory.getFile().getPart().getArtifact().getRepositoryName(),solution.getGroupId(),solution.getArtifactId(),solution.getVersion(),"definition",id);definitionReference.setQuality(definition.getRelease()!=null?ViewQuality.release:ViewQuality.development);references.add(definitionReference);
   }
   for(var terminal:graph.getTerminals()){
    var dependency=(com.braintribe.model.artifact.analysis.AnalysisDependency)terminal;
    if(dependency.getSolution()==null||!byId.containsKey(dependency.getSolution().asString()))invalid(view.getName(),terminal.asString(),"A terminal must be a view artifact with repositoryview.yaml");
    if(RepositoryNatures.view(view).getQuality()==ViewQuality.release && !(com.braintribe.model.version.VersionExpression.parse(dependency.getVersion()) instanceof com.braintribe.model.version.Version))invalid(view.getName(),terminal.asString(),"Release view roots require exact versions");
   }
   for(var entry:definitions.entrySet()){
    RepositoryView definition=entry.getKey();AnalysisArtifact solution=entry.getValue();boolean release=definition.getRelease()!=null;
    if(RepositoryNatures.view(view).getQuality()==ViewQuality.release&&!release)invalid(view.getName(),solution.asString(),"Expected a release view");
    if(RepositoryNatures.view(view).getQuality()==ViewQuality.development&&release && graph.getTerminals().stream().anyMatch(t->t instanceof com.braintribe.model.artifact.analysis.AnalysisDependency d&&d.getSolution()==solution))invalid(view.getName(),solution.asString(),"Expected a development view root");
    // Preserve source-view quality and identity instead of losing attribution in the merged filter.
    // All base copies are conservatively protected; later cleanup may narrow by the actual binding.
    for(String coordinate:locks(definition,new HashSet<>())){var id=VersionedArtifactIdentification.parse(coordinate);for(var owner:base.owners.values()){var ref=reference(owner.getName(),id.getGroupId(),id.getArtifactId(),id.getVersion(),"lock",solution.asString());ref.setQuality(release?ViewQuality.release:ViewQuality.development);references.add(ref);}}
    for(var dependency:solution.getDependencies()){
     // mc includes parent/import edges in this list when requested; they are descriptor relationships, not view inheritance.
     if("parent".equals(dependency.getScope())||"import".equals(dependency.getScope()))continue;
     var child=dependency.getSolution()==null?null:byId.get(dependency.getSolution().asString());
     if(child==null)invalid(view.getName(),dependency.asString(),"View "+solution.asString()+" requires its dependency to resolve to a view artifact");
     var childSolution=dependency.getSolution();var owner=references.stream().filter(r->"definition".equals(r.getKind())&&r.getVia().equals(childSolution.asString())).map(ViewReference::getOwnerRepository).findFirst().orElseThrow();var ref=reference(owner,childSolution.getGroupId(),childSolution.getArtifactId(),childSolution.getVersion(),"viewDependency",solution.asString());ref.setQuality(release?ViewQuality.release:ViewQuality.development);ref.setRequestedVersion(dependency.getVersion());references.add(ref);
     if(release&&(!(com.braintribe.model.version.VersionExpression.parse(dependency.getVersion()) instanceof com.braintribe.model.version.Version)||child.getRelease()==null))invalid(view.getName(),dependency.asString(),"Release views may depend only on exact release views");
    }
   }
   for(var stamp:inputs.descriptors.entrySet())if(stamp.getKey().endsWith(".pom")){
    var parsed=MavenPath.parse(stamp.getKey());references.add(reference(stamp.getValue().getPart().getArtifact().getRepositoryName(),parsed.group(),parsed.artifact(),parsed.version(),"descriptor",stamp.getKey()));signatures.add(stamp.getKey()+":"+stamp.getValue().getRevision());
   }
   // This is the same composition implementation used by mc's client-side view resolver.
   var ordered=new LinkedHashMap<RepositoryView,AnalysisArtifact>();definitions.entrySet().stream().sorted(Comparator.comparing(e->e.getValue().asString())).forEach(e->ordered.put(e.getKey(),e.getValue()));
   RepositoryConfiguration composed=BasicRepositoryViewResolver.composeRepositoryViews(ordered,Boolean.TRUE.equals(RepositoryNatures.view(view).getDevelopmentMode()),null,List.of());
   var constraints=new ArrayList<ViewConstraint>();Set<String> nodes=new HashSet<>();base.paths.values().stream().flatMap(List::stream).flatMap(p->p.repositories().stream()).forEach(r->nodes.add(r.getName()));
   for(var repository:composed.getRepositories()){
    String target=RepositoryNatures.view(view).getRepositoryMappings().getOrDefault(repository.getName(),repository.getName());if(!nodes.contains(target))invalid(view.getName(),repository.getName(),"Map view repository '"+repository.getName()+"' onto a node of the base repository graph");
    var filter=repository.getArtifactFilter();if(filter==null)filter=com.braintribe.devrock.model.repository.filters.AllMatchingArtifactFilter.T.create();String serialized=yaml(filter);var constraint=ViewConstraint.T.create();constraint.setTargetRepository(target);var own=ResolvedViewFilter.T.create();own.setDefinition(filter);constraint.setFilter(own);constraints.add(constraint);signatures.add(target+":"+serialized);

   }
   if(constraints.isEmpty())invalid(view.getName(),null,"View defines no repository filters");
   String fingerprint=hash("repository-view-projection-v2"+signatures.toString()+RepositoryNatures.view(view).getQuality()+RepositoryNatures.view(view).getDevelopmentMode()+MetadataFingerprint.of("$base",base,List.of(),List.of()));constraints.forEach(c->c.getFilter().setGeneration(fingerprint));
   return new Evaluation(constraints,references,new ArrayList<>(new TreeSet<>(byId.keySet())),fingerprint);
  }catch(UnsatisfiedMaybeTunneling e){throw e;}catch(Exception e){var reason=InvalidRepositoryView.T.create();reason.setRepositoryName(view.getName());reason.setText("Cannot resolve repository view");reason.getReasons().add(FailureReasons.from(e));throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}
 }
 private static UnsatisfiedMaybeTunneling failure(Repository view,Exception e){var reason=InvalidRepositoryView.T.create();reason.setRepositoryName(view.getName());reason.setText("Cannot resolve repository view");reason.getReasons().add(FailureReasons.from(e));return new UnsatisfiedMaybeTunneling(reason.asMaybe());}
 private static CompiledRepositoryView value(String name,Evaluation evaluation){var result=CompiledRepositoryView.T.create();result.setRepositoryName(name);result.setFingerprint(evaluation.fingerprint);result.setEvaluatedAt(new Date());result.setConstraints(evaluation.constraints);result.setReferences(evaluation.references);result.setViewArtifacts(evaluation.artifacts);return result;}
 /** Supplied analyses are compiled for the caller only, never promoted into the active cache. */
 public CompiledRepositoryView compile(CompileRepositoryView request,Set<String> roles){var view=repository(request.getName());if(view==null||RepositoryNatures.view(view)==null)throw new IllegalArgumentException("A view repository is required");var base=new ArtifactBrowser.Scope(sessions.get(),RepositoryNatures.view(view).getBase().getName(),roles,browser.unrestricted(),true);return value(view.getName(),compile(view,roles,base,request.getResolution(),inputs(view,roles,base,request.getResolution(),Map.of())));}
 CompiledRepositoryView selection(String label,Repository base,List<String> dependencies,Map<String,String> mappings,ViewQuality quality,Set<String> roles){return selection(label,base,dependencies,mappings,quality,roles,(path,count)->{});}
 CompiledRepositoryView selection(String label,Repository base,List<String> dependencies,Map<String,String> mappings,ViewQuality quality,Set<String> roles,java.util.function.BiConsumer<String,Integer> progress){
  var config=Repository.T.create();config.setName(label);config.setFormat(PackageFormat.maven);var nature=ViewNature.T.create();nature.setBase(base);nature.setViewDependencies(new ArrayList<>(dependencies));nature.setRepositoryMappings(new HashMap<>(mappings));nature.setQuality(quality);nature.setDevelopmentMode(false);config.setNature(nature);
  return evaluate(config,roles,new ArtifactBrowser.Scope(sessions.get(),base.getName(),roles,browser.unrestricted(),true),false,backend->backend.observeFiles(progress));
 }
 private static String yaml(Object value){var out=new ByteArrayOutputStream();new YamlMarshaller().marshall(out,value);return out.toString(StandardCharsets.UTF_8);}
 private static Set<String> locks(Object filter,Set<GenericEntity> seen){
  var result=new TreeSet<String>();if(!(filter instanceof GenericEntity entity)||!seen.add(entity))return result;
  if(entity instanceof LockArtifactFilter lock)result.addAll(lock.getLocks());
  for(var property:entity.entityType().getProperties()){Object value=property.get(entity);if(value instanceof GenericEntity)result.addAll(locks(value,seen));else if(value instanceof Collection<?> values)for(Object child:values)result.addAll(locks(child,seen));}return result;
 }
 private static ViewReference reference(String owner,String group,String artifact,String version,String kind,String via){var r=ViewReference.T.create();r.setOwnerRepository(owner);r.setGroupId(group);r.setArtifactId(artifact);r.setVersion(version);r.setKind(kind);r.setVia(via);return r;}
 private static String hash(String text){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
 public RepositoryViewInspection inspect(String name,Set<String> roles,boolean refresh){
  if(repository(name)==null||RepositoryNatures.view(repository(name))==null)throw new IllegalArgumentException("A view repository is required");var value=ensure(name,roles,refresh).get(name);
  // Detached response: a consumer must not be able to mutate a cached compilation.
  var result=RepositoryViewInspection.T.create();for(var property:CompiledRepositoryView.T.getProperties())if(!Set.of("id","globalId","partition").contains(property.getName()))property.set(result,property.get(value));return result.clone(com.braintribe.model.generic.reflection.ConfigurableCloningContext.build().done());
 }
 public RepositoryUsage usage(String name){
  if(repository(name)==null)throw new IllegalArgumentException("Repository does not exist");List<Repository> all=sessions.get().query().entities(EntityQueryBuilder.from(Repository.T).done()).list();Set<String> dependents=new TreeSet<>(),views=new TreeSet<>();dependents.add(name);boolean changed;
  do{changed=false;for(var candidate:all)if(!dependents.contains(candidate.getName())&&children(candidate).stream().anyMatch(c->dependents.contains(c.getName()))){dependents.add(candidate.getName());changed=true;}}while(changed);
  for(var candidate:all)if(dependents.contains(candidate.getName())&&RepositoryNatures.view(candidate)!=null)views.add(candidate.getName());dependents.remove(name);var result=RepositoryUsage.T.create();result.setRepositoryName(name);result.setDependents(new ArrayList<>(dependents));result.setViewRepositories(new ArrayList<>(views));return result;
 }
 static List<Repository> children(Repository repository){if(RepositoryNatures.view(repository)!=null)return List.of(RepositoryNatures.view(repository).getBase());if(RepositoryNatures.get(repository) instanceof CompositeNature composite)return composite.getDelegates().stream().map(RepositoryDelegate::getRepository).toList();return List.of();}
 public ViewArtifactSuggestions complete(String repository,String prefix,Set<String> roles){
  var scope=new ArtifactBrowser.Scope(sessions.get(),repository,roles,browser.unrestricted(),true);var result=ViewArtifactSuggestions.T.create();var names=new TreeSet<String>();
  for(var owner:scope.owners.values()){
   List<Part> parts=scope.session.query().entities(EntityQueryBuilder.from(Part.T).where().conjunction().property("artifact.repository.id").eq(owner.getId()).property("classifier").eq("repositoryview").property("type").eq("yaml").close().done()).list();
   for(var part:parts)if(scope.allowed(part,RepositoryAction.download)){var a=part.getArtifact();String id=a.getGroupId()+":"+a.getArtifactId()+"#"+a.getVersion();if(id.toLowerCase(Locale.ROOT).contains(Objects.toString(prefix,"").toLowerCase(Locale.ROOT)))names.add(id);}
  }result.setCoordinates(names.stream().limit(20).toList());return result;
 }
}

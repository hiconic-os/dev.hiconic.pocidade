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
import java.security.MessageDigest;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.*;
import com.braintribe.gm.model.reason.essential.InternalError;
import com.braintribe.gm.model.security.reason.Forbidden;
import com.braintribe.model.processing.service.api.ServiceRequestContext;
import com.braintribe.model.processing.service.common.context.UserSessionAspect;
import dev.hiconic.pocidade.model.api.*;
/** Descriptor stamps come from actual resolver reads, including parent/BOM/mediation inputs. */
public final class ResolutionPreparationService {
 private final ArtifactBrowser browser;
 public ResolutionPreparationService(ArtifactBrowser browser){this.browser=browser;}
 public Maybe<ResolutionPreparation> prepare(ServiceRequestContext context,PrepareResolution request){var user=context==null?null:context.findOrNull(UserSessionAspect.class);return prepare(request,user==null?Set.of():user.getEffectiveRoles());}
 public Maybe<ResolutionPreparation> prepare(PrepareResolution request,Set<String> roles){
  long started=System.nanoTime();
  if(request.getMode()==null)return Reasons.build(InvalidArgument.T).text("Preparation mode required").toMaybe();
  var resolve=ResolveArtifacts.T.create();resolve.setRepositoryName(request.getRepositoryName());resolve.setResolutionScope(request.getResolutionScope());resolve.setTerminals(new ArrayList<>(request.getTerminals()));resolve.setMode(request.getMode()==PreparationMode.classpath?ResolutionMode.classpath:ResolutionMode.transitive);resolve.setScope(request.getScope());resolve.setRespectExclusions(request.getRespectExclusions());resolve.setIncludeParents(request.getIncludeParents());resolve.setIncludeImports(request.getIncludeImports());
  PocidadeArtifactDataResolver[] captured={null};var graph=new ArtifactResolutionService(browser).resolveForPreparation(resolve,roles,backend->captured[0]=backend);if(graph.isUnsatisfied())return graph.whyUnsatisfied().asMaybe();
  var result=ResolutionPreparation.T.create();result.setRepositoryName(request.getRepositoryName());result.setPreparationId(UUID.randomUUID().toString());result.setResolutionScope(graph.get().getRequest().getResolutionScope());result.setElapsedMillis(graph.get().getElapsedMillis());result.setComplete(!graph.get().getResolution().hasFailed());result.setFailure(graph.get().getResolution().getFailure());
  var artifacts=new TreeMap<String,ArtifactCoordinates>();
  var reads=browser.readBatch(request.getRepositoryName(),result.getResolutionScope(),roles);
  for(var terminal:graph.get().getResolution().getTerminals()){
   var item=PreparedTerminal.T.create();item.setTerminal(terminal.asString());
   com.braintribe.model.artifact.analysis.AnalysisArtifact solution=null;
   if(terminal instanceof com.braintribe.model.artifact.analysis.AnalysisDependency dependency){item.setFailure(dependency.getFailure());solution=dependency.getSolution();}
   else if(terminal instanceof com.braintribe.model.artifact.analysis.AnalysisArtifact artifact){item.setFailure(artifact.getFailure());solution=artifact;}
   if(solution!=null)item.setArtifact(coordinates(solution.getGroupId(),solution.getArtifactId(),solution.getVersion()));result.getTerminals().add(item);
  }
  boolean compact=request.getEffectiveDescriptors()&&request.getMode()==PreparationMode.classpath&&!request.getIncludeParents()&&!request.getIncludeImports();result.setEffectiveDescriptors(compact);result.setMaxBulkEntries(BulkDownload.MAX_ENTRIES);
  var visited=captured[0].walkCompilations();
  var compiledById=new java.util.HashMap<String,com.braintribe.model.artifact.compiled.CompiledArtifact>();
  visited.forEach((id,compiled)->{if(compiled.isSatisfied())compiledById.put(id,compiled.get());});
  var wanted=new java.util.HashSet<String>();for(var terminal:request.getTerminals())wanted.add(terminal.substring(0,terminal.indexOf('#')));
  for(var id:visited.keySet())wanted.add(id.substring(0,id.indexOf('#')));
  for(var compiled:compiledById.values())for(var dependency:compiled.getDependencies())wanted.add(dependency.getGroupId()+":"+dependency.getArtifactId());
  for(var entry:captured[0].accessedFiles().entrySet()){
   var parsed=MavenPath.parse(entry.getKey());
   if(compact&&parsed.metadata()&&!wanted.contains(parsed.group()+":"+parsed.artifact()))continue;
   if(compact&&"pom".equals(parsed.type())&&Objects.toString(parsed.classifier(),"").isEmpty()&&entry.getValue().isSatisfied()){
    // Keep every version actually compiled for the walk, including discarded candidates.
    // Only pure compilation inputs (parents/BOMs) disappear into effective descriptors.
    if(!visited.containsKey(parsed.group()+":"+parsed.artifact()+"#"+parsed.version()))continue;
    try{String path=parsed.group().replace('.','/')+"/"+parsed.artifact()+"/"+parsed.version()+"/"+EffectiveDescriptorService.file(parsed.artifact(),parsed.version());
     var query=ListRepositoryPath.T.create();query.setRepositoryName(request.getRepositoryName());query.setResolutionScope(result.getResolutionScope());query.setPath(path);query.setFile(true);query.setFetch(false);
     var compiled=compiledById.get(parsed.group()+":"+parsed.artifact()+"#"+parsed.version());var stamp=compiled==null?((RepositoryInventory)reads.browse(query)).getFile():reads.effective(coordinates(parsed.group(),parsed.artifact(),parsed.version()),compiled,captured[0].recordedCompilation(compiled.asString()));var file=PreparedFile.T.create();file.setPart(address(path));file.setRevision(stamp.getRevision());file.setSize(stamp.getSize());file.getChecksums().putAll(stamp.getChecksums());result.getDescriptors().add(file);
     var scope=file.getPart().getArtifact();artifacts.put(key(scope),scope);var invalidation=PreparedInvalidation.T.create();invalidation.setTrigger(file);invalidation.setArtifact(scope);invalidation.setKind(InvalidationKind.compiledDescriptor);result.getInvalidations().add(invalidation);continue;
    }catch(UnsatisfiedMaybeTunneling|IllegalArgumentException unsupported){/* Preserve ordinary POM compilation for incomplete projections. */}
   }

   var file=PreparedFile.T.create();file.setPart(address(entry.getKey()));result.getDescriptors().add(file);
   if(entry.getValue().isUnsatisfied()){file.setFailure(entry.getValue().whyUnsatisfied());result.setComplete(false);continue;}
   var stamp=captured[0].descriptorStamps().get(entry.getKey());file.setRevision(stamp.getRevision());file.setSize(stamp.getSize());file.getChecksums().putAll(stamp.getChecksums());
   if(file.getSize()==null||file.getSize()<0||file.getChecksums().get("sha256")==null||!file.getChecksums().get("sha256").matches("[a-fA-F0-9]{64}"))try(var stream=entry.getValue().get().openStream().get()){var digest=MessageDigest.getInstance("SHA-256");byte[] buffer=new byte[65536];long size=0;int count;while((count=stream.read(buffer))!=-1){digest.update(buffer,0,count);size+=count;}if(file.getSize()!=null&&file.getSize()!=size)throw new java.io.IOException("Descriptor size changed");file.setSize(size);file.getChecksums().put("sha256",HexFormat.of().formatHex(digest.digest()));}
   catch(Exception e){file.setFailure(InternalError.from(e));result.setComplete(false);continue;}
   var scope=file.getPart().getArtifact();if(scope.getVersion()!=null)artifacts.put(key(scope),scope);
   var invalidation=PreparedInvalidation.T.create();invalidation.setTrigger(file);invalidation.setArtifact(scope);invalidation.setKind(scope.getVersion()==null?InvalidationKind.artifactVersions:file.getPart() instanceof NamedRepositoryPartAddress?InvalidationKind.versionState:InvalidationKind.compiledDescriptor);result.getInvalidations().add(invalidation);
  }
  for(var solution:graph.get().getResolution().getSolutions()){var scope=coordinates(solution.getGroupId(),solution.getArtifactId(),solution.getVersion());artifacts.putIfAbsent(key(scope),scope);}
  for(var scope:artifacts.values()){
   var artifact=PreparedArtifact.T.create();artifact.setArtifact(scope);result.getArtifacts().add(artifact);
   try{var inventory=reads.inventory(scope);for(var entry:inventory.getEntries())if(entry instanceof InventoryPart part){var known=PreparedFile.T.create();known.setPart(address(part.getPath()));known.setPotential(part.getPotential());known.setRevision(part.getRevision());known.setSize(part.getSize());known.getChecksums().putAll(part.getChecksums());if(!part.getCanDownload())known.setFailure(Reasons.build(Forbidden.T).text("Part download is not permitted").toReason());artifact.getParts().add(known);}artifact.setInventoryComplete(reads.hasCompleteInventory(scope));}
   catch(UnsatisfiedMaybeTunneling e){artifact.setFailure(e.getMaybe().whyUnsatisfied());artifact.setInventoryComplete(false);result.setComplete(false);}catch(Exception e){artifact.setFailure(InternalError.from(e));artifact.setInventoryComplete(false);result.setComplete(false);}
  }
  result.setElapsedMillis((System.nanoTime()-started)/1_000_000);
  // Reasons retain their modeled types, but artifact-valued context must not pull a graph into this response.
  return Maybe.complete(result.clone(com.braintribe.model.generic.reflection.ConfigurableCloningContext.build().withCanTransferPropertyTest((type,property,origin,clone,ai)->!(property.get(origin) instanceof com.braintribe.model.resource.Resource) && (!(origin instanceof com.braintribe.model.artifact.essential.ArtifactIdentification)||origin instanceof Reason||Set.of("groupId","artifactId","version","classifier","type").contains(property.getName()))).done()));
 }
 private static String key(ArtifactCoordinates scope){return scope.getGroupId()+":"+scope.getArtifactId()+"#"+scope.getVersion();}
 private static ArtifactCoordinates coordinates(String group,String name,String version){var c=ArtifactCoordinates.T.create();c.setGroupId(group);c.setArtifactId(name);c.setVersion(version);return c;}
 static RepositoryPartAddress address(String path){var parsed=MavenPath.parse(path);var scope=coordinates(parsed.group(),parsed.artifact(),parsed.version());
  if(parsed.metadata()||parsed.classifier()==null||parsed.type()==null){var p=NamedRepositoryPartAddress.T.create();p.setArtifact(scope);p.setFileName(parsed.file());return p;}
  var p=ConventionalRepositoryPartAddress.T.create();p.setArtifact(scope);p.setClassifier(parsed.classifier());p.setType(parsed.type());p.setResolvedVersion(parsed.resolved());return p;
 }
}

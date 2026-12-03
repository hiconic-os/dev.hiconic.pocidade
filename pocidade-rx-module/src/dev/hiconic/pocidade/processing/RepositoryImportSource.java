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
import java.util.*;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.NotFound;
import com.braintribe.model.resource.Resource;
import com.braintribe.model.version.Version;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;

/** Internal source expertise: selects authorized delegates without imposing a storage policy on them. */
final class RepositoryImportSource {
 record Opened(Resource resource,Map<String,String> checksums,AutoCloseable owner) implements AutoCloseable {public void close()throws Exception{owner.close();}}
 private final ArtifactBrowser browser;final ArtifactBrowser.Scope scope;private final ProxyCache transport;
 RepositoryImportSource(ArtifactBrowser browser,ArtifactBrowser.Scope scope,ProxyCache transport){this.browser=browser;this.scope=scope;this.transport=transport;}
 boolean hasRemote(){return scope.owners.values().stream().anyMatch(r->RepositoryNatures.get(r) instanceof RemoteNature);}
 private List<Repository> candidates(String path){var parsed=MavenPath.parse(path);var values=new ArrayList<>(scope.owners.values());values.removeIf(r->!scope.allowed(parsed.candidate(r),RepositoryAction.download));values.sort(Comparator.comparingInt(r->scope.rank(parsed.candidate(r),RepositoryAction.download)));return values;}
 void authorize(String coordinate){var id=OperationPlanStore.id(coordinate);String path=id.groupId().replace('.','/')+"/"+id.artifactId()+"/"+id.version()+"/"+id.artifactId()+"-"+id.version()+".pom";if(candidates(path).isEmpty())throw new UnsatisfiedMaybeTunneling(Reasons.build(com.braintribe.gm.model.security.reason.Forbidden.T).text("Source access is no longer permitted for "+coordinate).toMaybe());}
 private static boolean absent(UnsatisfiedMaybeTunneling e){return e.getMaybe().isUnsatisfiedBy(NotFound.T);}
 private static UnsatisfiedMaybeTunneling missing(String path){return new UnsatisfiedMaybeTunneling(Reasons.build(NotFound.T).text("No eligible source provides "+path).toMaybe());}
 private final Map<String,ArtifactBrowser.Scope> selections=new java.util.concurrent.ConcurrentHashMap<>();
 private ArtifactBrowser.Scope selected(String path){var parsed=MavenPath.parse(path);if(parsed.artifact()==null)return scope;String key=parsed.group()+":"+parsed.artifact();return selections.computeIfAbsent(key,k->ExclusiveRouting.select(scope,scope.paths.values().stream().flatMap(List::stream).findFirst().orElseThrow().repositories().get(0).getName(),parsed.group(),parsed.artifact(),candidate->{
   try{String metadata=parsed.group().replace('.','/')+"/"+parsed.artifact()+"/maven-metadata.xml";return !UpstreamMetadata.versions(new RepositoryImportSource(browser,candidate,transport).descriptorRaw(metadata)).isEmpty();}
   catch(UnsatisfiedMaybeTunneling absent){if(!absent(absent))throw absent;if(parsed.version()==null)return false;try{String pom=parsed.group().replace('.','/')+"/"+parsed.artifact()+"/"+parsed.version()+"/"+parsed.artifact()+"-"+parsed.version()+".pom";return new RepositoryImportSource(browser,candidate,transport).descriptorRaw(pom).length>0;}catch(UnsatisfiedMaybeTunneling noPom){if(absent(noPom))return false;throw noPom;}catch(Exception failure){throw new IllegalArgumentException("Cannot determine import source",failure);}}catch(Exception failure){throw new IllegalArgumentException("Cannot determine import source",failure);}
 }));}
 byte[] descriptor(String path)throws Exception{return new RepositoryImportSource(browser,selected(path),transport).descriptorRaw(path);}
 private byte[] descriptorRaw(String path)throws Exception{
  var parsed=MavenPath.parse(path);boolean merge=parsed.metadata()&&parsed.artifact()!=null&&parsed.version()==null;byte[] first=null;
  var versions=new TreeSet<String>((a,b)->{int c=Version.parse(a).compareTo(Version.parse(b));return c==0?a.compareTo(b):c;});
  for(var owner:candidates(path))try{
   byte[] bytes;if(RepositoryNatures.get(owner) instanceof RemoteNature)bytes=transport.readFeed(owner,path,null).bytes();else{var inspect=ListRepositoryPath.T.create();inspect.setRepositoryName(owner.getName());inspect.setPath(path);inspect.setFile(true);inspect.setFetch(true);inspect.setVerifyChecksum(true);var inventory=(RepositoryInventory)browser.browse(inspect,scope.roles);var request=DownloadRepositoryFile.T.create();request.setRepositoryName(owner.getName());request.setPath(path);request.setFile(true);request.setFetch(false);request.setExpectedRevision(inventory.getFile().getRevision());try(var input=((Resource)browser.browse(request,scope.roles)).openStream()){bytes=input.readNBytes(67108865);if(bytes.length>67108864)throw new IOException("Descriptor exceeds 64 MiB");}}
   if(!merge)return bytes;if(first==null)first=bytes;for(String version:UpstreamMetadata.versions(bytes))if(scope.allowed(MavenPath.parse(parsed.group().replace('.','/')+"/"+parsed.artifact()+"/"+version+"/"+parsed.artifact()+"-"+version+".pom").candidate(owner),RepositoryAction.download))versions.add(version);

  }catch(UnsatisfiedMaybeTunneling e){if(!absent(e))throw e;}
  if(first==null)throw missing(path);byte[] merged=UpstreamMetadata.remove(first,new HashSet<>(UpstreamMetadata.versions(first)));for(String version:versions)merged=UpstreamMetadata.add(merged,parsed.group(),parsed.artifact(),version);return merged;
 }
 Opened open(String path,Map<String,String> assertions)throws Exception{return new RepositoryImportSource(browser,selected(path),transport).openRaw(path,assertions);}
 private Opened openRaw(String path,Map<String,String> assertions)throws Exception{
  for(var owner:candidates(path))try{
   if(RepositoryNatures.get(owner) instanceof RemoteNature){var result=transport.openRemote(owner,path,assertions);return new Opened(result.resource(),Map.of(),result);}
   var query=ListRepositoryPath.T.create();query.setRepositoryName(owner.getName());query.setPath(path);query.setFile(true);query.setFetch(true);query.setVerifyChecksum(true);var inventory=(RepositoryInventory)browser.browseImport(query,scope.roles,assertions);UpstreamChecksums.assertions(owner,path,inventory.getFile().getChecksums(),assertions);var request=DownloadRepositoryFile.T.create();request.setRepositoryName(owner.getName());request.setPath(path);request.setFile(true);request.setFetch(false);request.setExpectedRevision(inventory.getFile().getRevision());return new Opened((Resource)browser.browse(request,scope.roles),new HashMap<>(inventory.getFile().getChecksums()),()->{});
  }catch(UnsatisfiedMaybeTunneling e){if(!absent(e))throw e;}
  throw missing(path);
 }
 UpstreamSyncReflection.Files parts(String coordinate,UpstreamSyncReflection reflection)throws Exception{var id=OperationPlanStore.id(coordinate);String path=id.groupId().replace('.','/')+"/"+id.artifactId()+"/"+id.version()+"/"+id.artifactId()+"-"+id.version()+".pom";return new RepositoryImportSource(browser,selected(path),transport).partsRaw(coordinate,reflection);}
 private UpstreamSyncReflection.Files partsRaw(String coordinate,UpstreamSyncReflection reflection)throws Exception{
  var id=OperationPlanStore.id(coordinate);String dir=id.groupId().replace('.','/')+"/"+id.artifactId()+"/"+id.version()+"/";var files=new TreeSet<String>();var checksums=new TreeMap<String,String>();
  for(var owner:scope.owners.values()){
   if(!scope.eligible(owner.getName(),new RepositoryPolicies.Address(id.groupId(),id.artifactId(),id.version(),null,null)))continue;
   if(RepositoryNatures.upstream(owner)!=null){try{var found=reflection.files(owner,coordinate);for(String path:found.paths())if(scope.allowed(MavenPath.parse(path).candidate(owner),RepositoryAction.download)){files.add(path);for(String algorithm:UpstreamChecksums.ALGORITHMS){String hash=found.checksums().get(path+"."+algorithm);if(hash!=null)checksums.putIfAbsent(path+"."+algorithm,hash);}}}catch(UnsatisfiedMaybeTunneling e){if(!absent(e))throw e;}}
   if(RepositoryNatures.stored(owner)!=null){var q=ListRepositoryPath.T.create();q.setRepositoryName(owner.getName());q.setPath(dir);q.setFetch(false);q.setPageLimit(0);try{var inventory=(RepositoryInventory)browser.browse(q,scope.roles);for(var e:inventory.getEntries())if(e instanceof InventoryPart p&&!EffectiveDescriptorService.descriptor(p)&&scope.allowed(MavenPath.parse(p.getPath()).candidate(owner),RepositoryAction.download)){files.add(p.getPath());p.getChecksums().forEach((a,h)->checksums.putIfAbsent(p.getPath()+"."+a,h));}}catch(UnsatisfiedMaybeTunneling e){if(!absent(e))throw e;}}
  }
  return new UpstreamSyncReflection.Files(List.copyOf(files),true,checksums);
 }
}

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
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.zip.GZIPInputStream;
import com.braintribe.devrock.mc.core.repository.index.*;
import com.braintribe.devrock.mc.core.commons.HtmlContentParser;
import com.braintribe.devrock.mc.core.resolver.HttpRepositoryArtifactDataResolver;
import com.braintribe.devrock.model.repository.ResolvingMavenHttpRepository;
import com.braintribe.model.artifact.compiled.CompiledArtifactIdentification;
import com.braintribe.model.artifact.essential.VersionedArtifactIdentification;
import com.braintribe.gm.model.reason.*;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.client.PocidadeRepositoryClient;

/** Artifact and file reflection remain separate capabilities; lack of completeness is explicit. */
class UpstreamSyncReflection implements AutoCloseable {
 record Inventory(List<String> coordinates,String revision,boolean complete){}
 record Files(List<String> paths,boolean complete,Map<String,String> checksums){
  // Sidecars are verification inputs, never independent synchronization payloads.
  Files{paths=paths.stream().filter(path->!UpstreamChecksums.sidecar(path)).distinct().sorted().toList();var assertions=new TreeMap<String,String>();for(var entry:checksums.entrySet())for(String algorithm:UpstreamChecksums.ALGORITHMS)if(entry.getKey().endsWith("."+algorithm)&&paths.contains(entry.getKey().substring(0,entry.getKey().length()-algorithm.length()-1)))assertions.put(entry.getKey(),entry.getValue());checksums=Map.copyOf(assertions);}
  Files(List<String> paths,boolean complete){this(paths,complete,Map.of());}
 }
 private final ProxyCache proxy;
 private final java.net.http.HttpClient graphClient=java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(15)).followRedirects(java.net.http.HttpClient.Redirect.NEVER).build();
 interface Operation {
  Inventory artifacts()throws Exception;
  Files files(String coordinate)throws Exception;
  default Files inventoryFiles(String coordinate)throws Exception{return files(coordinate);}
 }
 static boolean github(Repository repository){var nature=RepositoryNatures.upstream(repository);return nature!=null&&RepositoryUpstreams.access(nature) instanceof GitHubUpstreamAccess;}
 Operation open(Repository repository,GitHubSyncInventory.Pages pages,java.util.function.Consumer<GitHubSyncInventory.Progress> progress){
  var access=RepositoryUpstreams.access(RepositoryNatures.upstream(repository));
  var location=access instanceof GitHubUpstreamAccess github?new GitHubSyncInventory.Location(github.getOwner(),github.getRepository()):null;
  if(location!=null){var inventory=new GitHubSyncInventory(repository.getName(),location,githubTransport(repository),pages,progress);return new Operation(){public Inventory artifacts()throws Exception{return inventory.artifacts();}public Files files(String coordinate)throws Exception{return inventory.files(coordinate);}public Files inventoryFiles(String coordinate)throws Exception{return inventory.information(coordinate);}};}
  return new Operation(){public Inventory artifacts()throws Exception{return UpstreamSyncReflection.this.artifacts(repository,count->progress.accept(new GitHubSyncInventory.Progress(RepositorySyncPhase.readingInventory,count,0)));}public Files files(String coordinate)throws Exception{return UpstreamSyncReflection.this.files(repository,coordinate);}};
 }
 GitHubSyncInventory.Transport githubTransport(Repository repository){
  return githubTransport(proxy.authorization(repository));
 }
 GitHubSyncInventory.Transport githubTransport(String authorization){
  return body->{var request=java.net.http.HttpRequest.newBuilder(URI.create("https://api.github.com/graphql")).timeout(java.time.Duration.ofSeconds(60)).header("Content-Type","application/json").header("User-Agent","Pocidade-Sync/1");if(authorization!=null)request.header("Authorization",authorization);
   var response=graphClient.send(request.POST(java.net.http.HttpRequest.BodyPublishers.ofString(body,StandardCharsets.UTF_8)).build(),java.net.http.HttpResponse.BodyHandlers.ofInputStream());byte[] bytes;try(var input=response.body()){bytes=input.readNBytes(16777217);}if(bytes.length>16777216)throw new IOException("GitHub inventory response exceeds 16 MiB");var headers=new TreeMap<String,String>();for(String name:List.of("retry-after","x-ratelimit-remaining"))response.headers().firstValue(name).ifPresent(value->headers.put(name,value));return new GitHubSyncInventory.Response(response.statusCode(),new String(bytes,StandardCharsets.UTF_8),headers);
  };
 }

 private record GitHubTransport(String root,String authorization,org.apache.http.impl.client.CloseableHttpClient client){}
 private final Map<String,GitHubTransport> githubClients=new HashMap<>();private boolean closed;
 synchronized org.apache.http.impl.client.CloseableHttpClient githubClient(Repository repository,String authorization)throws IOException{
  if(closed)throw new IllegalStateException("Upstream reflection is closed");String root=RepositoryNatures.upstream(repository).getUpstreamUrl();var previous=githubClients.get(repository.getName());
  if(previous!=null&&Objects.equals(previous.root(),root)&&Objects.equals(previous.authorization(),authorization))return previous.client();
  if(previous!=null){githubClients.remove(repository.getName());previous.client().close();}
  var client=createGithubClient(authorization);githubClients.put(repository.getName(),new GitHubTransport(root,authorization,client));return client;
 }
 org.apache.http.impl.client.CloseableHttpClient createGithubClient(String authorization){
  var configuration=org.apache.http.client.config.RequestConfig.custom().setConnectTimeout(15000).setSocketTimeout(120000).setConnectionRequestTimeout(15000).build();
  return org.apache.http.impl.client.HttpClients.custom().disableRedirectHandling().setMaxConnTotal(8).setMaxConnPerRoute(4).setDefaultRequestConfig(configuration).addInterceptorFirst((org.apache.http.HttpRequestInterceptor)(request,context)->{var host=org.apache.http.client.protocol.HttpClientContext.adapt(context).getTargetHost();if(authorization!=null&&Set.of("api.github.com","github.com","maven.pkg.github.com").contains(host.getHostName())&&"https".equals(host.getSchemeName()))request.setHeader("Authorization",authorization);}).build();
 }
 @Override public synchronized void close(){if(closed)return;closed=true;for(var transport:githubClients.values())try{transport.client().close();}catch(IOException error){com.braintribe.logging.Logger.getLogger(UpstreamSyncReflection.class).warn("Could not close upstream reflection transport",error);}githubClients.clear();graphClient.close();}

 UpstreamSyncReflection(ProxyCache proxy){this.proxy=proxy;}
 Inventory artifacts(Repository repository)throws Exception{return artifacts(repository,count->{});}
 Inventory artifacts(Repository repository,java.util.function.IntConsumer progress)throws Exception{
  var source=(RepositoryNatures.upstream(repository)==null?null:RepositoryNatures.upstream(repository).getChangeSource());
  if(source instanceof ArtifactIndexChangeSource index){
   String path=index.getIndexPath();if(path==null){String base=index.getGroupId().replace('.','/')+"/"+index.getArtifactId()+"/";String version=RepositoryChangeSources.highest(proxy.readFeed(repository,base+"maven-metadata.xml",null).bytes(),index);if(version==null)throw new IllegalArgumentException("No matching artifact-index version");path=base+version+"/"+index.getArtifactId()+"-"+version+".gz";}
   byte[] bytes=proxy.readFeed(repository,path,null).bytes();ArtifactIndex parsed;
   try(var gzip=new GZIPInputStream(new ByteArrayInputStream(bytes))){byte[] expanded=gzip.readNBytes(134217729);if(expanded.length>134217728)throw new IllegalArgumentException("Artifact-index exceeds limit");parsed=ArtifactIndex.read(new ByteArrayInputStream(expanded),true);}
   var result=new TreeSet<String>();for(String coordinate:parsed.getArtifacts())if(parsed.get(coordinate).getLastOperation()!=ArtifactIndexOperation.DELETED){validate(coordinate);result.add(coordinate);}
   progress.accept(result.size());return new Inventory(List.copyOf(result),HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),source.getCompleteInventory());
  }
  if(source instanceof PocidadeApiChangeSource api)try(var client=client(repository,api)){
   var response=client.openScope(null,true);if(response.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(response);var page=response.get().getChanges();boolean complete=source.getCompleteInventory()&&page.getCompleteInventory();var result=new TreeSet<String>();var revision=MessageDigest.getInstance("SHA-256");String cursor=null;
   for(int pages=0;;pages++){if(pages>10000)throw new IllegalArgumentException("Sync cursor page limit exceeded");for(var change:page.getChanges()){var a=change.getArtifact();revision.update((Objects.toString(a.getGroupId(),"")+"\0"+Objects.toString(a.getArtifactId(),"")+"\0"+Objects.toString(a.getVersion(),"")+"\0"+change.getDeleted()+"\n").getBytes(StandardCharsets.UTF_8));if(a.getArtifactId()==null||a.getVersion()==null)continue;String c=a.getGroupId()+":"+a.getArtifactId()+"#"+a.getVersion();validate(c);if(change.getDeleted())result.remove(c);else result.add(c);}progress.accept(result.size());if(Objects.equals(cursor,page.getNextCursor()))throw new IllegalArgumentException("Sync cursor did not advance");cursor=page.getNextCursor();if(!page.getHasMore())break;var next=client.changes(cursor,response.get().getToken(),false);if(next.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(next);page=next.get();}
   // Cursors are opaque and randomized; only the visible ordered change stream defines a stable revision.
   return new Inventory(List.copyOf(result),HexFormat.of().formatHex(revision.digest()),complete);
  }
  throw new IllegalArgumentException("Sync requires artifact-index or Pocidade API artifact reflection");
 }
 Files files(Repository repository,String coordinate)throws Exception{
  var id=VersionedArtifactIdentification.parse(coordinate);String directory=id.getGroupId().replace('.','/')+"/"+id.getArtifactId()+"/"+id.getVersion()+"/";
  var source=(RepositoryNatures.upstream(repository)==null?null:RepositoryNatures.upstream(repository).getChangeSource());var result=new TreeSet<String>();var assertions=new TreeMap<String,String>();
  if(RepositoryUpstreams.access(RepositoryNatures.upstream(repository)) instanceof PocidadeUpstreamAccess api)try(var client=client(repository,api)){
   var response=client.inventoryDirectory(directory);if(response.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(response);if(response.get().getHasMore())throw new IllegalArgumentException("Truncated upstream part inventory");for(var entry:response.get().getEntries())if(entry instanceof InventoryPart part){ArtifactBrowser.validateFileName(part.getName());if(!EffectiveDescriptorService.descriptor(part)&&!UpstreamChecksums.sidecar(part.getName())){String path=directory+part.getName();result.add(path);part.getChecksums().forEach((algorithm,hash)->assertions.put(path+"."+algorithm,hash));}}
   if(result.isEmpty())throw new IllegalArgumentException("No reflected parts for artifact");return new Files(List.copyOf(result),response.get().getCompletePartInventory(),assertions);
  }
  URI root=URI.create(RepositoryNatures.upstream(repository).getUpstreamUrl());
  if(github(repository)){
   // Reuse mc package-page access, preserving exact download filenames.
   var resolver=new HttpRepositoryArtifactDataResolver();resolver.setRoot(root.toString());resolver.setRepositoryId(repository.getName());resolver.setGithubHandlingEnabled(true);
   resolver.setHttpClient(githubClient(repository,proxy.authorization(repository)));var parts=resolver.getGitHubFileNamesReasoned(CompiledArtifactIdentification.parse(coordinate));if(parts.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(parts);for(String file:parts.get()){ArtifactBrowser.validateFileName(file);result.add(directory+file);}
   if(result.isEmpty())throw new IllegalArgumentException("GitHub part reflection returned no files");return new Files(List.copyOf(result),true);
  }
  String html=new String(proxy.readFeed(repository,directory,null).bytes(),StandardCharsets.UTF_8);if(!html.toLowerCase(Locale.ROOT).contains("<a"))throw new IllegalArgumentException("Upstream has no supported HTML part inventory");
  URI base=URI.create(root.toString().replaceAll("/+$","")+"/").resolve(directory);
  for(String href:HtmlContentParser.extractHrefs(html)){
   URI link;try{link=base.resolve(href.replace("&amp;","&"));}catch(Exception ignored){continue;}
   if(!Objects.equals(base.getScheme(),link.getScheme())||!Objects.equals(base.getRawAuthority(),link.getRawAuthority())||link.getQuery()!=null||link.getFragment()!=null||link.getRawPath().endsWith("/"))continue;
   String raw=link.getRawPath();if(!raw.startsWith(base.getRawPath()))continue;String file=URLDecoder.decode(raw.substring(base.getRawPath().length()).replace("+","%2B"),StandardCharsets.UTF_8);if(file.contains("/"))continue;ArtifactBrowser.validateFileName(file);result.add(directory+file);if(result.size()>10000)throw new IllegalArgumentException("Part inventory exceeds limit");
  }
  if(result.isEmpty())throw new IllegalArgumentException("Upstream HTML inventory returned no files");return new Files(List.copyOf(result),true);
 }
 private PocidadeRepositoryClient client(Repository repository,PocidadeApiChangeSource ignored){var access=RepositoryUpstreams.access(RepositoryNatures.upstream(repository));if(!(access instanceof PocidadeUpstreamAccess api))throw new IllegalArgumentException("Pocidade change source requires Pocidade upstream access");return client(repository,api);}
 private PocidadeRepositoryClient client(Repository repository,PocidadeUpstreamAccess api){var remote=ResolvingMavenHttpRepository.T.create();remote.setName(repository.getName());remote.setApiUrl(api.getEndpointUrl());remote.setUrl(RepositoryNatures.upstream(repository).getUpstreamUrl());String name=api.getRepositoryName();if(name==null){String path=URI.create(remote.getUrl()).getPath().replaceAll("/+$","");name=path.substring(path.lastIndexOf('/')+1);}remote.setRepositoryName(name);return new PocidadeRepositoryClient(remote,proxy.authorization(repository));}
 static void validate(String coordinate){var id=VersionedArtifactIdentification.parse(coordinate);var address=NamedRepositoryPartAddress.T.create();var a=ArtifactCoordinates.T.create();a.setGroupId(id.getGroupId());a.setArtifactId(id.getArtifactId());a.setVersion(id.getVersion());address.setArtifact(a);address.setFileName("pom");RepositoryPartAddresses.toPath(address);}
}

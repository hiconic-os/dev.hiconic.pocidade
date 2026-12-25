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
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.reason.UpstreamReflectionFailed;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;

/** Import-only GitHub expertise. Cursor chains are serial; independent file batches use three slots. */
final class GitHubSyncInventory {
 record Location(String owner,String repository){}
 record Progress(RepositorySyncPhase phase,int completed,int total,int processedPages){Progress(RepositorySyncPhase phase,int completed,int total){this(phase,completed,total,-1);}}
 interface Pages {String load(String key);void save(String key,String payload);}
 record Response(int status,String body,Map<String,String> headers){}
 @FunctionalInterface interface Transport {Response post(String body)throws Exception;}
 private record Version(String id,String packageName,String version){}
 private record PackagePage(String id,String name,int total,List<Version> versions,String cursor){}
 private record File(String name,long size,Map<String,String> hashes){}
 private final String repositoryName;private final Location location;private final Transport transport;private final Pages pages;private final Consumer<Progress> progress;
 private Map<String,UpstreamSyncReflection.Files> resolved;
 private final Map<String,Version> coordinateVersions=new HashMap<>();
 private int catalogCompleted,partCompleted,partTotal;private final java.util.concurrent.atomic.AtomicInteger catalogPages=new java.util.concurrent.atomic.AtomicInteger(),partPages=new java.util.concurrent.atomic.AtomicInteger();
 private synchronized void report(RepositorySyncPhase phase,int completed,int total){if(phase==RepositorySyncPhase.readingPartInventory){partCompleted=Math.max(partCompleted,completed);partTotal=total;progress.accept(new Progress(phase,partCompleted,total,partPages.get()));}else{catalogCompleted=Math.max(catalogCompleted,completed);progress.accept(new Progress(phase,catalogCompleted,total,catalogPages.get()));}}
 private synchronized void pageFinished(String stage){if(stage.equals("parts")){partPages.incrementAndGet();progress.accept(new Progress(RepositorySyncPhase.readingPartInventory,partCompleted,partTotal,partPages.get()));}else{catalogPages.incrementAndGet();progress.accept(new Progress(RepositorySyncPhase.readingInventory,catalogCompleted,0,catalogPages.get()));}}

 private static final int BATCH=50,PARALLELISM=3,MAX_VERSIONS=Integer.MAX_VALUE;
 private static final String INFO="totalCount pageInfo{hasNextPage endCursor}";
 private static final String VERSIONS="versions(first:100,after:$after){"+INFO+" nodes{id version}}";
 private static final String PACKAGES="query($owner:String!,$repo:String!,$after:String){rateLimit{cost remaining} repository(owner:$owner,name:$repo){nameWithOwner packages(first:100,after:$after,packageType:MAVEN){"+INFO+" nodes{id name versions(first:100){"+INFO+" nodes{id version}}}}}}";
 private static final String MORE_VERSIONS="query($id:ID!,$after:String){rateLimit{cost remaining} node(id:$id){... on Package{id name "+VERSIONS+"}}}";
 private static final String FILES="query($ids:[ID!]!,$after:String){rateLimit{cost remaining} nodes(ids:$ids){... on PackageVersion{id version files(first:100,after:$after){"+INFO+" nodes{name size sha256 sha1 md5}}}}}";
 static Location location(String url){
  if(url==null)return null;URI u;try{u=URI.create(url);}catch(IllegalArgumentException e){return null;}
  if(!"maven.pkg.github.com".equalsIgnoreCase(u.getHost()))return null;
  if(!"https".equals(u.getScheme())||u.getUserInfo()!=null||u.getRawQuery()!=null||u.getFragment()!=null||u.getPort()!=-1&&u.getPort()!=443)throw new IllegalArgumentException("GitHub reflection requires a plain HTTPS Maven repository URL");
  String[] path=u.getPath().replaceAll("/+$","").split("/");if(path.length!=3||!path[1].matches("[A-Za-z0-9_.-]+")||!path[2].matches("[A-Za-z0-9_.-]+"))throw new IllegalArgumentException("GitHub reflection requires an explicit owner/repository URL");
  return new Location(path[1],path[2]);
 }
 GitHubSyncInventory(String repositoryName,Location location,Transport transport,Pages pages,Consumer<Progress> progress){this.repositoryName=repositoryName;this.location=location;this.transport=transport;this.pages=pages;this.progress=progress;}
 static Pages memoryPages(){return new Pages(){final Map<String,String> values=new ConcurrentHashMap<>();public String load(String key){return values.get(key);}public void save(String key,String payload){values.put(key,payload);}};}
 UpstreamSyncReflection.Inventory artifacts()throws Exception{
  try{
   report(RepositorySyncPhase.readingInventory,0,0);var versions=catalog();report(RepositorySyncPhase.readingInventory,versions.size(),versions.size());report(RepositorySyncPhase.readingPartInventory,0,versions.size());
   var files=files(versions);var identities=new HashMap<String,Set<String>>();
   for(var v:versions)for(var f:files.get(v.id())){
    String aid=null;if(f.name().endsWith("-"+v.version()+".pom"))aid=f.name().substring(0,f.name().length()-("-"+v.version()+".pom").length());
    if(aid!=null&&v.packageName().endsWith("."+aid))identities.computeIfAbsent(v.packageName(),k->new HashSet<>()).add(aid);
   }
   // Packages without POMs (e.g. artifact-index) can still establish an unambiguous conventional basename.
   for(var v:versions)if(!identities.containsKey(v.packageName()))for(var f:files.get(v.id())){
    String marker="-"+v.version();int at=f.name().indexOf(marker);if(at<1)continue;String aid=f.name().substring(0,at),tail=f.name().substring(at+marker.length());
    if((tail.startsWith(".")||tail.startsWith("-"))&&v.packageName().endsWith("."+aid))identities.computeIfAbsent(v.packageName(),k->new HashSet<>()).add(aid);
   }
   var result=new TreeMap<String,UpstreamSyncReflection.Files>();var revision=new StringBuilder();
   for(var v:versions){var candidates=identities.get(v.packageName());if(candidates==null||candidates.size()!=1)throw invalid("identity","Cannot establish unambiguous Maven coordinates for GitHub package "+v.packageName());String aid=candidates.iterator().next(),group=v.packageName().substring(0,v.packageName().length()-aid.length()-1);String coordinate=group+":"+aid+"#"+v.version();UpstreamSyncReflection.validate(coordinate);coordinateVersions.put(coordinate,v);
    String directory=group.replace('.','/')+"/"+aid+"/"+v.version()+"/";var paths=new ArrayList<String>();var hashes=new TreeMap<String,String>();
    for(var f:files.get(v.id())){String path=directory+f.name();if(UpstreamChecksums.sidecar(path))continue;paths.add(path);for(var h:f.hashes().entrySet())hashes.put(path+"."+h.getKey(),h.getValue());}
    var reflected=new UpstreamSyncReflection.Files(paths,true,hashes);if(result.put(coordinate,reflected)!=null)throw invalid("identity","GitHub packages collapse to duplicate Maven coordinates");
   }
   for(var entry:result.entrySet()){revision.append(entry.getKey()).append('\n');for(var path:entry.getValue().paths())revision.append(path).append('\n');revision.append(GitHubInventoryJson.write(entry.getValue().checksums())).append('\n');}
   resolved=Map.copyOf(result);return new UpstreamSyncReflection.Inventory(List.copyOf(result.keySet()),digest(revision.toString()),true);
  }catch(InterruptedException e){Thread.currentThread().interrupt();throw e;}catch(UnsatisfiedMaybeTunneling e){throw e;}catch(Exception e){throw invalid("inventory","GitHub inventory returned malformed or inconsistent data");}
 }
 UpstreamSyncReflection.Files information(String coordinate)throws Exception{if(resolved==null)artifacts();var result=resolved.get(coordinate);if(result==null)throw invalid("parts","Artifact is absent from the completed GitHub inventory: "+coordinate);return result;}
 UpstreamSyncReflection.Files files(String coordinate)throws Exception{if(resolved==null)artifacts();var result=resolved.get(coordinate);if(result==null)throw invalid("parts","Artifact is absent from the completed GitHub inventory: "+coordinate);
  if(result.paths().isEmpty()){
   var version=coordinateVersions.get(coordinate);var fresh=fileBatch(List.of(version),true).get(version.id());var id=com.braintribe.model.artifact.essential.VersionedArtifactIdentification.parse(coordinate);String directory=id.getGroupId().replace('.','/')+"/"+id.getArtifactId()+"/"+id.getVersion()+"/";var paths=new ArrayList<String>();var hashes=new TreeMap<String,String>();for(var file:fresh){String path=directory+file.name();paths.add(path);file.hashes().forEach((a,h)->hashes.put(path+"."+a,h));}result=new UpstreamSyncReflection.Files(List.copyOf(paths),true,Map.copyOf(hashes));
  }return result;}
 private List<Version> catalog()throws Exception{
  var packages=new LinkedHashMap<String,PackagePage>();var versions=new ArrayList<Version>();String cursor=null;int total=-1;var cursors=new HashSet<String>();
  do{var vars=new LinkedHashMap<String,Object>();vars.put("owner",location.owner());vars.put("repo",location.repository());vars.put("after",cursor);var data=query(PACKAGES,vars,"catalog");var repo=map(data.get("repository"));if(!(location.owner()+"/"+location.repository()).equalsIgnoreCase(text(repo,"nameWithOwner")))throw invalid("catalog","GitHub repository is unavailable or differs from configured upstream");var connection=map(repo.get("packages"));int expected=count(connection);if(total!=-1&&total!=expected)throw invalid("catalog","GitHub package count changed while reading inventory; retry discovery");total=expected;
   for(var raw:list(connection,"nodes")){var p=packagePage(map(raw));if(packages.put(p.id(),p)!=null)throw invalid("catalog","Duplicate GitHub package page");versions.addAll(p.versions());limit(versions.size());}
   cursor=next(connection);if(cursor!=null&&!cursors.add(cursor))throw invalid("catalog","GitHub package cursor did not advance");report(RepositorySyncPhase.readingInventory,versions.size(),0);
  }while(cursor!=null);
  if(packages.size()!=total)throw invalid("catalog","Incomplete GitHub package inventory");
  for(var first:packages.values()){var seen=new HashSet<String>();var ids=new HashSet<String>();first.versions().forEach(v->ids.add(v.id()));int received=first.versions().size();cursor=first.cursor();
   while(cursor!=null){if(!seen.add(cursor))throw invalid("catalog","GitHub version cursor did not advance");var page=packagePage(map(query(MORE_VERSIONS,Map.of("id",first.id(),"after",cursor),"versions").get("node")));if(!page.id().equals(first.id())||!page.name().equals(first.name())||page.total()!=first.total())throw invalid("catalog","GitHub package changed during version pagination");for(var v:page.versions()){if(!ids.add(v.id()))throw invalid("catalog","Duplicate GitHub version");versions.add(v);received++;limit(versions.size());}cursor=page.cursor();report(RepositorySyncPhase.readingInventory,versions.size(),0);}
   if(received!=first.total())throw invalid("catalog","Incomplete GitHub version inventory");
  }
  if(versions.stream().map(Version::id).distinct().count()!=versions.size())throw invalid("catalog","Duplicate GitHub version IDs");return versions;
 }
 private PackagePage packagePage(Map<String,Object> p){String id=text(p,"id"),name=text(p,"name");var connection=map(p.get("versions"));var versions=new ArrayList<Version>();for(var raw:list(connection,"nodes")){var v=map(raw);versions.add(new Version(text(v,"id"),name,text(v,"version")));}return new PackagePage(id,name,count(connection),versions,next(connection));}
 private Map<String,List<File>> files(List<Version> versions)throws Exception{
  var pool=Executors.newFixedThreadPool(PARALLELISM,Thread.ofPlatform().daemon(true).name("pocidade-github-inventory-",0).factory());var completion=new ExecutorCompletionService<Map<String,List<File>>>(pool);var tasks=new ArrayList<Future<Map<String,List<File>>>>();var result=new HashMap<String,List<File>>();int sent=0,finished=0;boolean interrupted=false;
  try{while(sent<versions.size()||finished<sent){while(tasks.size()<PARALLELISM&&sent<versions.size()){var batch=List.copyOf(versions.subList(sent,Math.min(sent+BATCH,versions.size())));sent+=batch.size();tasks.add(completion.submit(()->fileBatch(batch)));}var task=completion.take();tasks.remove(task);Map<String,List<File>> batch;try{batch=task.get();}catch(ExecutionException e){if(e.getCause() instanceof Exception cause)throw cause;throw e;}result.putAll(batch);finished+=batch.size();report(RepositorySyncPhase.readingPartInventory,finished,versions.size());}return result;
  }finally{for(var task:tasks)task.cancel(true);pool.shutdownNow();interrupted=Thread.interrupted();while(!pool.isTerminated())try{pool.awaitTermination(1,TimeUnit.SECONDS);}catch(InterruptedException e){interrupted=true;pool.shutdownNow();}if(interrupted)Thread.currentThread().interrupt();}
 }
 private Map<String,List<File>> fileBatch(List<Version> versions)throws Exception{return fileBatch(versions,false);}
 private Map<String,List<File>> fileBatch(List<Version> versions,boolean refresh)throws Exception{
  var vars=new LinkedHashMap<String,Object>();vars.put("ids",versions.stream().map(Version::id).toList());vars.put("after",null);var data=query(FILES,vars,"parts",refresh);var nodes=list(data,"nodes");if(nodes.size()!=versions.size())throw invalid("parts","Missing GitHub version results");var result=new HashMap<String,List<File>>();
  for(int i=0;i<nodes.size();i++){var v=versions.get(i);var node=map(nodes.get(i));if(!v.id().equals(text(node,"id"))||!v.version().equals(text(node,"version")))throw invalid("parts","GitHub returned a different version");var connection=map(node.get("files"));int total=count(connection);var files=new ArrayList<File>();var names=new HashSet<String>();var cursors=new HashSet<String>();
   while(true){if(count(connection)!=total)throw invalid("parts","GitHub file count changed during pagination");for(var raw:list(connection,"nodes")){var f=map(raw);String name=text(f,"name");ArtifactBrowser.validateFileName(name);if(!names.add(name))throw invalid("parts","Duplicate GitHub filename");long size=number(f,"size");if(size<0)throw invalid("parts","Invalid GitHub file size");var hashes=new TreeMap<String,String>();for(var algorithm:List.of("sha256","sha1","md5"))if(f.get(algorithm)!=null){String hash=text(f,algorithm).toLowerCase(Locale.ROOT);int digits=switch(algorithm){case "sha256"->64;case "sha1"->40;default->32;};if(!hash.matches("[a-f0-9]{"+digits+"}"))throw invalid("parts","Invalid GitHub checksum");hashes.put(algorithm,hash);}if(!UpstreamChecksums.sidecar(name))files.add(new File(name,size,Map.copyOf(hashes)));if(names.size()>10000)throw invalid("parts","GitHub part inventory exceeds limit");}
    String cursor=next(connection);if(cursor==null)break;if(!cursors.add(cursor))throw invalid("parts","GitHub file cursor did not advance");var next=map(list(query(FILES,Map.of("ids",List.of(v.id()),"after",cursor),"parts",refresh),"nodes").get(0));if(!v.id().equals(text(next,"id"))||!v.version().equals(text(next,"version")))throw invalid("parts","GitHub version changed during file pagination");connection=map(next.get("files"));
   }
   if(names.size()!=total)throw invalid("parts","Incomplete GitHub file inventory");result.put(v.id(),List.copyOf(files));
  }return result;
 }
 private Map<String,Object> query(String query,Map<String,Object> variables,String stage)throws Exception{return query(query,variables,stage,false);}
 private Map<String,Object> query(String query,Map<String,Object> variables,String stage,boolean refresh)throws Exception{
  if(Thread.currentThread().isInterrupted())throw new InterruptedException();String request=GitHubInventoryJson.write(Map.of("query",query,"variables",variables)),key=digest("github-v1\n"+location+"\n"+request);String cached=refresh?null:pages.load(key);if(cached!=null){var data=map(GitHubInventoryJson.read(cached));pageFinished(stage);return data;}
  for(int attempt=0;attempt<3;attempt++){
   Response response;try{response=transport.post(request);}catch(InterruptedException e){throw e;}catch(IOException e){if(attempt==2)throw failed(stage,null,true,"GitHub inventory transport failed; resume to reuse completed pages");Thread.sleep(1000L*(attempt+1));continue;}
   boolean retry=Set.of(429,502,503,504).contains(response.status())||response.status()==403&&("0".equals(response.headers().get("x-ratelimit-remaining"))||response.headers().containsKey("retry-after"));
   if(response.status()!=200){if(retry&&attempt<2){long delay=1000L*(attempt+1);String after=response.headers().get("retry-after");if(after!=null)try{delay=Math.max(delay,Long.parseLong(after)*1000);}catch(NumberFormatException ignored){}if(delay>60000)throw failed(stage,response.status(),true,"GitHub rate limit requires a later resume");Thread.sleep(delay);continue;}throw failed(stage,response.status(),retry,"GitHub inventory request was rejected; check upstream access or resume after a temporary failure");}
   var envelope=map(GitHubInventoryJson.read(response.body()));if(envelope.get("errors") instanceof List<?> errors&&!errors.isEmpty()){boolean temporary=errors.stream().map(GitHubSyncInventory::map).anyMatch(e->Set.of("INTERNAL","RATE_LIMITED").contains(Objects.toString(e.get("type"),"")));if(temporary&&attempt<2){Thread.sleep(1000L*(attempt+1));continue;}var failure=failed(stage,200,temporary,"GitHub GraphQL returned errors; partial inventory was rejected");for(var raw:errors){var cause=com.braintribe.gm.model.reason.essential.InvalidArgument.T.create();cause.setText("GitHub API error type: "+Objects.toString(map(raw).get("type"),"unspecified"));failure.getMaybe().whyUnsatisfied().getReasons().add(cause);}throw failure;}
   var data=map(envelope.get("data"));if(data.get("rateLimit") instanceof Map<?,?> rate&&rate.get("remaining") instanceof Number n&&n.longValue()<10)throw failed(stage,200,true,"GitHub query budget is nearly exhausted; resume after reset");pages.save(key,GitHubInventoryJson.write(data));pageFinished(stage);return data;
  }throw failed(stage,null,true,"GitHub retry limit reached");
 }
 private void limit(int count){if(count>MAX_VERSIONS)throw invalid("catalog","GitHub inventory exceeds 100000 versions");}
 private UnsatisfiedMaybeTunneling invalid(String stage,String text){return failed(stage,null,false,text);}
 private UnsatisfiedMaybeTunneling failed(String stage,Integer status,boolean retryable,String text){var reason=UpstreamReflectionFailed.T.create();reason.setRepositoryName(repositoryName);reason.setStage(stage);reason.setUpstreamStatus(status);reason.setRetryable(retryable);reason.setText(text);return new UnsatisfiedMaybeTunneling(reason.asMaybe());}
 @SuppressWarnings("unchecked") static Map<String,Object> map(Object value){if(!(value instanceof Map<?,?>))throw new IllegalArgumentException("Expected GitHub object");return (Map<String,Object>)value;}
 static List<?> list(Map<String,Object> value,String key){if(!(value.get(key) instanceof List<?> result))throw new IllegalArgumentException("Expected GitHub list");return result;}
 static String text(Map<String,Object> value,String key){if(!(value.get(key) instanceof String s)||s.isEmpty())throw new IllegalArgumentException("Expected GitHub string");return s;}
 static long number(Map<String,Object> value,String key){if(!(value.get(key) instanceof Number n))throw new IllegalArgumentException("Expected GitHub number");return n.longValue();}
 private static int count(Map<String,Object> value){long count=number(value,"totalCount");if(count<0||count>Integer.MAX_VALUE)throw new IllegalArgumentException("Invalid GitHub count");return (int)count;}
 private static String next(Map<String,Object> value){var page=map(value.get("pageInfo"));if(!(page.get("hasNextPage") instanceof Boolean more))throw new IllegalArgumentException("Missing GitHub page status");return more?text(page,"endCursor"):null;}
 private static String digest(String text)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}
}

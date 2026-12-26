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
import java.util.function.Supplier;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.*;
import com.braintribe.model.generic.eval.Evaluator;
import com.braintribe.model.service.api.ServiceRequest;
import com.braintribe.model.resource.Resource;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.version.Version;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;

/** Request-local, authorized projection. No merged bytes are persisted into a physical repository. */
final class MetadataProjection {
 record Projection(byte[] bytes,InventoryPart file,boolean browsable) {
  Resource resource(){var r=Resource.createTransient(()->new ByteArrayInputStream(bytes));r.setName(file.getName());r.setFileSize((long)bytes.length);r.setMimeType(file.getType().equals("xml")?"application/xml":"text/plain");return r;}
 }
 private record Contribution(RepositoryMetadata part,Element root){}
 private record Winner(Element element,int rank){}
 private final ArtifactBrowser.Scope scope;
 private final Supplier<Evaluator<ServiceRequest>> storage;
 private final MetadataProjectionCache materializations;
 private final ResourceSourceAccess resources;
 private final Map<String,Optional<Projection>> cache=new HashMap<>();
 private static final int MAX_BYTES=16*1024*1024,MAX_ENTRIES=100000;
 MetadataProjection(ArtifactBrowser.Scope scope,Supplier<Evaluator<ServiceRequest>> storage,MetadataProjectionCache materializations,ResourceSourceAccess resources){this.scope=scope;this.storage=storage;this.materializations=materializations;this.resources=resources;}
 Projection project(String requested) {
        try(var resolutionTrace=ResolutionTrace.phase("metadata.project","",requested)){
  if(!scope.projectsMetadata() || storage==null && !scope.requiresMetadataProjection())return null;
  String path=MavenInventory.normalize(requested);if(!path.endsWith("/maven-metadata.xml"))return null;
  try{return cache.computeIfAbsent(path,key->Optional.ofNullable(build(key,true))).orElse(null);}catch(UnsatisfiedMaybeTunneling error){
   if(error.getMaybe().whyUnsatisfied() instanceof dev.hiconic.pocidade.model.reason.InvalidRepositoryMetadata reason){reason.setPath(path);scope.paths.values().stream().flatMap(List::stream).findFirst().ifPresent(branch->reason.setRepositoryName(branch.repositories().get(0).getName()));}throw error;
  }

        }
}
 Projection sidecar(String path) {
  int position=path.lastIndexOf("maven-metadata.xml.");if(position<0)return null;
  String base=path.substring(0,position)+"maven-metadata.xml",algorithm=path.substring(position+19);
  if(!Set.of("md5","sha1","sha256","sha512","asc").contains(algorithm))return null;
  Projection metadata=project(base);if(metadata==null)return null;
  if(algorithm.equals("asc"))throw new UnsatisfiedMaybeTunneling(Reasons.build(NotFound.T).text("Generated metadata has no upstream signature").toMaybe());
  byte[] bytes=(metadata.file().getChecksums().get(algorithm)+"\n").getBytes(StandardCharsets.US_ASCII);
  var file=copy(metadata.file());file.setPath(path);file.setName("maven-metadata.xml."+algorithm);file.setClassifier("maven-metadata.xml");file.setType(algorithm);describe(file,bytes);
  return new Projection(bytes,file,metadata.browsable());
 }
 boolean hasVersions(String owner,String path){
  var result=new MetadataProjection(scope.only(owner),storage,materializations,resources).project(path);
  return result!=null&&new String(result.bytes(),StandardCharsets.UTF_8).contains("<version>");
 }
 Projection potential(String requested){
  if(!scope.projectsMetadata() || storage==null&&!scope.requiresMetadataProjection())return null;
  String path=MavenInventory.normalize(requested);if(!path.endsWith("/maven-metadata.xml"))return null;return build(path,false);
 }
 private Projection build(String path,boolean materialize) {
  if(scope.owners.isEmpty())return null;
  var ids=scope.owners.values().stream().map(r->(Object)r.getId()).collect(java.util.stream.Collectors.toSet());
  String parent=path.substring(0,path.lastIndexOf('/'));String[] segments=parent.split("/");
  var query=EntityQueryBuilder.from(RepositoryMetadata.T).where().conjunction().property("repository.id").in(ids).property(NamedPart.fileName).eq("maven-metadata.xml").disjunction();
  for(int tail=0;tail<=2 && segments.length>tail;tail++) {
   var clause=query.conjunction();clause.property(NamedPart.groupId).eq(String.join(".",Arrays.copyOf(segments,segments.length-tail)))
    .property(NamedPart.artifactId).eq(tail==0?null:segments[segments.length-tail]).property(NamedPart.version).eq(tail<2?null:segments[segments.length-1]);clause.close();
  }
  List<RepositoryMetadata> candidates;
  if(scope.memory!=null){candidates=new ArrayList<>();for(var owner:scope.owners.values())candidates.addAll(scope.memory.metadata(owner,path));}
  else{candidates=scope.readQueries().entities(query.close().close().done()).list();if(scope.graphs!=null)candidates=scope.graphs.parts(scope.session,candidates);}
  candidates=candidates.stream().filter(part->path(part).equals(path) && scope.allowed(part,RepositoryAction.download)).sorted(Comparator.comparingInt(part->scope.rank(part,RepositoryAction.download))).toList();
  var expanded=new ArrayList<RepositoryMetadata>();
  for(var candidate:candidates){var local=ContentOrigins.localMetadata(candidate);if(local!=null)expanded.add(local);if(local==null || !ContentOrigins.local(candidate,scope.owners.get(candidate.getRepository().getName())))expanded.add(candidate);}
  candidates=expanded;
  String group=null,artifact=null,version=null;
  if(!candidates.isEmpty()){var first=candidates.get(0);group=first.getGroupId();artifact=first.getArtifactId();version=first.getVersion();}
  // Native artifact records are authoritative even when no metadata file has been uploaded.
  List<Artifact> local=new ArrayList<>();
  MavenPath guessed=MavenPath.parse(path);
  String queryGroup=group==null?guessed.group():group,queryArtifact=group==null?guessed.artifact():artifact;
  if(queryArtifact!=null && guessed.version()==null) {
   List<Artifact> rows;
   if(scope.memory!=null){rows=new ArrayList<>();for(var owner:scope.owners.values())rows.addAll(scope.memory.coordinateVersions(owner,queryGroup,queryArtifact));}
   else rows=scope.session.query().entities(EntityQueryBuilder.from(Artifact.T).where().conjunction().property("repository.id").in(ids).property(Artifact.groupId).eq(queryGroup).property(Artifact.artifactId).eq(queryArtifact).close().done()).list();
   for(var a:rows)if((RepositoryNatures.get(a.getRepository()) instanceof NativeNature || Boolean.TRUE.equals(a.getLocallyPublished())) && (a.getGroupId().replace('.','/')+"/"+a.getArtifactId()+"/maven-metadata.xml").equals(path)
     && a.getState()==PublicationState.published && scope.metadataAllowed(a.getRepository().getName(),a.getGroupId(),a.getArtifactId(),a.getVersion(),null,null,scope.roles))local.add(a);
   if(group==null && !local.isEmpty()){group=queryGroup;artifact=queryArtifact;}
  }
  if(group==null)return null;
  for(var part:candidates)if(!Objects.equals(group,part.getGroupId()) || !Objects.equals(artifact,part.getArtifactId()) || !Objects.equals(version,part.getVersion()))invalid("Ambiguous metadata scopes at the same Maven path");
  final String g=group,a=artifact,v=version;final List<RepositoryMetadata> sources=candidates;
  if(!materialize){
   var file=InventoryPart.T.create();file.setName("maven-metadata.xml");file.setPath(path);file.setClassifier("maven-metadata");file.setType("xml");file.setLiteral(true);file.setMetadata(true);file.setGenerated(true);file.setPotential(true);file.setCanDownload(true);
   boolean browsable=candidates.stream().anyMatch(part->scope.allowed(part,RepositoryAction.browse))||local.stream().anyMatch(value->scope.allowed(value,null));
   if(!sources.isEmpty())file.setPart(selector(sources.get(0)));else if(!local.isEmpty()){var n=RepositoryMetadata.T.create();n.setRepository(local.get(0).getRepository());n.setGroupId(group);n.setArtifactId(artifact);file.setPart(selector(n));}
   return new Projection(null,file,browsable);
  }
  String key=MetadataFingerprint.of(path,scope,sources,local);
  return materializations.materialize(key,()->materialize(path,sources,local,g,a,v));
 }
 private Projection materialize(String path,List<RepositoryMetadata> candidates,List<Artifact> local,String group,String artifact,String version) {
        try(var resolutionTrace=ResolutionTrace.phase("metadata.materialize","",path)){
  var contributions=new ArrayList<Contribution>();int total=0;
  try {
   for(var part:candidates) {
    if(storage==null)throw new UnsatisfiedMaybeTunneling(Reasons.build(UnsupportedOperation.T).text("Resource storage is not configured").toMaybe());
    Resource payload=resources.resource(part);
    byte[] bytes;try(var input=payload.openStream()){bytes=input.readNBytes(MAX_BYTES-total+1);}total+=bytes.length;if(total>MAX_BYTES)invalid("Metadata contributions exceed 16 MiB");
    var factory=DocumentBuilderFactory.newInstance();factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);factory.setFeature("http://xml.org/sax/features/external-general-entities",false);factory.setFeature("http://xml.org/sax/features/external-parameter-entities",false);factory.setXIncludeAware(false);factory.setExpandEntityReferences(false);
    var builder=factory.newDocumentBuilder();builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler());var root=builder.parse(new ByteArrayInputStream(bytes)).getDocumentElement();
    boolean githubBoundary=githubContribution(part) && MavenPath.githubCoordinatesMatch(group,artifact,version,field(root,"groupId"),field(root,"artifactId"),field(root,"version"));
    if(!root.getTagName().equals("metadata") || !githubBoundary && (field(root,"groupId")!=null && !Objects.equals(group,field(root,"groupId")) || !Objects.equals(artifact,field(root,"artifactId")) || !Objects.equals(version,field(root,"version"))))invalid("Stored metadata coordinates do not match their repository path");
    contributions.add(new Contribution(part,root));
   }
   var xml=new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<metadata>\n");tag(xml,1,"groupId",group);tag(xml,1,"artifactId",artifact);tag(xml,1,"version",version);
   String updated=null;for(var c:contributions){String value=field(child(c.root(),"versioning"),"lastUpdated");if(value!=null){if(!value.matches("\\d{14}"))invalid("Invalid metadata lastUpdated value");if(updated==null || value.compareTo(updated)>0)updated=value;}}
   if(artifact==null)plugins(xml,contributions,group);
   else if(version==null)versions(xml,contributions,local,group,artifact,updated);
   else snapshots(xml,contributions,group,artifact,version,updated);
   xml.append("</metadata>\n");byte[] bytes=xml.toString().getBytes(StandardCharsets.UTF_8);if(bytes.length>MAX_BYTES)invalid("Generated metadata exceeds 16 MiB");
   var file=InventoryPart.T.create();file.setName("maven-metadata.xml");file.setPath(path);file.setClassifier("maven-metadata");file.setType("xml");file.setLiteral(true);file.setMetadata(true);file.setGenerated(true);file.setCanDownload(true);
   boolean browsable=candidates.stream().anyMatch(part->scope.allowed(part,RepositoryAction.browse));
   if(!local.isEmpty())browsable|=local.stream().anyMatch(a->scope.allowed(a,null));
   // Conservative: never shared-cache a projection containing a private contribution.
   file.setPubliclyDownloadable(false);
   if(!candidates.isEmpty())file.setPart(selector(candidates.get(0)));else if(!local.isEmpty()){var first=local.get(0);var n=RepositoryMetadata.T.create();n.setRepository(first.getRepository());n.setGroupId(group);n.setArtifactId(artifact);file.setPart(selector(n));}
   // Source timestamps do not track view/filter changes. Omit Last-Modified and use the generated ETag.
   describe(file,bytes);return new Projection(bytes,file,browsable);
  }catch(UnsatisfiedMaybeTunneling e){throw e;}catch(Exception e){invalid("Could not project valid Maven metadata");return null;}

        }
}
 private void versions(StringBuilder xml,List<Contribution> sources,List<Artifact> local,String group,String artifact,String updated) {
  var versions=new TreeSet<String>((a,b)->{int order=Version.parse(a).compareTo(Version.parse(b));return order==0?a.compareTo(b):order;});int count=0;
  // Native deletions must also suppress stale versions in previously uploaded Maven metadata.
  var nativeOwners=new HashSet<String>();for(var c:sources)if(RepositoryNatures.get(scope.owners.get(c.part().getRepository().getName())) instanceof NativeNature)nativeOwners.add(c.part().getRepository().getName());
  var removed=new HashSet<String>();if(!nativeOwners.isEmpty()){var seen=new HashSet<String>();for(int offset=0;;offset+=200){var events=scope.session.query().entities(EntityQueryBuilder.from(RepositoryChangeRecord.T).where().conjunction().property("owner").in(nativeOwners).property("groupId").eq(group).property("artifactId").eq(artifact).close().orderBy("sequence",com.braintribe.model.query.OrderingDirection.descending).paging(200,offset).done()).<RepositoryChangeRecord>list();for(var event:events)if(event.getVersion()!=null&&!event.getExternalInvalidation()&&seen.add(event.getOwner()+"#"+event.getVersion())&&event.getDeleted())removed.add(event.getOwner()+"#"+event.getVersion());if(events.size()<200)break;}}
  for(var c:sources)for(var element:children(child(child(c.root(),"versioning"),"versions"),"version")) {
   if(++count>MAX_ENTRIES)invalid("Too many metadata entries");String version=element.getTextContent().trim();safe(version);
   if(!removed.contains(c.part().getRepository().getName()+"#"+version)&&scope.metadataAllowed(c.part().getRepository().getName(),group,artifact,version,null,null,scope.roles))versions.add(version);
  }
  for(var a:local){if(++count>MAX_ENTRIES)invalid("Too many metadata entries");versions.add(a.getVersion());}
  xml.append("  <versioning>\n");if(!versions.isEmpty())tag(xml,2,"latest",versions.last());
  String release=versions.stream().filter(v->!v.toUpperCase(Locale.ROOT).endsWith("-SNAPSHOT")).reduce((a,b)->b).orElse(null);tag(xml,2,"release",release);
  xml.append("    <versions>\n");for(var v:versions)tag(xml,3,"version",v);xml.append("    </versions>\n");tag(xml,2,"lastUpdated",updated);xml.append("  </versioning>\n");
 }
 private void plugins(StringBuilder xml,List<Contribution> sources,String group) {
  var plugins=new LinkedHashMap<String,Winner>();int count=0;
  for(var c:sources)for(var plugin:children(child(c.root(),"plugins"),"plugin")){if(++count>MAX_ENTRIES)invalid("Too many metadata entries");String prefix=field(plugin,"prefix"),artifact=field(plugin,"artifactId");safe(prefix);safe(artifact);if(scope.metadataAllowed(c.part().getRepository().getName(),group,artifact,null,null,null,scope.roles))plugins.compute(prefix,(key,old)->{int rank=scope.metadataRank(c.part().getRepository().getName(),group,artifact,null,null,null,scope.roles);return old==null || rank<old.rank()?new Winner(plugin,rank):old;});}
  xml.append("  <plugins>\n");for(var winner:plugins.values()){var p=winner.element();xml.append("    <plugin>\n");tag(xml,3,"name",field(p,"name"));tag(xml,3,"prefix",field(p,"prefix"));tag(xml,3,"artifactId",field(p,"artifactId"));xml.append("    </plugin>\n");}xml.append("  </plugins>\n");
 }
 private void snapshots(StringBuilder xml,List<Contribution> sources,String group,String artifact,String version,String updated) {
  var entries=new LinkedHashMap<List<String>,Winner>();Element snapshot=null;int count=0;
  for(var c:sources){var versioning=child(c.root(),"versioning");if(snapshot==null)snapshot=child(versioning,"snapshot");
   for(var entry:children(child(versioning,"snapshotVersions"),"snapshotVersion")) {
    if(++count>MAX_ENTRIES)invalid("Too many metadata entries");String classifier=Objects.toString(field(entry,"classifier"),""),extension=field(entry,"extension"),value=field(entry,"value");safe(extension);safe(value);if(!classifier.isEmpty())safe(classifier);
    if(!scope.metadataAllowed(c.part().getRepository().getName(),group,artifact,version,classifier,extension,scope.roles))continue;
    entries.compute(List.of(classifier,extension),(key,old)->{int rank=scope.metadataRank(c.part().getRepository().getName(),group,artifact,version,classifier,extension,scope.roles);return old==null || rank<old.rank()?new Winner(entry,rank):old;});
   }
  }
  xml.append("  <versioning>\n");if(snapshot!=null){xml.append("    <snapshot>\n");tag(xml,3,"timestamp",field(snapshot,"timestamp"));tag(xml,3,"buildNumber",field(snapshot,"buildNumber"));tag(xml,3,"localCopy",field(snapshot,"localCopy"));xml.append("    </snapshot>\n");}
  if(!entries.isEmpty()){xml.append("    <snapshotVersions>\n");for(var winner:entries.values()){var e=winner.element();xml.append("      <snapshotVersion>\n");for(String key:List.of("classifier","extension","value","updated"))tag(xml,4,key,field(e,key));xml.append("      </snapshotVersion>\n");}xml.append("    </snapshotVersions>\n");}
  tag(xml,2,"lastUpdated",updated);xml.append("  </versioning>\n");
 }
 private static void safe(String value){if(value==null || value.length()>512)invalid("Invalid metadata coordinate");ArtifactBrowser.validateFileName(value);}
 /** Provenance survives takeover; local uploads cannot opt into the GitHub exception. */
 static boolean githubContribution(RepositoryMetadata part){
  if(part.getOrigin()!=ContentOrigin.upstream||part.getOriginUrl()==null)return false;
  try{var origin=java.net.URI.create(part.getOriginUrl());return "https".equalsIgnoreCase(origin.getScheme())&&"maven.pkg.github.com".equalsIgnoreCase(origin.getHost())&&origin.getUserInfo()==null&&origin.getPath().endsWith("/"+path(part));}catch(IllegalArgumentException invalid){return false;}
 }
 private static String path(RepositoryMetadata part){return part.getGroupId().replace('.','/')+"/"+(part.getArtifactId()==null?"":part.getArtifactId()+"/")+(part.getVersion()==null?"":part.getVersion()+"/")+part.getFileName();}
 private static Element child(Element parent,String name){if(parent==null)return null;for(var n=parent.getFirstChild();n!=null;n=n.getNextSibling())if(n instanceof Element e && e.getTagName().equals(name))return e;return null;}
 private static List<Element> children(Element parent,String name){var result=new ArrayList<Element>();if(parent!=null)for(var n=parent.getFirstChild();n!=null;n=n.getNextSibling())if(n instanceof Element e && e.getTagName().equals(name))result.add(e);return result;}
 private static String field(Element parent,String name){var node=child(parent,name);return node==null?null:node.getTextContent().trim();}
 private static void tag(StringBuilder out,int indent,String key,String value){if(value!=null)out.append("  ".repeat(indent)).append('<').append(key).append('>').append(value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")).append("</").append(key).append(">\n");}
 private static ArtifactPartAddress selector(RepositoryMetadata part){var a=ArtifactAddress.T.create();a.setRepositoryName(part.getRepository().getName());a.setGroupId(part.getGroupId());a.setArtifactId(part.getArtifactId());a.setVersion(part.getVersion());var selector=ArtifactPartAddress.T.create();selector.setArtifact(a);selector.setFileName(part.getFileName());return selector;}
 private static InventoryPart copy(InventoryPart source){var result=InventoryPart.T.create();for(var p:InventoryPart.T.getProperties())if(!Set.of("id","globalId","partition").contains(p.getName()))p.set(result,p.get(source));return result;}
 private static void describe(InventoryPart file,byte[] bytes){var hashes=new LinkedHashMap<String,String>();try{for(String algorithm:List.of("MD5","SHA-1","SHA-256","SHA-512"))hashes.put(algorithm.toLowerCase(Locale.ROOT).replace("-",""),HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(bytes)));}catch(Exception e){throw new IllegalStateException(e);}file.setChecksums(hashes);file.setSize((long)bytes.length);file.setRevision("metadata:"+hashes.get("sha256"));}
 private static void invalid(String text){var reason=dev.hiconic.pocidade.model.reason.InvalidRepositoryMetadata.T.create();reason.setText(text);throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}
}

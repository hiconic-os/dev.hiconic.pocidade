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
import java.nio.file.*;
import java.io.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.locks.Lock;
import java.util.function.*;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.*;
import com.braintribe.gm.model.security.reason.Forbidden;
import com.braintribe.model.generic.eval.Evaluator;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.resource.Resource;
import com.braintribe.model.resource.source.ResourceSource;
import com.braintribe.model.service.api.ServiceRequest;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;
import dev.hiconic.pocidade.model.reason.*;
import hiconic.rx.resource.model.api.*;

/** One publication transaction shared by modeled API and Maven PUT. No upstream write-through. */
final class RepositoryPublisher {
 private ResourceSourceAccess resources;
 RepositoryPublisher withResourceSources(ResourceSourceAccess value){resources=value;return this;}
 private final Supplier<PersistenceGmSession> sessions;
 private final Supplier<Evaluator<ServiceRequest>> storage;
 private final Lock mutation;
 private final PocidadeConfiguration config;
 private final boolean unrestricted;
 RepositoryPublisher(Supplier<PersistenceGmSession> sessions,Supplier<Evaluator<ServiceRequest>> storage,Lock mutation,PocidadeConfiguration config,boolean unrestricted){this.sessions=sessions;this.storage=storage;this.mutation=mutation;this.config=config;this.unrestricted=unrestricted;this.resources=new ResourceSourceAccess(config,storage);}
 PublicationResult publish(PublishRepositoryPart request,Set<String> roles)throws Exception {
  require(request.getData()!=null,"Publication data required");require((request.getPart()==null)!=(request.getPath()==null),"Supply exactly one structured part address or transport path");
  String path=request.getPart()==null?MavenInventory.normalize(request.getPath()):RepositoryPartAddresses.toPath(request.getPart());
  require(!path.endsWith("/"),"A file path is required");MavenPath parsed=MavenPath.parse(path);
  require(!EffectiveDescriptorService.matches(parsed)&&!(ChecksumParts.base(path)!=null&&EffectiveDescriptorService.matches(MavenPath.parse(ChecksumParts.base(path)))),"Effective descriptors are generated and cannot be uploaded");
  if(request.getPart()!=null){var a=request.getPart().getArtifact();parsed=new MavenPath(a.getGroupId(),a.getArtifactId(),a.getVersion(),parsed.file(),request.getPart() instanceof ConventionalRepositoryPartAddress?parsed.classifier():null,parsed.type(),parsed.resolved(),parsed.metadata());}
  var before=new ArtifactBrowser.Scope(sessions.get(),request.getRepositoryName(),roles,unrestricted,true);Repository expected=owner(before,request.getRepositoryName());
  if(parsed.metadata() && request.getPart()==null)authorizeUnknownMetadata(before,expected,parsed,path);else authorize(before,expected,parsed); // Before opening the upload stream.
  if(storage==null)throw new UnsatisfiedMaybeTunneling(Reasons.build(UnsupportedOperation.T).text("Resource storage is not configured").toMaybe());
  long limit=config.getMaxPublishPartBytes()==null?268435456L:config.getMaxPublishPartBytes();require(limit>0,"Invalid publication size limit");
  if(request.getData().getFileSize()!=null && request.getData().getFileSize()>limit)tooLarge(expected,path);
  Path temp=Files.createTempFile("pocidade-publication-",".part");
  try {
   var digests=new LinkedHashMap<String,MessageDigest>();for(String algorithm:List.of("MD5","SHA-1","SHA-256","SHA-512"))digests.put(algorithm,MessageDigest.getInstance(algorithm));long size=0;
   try(var input=request.getData().openStream();var output=Files.newOutputStream(temp)){byte[] bytes=new byte[65536];int read;while((read=input.read(bytes))!=-1){size+=read;if(size>limit)tooLarge(expected,path);for(var digest:digests.values())digest.update(bytes,0,read);output.write(bytes,0,read);}}
   require(request.getData().getFileSize()==null || request.getData().getFileSize()==size,"Declared publication size does not match payload");
   var hashes=new LinkedHashMap<String,String>();for(var e:digests.entrySet())hashes.put(e.getKey().toLowerCase(Locale.ROOT).replace("-",""),HexFormat.of().formatHex(e.getValue().digest()));
   for(var e:request.getExpectedChecksums().entrySet()){String algorithm=e.getKey().toLowerCase(Locale.ROOT).replace("-","");require(hashes.containsKey(algorithm),"Unsupported checksum algorithm");require(hashes.get(algorithm).equalsIgnoreCase(e.getValue()),"Publication checksum mismatch: "+algorithm);}
   if(parsed.metadata()){require(size<=16*1024*1024,"Metadata exceeds 16 MiB");MavenPath identified;try{identified=parsed.metadata(temp,path);}catch(IllegalArgumentException e){throw e;}catch(Exception e){throw new IllegalArgumentException("Invalid Maven metadata XML",e);}if(request.getPart()!=null)require(identified.equals(parsed),"Metadata coordinates do not match structured address");parsed=identified;}
   mutation.lock();
   try {
    var session=sessions.get();var scope=new ArtifactBrowser.Scope(session,request.getRepositoryName(),roles,unrestricted,true);var repo=owner(scope,request.getRepositoryName());
    require(repo.getRevision()==expected.getRevision(),"Repository configuration changed during publication; retry");authorize(scope,repo,parsed);
    Part target=StoredParts.find(session,repo,path,parsed);boolean created=target==null;StoredContent old=target instanceof RepositoryMetadata m && m.getLocalContribution()!=null?m.getLocalContribution():target;
    boolean wasLocal=old!=null && ContentOrigins.local(old,repo);
    boolean unchanged=old!=null && hashes.get("sha256").equals(old.getChecksums().get("sha256"));
    if(target!=null && !parsed.metadata() && !unchanged)conflict(repo,path,"Immutable address already contains different bytes");
    String sidecar=checksumAlgorithm(parsed.file());
    if(sidecar!=null){
     require(size<=1024,"Invalid checksum sidecar");String value=Files.readString(temp).trim();int digits=switch(sidecar){case "md5"->32;case "sha1"->40;case "sha256"->64;default->128;};require(value.matches("[a-fA-F0-9]{"+digits+"}"),"Checksum sidecar must contain one hexadecimal digest");
     String base=path.substring(0,path.length()-sidecar.length()-1);var basePart=StoredParts.find(session,repo,base,MavenPath.parse(base));
     require(ChecksumParts.algorithm(base)==null,"Checksums of checksum files are not supported");
     if(basePart!=null){if(!scope.allowed(basePart,RepositoryAction.publish))throw new UnsatisfiedMaybeTunneling(Reasons.build(Forbidden.T).text("Publication is not permitted for the checksum base content").toMaybe());}else authorize(scope,repo,MavenPath.parse(base));
     if(basePart!=null){StoredContent claim=basePart instanceof RepositoryMetadata m && m.getLocalContribution()!=null?m.getLocalContribution():basePart;require(value.equalsIgnoreCase(claim.getChecksums().get(sidecar)),"Checksum sidecar does not match the stored publication");}
     if(basePart==null){var pending=pending(session,repo,base);if(pending==null){pending=session.create(PendingChecksum.T);pending.setRepository(repo);pending.setPath(base);}String previous=pending.getChecksums().putIfAbsent(sidecar,value.toLowerCase(Locale.ROOT));require(previous==null||previous.equalsIgnoreCase(value),"Conflicting pending checksum");session.commit();}
     return result(path,false,true,size,hashes);
    } else {
     var pending=pending(session,repo,path);if(pending!=null){for(var assertion:pending.getChecksums().entrySet())if(!hashes.get(assertion.getKey()).equalsIgnoreCase(assertion.getValue()))conflict(repo,path,"Previously published checksum conflicts with uploaded bytes");session.deleteEntity(pending,com.braintribe.model.generic.manipulation.DeleteMode.ignoreReferences);}
    }

    if(target==null)target=StoredParts.create(session,repo,parsed);
    StoredContent destination=target;
    if(target instanceof RepositoryMetadata metadata){var local=metadata.getLocalContribution();if(local==null){local=session.create(MetadataContribution.T);metadata.setLocalContribution(local);}destination=local;}
    if(!unchanged || destination.getSource()==null){
     var storedSource=resources.storePart(Resource.createTransient(()->Files.newInputStream(temp)),config.getStorageId(),repo.getName(),path);
     ResourceSource supplied=storedSource,source=(ResourceSource)session.create(supplied.entityType());for(var property:supplied.entityType().getProperties())if(!Set.of("id","globalId","partition").contains(property.getName()))property.set(source,property.get(supplied));
     PayloadReferences.attach(session,destination,source);destination.setSize(size);destination.setChecksums(hashes);destination.setCreatedAt(new Date());
    }
    destination.setOrigin(ContentOrigin.local);
    if(target instanceof RepositoryMetadata metadata){if(metadata.getSource()==null || ContentOrigins.local(metadata,repo))ContentOrigins.copy(destination,metadata);}
    else {target.setOrigin(ContentOrigin.local);target.setOriginUrl(null);target.setUpstreamEtag(null);target.setUpstreamLastModified(null);if(target.getArtifact()!=null && sidecar==null){target.getArtifact().setLocallyPublished(true);target.getArtifact().setState(PublicationState.published);}}
    // Sidecars arriving first must not advertise a version without a substantive part.

    if(!unchanged || !wasLocal)RepositoryJournal.changed(session,target,false);
    session.commit();return result(path,created,unchanged,size,hashes);
   } finally {mutation.unlock();}
  }finally{Files.deleteIfExists(temp);}
 }
 private static PendingChecksum pending(PersistenceGmSession session,Repository repo,String path){return (PendingChecksum)session.query().entities(com.braintribe.model.processing.query.fluent.EntityQueryBuilder.from(PendingChecksum.T).where().conjunction().property("repository.id").eq(repo.getId()).property("path").eq(path).close().done()).first();}
 private static String checksumAlgorithm(String file){int dot=file.lastIndexOf('.');String value=dot<0?"":file.substring(dot+1);return Set.of("md5","sha1","sha256","sha512").contains(value)?value:null;}
 private Repository owner(ArtifactBrowser.Scope scope,String name){require(name!=null&&!name.isBlank(),"Repository name required");var repo=scope.owners.get(name);if(repo==null){var reason=RepositoryNotFound.T.create();reason.setRepositoryName(name);reason.setText("Writable repository not found; composite and view repositories cannot receive publications");throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}require(repo.getFormat()==PackageFormat.maven && RepositoryNatures.stored(repo)!=null,"A physical Maven repository is required");return repo;}
 private static void authorizeUnknownMetadata(ArtifactBrowser.Scope scope,Repository repo,MavenPath parsed,String path){
  if(scope.allowed(parsed.candidate(repo),RepositoryAction.publish))return;
  String parent=path.substring(0,path.lastIndexOf('/'));String[] segments=parent.split("/");
  for(int tail=0;tail<=2 && segments.length>tail;tail++){
   var possible=new MavenPath(String.join(".",Arrays.copyOf(segments,segments.length-tail)),tail==0?null:segments[segments.length-tail],tail<2?null:segments[segments.length-1],parsed.file(),null,null,null,true);
   if(scope.allowed(possible.candidate(repo),RepositoryAction.publish))return;
  }
  authorize(scope,repo,parsed);
 }
 private static void authorize(ArtifactBrowser.Scope scope,Repository repo,MavenPath parsed){if(!scope.allowed(parsed.candidate(repo),RepositoryAction.publish))throw new UnsatisfiedMaybeTunneling(Reasons.build(Forbidden.T).text("Publication is not permitted for these coordinates").toMaybe());}
 private static PublicationResult result(String path,boolean created,boolean unchanged,long size,Map<String,String> hashes){var r=PublicationResult.T.create();r.setPath(path);r.setCreated(created);r.setUnchanged(unchanged);r.setSize(size);r.setChecksums(hashes);r.setOrigin(ContentOrigin.local);return r;}
 private static void require(boolean condition,String message){if(!condition)throw new IllegalArgumentException(message);}
 private static void conflict(Repository repo,String path,String text){var reason=PublicationConflict.T.create();reason.setRepositoryName(repo.getName());reason.setPath(path);reason.setText(text);throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}
 private static void tooLarge(Repository repo,String path){var reason=PublicationTooLarge.T.create();reason.setRepositoryName(repo.getName());reason.setPath(path);reason.setText("Publication exceeds the configured size limit");throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}
}

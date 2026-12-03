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
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import com.braintribe.gm.model.reason.essential.NotFound;
import com.braintribe.gm.model.security.reason.Forbidden;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.reason.RepositoryNotFound;

/** Logical coordinate projection, not a persisted filesystem. Only API processors access storage/policy. */
final class MavenInventory {
    private final ArtifactBrowser.Scope scope;
    private final Map<List<String>,Artifact> artifacts=new HashMap<>();
    private final Map<String,InventoryEntry> children=new HashMap<>();
    private final Map<String,Integer> priority=new HashMap<>();
    private final Map<String,Integer> chosen=new HashMap<>();
    private record Location(String groupId,String artifactId,String version) {}
    private final Set<Location> locations=new HashSet<>();
    private final java.util.function.Function<String,InventoryPart> metadata;
    private final java.util.function.Function<InventoryLocation,InventoryPart> effective;
    private InventoryPart file;
    private int filePriority=Integer.MAX_VALUE;
    private String path,prefix;
    private boolean explicitDirectory,exists,visibleDirectory;
    MavenInventory(ArtifactBrowser.Scope scope){this(scope,null);}
    MavenInventory(ArtifactBrowser.Scope scope,java.util.function.Function<String,InventoryPart> metadata){this(scope,metadata,null);}
    MavenInventory(ArtifactBrowser.Scope scope,java.util.function.Function<String,InventoryPart> metadata,java.util.function.Function<InventoryLocation,InventoryPart> effective){this.effective=effective;this.scope=scope;this.metadata=metadata;int i=0;for(String owner:scope.owners.keySet())priority.put(owner,i++);}
    RepositoryInventory inspect(ListRepositoryPath request) {return inspect(request,null);}
    /** Non-null coordinates are an internal, already-admitted artifact inventory, not a public folder interpretation. */
    RepositoryInventory inspect(ListRepositoryPath request,ArtifactCoordinates coordinates) {
        if(request.getRepositoryName()==null || request.getRepositoryName().isBlank())throw new IllegalArgumentException("Repository name required");
        var repository=scope.entrypoints.get(request.getRepositoryName());
        if(repository==null){var reason=RepositoryNotFound.T.create();reason.setRepositoryName(request.getRepositoryName());reason.setText("Repository not found");throw new UnsatisfiedMaybeTunneling(reason.asMaybe());}
        if(repository.getFormat()!=PackageFormat.maven)throw new IllegalArgumentException("This endpoint requires a Maven repository");
        String raw=Objects.toString(request.getPath(),"");explicitDirectory=raw.endsWith("/");path=normalize(raw);prefix=path.isEmpty()?"":path+"/";
        // Exact part lookups use physical coordinate keys. Folder and ambiguous paths retain the full projection below.
        if(!explicitDirectory && !path.isEmpty()){
            MavenPath parsed=null;try{parsed=MavenPath.parse(path);}catch(IllegalArgumentException ignored){/* A directory need not be a valid file address. */}
            if(parsed!=null)for(var owner:scope.owners.values()){
                var part=scope.find(owner,path,parsed);
                if(part!=null)accept(part,path.substring(0,path.lastIndexOf('/')+1),owner.getName());
            }
            if(file!=null){var result=RepositoryInventory.T.create();result.setRepositoryName(request.getRepositoryName());result.setPath(path);result.setFile(file);return result;}
        }
        java.util.function.BiPredicate<Artifact,List<Part>> visitor=(artifact,parts)->{
            String base=artifact.getGroupId().replace('.','/')+"/"+artifact.getArtifactId()+"/"+artifact.getVersion()+"/";
            if(coveredFolder(base,artifact.getGroupId(),artifact.getArtifactId(),artifact.getVersion()))return true;
            if(parts.isEmpty()) {boolean visible=scope.allowed(artifact,null);directory(base,visible);if(visible)locate(artifact.getGroupId(),artifact.getArtifactId(),artifact.getVersion());}
            for(Part part:parts)accept(part,base,artifact.getRepository().getName());return true;
        };
        if(coordinates==null)scope.scanPath(path,visitor);else scope.scan(coordinates.getGroupId(),coordinates.getArtifactId(),coordinates.getVersion(),visitor);
        if(coordinates!=null)for(var owner:scope.owners.values()){
            var address=ArtifactAddress.T.create();address.setRepositoryName(owner.getName());address.setGroupId(coordinates.getGroupId());address.setArtifactId(coordinates.getArtifactId());address.setVersion(coordinates.getVersion());
            for(var part:scope.named(address))accept(part,prefix,owner.getName());
        }
        List<NamedPart> cachedNamed=null;
        if(coordinates==null&&scope.memory!=null){cachedNamed=new ArrayList<>();for(var owner:scope.owners.values())cachedNamed.addAll(scope.memory.browseNamed(owner,path));}
        int offset=0;
        while(coordinates==null && !scope.owners.isEmpty()) {
            var builder=EntityQueryBuilder.from(NamedPart.T).where().conjunction().property("repository.id").in(scope.owners.values().stream().map(r->(Object)r.getId()).collect(java.util.stream.Collectors.toSet()));
            MavenPathCandidates.constrain(builder,path,true);
            List<NamedPart> batch=cachedNamed==null?scope.readQueries().entities(builder.close().orderBy("id").paging(200,offset).done()).list():new ArrayList<>(cachedNamed.subList(Math.min(offset,cachedNamed.size()),Math.min(offset+200,cachedNamed.size())));
            int loaded=batch.size();
            if(path.isEmpty())batch=new ArrayList<>(batch.stream().filter(part->!coveredFolder(part.getGroupId().replace('.','/')+"/"+(part.getArtifactId()==null?"":part.getArtifactId()+"/")+(part.getVersion()==null?"":part.getVersion()+"/"),part.getGroupId(),part.getArtifactId(),part.getVersion())).toList());
            if(scope.graphs!=null){
                var details=new ArrayList<NamedPart>();var folders=new ArrayList<NamedPart>();
                for(var part:batch){String full=part.getGroupId().replace('.','/')+"/"+(part.getArtifactId()==null?"":part.getArtifactId()+"/")+(part.getVersion()==null?"":part.getVersion()+"/")+part.getFileName();
                    boolean direct=full.equals(path)||full.startsWith(prefix)&&full.substring(prefix.length()).indexOf('/')<0;(direct?details:folders).add(part);}
                batch=scope.graphs.parts(scope.session,details);batch.addAll(scope.graphs.visibility(scope.session,folders));
            }
            for(NamedPart part:batch) {
                String base=part.getGroupId().replace('.','/')+"/"+(part.getArtifactId()==null?"":part.getArtifactId()+"/")+(part.getVersion()==null?"":part.getVersion()+"/");
                accept(part,base,part.getRepository().getName());
            }
            if(loaded<200)break;offset+=loaded;
        }
        if(metadata!=null && (explicitDirectory || file==null)) {
            var generated=metadata.apply(prefix+"maven-metadata.xml");
            if(generated!=null){children.put("maven-metadata.xml",generated);visibleDirectory=true;exists=true;}
        }
        var result=RepositoryInventory.T.create();result.setRepositoryName(request.getRepositoryName());
        if(file!=null && !explicitDirectory){result.setPath(path);result.setFile(file);return result;}
        result.setDirectory(true);result.setPath(prefix);
        if(locations.size()==1){var value=locations.iterator().next();var location=InventoryLocation.T.create();location.setGroupId(value.groupId());location.setArtifactId(value.artifactId());location.setVersion(value.version());result.setLocation(location);}
        if(children.isEmpty() && !visibleDirectory) {
            var rootAddress=new RepositoryPolicies.Address(null,null,null,null,null);
            boolean rootAllowed=scope.unrestricted || scope.paths.values().stream().flatMap(List::stream).anyMatch(branch->branch.repositories().stream().allMatch(repo->RepositoryPolicies.decide(scope.global,repo.getRules(),scope.roles,RepositoryAction.browse,rootAddress).allowed()));
            if((path.isEmpty() && !rootAllowed) || exists) {
                if(!rootAllowed || !path.isEmpty())throw new UnsatisfiedMaybeTunneling(com.braintribe.gm.model.reason.Reasons.build(Forbidden.T).text("Repository path is not accessible: "+path).toMaybe());
            } else if(!path.isEmpty())throw new UnsatisfiedMaybeTunneling(com.braintribe.gm.model.reason.Reasons.build(NotFound.T).text("Repository path not found: "+path).toMaybe());
        }
        if(coordinates==null && effective!=null && result.getLocation()!=null && result.getLocation().getVersion()!=null){var value=effective.apply(result.getLocation());if(value!=null)children.put(value.getName(),value);}
        // Prepare conveys each base part's checksums directly; enumerating derived sidecars multiplies the payload.
        if(coordinates==null && request.getIncludeChecksums())ChecksumParts.list(children);
        var entries=new ArrayList<>(children.values());entries.sort(Comparator.comparing((InventoryEntry e)->!(e instanceof InventoryFolder)).thenComparingInt(e->e instanceof InventoryPart part?ArtifactBrowser.naturalRank(part.getClassifier(),part.getType(),part.getMetadata(),part.getLiteral()):0).thenComparing(InventoryEntry::getName));
        int start=Math.min(request.getPageOffset(),entries.size());int end=request.getPageLimit()==0?entries.size():(int)Math.min(entries.size(),(long)start+request.getPageLimit());
        result.setCompletePartInventory(start==0 && end==entries.size() && entries.stream().noneMatch(e->e instanceof InventoryFolder) && !scope.owners.isEmpty() && scope.owners.values().stream().allMatch(r->RepositoryNatures.get(r) instanceof NativeNature));
        result.setEntries(new ArrayList<>(entries.subList(start,end)));result.setHasMore(end<entries.size());return result;
    }
    public static String normalize(String path) {
        String value=path.startsWith("/")?path.substring(1):path;
        if(value.endsWith("/"))value=value.substring(0,value.length()-1);
        if(value.length()>2048)throw new IllegalArgumentException("Repository path too long");
        if(!value.isEmpty())for(String segment:value.split("/",-1))ArtifactBrowser.validateFileName(segment);
        return value;
    }
    private void directory(String full,boolean visible) {
        if(full.equals(prefix) && visible)visibleDirectory=true;
        if(full.equals(prefix) || full.startsWith(prefix))exists=true;
        if(!visible || !full.startsWith(prefix) || full.equals(prefix))return;
        String next=full.substring(prefix.length()).split("/",2)[0];folder(next);
    }
    private void locate(String group,String artifact,String version) {
        if(path.isEmpty())return;
        String groupPath=group.replace('.','/');
        if(groupPath.equals(path) || groupPath.startsWith(prefix))locations.add(new Location(path.replace('/','.'),null,null));
        if(artifact!=null) {
            String artifactPath=groupPath+"/"+artifact;
            if(artifactPath.equals(path))locations.add(new Location(group,artifact,null));
            if(version!=null && (artifactPath+"/"+version).equals(path))locations.add(new Location(group,artifact,version));
        }
    }
    private void folder(String name) {
        if(name.isEmpty())return;String key=name+"/";
        children.computeIfAbsent(key,k->{var folder=InventoryFolder.T.create();folder.setName(name);folder.setPath(prefix+key);return folder;});
    }
    // Skip a proven immediate folder only when this entry cannot introduce another group/artifact interpretation.
    private boolean coveredFolder(String base,String group,String artifact,String version){
        if(!base.startsWith(prefix)||base.equals(prefix))return false;
        String relative=base.substring(prefix.length());int slash=relative.indexOf('/');
        if(slash<=0||!children.containsKey(relative.substring(0,slash)+"/"))return false;
        if(path.isEmpty())return true;
        String groupPath=group.replace('.','/');
        if(groupPath.equals(path)||groupPath.startsWith(prefix))return locations.contains(new Location(path.replace('/','.'),null,null));
        if(artifact!=null){String artifactPath=groupPath+"/"+artifact;if(artifactPath.equals(path))return locations.contains(new Location(group,artifact,null));if(version!=null&&(artifactPath+"/"+version).equals(path))return locations.contains(new Location(group,artifact,version));}
        return true;
    }
    private void accept(Part part,String base,String owner) {
        if(part instanceof NamedPart named){if(coveredFolder(base,named.getGroupId(),named.getArtifactId(),named.getVersion()))return;}
        else {var artifact=part.getArtifact();if(coveredFolder(base,artifact.getGroupId(),artifact.getArtifactId(),artifact.getVersion()))return;}
        if(!scope.eligible(part))return;
        String full=base+ArtifactBrowser.fileName(part);boolean exact=full.equals(path) && !explicitDirectory;
        if(exact || full.startsWith(prefix))exists=true;
        boolean visible=scope.allowed(part,RepositoryAction.browse),download=scope.allowed(part,RepositoryAction.download);
        if(exact && (visible || download)) {
            int rank=Math.min(scope.rank(part,RepositoryAction.browse),scope.rank(part,RepositoryAction.download));if(rank<filePriority){file=info(part,full,owner,download);filePriority=rank;}
        }
        if(visible) {
            if(part instanceof NamedPart named)locate(named.getGroupId(),named.getArtifactId(),named.getVersion());
            else {var artifact=part.getArtifact();locate(artifact.getGroupId(),artifact.getArtifactId(),artifact.getVersion());}
        }
        if(!visible || !full.startsWith(prefix))return;
        String relative=full.substring(prefix.length());int slash=relative.indexOf('/');
        if(slash>=0){folder(relative.substring(0,slash));return;}
        int rank=scope.rank(part,RepositoryAction.browse);if(rank>=chosen.getOrDefault(relative,Integer.MAX_VALUE))return;
        children.put(relative,info(part,full,owner,download));chosen.put(relative,rank);
    }
    private InventoryPart info(Part part,String full,String owner,boolean download) {
        var address=ArtifactAddress.T.create();address.setRepositoryName(owner);
        if(part instanceof NamedPart named){address.setGroupId(named.getGroupId());address.setArtifactId(named.getArtifactId());address.setVersion(named.getVersion());}
        else {address.setGroupId(part.getArtifact().getGroupId());address.setArtifactId(part.getArtifact().getArtifactId());address.setVersion(part.getArtifact().getVersion());}
        var selector=ArtifactPartAddress.T.create();selector.setArtifact(address);
        if(part instanceof NamedPart)selector.setFileName(ArtifactBrowser.fileName(part));
        else {selector.setClassifier(part.getClassifier());selector.setType(part.getType());selector.setResolvedVersion(part.getResolvedVersion());}
        var entry=InventoryPart.T.create();entry.setName(ArtifactBrowser.fileName(part));entry.setPath(full);entry.setPart(selector);
        entry.setClassifier(ArtifactBrowser.classifier(part));entry.setType(ArtifactBrowser.type(part));entry.setLiteral(part instanceof NamedPart);entry.setMetadata(part instanceof RepositoryMetadata);
        entry.setSize(part.getSize());entry.setCreatedAt(part.getCreatedAt());entry.setChecksums(new HashMap<>(part.getChecksums()));entry.setCanDownload(download);entry.setRevision(ArtifactBrowser.revision(part));
        entry.setPubliclyDownloadable(scope.allowed(part,RepositoryAction.download,Set.of()));
        Artifact artifact=part instanceof NamedPart named
            ?named.getArtifactId()==null || named.getVersion()==null?null:artifacts.computeIfAbsent(List.of(owner,named.getGroupId(),named.getArtifactId(),named.getVersion()),key->
                (Artifact)scope.readQueries().entities(EntityQueryBuilder.from(Artifact.T).where().conjunction()
                    .property("repository.id").eq(scope.owners.get(owner).getId()).property(Artifact.groupId).eq(named.getGroupId())
                    .property(Artifact.artifactId).eq(named.getArtifactId()).property(Artifact.version).eq(named.getVersion()).close().paging(1,0).done()).first())
            :part.getArtifact();
        entry.setImmutable(artifact!=null && artifact.getState()==PublicationState.published
            && !artifact.getVersion().toUpperCase(Locale.ROOT).endsWith("-SNAPSHOT") && !(part instanceof RepositoryMetadata)
            && !ArtifactBrowser.fileName(part).startsWith("maven-metadata"));
        return entry;
    }
}

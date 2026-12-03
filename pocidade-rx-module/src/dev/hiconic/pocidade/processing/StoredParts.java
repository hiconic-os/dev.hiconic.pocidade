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
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;
final class StoredParts {
    static Part create(PersistenceGmSession s,Repository repo,MavenPath path) {
        Artifact artifact=null;
        if(path.version()!=null && !path.metadata()) {
            artifact=(Artifact)s.query().entities(EntityQueryBuilder.from(Artifact.T).where().conjunction().property("repository.id").eq(repo.getId()).property(Artifact.groupId).eq(path.group()).property(Artifact.artifactId).eq(path.artifact()).property(Artifact.version).eq(path.version()).close().done()).first();
            if(artifact==null){artifact=s.create(Artifact.T);artifact.setRepository(repo);artifact.setGroupId(path.group());artifact.setArtifactId(path.artifact());artifact.setVersion(path.version());artifact.setState(PublicationState.staging);}
        }
        if(path.classifier()!=null){var part=s.create(Part.T);part.setArtifact(artifact);part.setClassifier(path.classifier());part.setType(path.type());part.setResolvedVersion(path.resolved());return part;}
        NamedPart part=path.metadata()?s.create(RepositoryMetadata.T):s.create(NamedPart.T);part.setArtifact(artifact);part.setRepository(repo);part.setGroupId(path.group());part.setArtifactId(path.artifact());part.setVersion(path.version());part.setFileName(path.file());return part;
    }
    static Part find(PersistenceGmSession s,Repository owner,String requested,MavenPath parsed) {
        if(parsed.version()!=null) {
            List<Part> parts=s.query().entities(EntityQueryBuilder.from(Part.T).where().conjunction().property("artifact.repository.id").eq(owner.getId()).property("artifact.groupId").eq(parsed.group()).property("artifact.artifactId").eq(parsed.artifact()).property("artifact.version").eq(parsed.version()).close().done()).list();
            for(Part part:parts)if(ArtifactBrowser.fileName(part).equals(parsed.file()))return part;
        }
        // Most calls hit the parsed coordinates immediately. Keep the other legal boundaries for
        // group metadata and literal version metadata, without hydrating every same-named file.
        record Coordinates(String group,String artifact,String version){}
        var coordinates=new LinkedHashSet<Coordinates>();coordinates.add(new Coordinates(parsed.group(),parsed.artifact(),parsed.version()));
        String[] pieces=requested.split("/");int parents=pieces.length-1;
        for(int groupLength=Math.max(1,parents-2);groupLength<=parents;groupLength++){
            int remaining=parents-groupLength;
            coordinates.add(new Coordinates(String.join(".",Arrays.copyOf(pieces,groupLength)),remaining>=1?pieces[groupLength]:null,remaining==2?pieces[groupLength+1]:null));
        }
        for(var address:coordinates){
            NamedPart part=s.query().entities(EntityQueryBuilder.from(NamedPart.T).where().conjunction()
                .property("repository.id").eq(owner.getId()).property(NamedPart.groupId).eq(address.group())
                .property(NamedPart.artifactId).eq(address.artifact()).property(NamedPart.version).eq(address.version())
                .property(NamedPart.fileName).eq(parsed.file()).close().paging(1,0).done()).first();
            if(part!=null){String full=part.getGroupId().replace('.','/')+"/"+(part.getArtifactId()==null?"":part.getArtifactId()+"/")+(part.getVersion()==null?"":part.getVersion()+"/")+part.getFileName();if(full.equals(requested))return part;}
        }
        return null;
    }
}

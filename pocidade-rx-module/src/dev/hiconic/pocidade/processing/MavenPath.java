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
import java.util.regex.*;
import java.nio.file.Path;
import javax.xml.parsers.DocumentBuilderFactory;
import dev.hiconic.pocidade.model.*;

/** Coordinate addressing plus literal filenames; every parsed address must round-trip to the requested path. */
record MavenPath(String group,String artifact,String version,String file,String classifier,String type,String resolved,boolean metadata) {
    static MavenPath parse(String path) {
        String[] pieces=path.split("/");if(pieces.length<2)throw new IllegalArgumentException("A Maven file path is required");
        String file=pieces[pieces.length-1];boolean meta=file.startsWith("maven-metadata") && (file.endsWith(".xml") || file.contains(".xml."));
        int parent=pieces.length-1;
        if(meta && parent==1)return new MavenPath(pieces[0],null,null,file,null,null,null,file.equals("maven-metadata.xml"));
        boolean gav=!meta || parent>=3 && pieces[parent-1].endsWith("-SNAPSHOT");
        if(gav && parent<3)throw new IllegalArgumentException("A group/artifact/version file path is required");
        String version=gav?pieces[parent-1]:null,artifact=pieces[gav?parent-2:parent-1];
        String group=String.join(".",Arrays.copyOf(pieces,gav?parent-2:parent-1));
        if(group.isBlank())throw new IllegalArgumentException("Maven group required");
        String classifier=null,type=null,resolved=version;
        if(!meta && version!=null) {
            String prefix=artifact+"-"+version;
            if(version.endsWith("-SNAPSHOT") && !file.startsWith(prefix)) {
                var matcher=Pattern.compile("^"+Pattern.quote(artifact+"-"+version.substring(0,version.length()-9))+"-(\\d{8}\\.\\d{6}-\\d+)(?=[.-])").matcher(file);
                if(matcher.find()){resolved=version.substring(0,version.length()-9)+"-"+matcher.group(1);prefix=artifact+"-"+resolved;}
            }
            if(file.startsWith(prefix)) {
                String tail=file.substring(prefix.length());int dot=tail.indexOf('.');
                if(dot>=0 && dot<tail.length()-1 && (dot==0 || tail.startsWith("-") && dot>1)){classifier=dot==0?"":tail.substring(1,dot);type=tail.substring(dot+1);}
            }
        }
        return new MavenPath(group,artifact,version,file,classifier,type,resolved,meta && file.equals("maven-metadata.xml"));
    }
    MavenPath metadata(Path data,String requested)throws Exception {
        return metadata(data,requested,false);
    }
    MavenPath metadata(Path data,String requested,boolean githubFlattenedIdentity)throws Exception {
        if(!metadata)return this;
        var factory=DocumentBuilderFactory.newInstance();factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);factory.setFeature("http://xml.org/sax/features/external-general-entities",false);factory.setFeature("http://xml.org/sax/features/external-parameter-entities",false);factory.setXIncludeAware(false);factory.setExpandEntityReferences(false);
        var builder=factory.newDocumentBuilder();builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler());var root=builder.parse(data.toFile()).getDocumentElement();
        if(!root.getTagName().equals("metadata"))throw new IllegalArgumentException("Upstream metadata has no metadata root");
        if(root.getElementsByTagName("*").getLength()>500000)throw new IllegalArgumentException("Too many metadata elements");
        for(String tag:List.of("version","artifactId","prefix","extension","classifier","value")){
            var entries=root.getElementsByTagName(tag);if(entries.getLength()>100000)throw new IllegalArgumentException("Too many metadata entries");
            for(int i=0;i<entries.getLength();i++){
                String value=entries.item(i).getTextContent().trim();if(tag.equals("classifier") && value.isEmpty())continue;
                if(value.isBlank() || value.length()>512)throw new IllegalArgumentException("Invalid metadata coordinate");ArtifactBrowser.validateFileName(value);
                if(tag.equals("version"))com.braintribe.model.version.Version.parse(value);
            }
        }
        var updates=root.getElementsByTagName("lastUpdated");for(int i=0;i<updates.getLength();i++)if(!updates.item(i).getTextContent().trim().matches("\\d{14}"))throw new IllegalArgumentException("Invalid metadata lastUpdated value");
        java.util.function.Function<String,String> field=name->{for(var node=root.getFirstChild();node!=null;node=node.getNextSibling())if(node instanceof org.w3c.dom.Element e && e.getTagName().equals(name))return e.getTextContent().trim();return null;};
        String g=field.apply("groupId"),a=field.apply("artifactId"),v=field.apply("version");
        if(g==null || g.isBlank()){g=requested.substring(0,requested.lastIndexOf('/')).replace('/','.');a=null;v=null;}
        var parsed=new MavenPath(g,a,v,file,null,null,null,true);
        // GitHub derives Maven identities from a flattened dotted package name. For artifactIds
        // containing dots it may put part of the artifactId in groupId. The requested GA remains
        // the authority; only an identical flattened identity from an explicitly GitHub source qualifies.
        if(githubFlattenedIdentity && !parsed.path().equals(requested) && githubCoordinatesMatch(group,artifact,version,g,a,v) && path().equals(requested))
            return new MavenPath(group,artifact,null,file,null,null,null,true);
        if(!parsed.path().equals(requested))throw new IllegalArgumentException("Upstream metadata coordinates do not match its path");return parsed;
    }
    static boolean githubCoordinatesMatch(String group,String artifact,String version,String actualGroup,String actualArtifact,String actualVersion){
        return version==null && actualVersion==null && group!=null && artifact!=null && artifact.contains(".") && actualGroup!=null && actualArtifact!=null
            && (group+"."+artifact).equals(actualGroup+"."+actualArtifact);
    }
    String path(){return group.replace('.','/')+"/"+(artifact==null?"":artifact+"/")+(version==null?"":version+"/")+file;}
    Part candidate(Repository repository) {
        if(classifier!=null){var a=Artifact.T.create();a.setRepository(repository);a.setGroupId(group);a.setArtifactId(artifact);a.setVersion(version);var part=Part.T.create();part.setArtifact(a);part.setClassifier(classifier);part.setType(type);part.setResolvedVersion(resolved);return part;}
        NamedPart part=metadata?RepositoryMetadata.T.create():NamedPart.T.create();part.setRepository(repository);part.setGroupId(group);part.setArtifactId(artifact);part.setVersion(version);part.setFileName(file);return part;
    }
}

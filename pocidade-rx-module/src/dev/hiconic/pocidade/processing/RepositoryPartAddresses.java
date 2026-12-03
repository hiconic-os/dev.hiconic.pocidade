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
import dev.hiconic.pocidade.model.api.*;
/** One boundary adapter from explicit logical identities to the existing Maven HTTP/download path. */
public final class RepositoryPartAddresses {
 private RepositoryPartAddresses(){}
 public static String toPath(RepositoryPartAddress part){
  require(part!=null&&part.getArtifact()!=null,"Part coordinates required");var artifact=part.getArtifact();
  String group=artifact.getGroupId(),name=artifact.getArtifactId(),version=artifact.getVersion();
  require(group!=null&&!group.isBlank(),"GroupId required");for(String segment:group.split("\\.",-1))segment(segment,"GroupId segment");
  String path=group.replace('.','/')+"/";
  if(name!=null){segment(name,"ArtifactId");path+=name+"/";}
  if(version!=null){require(name!=null,"A version requires an artifactId");segment(version,"Version");require(version.chars().noneMatch(c->"[],()".indexOf(c)>=0),"An exact version is required, not a range");path+=version+"/";}
  if(part instanceof NamedRepositoryPartAddress named){segment(named.getFileName(),"Filename");return path+named.getFileName();}
  if(part instanceof ConventionalRepositoryPartAddress normal){
   require(name!=null&&version!=null,"Conventional parts require artifactId and version");segment(normal.getType(),"Part type");String classifier=normal.getClassifier();if(classifier!=null&&!classifier.isEmpty())segment(classifier,"Classifier");
   String resolved=normal.getResolvedVersion();
   if(resolved==null)resolved=version;else{segment(resolved,"Resolved version");if(!resolved.equals(version)){
    require(version.endsWith("-SNAPSHOT"),"Only snapshots may override the filename version");String base=version.substring(0,version.length()-9);
    require(resolved.startsWith(base+"-")&&resolved.substring(base.length()+1).matches("\\d{8}\\.\\d{6}-\\d+"),"Invalid timestamped snapshot version");
   }}
   return path+name+"-"+resolved+(classifier==null||classifier.isEmpty()?"":"-"+classifier)+"."+normal.getType();
  }
  throw new IllegalArgumentException("Unsupported part address type");
 }
 private static void segment(String value,String label){require(value!=null&&!value.isBlank(),label+" required");ArtifactBrowser.validateFileName(value);}
 private static void require(boolean condition,String message){if(!condition)throw new IllegalArgumentException(message);}
}

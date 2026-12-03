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
import dev.hiconic.pocidade.model.api.ArtifactCoordinateSuggestions;
/** Streaming completion over authorized known content; response size never determines uniqueness. */
final class ArtifactCoordinateCompletion {
 private final String prefix,head,group,artifact,version;private final int colon,hash;
 private final Candidates groups=new Candidates(),coordinates=new Candidates(),groupCoordinates=new Candidates(),fullCoordinates=new Candidates();
 ArtifactCoordinateCompletion(String input){
  prefix=Objects.toString(input,"").trim().toLowerCase(Locale.ROOT);
  if(prefix.length()>256)throw new IllegalArgumentException("Completion prefix exceeds 256 characters");
  hash=prefix.indexOf('#');head=hash<0?prefix:prefix.substring(0,hash);colon=head.indexOf(':');
  group=colon<0?null:head.substring(0,colon);artifact=colon<0?head:head.substring(colon+1);version=hash<0?"":prefix.substring(hash+1);
 }
 String exactGroup(){return group;}
 String exactArtifact(){return hash>=0&&colon>=0?artifact:null;}
 void accept(String g,String a,String v){
  String gl=g.toLowerCase(Locale.ROOT),al=a.toLowerCase(Locale.ROOT),base=g+":"+a;
  if(colon<0&&hash<0&&gl.startsWith(prefix)){groups.add(g+":");groupCoordinates.add(base+"#"+v);}
  if(colon>=0&&!gl.equals(group))return;
  if(hash>=0){if(!al.equals(artifact)||!v.toLowerCase(Locale.ROOT).startsWith(version))return;coordinates.add(base+"#"+v);fullCoordinates.add(base+"#"+v);}
  else if(colon>=0?al.startsWith(artifact):al.contains(artifact)){coordinates.add(base+"#");fullCoordinates.add(base+"#"+v);}
 }
 ArtifactCoordinateSuggestions result(){
  boolean grouped=colon<0&&hash<0&&groups.first!=null;
  var result=(grouped?groups:coordinates).result();var full=(grouped?groupCoordinates:fullCoordinates).result();
  result.setCommonPrefix(full.getCommonPrefix());result.setUnique(full.getUnique());return result;
 }
 private static final class Candidates {
  final TreeSet<String> sample=new TreeSet<>();String first,common;boolean different,more;
  void add(String value){
   if(first==null){first=value;common=value;}else {different|=!first.equals(value);int i=0;while(i<common.length()&&i<value.length()&&common.charAt(i)==value.charAt(i))i++;common=common.substring(0,i);}
   sample.add(value);if(sample.size()>12){sample.pollLast();more=true;}
  }
  ArtifactCoordinateSuggestions result(){var result=ArtifactCoordinateSuggestions.T.create();result.setSuggestions(new ArrayList<>(sample));result.setCommonPrefix(common==null?"":common);result.setUnique(first!=null&&!different);result.setHasMore(more);return result;}
 }
}

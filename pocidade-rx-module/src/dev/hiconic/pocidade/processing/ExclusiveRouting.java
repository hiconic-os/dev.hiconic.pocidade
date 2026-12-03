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
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
/** Select at delegation boundaries, retaining a selected composite's own internal composition. */
final class ExclusiveRouting {
 interface Finding {boolean test(ArtifactBrowser.Scope scope);}
 static ArtifactBrowser.Scope select(ArtifactBrowser.Scope scope,String root,String group,String artifact,Finding finding){
  if(group==null||artifact==null)return scope;
  Repository repository=scope.paths.values().stream().flatMap(List::stream).flatMap(b->b.repositories().stream()).filter(r->r.getName().equals(root)).findFirst().orElse(null);
  return repository==null?scope:select(scope,repository,List.of(root),finding);
 }
 private static ArtifactBrowser.Scope select(ArtifactBrowser.Scope scope,Repository repository,List<String> prefix,Finding finding){
  var view=RepositoryNatures.view(repository);
  if(view!=null)return select(scope,view.getBase(),append(prefix,view.getBase().getName()),finding);
  var composite=RepositoryNatures.composite(repository);if(composite==null)return scope;
  var merged=new ArrayList<ArtifactBrowser.Scope>();
  // Explicit list order among exclusive delegates; merging delegates contribute only in fallback.
  for(var edge:composite.getDelegates()){
   if(Boolean.FALSE.equals(edge.getExclusive()))continue;
   var child=edge.getRepository();var childPrefix=append(prefix,child.getName());var candidate=scope.subtree(childPrefix,edge);
   if(candidate.owners.isEmpty())continue;
   candidate=select(candidate,child,childPrefix,finding);
   if(!candidate.owners.isEmpty()&&finding.test(candidate))return candidate;
  }
  for(var edge:composite.getDelegates())if(Boolean.FALSE.equals(edge.getExclusive())){
   var child=edge.getRepository();var childPrefix=append(prefix,child.getName());var candidate=scope.subtree(childPrefix,edge);
   if(!candidate.owners.isEmpty())merged.add(select(candidate,child,childPrefix,finding));
  }
  return scope.union(merged);
 }
 private static List<String> append(List<String> prefix,String name){var result=new ArrayList<>(prefix);result.add(name);return result;}
}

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
import java.util.function.Predicate;
import dev.hiconic.pocidade.model.*;
/** Source consent and consumer opt-in are independent, per edge, read-only and non-transitive. */
final class RepositoryDelegation {
 record Check(Repository repository,String consumer,boolean delegated){}
 static List<Check> checks(List<Repository> chain,List<RepositoryDelegate> edges,RepositoryAction action){
  var result=new ArrayList<Check>();
  for(int i=0;i<chain.size();i++){
   var source=chain.get(i);Repository consumer=i==0?null:chain.get(i-1);boolean delegated=false;
   if(consumer!=null&&(action==RepositoryAction.browse||action==RepositoryAction.download)){
    var nature=RepositoryNatures.get(consumer);
    boolean opted=nature instanceof ViewNature view&&view.getUseDelegatedAccess()||nature instanceof CompositeNature composite&&edges.stream().anyMatch(edge->edge.getRepository().getName().equals(source.getName())&&composite.getDelegates().contains(edge)&&edge.getUseDelegatedAccess());
    delegated=opted&&source.getDelegatedReadConsumerIds().contains(Objects.toString(consumer.getId(),""));
   }
   result.add(new Check(source,consumer==null?null:consumer.getName(),delegated));
  }
  return List.copyOf(result);
 }
 static boolean allowed(List<Repository> chain,List<RepositoryDelegate> edges,RepositoryAction action,Predicate<Repository> userPermission){
  return checks(chain,edges,action).stream().allMatch(check->check.delegated()||userPermission.test(check.repository()));
 }
}

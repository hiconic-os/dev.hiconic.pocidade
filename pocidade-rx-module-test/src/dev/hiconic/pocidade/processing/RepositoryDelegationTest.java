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
import org.junit.Test;
import static org.junit.Assert.*;
import dev.hiconic.pocidade.model.*;
public class RepositoryDelegationTest {
 private Repository repository(String name,RepositoryNature nature){var r=Repository.T.create();r.setName(name);r.setId(name+"-stable-id");r.setNature(nature);return r;}
 private RepositoryDelegate edge(Repository parent,Repository source,boolean use){var e=RepositoryDelegate.T.create();e.setRepository(source);e.setUseDelegatedAccess(use);((CompositeNature)parent.getNature()).getDelegates().add(e);return e;}
 @Test public void bypassRequiresBothSidesAndOnlyAppliesToReadActions(){
  var consumer=repository("composite",CompositeNature.T.create());var source=repository("storage",NativeNature.T.create());var edge=edge(consumer,source,false);var chain=List.of(consumer,source);
  assertFalse(RepositoryDelegation.allowed(chain,List.of(edge),RepositoryAction.download,r->r==consumer));
  edge.setUseDelegatedAccess(true);assertFalse(RepositoryDelegation.allowed(chain,List.of(edge),RepositoryAction.download,r->r==consumer));
  source.getDelegatedReadConsumerIds().add("composite-stable-id");assertTrue(RepositoryDelegation.allowed(chain,List.of(edge),RepositoryAction.download,r->r==consumer));
  for(var action:List.of(RepositoryAction.publish,RepositoryAction.delete,RepositoryAction.manage,RepositoryAction.deleteUpstream))assertFalse(RepositoryDelegation.allowed(chain,List.of(edge),action,r->r==consumer));
  assertFalse(RepositoryDelegation.allowed(chain,List.of(edge),RepositoryAction.download,r->false));
 }
 @Test public void consentIsConsumerSpecificAndDoesNotFlowThroughNestedComposites(){
  var outer=repository("outer",CompositeNature.T.create());var inner=repository("inner",CompositeNature.T.create());var source=repository("storage",NativeNature.T.create());
  var first=edge(outer,inner,true);var second=edge(inner,source,false);inner.getDelegatedReadConsumerIds().add("outer-stable-id");source.getDelegatedReadConsumerIds().add("outer-stable-id");
  assertFalse(RepositoryDelegation.allowed(List.of(outer,inner,source),List.of(first,second),RepositoryAction.download,r->r==outer));
  second.setUseDelegatedAccess(true);assertFalse(RepositoryDelegation.allowed(List.of(outer,inner,source),List.of(first,second),RepositoryAction.download,r->r==outer));
  source.getDelegatedReadConsumerIds().add("inner-stable-id");assertTrue(RepositoryDelegation.allowed(List.of(outer,inner,source),List.of(first,second),RepositoryAction.download,r->r==outer));
 }
 @Test public void viewsUseTheSameTwoSidedConsentAndRevocationRestoresUserChecks(){
  var viewNature=ViewNature.T.create();var view=repository("release",viewNature);var source=repository("storage",NativeNature.T.create());viewNature.setBase(source);viewNature.setUseDelegatedAccess(true);source.getDelegatedReadConsumerIds().add("release-stable-id");
  assertTrue(RepositoryDelegation.allowed(List.of(view,source),List.of(),RepositoryAction.browse,r->r==view));
  source.getDelegatedReadConsumerIds().clear();assertFalse(RepositoryDelegation.allowed(List.of(view,source),List.of(),RepositoryAction.browse,r->r==view));
  assertTrue(RepositoryDelegation.allowed(List.of(view,source),List.of(),RepositoryAction.browse,r->true));
 }
}

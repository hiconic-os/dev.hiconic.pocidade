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
import org.junit.Test;
import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;
import dev.hiconic.pocidade.model.api.*;
public class RepositoryCacheAdministrationTest extends AbstractRxTest {
 private <T> com.braintribe.gm.model.reason.Maybe<T> call(com.braintribe.model.generic.eval.EvalContext<T> evaluation){evaluation.setAttribute(com.braintribe.model.processing.service.api.aspect.DomainIdAspect.class,"pocidade");return evaluation.getReasoned();}
 @Test public void systemAdministrationReportsMemoryAndReceivesSingleReplicaPurgeAcknowledgement(){
  var evaluator=platformContract.serviceProcessing().systemEvaluator();
  var status=GetRepositoryMemoryStatus.T.create();var before=call(status.eval(evaluator));assertTrue(before.isSatisfied());assertEquals("onDemand",before.get().getWarmupMode());
  var clear=ClearRepositoryCaches.T.create();clear.setCluster(true);clear.setIncludeDocuments(true);var result=call(clear.eval(evaluator));assertTrue(result.isUnsatisfied()?result.whyUnsatisfied().stringify():"",result.isSatisfied());assertEquals(Boolean.TRUE,result.get());
  assertEquals(0,call(status.eval(evaluator)).get().getEntries());
 }
}

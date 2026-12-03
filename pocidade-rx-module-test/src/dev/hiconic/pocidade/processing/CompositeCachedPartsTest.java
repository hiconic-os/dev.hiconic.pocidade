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

import static org.junit.Assert.*;
import java.io.ByteArrayInputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import com.sun.net.httpserver.HttpServer;
import org.junit.Test;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.resource.Resource;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;

public class CompositeCachedPartsTest extends AbstractRxTest {
 private Repository repository(PersistenceGmSession s,RepositoryNature nature){var r=s.create(Repository.T);r.setName("cached-"+UUID.randomUUID());r.setFormat(PackageFormat.maven);r.setNature(nature);var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download,RepositoryAction.publish));r.getRules().add(rule);return r;}
 private void put(ArtifactBrowser browser,Repository repo,String path,String body)throws Exception{var request=PublishRepositoryPart.T.create();request.setRepositoryName(repo.getName());request.setPath(path);request.setData(Resource.createTransient(()->new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8))));browser.publish(request,Set.of());}
 @Test public void cachedLaterDelegateAvoidsAllUpstreamProbesAndStillHonorsOrderAndAccess()throws Exception{
  var hits=new AtomicInteger();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/",exchange->{hits.incrementAndGet();exchange.sendResponseHeaders(503,-1);exchange.close();});server.start();
  try{var access=resolveExportContract(AccessContract.class);var s=access.systemSessionFactory().newSession("pocidade");var proxy=s.create(ProxyNature.T);proxy.setUpstreamUrl("http://127.0.0.1:"+server.getAddress().getPort()+"/");var first=repository(s,proxy);var second=repository(s,s.create(NativeNature.T));var composite=s.create(CompositeNature.T);for(var child:List.of(first,second)){var d=s.create(RepositoryDelegate.T);d.setRepository(child);d.setExclusive(false);composite.getDelegates().add(d);}var root=repository(s,composite);s.commit();
   var browser=new ArtifactBrowser(()->access.systemSessionFactory().newSession("pocidade"),()->true,new ReentrantLock(),()->platformContract.serviceProcessing().systemEvaluator());var config=PocidadeConfiguration.T.create();config.setStorageId("pocidade-parts");browser.setConfiguration(config);
   String path="dev/cached/lib/1.0/lib-1.0.pom";put(browser,second,path,"<project>second</project>");var request=ListRepositoryPath.T.create();request.setRepositoryName(root.getName());request.setPath(path);var page=(RepositoryInventory)browser.browse(request,Set.of());assertEquals(second.getName(),page.getFile().getPart().getArtifact().getRepositoryName());assertEquals("A cached later delegate must avoid probing the earlier remote",0,hits.get());
   put(browser,first,path,"<project>first</project>");page=(RepositoryInventory)browser.browse(request,Set.of());assertEquals("Local candidates still obey delegate order",first.getName(),page.getFile().getPart().getArtifact().getRepositoryName());assertEquals(0,hits.get());
   String hidden="dev/cached/hidden/1.0/hidden-1.0.pom";put(browser,second,hidden,"<project>hidden</project>");second.getRules().get(0).setEffect(RuleEffect.deny);s.commit();request.setPath(hidden);assertTrue(browser.process(null,request).isUnsatisfied());assertEquals("Denied cached content must not suppress the permitted candidate",1,hits.get());
   second.getRules().get(0).setEffect(RuleEffect.allow);var filter=s.create(CoordinateArtifactFilter.T);filter.setGroupIdPattern("other");RepositoryNatures.composite(root).getDelegates().get(1).setFilter(filter);s.commit();assertTrue(browser.process(null,request).isUnsatisfied());assertEquals("Excluded cached content is not a usable hit",2,hits.get());
  }finally{server.stop(0);}
 }
}

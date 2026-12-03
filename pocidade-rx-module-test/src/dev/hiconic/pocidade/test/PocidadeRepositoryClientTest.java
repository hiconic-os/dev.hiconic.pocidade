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
package dev.hiconic.pocidade.test;
import org.junit.Test;
import static org.junit.Assert.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import com.sun.net.httpserver.HttpServer;
import com.braintribe.devrock.model.repository.*;
import dev.hiconic.pocidade.client.PocidadeRepositoryClient;
import dev.hiconic.pocidade.model.api.*;
public class PocidadeRepositoryClientTest {
 @Test public void typedSelectionDoesNotProbeOrdinaryOrOfflineRepositories(){assertTrue(PocidadeRepositoryClient.openIfSupported(MavenHttpRepository.T.create()).isEmpty());var r=ResolvingMavenHttpRepository.T.create();r.setOffline(true);assertTrue(PocidadeRepositoryClient.openIfSupported(r).isEmpty());r.setOffline(false);r.setRepositoryName("repo");r.setApiUrl("https://user:password@example.invalid/rpc");assertThrows(IllegalArgumentException.class,()->new PocidadeRepositoryClient(r));}
 @Test public void credentialsStayOnApiOriginAcrossRedirects()throws Exception{
  var destination=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);var source=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);var first=new AtomicReference<String>();var second=new AtomicReference<String>();var count=new AtomicInteger();
  destination.createContext("/rpc",exchange->{second.set(exchange.getRequestHeaders().getFirst("Authorization"));count.incrementAndGet();exchange.sendResponseHeaders(503,-1);exchange.close();});destination.start();
  source.createContext("/rpc",exchange->{first.set(exchange.getRequestHeaders().getFirst("Authorization"));exchange.getRequestBody().transferTo(java.io.OutputStream.nullOutputStream());exchange.getResponseHeaders().set("Location","http://127.0.0.1:"+destination.getAddress().getPort()+"/rpc");exchange.sendResponseHeaders(303,-1);exchange.close();});source.start();
  try{var r=ResolvingMavenHttpRepository.T.create();r.setRepositoryName("repo");r.setApiUrl("http://127.0.0.1:"+source.getAddress().getPort()+"/rpc");r.setUser("fixture");r.setPassword("fixture-password");try(var client=new PocidadeRepositoryClient(r)){try{client.prepare(List.of("test:root#1"),PreparationMode.dependencyGraph,ResolutionScope.compile);}catch(RuntimeException expected){/* Fake endpoint deliberately returns no RPC response. */}}
   assertNotNull("API origin receives credentials",first.get());assertTrue(first.get().startsWith("Basic "));assertEquals("Redirect must have been followed",1,count.get());assertNull("Different origin must never receive credentials",second.get());
  }finally{source.stop(0);destination.stop(0);}
 }
}

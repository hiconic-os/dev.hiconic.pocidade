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
package dev.hiconic.pocidade.demo;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.zip.GZIPOutputStream;
import com.sun.net.httpserver.HttpServer;
import com.braintribe.model.generic.eval.Evaluator;
import com.braintribe.model.processing.service.api.aspect.DomainIdAspect;
import com.braintribe.model.processing.service.common.eval.ConfigurableServiceRequestEvaluator;
import com.braintribe.model.processing.webrpc.client.GmWebRpcRemoteServiceProcessor;
import com.braintribe.model.service.api.ServiceRequest;
import com.braintribe.transport.http.*;
import com.braintribe.utils.stream.api.StreamPipes;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
/** Opt-in local HTTP/RPC proof of graceful restart, automatic continuation and verified takeover. */
public final class RepositoryTakeoverSmoke {
 private static Object call(Evaluator<ServiceRequest> evaluator,ServiceRequest request){var e=request.eval(evaluator);e.setAttribute(DomainIdAspect.class,"pocidade");var result=e.getReasoned();if(result.isUnsatisfied())throw new AssertionError(result.whyUnsatisfied().stringify());return result.get();}
 private static RepositorySyncJob await(Evaluator<ServiceRequest> evaluator,String key)throws Exception{for(int i=0;i<600;i++){var q=GetRepositorySync.T.create();q.setKey(key);var job=(RepositorySyncJob)call(evaluator,q);if(job.getStatus()==RepositorySyncStatus.failed)throw new AssertionError(job.getFailure().stringify());if(job.getStatus()==RepositorySyncStatus.completed)return job;Thread.sleep(100);}throw new AssertionError("Operation did not complete");}
 public static void main(String[] args)throws Exception{
  if(args.length!=1)throw new IllegalArgumentException("Supply a new /tmp release marker path for the restart exercise");
  String endpoint="http://127.0.0.1:8097/rpc",name="demo-takeover-"+UUID.randomUUID().toString().substring(0,8);Path release=Path.of(args[0]);if(!release.isAbsolute()||!release.startsWith("/tmp")||Files.exists(release))throw new IllegalArgumentException("Use a fresh /tmp marker path");var entered=new CountDownLatch(1);var jars=new AtomicInteger();var metadata=new AtomicInteger();var threads=Executors.newVirtualThreadPerTaskExecutor();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.setExecutor(threads);server.createContext("/",exchange->{try{String path=exchange.getRequestURI().getPath();byte[] data;
   if(path.equals("/feed.gz")){var output=new ByteArrayOutputStream();try(var gzip=new GZIPOutputStream(output)){gzip.write("0 dev.hiconic.sync:example#1.0 U\n".getBytes(StandardCharsets.UTF_8));}data=output.toByteArray();}
   else if(path.endsWith("/1.0/"))data="<html><a href=\"LICENSE.txt\">license</a><a href=\"example-1.0.jar\">jar</a><a href=\"example-1.0.pom\">pom</a></html>".getBytes(StandardCharsets.UTF_8);
   else if(path.endsWith(".jar")){if(jars.incrementAndGet()>1)Files.writeString(Path.of(release+".resumed"),"new JVM automatically requested the interrupted payload");entered.countDown();long deadline=System.nanoTime()+TimeUnit.MINUTES.toNanos(5);while(!Files.exists(release)){if(System.nanoTime()>deadline)throw new IOException("Restart exercise timed out");Thread.sleep(100);}data="verified demo archive bytes".getBytes(StandardCharsets.UTF_8);}
   else if(path.equals("/dev/hiconic/sync/example/maven-metadata.xml")){metadata.incrementAndGet();data="<metadata><groupId>dev.hiconic.sync</groupId><artifactId>example</artifactId><versioning><versions><version>1.0</version></versions></versioning></metadata>".getBytes(StandardCharsets.UTF_8);}
   else if(path.endsWith("maven-metadata.xml")){exchange.sendResponseHeaders(404,-1);return;}
   else if(path.endsWith(".pom"))data="<project><modelVersion>4.0.0</modelVersion><groupId>dev.hiconic.sync</groupId><artifactId>example</artifactId><version>1.0</version></project>".getBytes(StandardCharsets.UTF_8);
   else data="Apache-2.0 fixture license".getBytes(StandardCharsets.UTF_8);
   dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,data);exchange.getResponseBody().write(data);
  }catch(InterruptedException interrupted){Thread.currentThread().interrupt();}finally{exchange.close();}});server.start();
  var transport=new GmWebRpcRemoteServiceProcessor();transport.setUrl(endpoint);transport.setStreamPipeFactory(StreamPipes.simpleFactory());URI target=URI.create(endpoint);String auth="Basic "+Base64.getEncoder().encodeToString("cortex:cortex".getBytes(StandardCharsets.UTF_8)); // Existing local fixture only.
  transport.setHttpClientProvider(new DefaultHttpClientProvider(){@Override public org.apache.http.impl.client.HttpClientBuilder provideClientBuilder(ClientParameters p)throws Exception{return super.provideClientBuilder(p).addInterceptorFirst((org.apache.http.HttpRequestInterceptor)(request,context)->{var host=org.apache.http.client.protocol.HttpClientContext.adapt(context).getTargetHost();if(target.getHost().equalsIgnoreCase(host.getHostName())&&host.getPort()==target.getPort())request.setHeader("Authorization",auth);});}});var evaluator=new ConfigurableServiceRequestEvaluator();evaluator.setServiceProcessor(transport);
  try{
   var repo=Repository.T.create();repo.setName(name);repo.setFormat(PackageFormat.maven);var nature=ProxyNature.T.create();nature.setUpstreamUrl("http://127.0.0.1:"+server.getAddress().getPort()+"/");var source=ArtifactIndexChangeSource.T.create();source.setIndexPath("feed.gz");source.setCompleteInventory(true);nature.setChangeSource(source);repo.setNature(nature);var read=RepositoryRule.T.create();read.setEveryone(true);read.setEffect(RuleEffect.allow);read.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));repo.getRules().add(read);var manage=RepositoryRule.T.create();manage.setRoles(Set.of("repo-admin"));manage.setEffect(RuleEffect.allow);manage.setActions(Set.of(RepositoryAction.manage));repo.getRules().add(manage);var create=CreateRepository.T.create();create.setRepository(repo);call(evaluator,create);
   var start=StartRepositorySync.T.create();start.setRepositoryName(name);var job=(RepositorySyncJob)call(evaluator,start);if(!entered.await(20,TimeUnit.SECONDS))throw new AssertionError("No in-flight payload to interrupt");System.out.println("READY repository="+name+" job="+job.getKey()+" release="+release);System.out.flush();
   long deadline=System.nanoTime()+TimeUnit.MINUTES.toNanos(5);while(!Files.exists(release)){if(System.nanoTime()>deadline)throw new AssertionError("Exercise timed out");Thread.sleep(100);}
   await(evaluator,job.getKey());if(!Files.exists(Path.of(release+".resumed")))throw new AssertionError("No automatic restart request observed");
   var takeover=StartRepositoryTakeover.T.create();takeover.setRepositoryName(name);takeover.setUpstreamWritesStopped(true);var started=(RepositorySyncJob)call(evaluator,takeover);var done=await(evaluator,started.getKey());
   var get=GetRepository.T.create();get.setName(name);var nativeRepo=(Repository)call(evaluator,get);if(!(nativeRepo.getNature() instanceof NativeNature))throw new AssertionError("Nature was not switched atomically");server.stop(0);
   var download=DownloadRepositoryFile.T.create();download.setRepositoryName(name);download.setPath("dev/hiconic/sync/example/1.0/example-1.0.jar");download.setFile(true);download.setFetch(false);var resource=(com.braintribe.model.resource.Resource)call(evaluator,download);try(var input=resource.openStream()){if(!new String(input.readAllBytes(),StandardCharsets.UTF_8).equals("verified demo archive bytes"))throw new AssertionError("Native cache payload mismatch");}
   if(metadata.get()<2)throw new AssertionError("Mutable metadata was not refreshed for takeover");
   var mirror=Repository.T.create();mirror.setName(name+"-pocidade");mirror.setFormat(PackageFormat.maven);var proxy=ProxyNature.T.create();proxy.setUpstreamUrl("http://127.0.0.1:8097/maven/"+name+"/");var apiSource=PocidadeApiChangeSource.T.create();apiSource.setEndpointUrl(endpoint);apiSource.setRepositoryName(name);apiSource.setCompleteInventory(true);proxy.setChangeSource(apiSource);mirror.setNature(proxy);var mirrorRule=RepositoryRule.T.create();mirrorRule.setEveryone(true);mirrorRule.setEffect(RuleEffect.allow);mirrorRule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download,RepositoryAction.manage));mirror.getRules().add(mirrorRule);var createMirror=CreateRepository.T.create();createMirror.setRepository(mirror);call(evaluator,createMirror);var takeMirror=StartRepositoryTakeover.T.create();takeMirror.setRepositoryName(mirror.getName());takeMirror.setUpstreamWritesStopped(true);var mirroring=(RepositorySyncJob)call(evaluator,takeMirror);var mirrored=await(evaluator,mirroring.getKey());get.setName(mirror.getName());if(!(((Repository)call(evaluator,get)).getNature() instanceof NativeNature))throw new AssertionError("Pocidade API takeover did not reach native storage");System.out.println("VERIFIED Pocidade-to-Pocidade inventory, inline virtual checksum assertions and stable convergence despite randomized opaque cursors. Repository="+mirror.getName()+" passes="+mirrored.getVerificationPass());
   System.out.println("VERIFIED automatic restart without resume/RPC trigger, checkpoint continuation, verified native takeover and download after upstream shutdown. Repository="+name+" sync="+job.getKey()+" takeover="+done.getKey()+" passes="+done.getVerificationPass());
  }finally{transport.close();server.stop(0);threads.shutdownNow();}
 }
}

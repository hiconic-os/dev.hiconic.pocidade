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
/** Local fixture only: real HTTP/RPC admin authorization, durable failure and explicit resume. */
public class ProxySyncSmoke {
 private static Object call(Evaluator<ServiceRequest> evaluator,ServiceRequest request){var e=request.eval(evaluator);e.setAttribute(DomainIdAspect.class,"pocidade");var result=e.getReasoned();if(result.isUnsatisfied())throw new AssertionError(result.whyUnsatisfied().stringify());return result.get();}
 private static RepositorySyncJob await(Evaluator<ServiceRequest> evaluator,String key,RepositorySyncStatus status)throws Exception{for(int i=0;i<200;i++){var q=GetRepositorySync.T.create();q.setKey(key);var job=(RepositorySyncJob)call(evaluator,q);if(job.getStatus()==status)return job;Thread.sleep(100);}throw new AssertionError("Sync did not reach "+status);}
 public static void main(String[] args)throws Exception{
  String endpoint=args.length>0?args[0]:"http://127.0.0.1:8097/rpc",name="demo-sync-"+UUID.randomUUID().toString().substring(0,8);var fail=new AtomicBoolean(true);var hits=new ConcurrentHashMap<String,AtomicInteger>();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/",exchange->{String path=exchange.getRequestURI().getPath();hits.computeIfAbsent(path,p->new AtomicInteger()).incrementAndGet();try{byte[] data;
   if(path.equals("/feed.gz")){var output=new ByteArrayOutputStream();try(var gzip=new GZIPOutputStream(output)){gzip.write("0 dev.hiconic.sync:example#1.0 U\n".getBytes(StandardCharsets.UTF_8));}data=output.toByteArray();}
   else if(path.endsWith("/1.0/"))data="<html><a href=\"LICENSE.txt\">license</a><a href=\"example-1.0.jar\">jar</a><a href=\"example-1.0.pom\">pom</a></html>".getBytes(StandardCharsets.UTF_8);
   else if(path.endsWith(".jar")){if(fail.get())exchange.getResponseHeaders().set("X-Checksum-Sha256","0".repeat(64));data="demo archive bytes".getBytes(StandardCharsets.UTF_8);}
   else if(path.equals("/dev/hiconic/sync/example/maven-metadata.xml"))data="<metadata><groupId>dev.hiconic.sync</groupId><artifactId>example</artifactId><versioning><versions><version>1.0</version></versions></versioning></metadata>".getBytes(StandardCharsets.UTF_8);
   else if(path.endsWith("maven-metadata.xml")){exchange.sendResponseHeaders(404,-1);return;}
   else if(path.endsWith(".pom"))data="<project><modelVersion>4.0.0</modelVersion><groupId>dev.hiconic.sync</groupId><artifactId>example</artifactId><version>1.0</version></project>".getBytes(StandardCharsets.UTF_8);
   else data="Apache-2.0 demo license".getBytes(StandardCharsets.UTF_8);dev.hiconic.pocidade.test.UpstreamFixture.respond(exchange,data);exchange.getResponseBody().write(data);
  }finally{exchange.close();}});server.start();
  var transport=new GmWebRpcRemoteServiceProcessor();transport.setUrl(endpoint);transport.setStreamPipeFactory(StreamPipes.simpleFactory());URI target=URI.create(endpoint);String auth="Basic "+Base64.getEncoder().encodeToString("cortex:cortex".getBytes(StandardCharsets.UTF_8)); // Existing local fixture only.
  transport.setHttpClientProvider(new DefaultHttpClientProvider(){@Override public org.apache.http.impl.client.HttpClientBuilder provideClientBuilder(ClientParameters p)throws Exception{return super.provideClientBuilder(p).addInterceptorFirst((org.apache.http.HttpRequestInterceptor)(request,context)->{var host=org.apache.http.client.protocol.HttpClientContext.adapt(context).getTargetHost();if(target.getHost().equalsIgnoreCase(host.getHostName())&&host.getPort()==target.getPort())request.setHeader("Authorization",auth);});}});var evaluator=new ConfigurableServiceRequestEvaluator();evaluator.setServiceProcessor(transport);
  try{
   var repo=Repository.T.create();repo.setName(name);repo.setFormat(PackageFormat.maven);var nature=ProxyNature.T.create();nature.setUpstreamUrl("http://127.0.0.1:"+server.getAddress().getPort()+"/");var source=ArtifactIndexChangeSource.T.create();source.setIndexPath("feed.gz");source.setCompleteInventory(true);nature.setChangeSource(source);repo.setNature(nature);var read=RepositoryRule.T.create();read.setEveryone(true);read.setEffect(RuleEffect.allow);read.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));repo.getRules().add(read);var manage=RepositoryRule.T.create();manage.setRoles(Set.of("repo-admin"));manage.setEffect(RuleEffect.allow);manage.setActions(Set.of(RepositoryAction.manage));repo.getRules().add(manage);var create=CreateRepository.T.create();create.setRepository(repo);call(evaluator,create);
   var start=StartRepositorySync.T.create();start.setRepositoryName(name);var started=(RepositorySyncJob)call(evaluator,start);var failed=await(evaluator,started.getKey(),RepositorySyncStatus.failed);if(failed.getFailure()==null)throw new AssertionError("Failure not persisted");
   if(failed.getFailure().getReasons().stream().noneMatch(reason->reason instanceof dev.hiconic.pocidade.model.reason.UpstreamChecksumMismatch))throw new AssertionError("Checksum mismatch detail was not persisted");
   String maven=endpoint.substring(0,endpoint.lastIndexOf('/'))+"/maven/"+name+"/dev/hiconic/sync/example/1.0/example-1.0.jar";var http=java.net.http.HttpClient.newHttpClient();var rejected=http.send(java.net.http.HttpRequest.newBuilder(URI.create(maven)).header("Accept","application/json").timeout(java.time.Duration.ofSeconds(30)).GET().build(),java.net.http.HttpResponse.BodyHandlers.ofString());if(rejected.statusCode()!=502||!rejected.body().contains("UpstreamChecksumMismatch"))throw new AssertionError("Maven HTTP did not report checksum mismatch as Reason502");
   var inspect=ListRepositoryPath.T.create();inspect.setRepositoryName(name);inspect.setPath("dev/hiconic/sync/example/1.0/example-1.0.jar");inspect.setFetch(false);inspect.setFile(true);var evaluation=inspect.eval(evaluator);evaluation.setAttribute(DomainIdAspect.class,"pocidade");if(!evaluation.getReasoned().isUnsatisfied())throw new AssertionError("Rejected payload was cached");

   fail.set(false);var resume=ResumeRepositorySync.T.create();resume.setKey(started.getKey());call(evaluator,resume);var done=await(evaluator,started.getKey(),RepositorySyncStatus.completed);if(done.getCompletedArtifacts()!=1||done.getCompletedFiles()!=4||!done.getCompleteInventory()||!done.getCompletePartReflection())throw new AssertionError(done.stringify());if(hits.get("/feed.gz").get()!=1||hits.get("/dev/hiconic/sync/example/1.0/LICENSE.txt").get()!=1)throw new AssertionError("Completed checkpoint was fetched twice");
   var get=GetRepository.T.create();get.setName(name);var configured=(Repository)call(evaluator,get);((ProxyNature)configured.getNature()).setSealed(true);var update=UpdateRepository.T.create();update.setRepository(configured);call(evaluator,update);
   System.out.println("Verified real proxy checksum rejection, Maven Reason502, absent invalid cache entry, persisted Reason, resume and metadata/literal parts; no repeated index or completed file. Repository="+name+" job="+done.getKey());
  }finally{transport.close();server.stop(0);}
 }
}

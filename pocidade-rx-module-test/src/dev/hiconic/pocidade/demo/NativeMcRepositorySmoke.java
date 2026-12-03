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
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import com.braintribe.devrock.model.repository.*;
import com.braintribe.devrock.mc.api.classpath.*;
import com.braintribe.devrock.mc.api.event.*;
import com.braintribe.devrock.model.mc.core.event.*;
import com.braintribe.devrock.mc.core.wirings.classpath.ClasspathResolverWireModule;
import com.braintribe.devrock.mc.core.wirings.configuration.contract.RepositoryConfigurationContract;
import com.braintribe.model.artifact.compiled.CompiledDependencyIdentification;
import com.braintribe.gm.model.reason.Maybe;
import com.braintribe.wire.api.Wire;
import com.braintribe.utils.collection.impl.AttributeContexts;
/** Normal mc Wire entry point, with a source terminal, installed repository and native Pocidade expertise. */
public final class NativeMcRepositorySmoke {
 public static void main(String[] args)throws Exception{
  String endpoint=args.length>0?args[0]:"http://127.0.0.1:8097/rpc";Path root=Files.createTempDirectory("native-mc-pocidade-");
  try{
   Files.createDirectories(root.resolve("sources/app"));Files.createDirectories(root.resolve("inst"));
   Files.writeString(root.resolve("sources/app/pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>demo.local</groupId><artifactId>app</artifactId><version>1.0</version><packaging>pom</packaging><dependencies><dependency><groupId>dev.hiconic.public</groupId><artifactId>public-library</artifactId><version>[1,2)</version></dependency></dependencies></project>");
   var config=RepositoryConfiguration.T.create();config.setCachePath(root.resolve("cache").toString());
   var sources=CodebaseRepository.T.create();sources.setName("sources");sources.setRootPath(root.resolve("sources").toString());sources.setTemplate("${artifactId}");sources.setCachable(false);
   var installed=MavenFileSystemRepository.T.create();installed.setName("inst");installed.setRootPath(root.resolve("inst").toString());installed.setCachable(false);
   var remote=ResolvingMavenHttpRepository.T.create();remote.setName("pocidade-live");remote.setRepositoryName(args.length>1?args[1]:"demo-open");remote.setApiUrl(endpoint);remote.setUrl(endpoint.substring(0,endpoint.lastIndexOf('/'))+"/this-maven-url-must-not-be-used");
   config.setRepositories(List.of(sources,installed,remote));
   var events=new CopyOnWriteArrayList<com.braintribe.model.generic.GenericEntity>();var attributes=AttributeContexts.derivePeek().set(EventBroadcasterAttribute.class,(EventBroadcaster)events::add).build();
   AttributeContexts.with(attributes).run(()->{
    try(var wire=Wire.contextBuilder(ClasspathResolverWireModule.INSTANCE).bindContract(RepositoryConfigurationContract.class,()->Maybe.complete(config)).build()){
     var resolver=wire.contract();var backend=resolver.transitiveResolverContract().dataResolverContract().backendContract().repository(remote);
     if(!(backend instanceof dev.hiconic.pocidade.client.PocidadeArtifactDataResolver))throw new AssertionError("Factory did not select native Pocidade expertise");
     var result=resolver.classpathResolver().resolve(ClasspathResolutionContext.build().enrichJar(true).enrichJavadoc(false).enrichSources(false).lenient(true).done(),List.of(CompiledDependencyIdentification.parse("demo.local:app#1.0")));
     if(result.hasFailed())throw new AssertionError(result.getFailure().stringify());
     if(result.getSolutions().stream().noneMatch(a->a.getGroupId().equals("dev.hiconic.public")&&a.getArtifactId().equals("public-library")))throw new AssertionError("Remote dependency absent");
     if(!Files.isRegularFile(root.resolve("cache/dev/hiconic/public/public-library/1.0.0/public-library-1.0.0.jar")))throw new AssertionError("Normal mc cache was not populated");
     if(!Files.isRegularFile(root.resolve("cache/dev/hiconic/public/public-library/maven-metadata-pocidade-live.xml")))throw new AssertionError("Repository alias metadata missing");
     if(events.stream().noneMatch(e->e instanceof OnPartDownloaded d&&"pocidade-live".equals(d.getRepositoryOrigin())))throw new AssertionError("Download events missing");
    }catch(Exception e){throw new RuntimeException(e);}
   });
   System.out.println("Verified normal mc Wire/classpath walk: codebase terminal + inst + Pocidade API expertise, alias metadata, cached JAR and normal download events; Maven URL was deliberately invalid.");
  }finally{try(var paths=Files.walk(root)){for(var path:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(path);}}
 }
}

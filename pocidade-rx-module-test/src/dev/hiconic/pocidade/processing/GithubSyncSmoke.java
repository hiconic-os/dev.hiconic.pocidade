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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Pattern;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import hiconic.rx.resource.model.api.GetResourcePayload;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.configuration.*;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;

/** Opt-in, read-only hiconic-os integration smoke. The token lives only in the process configuration. */
public final class GithubSyncSmoke extends AbstractRxTest {
 private final ReentrantLock lock=new ReentrantLock();
 private PersistenceGmSession session(){return resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade");}
 private ArtifactBrowser browser(PocidadeConfiguration config){var b=new ArtifactBrowser(this::session,()->true,lock,()->platformContract.serviceProcessing().systemEvaluator());b.setConfiguration(config);return b;}
 public static void main(String[] args)throws Exception{if(args.length<2)throw new IllegalArgumentException("Supply index version and exact GAVs selected from that index");String token=System.getenv("GITHUB_READ_PACKAGES_TOKEN");if(token==null||token.isBlank())throw new IllegalArgumentException("GITHUB_READ_PACKAGES_TOKEN required");var smoke=new GithubSyncSmoke();smoke.onBefore();try{smoke.run(args,token);}finally{smoke.onAfter();}}
 private void run(String[] args,String token)throws Exception{
  if(!args[0].matches("\\d+"))throw new IllegalArgumentException("Numeric artifact-index version required");
  var config=PocidadeConfiguration.T.create();var credentials=ProxyCredentials.T.create();credentials.setUsername("ignored");credentials.setPassword(token);config.getProxyCredentials().put("hiconic-smoke",credentials);
  var s=session();var repo=s.create(Repository.T);repo.setName("hiconic-github-smoke");repo.setFormat(PackageFormat.maven);var nature=s.create(ProxyNature.T);nature.setUpstreamUrl("https://maven.pkg.github.com/hiconic-os/maven-repo-dev/");nature.setCredentialReference("hiconic-smoke");var source=s.create(ArtifactIndexChangeSource.T);source.setIndexPath("meta/artifact-index/"+args[0]+"/artifact-index-"+args[0]+".gz");source.setCompleteInventory(true);nature.setChangeSource(source);var union=s.create(ArtifactFilterGroup.T);union.setOperator(FilterOperator.any);nature.setArtifactFilter(union);repo.setNature(nature);
  var wanted=new ArrayList<String>();for(int i=1;i<args.length;i++){var id=com.braintribe.model.artifact.essential.VersionedArtifactIdentification.parse(args[i]);wanted.add(args[i]);var filter=s.create(CoordinateArtifactFilter.T);filter.setGroupIdPattern(Pattern.quote(id.getGroupId()));filter.setArtifactIdPattern(Pattern.quote(id.getArtifactId()));filter.setVersionRange(id.getVersion());union.getOperands().add(filter);}
  var rule=s.create(RepositoryRule.T);rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download,RepositoryAction.manage));repo.getRules().add(rule);s.commit();
  var b=browser(config);var reflection=new UpstreamSyncReflection(new ProxyCache(this::session,()->platformContract.serviceProcessing().systemEvaluator(),lock,config,b.freshness()));var expected=new TreeSet<String>();
  for(String coordinate:wanted){var files=reflection.files(repo,coordinate);System.out.println("REFLECTED "+coordinate+" "+files.paths());expected.addAll(files.paths());}
  String key;boolean paused=false;try(var sync=b.sync()){key=sync.start(repo.getName(),Set.of()).getKey();long end=System.currentTimeMillis()+180000;while(System.currentTimeMillis()<end){var job=sync.get(key);if(job.getStatus()==RepositorySyncStatus.failed)throw new AssertionError(job.getFailure().stringify());if(job.getCompletedFiles()>0&&job.getStatus()==RepositorySyncStatus.syncing){sync.pause(key);paused=true;break;}if(job.getStatus()==RepositorySyncStatus.completed)break;Thread.sleep(100);}if(!paused)throw new AssertionError("Did not observe an active checkpoint to interrupt");await(sync,key,RepositorySyncStatus.paused);System.out.println("PAUSED after durable file checkpoint");}
  var restarted=browser(config);try(var sync=restarted.sync()){sync.resume(key,Set.of());var done=await(sync,key,RepositorySyncStatus.completed);if(done.getTotalArtifacts()!=wanted.size()||done.getCompletedArtifacts()!=wanted.size())throw new AssertionError("Unexpected artifact count");if(!done.getCompletePartReflection())throw new AssertionError("Exact GitHub file reflection should be complete");
   int verified=0;for(String path:expected){if(UpstreamChecksums.sidecar(path)){if(StoredParts.find(session(),repo,path,MavenPath.parse(path))!=null)throw new AssertionError("Checksum must not be stored as blob: "+path);continue;}var part=StoredParts.find(session(),repo,path,MavenPath.parse(path));if(part==null)throw new AssertionError("Reflected part missing: "+path);if(!UpstreamChecksums.verified(part))throw new AssertionError("Missing independent upstream verification: "+path);var payload=GetResourcePayload.T.create();payload.setDomainId("pocidade");payload.setResourceSource(part.getSource());var result=payload.eval(platformContract.serviceProcessing().systemEvaluator()).getReasoned();if(result.isUnsatisfied())throw new AssertionError("Cannot read stored part");var digest=MessageDigest.getInstance("SHA-256");long size=0;try(var input=result.get().getResource().openStream()){byte[] bytes=new byte[65536];int count;while((count=input.read(bytes))!=-1){digest.update(bytes,0,count);size+=count;}}if(size!=part.getSize()||!HexFormat.of().formatHex(digest.digest()).equals(part.getChecksums().get("sha256")))throw new AssertionError("Stored content hash mismatch: "+path);verified++;}
   System.out.println("VERIFIED hiconic-os index "+args[0]+": "+wanted.size()+" artifacts, "+verified+" content files and "+(expected.size()-verified)+" virtual checksum assertions processed; content present with matching persisted byte counts/SHA-256 AND persisted independent upstream checksum verification; pause/new-worker resume completed.");
  }finally{credentials.setPassword(null);config.getProxyCredentials().clear();}
 }
 private static RepositorySyncJob await(RepositorySyncService sync,String key,RepositorySyncStatus status)throws Exception{long end=System.currentTimeMillis()+240000;while(System.currentTimeMillis()<end){var job=sync.get(key);if(job.getStatus()==status)return job;if(job.getStatus()==RepositorySyncStatus.failed)throw new AssertionError(job.getFailure().stringify());Thread.sleep(100);}throw new AssertionError("Timed out waiting for "+status);}
}

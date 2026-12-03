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
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** Explicit, read-only live audit; never run by the automated unit suite. No token is written or logged. */
public class GitHubGraphQlSmoke {
 public static void main(String[] args)throws Exception{
  String token=System.getenv("GITHUB_READ_PACKAGES_TOKEN");if(token==null||token.isBlank())throw new IllegalStateException("Read token unavailable");
  String owner=args.length>1?args[1]:"Proventem-Claims-Platform",repo=args.length>2?args[2]:"maven-repo";Path directory=Path.of(args[0]);Files.createDirectories(directory);
  var pages=new GitHubSyncInventory.Pages(){public String load(String key){try{Path path=directory.resolve(key+".json");return Files.exists(path)?Files.readString(path):null;}catch(Exception e){throw new RuntimeException("Cannot read inventory checkpoint",e);}}public synchronized void save(String key,String payload){try{Path temp=Files.createTempFile(directory,"page-",".tmp");Files.writeString(temp,payload);Files.move(temp,directory.resolve(key+".json"),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(Exception e){throw new RuntimeException("Cannot write inventory checkpoint",e);}}};
  try(var reflection=new UpstreamSyncReflection(null)){String auth="Basic "+Base64.getEncoder().encodeToString(("token:"+token).getBytes(StandardCharsets.UTF_8));long started=System.nanoTime();var inventory=new GitHubSyncInventory(repo,new GitHubSyncInventory.Location(owner,repo),reflection.githubTransport(auth),pages,p->System.out.println(p.phase()+" "+p.completed()+"/"+p.total()));var result=inventory.artifacts();int count=0,assertions=0;for(String coordinate:result.coordinates()){var parts=inventory.files(coordinate);count+=parts.paths().size();assertions+=parts.checksums().size();}System.out.println("COMPLETE="+result.complete()+" versions="+result.coordinates().size()+" payloadFiles="+count+" assertions="+assertions+" elapsedMs="+(System.nanoTime()-started)/1000000);}
 }
}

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
import java.util.*;
import org.junit.Test;
import com.braintribe.devrock.mc.core.resolver.HttpRepositoryArtifactDataResolver;
public class GithubFileReflectionTest {
 private String file(String name){return "<a href=\"https://github-registry-files.githubusercontent.com/123/file?x=y\"><span><svg/></span><span class=\"flex-auto text-left\">\n"+name+"\n</span></a>";}
 @Test public void reflectsAllDownloadFilesWithoutGuessingFromArtifactPrefix(){
  var names=List.of("lib-1.0.jar","LICENSE.txt","NOTICE","maven-metadata.xml","lib-1.0.jar.sha256","maven-metadata.xml.sha1","strange&amp;name.zip");
  String html="<span class=\"flex-auto text-left\">not-a-part</span>"+String.join("",names.stream().map(this::file).toList());
  assertEquals(List.of("lib-1.0.jar","LICENSE.txt","NOTICE","maven-metadata.xml","lib-1.0.jar.sha256","maven-metadata.xml.sha1","strange&name.zip"),HttpRepositoryArtifactDataResolver.parseGitHubFileNames(html+file("LICENSE.txt")));
 }
 @Test public void decodesEntitiesOnceAndRejectsEncodedSeparators(){assertEquals(List.of("NOTICE.txt","a&lt;b"),HttpRepositoryArtifactDataResolver.parseGitHubFileNames(file("NOTICE&#46;txt")+file("a&amp;lt;b")));assertThrows(IllegalArgumentException.class,()->HttpRepositoryArtifactDataResolver.parseGitHubFileNames(file("..&#47;escape")));}
 @Test public void rejectsEscapingFileNames(){assertThrows(IllegalArgumentException.class,()->HttpRepositoryArtifactDataResolver.parseGitHubFileNames(file("../escape")));}
}

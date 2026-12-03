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
public class ArtifactCoordinateCompletionTest {
 @Test public void suggestionStagesDoNotLimitFullCoordinateCompletion(){
  var groups=new ArtifactCoordinateCompletion("com.brain");groups.accept("com.braintribe.gm","gm-core-api","2.0.139");groups.accept("com.braintribe.common","logging","2.0.24");assertEquals("com.braintribe.",groups.result().getCommonPrefix());assertFalse(groups.result().getUnique());
  var artifacts=new ArtifactCoordinateCompletion("com.braintribe.gm:gm-c");artifacts.accept("com.braintribe.gm","gm-core-api","1.0");artifacts.accept("com.braintribe.gm","gm-core-api","2.0");assertEquals("com.braintribe.gm:gm-core-api#",artifacts.result().getCommonPrefix());assertFalse(artifacts.result().getUnique());assertEquals(1,artifacts.result().getSuggestions().size());
  var versions=new ArtifactCoordinateCompletion("com.braintribe.gm:gm-core-api#2.0.13");versions.accept("com.braintribe.gm","gm-core-api","2.0.138");versions.accept("com.braintribe.gm","gm-core-api","2.0.139");versions.accept("com.braintribe.gm","gm-core-api-test","2.0.137");assertEquals("com.braintribe.gm:gm-core-api#2.0.13",versions.result().getCommonPrefix());assertEquals(2,versions.result().getSuggestions().size());
 }
 @Test public void aCandidateBeyondThePopupLimitStillConstrainsThePrefix(){
  var completion=new ArtifactCoordinateCompletion("test.group:lib");for(int i=0;i<200;i++)completion.accept("test.group","library-"+i,"1");completion.accept("test.group","lib-other","1");var result=completion.result();assertEquals("test.group:lib",result.getCommonPrefix());assertFalse(result.getUnique());assertTrue(result.getHasMore());assertEquals(12,result.getSuggestions().size());
 }
 @Test public void unqualifiedArtifactAndUnknownPrefixesRemainSupported(){var c=new ArtifactCoordinateCompletion("core-api");c.accept("org.vendor","gm-core-api","2");assertEquals("org.vendor:gm-core-api#2",c.result().getCommonPrefix());assertTrue(c.result().getUnique());var empty=new ArtifactCoordinateCompletion("unknown").result();assertTrue(empty.getSuggestions().isEmpty());assertFalse(empty.getUnique());}
 @Test public void completionCrossesEveryUnambiguousLevelAndStopsInsideTheNextAmbiguity(){
  var unique=new ArtifactCoordinateCompletion("org.uni");unique.accept("org.unique","only-artifact","1.2.3");assertEquals("org.unique:only-artifact#1.2.3",unique.result().getCommonPrefix());assertTrue(unique.result().getUnique());assertEquals(java.util.List.of("org.unique:"),unique.result().getSuggestions());
  var versions=new ArtifactCoordinateCompletion("org.ver");versions.accept("org.versions","only-artifact","1.2.30");versions.accept("org.versions","only-artifact","1.2.31");assertEquals("org.versions:only-artifact#1.2.3",versions.result().getCommonPrefix());assertFalse(versions.result().getUnique());
  var artifacts=new ArtifactCoordinateCompletion("org.art");artifacts.accept("org.artifacts","shared-core","1");artifacts.accept("org.artifacts","shared-api","1");assertEquals("org.artifacts:shared-",artifacts.result().getCommonPrefix());assertFalse(artifacts.result().getUnique());
 }

}

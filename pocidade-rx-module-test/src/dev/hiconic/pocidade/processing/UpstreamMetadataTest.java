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
import org.junit.Test;import static org.junit.Assert.*;import java.util.*;import java.nio.charset.StandardCharsets;
public class UpstreamMetadataTest {
 @Test public void deletionPreservesExtensionsAndRecomputesSemanticLatest()throws Exception{String xml="<metadata><groupId>g</groupId><artifactId>a</artifactId><extension>keep</extension><versioning><latest>2.0</latest><release>2.0</release><versions><version>1.9</version><version>1.10</version><version>2.0</version></versions><custom>keep-too</custom></versioning></metadata>";byte[] result=UpstreamMetadata.remove(xml.getBytes(StandardCharsets.UTF_8),Set.of("2.0"));String text=new String(result,StandardCharsets.UTF_8);assertEquals(List.of("1.9","1.10"),UpstreamMetadata.versions(result));assertTrue(text.contains("<latest>1.10</latest>"));assertTrue(text.contains("<release>1.10</release>"));assertTrue(text.contains("<extension>keep</extension>"));assertTrue(text.contains("<custom>keep-too</custom>"));}
 @Test public void noSurvivingVersionRemovesLatestAndRelease()throws Exception{byte[] xml=UpstreamMetadata.add(null,"g","a","1");String result=new String(UpstreamMetadata.remove(xml,Set.of("1")),StandardCharsets.UTF_8);assertFalse(result.contains("<latest>"));assertFalse(result.contains("<release>"));}
 @Test public void metadataRejectsExternalEntities(){assertThrows(Exception.class,()->UpstreamMetadata.parse("<!DOCTYPE metadata [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><metadata>&x;</metadata>".getBytes(StandardCharsets.UTF_8)));}
 @Test public void indexPublicationDoesNotDuplicateVersion()throws Exception{byte[] xml=UpstreamMetadata.add(null,"g","a","1");assertEquals(List.of("1"),UpstreamMetadata.versions(UpstreamMetadata.add(xml,"g","a","1")));}
}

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
import java.io.*;import java.nio.charset.StandardCharsets;import java.util.*;import java.util.zip.*;
import org.junit.Test;import static org.junit.Assert.*;
import com.braintribe.model.resource.Resource;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;
public class ArchiveBrowserTest {
 private Resource archive()throws Exception{var data=new ByteArrayOutputStream();try(var zip=new ZipOutputStream(data)){for(String name:List.of("META-INF/","META-INF/MANIFEST.MF","demo/Test.java","data.bin","../unsafe.txt")){zip.putNextEntry(new ZipEntry(name));if(!name.endsWith("/"))zip.write((name.equals("data.bin")?"\0\1\2":"Manifest-Version: 1.0\npublic class Test {}\n").getBytes(StandardCharsets.UTF_8));zip.closeEntry();}}byte[] bytes=data.toByteArray();var resource=Resource.createTransient(()->new ByteArrayInputStream(bytes));resource.setFileSize((long)bytes.length);return resource;}
 @Test public void inspectsDirectoriesAndPreviewsOrDownloadsEntriesWithoutExtraction()throws Exception{
  var browser=new ArchiveBrowser(null);var inventory=(ArchiveInventory)browser.process(archive(),"jar",InspectArtifactArchive.T.create());assertEquals(4,inventory.getEntries().size());assertEquals(1,inventory.getIgnoredEntries());assertFalse(inventory.getTruncated());assertFalse(inventory.getEntries().stream().filter(e->e.getName().equals("data.bin")).findFirst().get().getCanPreview());
  var preview=PreviewArchiveEntry.T.create();preview.setEntryName("META-INF/MANIFEST.MF");preview.setMaxBytes(8);var text=(PartPreview)browser.process(archive(),"jar",preview);assertTrue(text.getTruncated());assertEquals("Manifest",text.getText());
  var download=DownloadArchiveEntry.T.create();download.setEntryName("data.bin");var resource=(Resource)browser.process(archive(),"zip",download);assertEquals("data.bin",resource.getName());try(var stream=resource.openStream()){assertArrayEquals(new byte[]{0,1,2},stream.readAllBytes());}
 }
 @Test public void rejectsUnsafePathsAndEnforcesLimits()throws Exception{
  var request=PreviewArchiveEntry.T.create();request.setMaxBytes(100);request.setEntryName("../unsafe.txt");try{new ArchiveBrowser(null).process(archive(),"jar",request);fail();}catch(IllegalArgumentException expected){}
  var config=PocidadeConfiguration.T.create();config.setMaxArchiveEntries(1);var result=(ArchiveInventory)new ArchiveBrowser(config).process(archive(),"jar",InspectArtifactArchive.T.create());assertTrue(result.getTruncated());assertEquals(1,result.getEntries().size());
  config.setMaxArchiveBytes(1L);try{new ArchiveBrowser(config).process(archive(),"jar",InspectArtifactArchive.T.create());fail();}catch(IllegalArgumentException expected){}
  config.setMaxArchiveBytes(10000L);config.setMaxArchiveEntryBytes(1L);var download=DownloadArchiveEntry.T.create();download.setEntryName("data.bin");try{new ArchiveBrowser(config).process(archive(),"zip",download);fail();}catch(IllegalArgumentException expected){}
 }
 @Test public void browsesImmediatePathsImplicitDirectoriesAndBoundedTextPreviews()throws Exception {
  var request=BrowseArtifactArchive.T.create();request.setPageLimit(1);var browser=new ArchiveBrowser(null);
  var root=(ArchivePathInventory)browser.process(archive(),"jar",request);assertTrue(root.getDirectory());assertTrue(root.getHasMore());assertEquals("META-INF/",root.getEntries().get(0).getName());assertEquals(1,root.getIgnoredEntries());
  request.setArchivePath("demo/");var folder=(ArchivePathInventory)browser.process(archive(),"jar",request);assertEquals("demo/Test.java",folder.getEntries().get(0).getName());
  request.setArchivePath("META-INF/MANIFEST.MF");var file=(ArchivePathInventory)browser.process(archive(),"jar",request);assertFalse(file.getDirectory());assertTrue(file.getPreview().getText().contains("Manifest-Version"));
  request.setArchivePath("data.bin");file=(ArchivePathInventory)browser.process(archive(),"zip",request);assertNull(file.getPreview());assertFalse(file.getEntry().getCanPreview());
  request.setArchivePath("../unsafe.txt");try{browser.process(archive(),"jar",request);fail();}catch(IllegalArgumentException expected){}
 }

}

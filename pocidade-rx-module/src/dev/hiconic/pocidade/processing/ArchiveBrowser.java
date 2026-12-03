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
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import com.braintribe.model.resource.Resource;
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.NotFound;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;

/** Bounded inspection only: archive paths are never extracted into the filesystem. */
final class ArchiveBrowser {
    private final long maxArchive,maxEntry;private final int maxEntries;
    ArchiveBrowser(PocidadeConfiguration config) {
        maxArchive=config==null || config.getMaxArchiveBytes()==null?67108864L:config.getMaxArchiveBytes();
        maxEntry=config==null || config.getMaxArchiveEntryBytes()==null?33554432L:config.getMaxArchiveEntryBytes();
        maxEntries=config==null || config.getMaxArchiveEntries()==null?5000:config.getMaxArchiveEntries();
        if(maxArchive<=0 || maxEntry<=0 || maxEntry>=Integer.MAX_VALUE || maxEntries<=0)throw new IllegalArgumentException("Invalid archive limits");
    }
    static boolean supports(String type){return Set.of("jar","zip","war","ear").contains(type.toLowerCase(Locale.ROOT));}
    Object process(Resource resource,String type,ArtifactArchiveRequest request)throws IOException {
        if(!supports(type))throw new IllegalArgumentException("No ZIP/JAR inspection for this file type");
        if(resource.getFileSize()!=null && resource.getFileSize()>maxArchive)throw new IllegalArgumentException("Archive exceeds the inspection size limit; download it instead");
        Path temp=Files.createTempFile("pocidade-archive-",".zip");
        try {
            try(var input=resource.openStream();var output=Files.newOutputStream(temp)){copy(input,output,maxArchive);}
            try(var zip=new ZipFile(temp.toFile())) {
                if(request instanceof InspectArtifactArchive)return inventory(zip);
                if(request instanceof BrowseArtifactArchive browse)return browse(zip,browse);
                String name=request instanceof PreviewArchiveEntry preview?preview.getEntryName():((DownloadArchiveEntry)request).getEntryName();
                if(!safe(name))throw new IllegalArgumentException("A safe archive entry path is required");
                ZipEntry entry=zip.getEntry(name);
                if(entry==null || entry.isDirectory())throw new UnsatisfiedMaybeTunneling(Reasons.build(NotFound.T).text("Archive entry not found").toMaybe());
                if(entry.getSize()>maxEntry)throw new IllegalArgumentException("Archive entry exceeds the configured size limit");
                if(request instanceof PreviewArchiveEntry preview) {
                    if(preview.getMaxBytes()<1 || preview.getMaxBytes()>262144)throw new IllegalArgumentException("Preview limit must be 1..262144 bytes");
                    String language=language(name);if(language==null)throw new IllegalArgumentException("No text preview for this archive entry");
                    int limit=(int)Math.min(maxEntry,preview.getMaxBytes());byte[] bytes;
                    try(var input=zip.getInputStream(entry)){bytes=input.readNBytes(limit+1);}
                    var result=PartPreview.T.create();result.setLanguage(language);result.setText(new String(bytes,0,Math.min(bytes.length,limit),StandardCharsets.UTF_8));result.setTruncated(bytes.length>limit);return result;
                }
                var bytes=new ByteArrayOutputStream();try(var input=zip.getInputStream(entry)){copy(input,bytes,maxEntry);}
                byte[] data=bytes.toByteArray();var result=Resource.createTransient(()->new ByteArrayInputStream(data));result.setName(name.substring(name.lastIndexOf('/')+1));result.setFileSize((long)data.length);result.setMimeType("application/octet-stream");return result;
            } catch(ZipException e){throw new IllegalArgumentException("The file is not a readable ZIP/JAR archive");}
        }finally{Files.deleteIfExists(temp);}
    }
    private ArchivePathInventory browse(ZipFile zip,BrowseArtifactArchive request)throws IOException {
        if(request.getPageOffset()<0 || request.getPageLimit()<1 || request.getPageLimit()>1000)throw new IllegalArgumentException("Archive pagination requires offset >= 0 and limit 1..1000");
        String path=Objects.toString(request.getArchivePath(),"");if(!path.isEmpty() && !safe(path))throw new IllegalArgumentException("A safe archive-relative path is required");
        var result=ArchivePathInventory.T.create();result.setArchivePath(path);
        ZipEntry selected=path.isEmpty()?null:zip.getEntry(path);
        if(selected!=null && !selected.isDirectory()) {
            result.setEntry(entryInfo(selected));result.getEntry().setCanPreview(result.getEntry().getCanPreview() && selected.getSize()<=maxEntry);
            if(result.getEntry().getCanPreview()) {
                int limit=(int)Math.min(maxEntry,65536);byte[] bytes;try(var input=zip.getInputStream(selected)){bytes=input.readNBytes(limit+1);}
                var preview=PartPreview.T.create();preview.setText(new String(bytes,0,Math.min(bytes.length,limit),StandardCharsets.UTF_8));preview.setLanguage(language(path));preview.setTruncated(bytes.length>limit);result.setPreview(preview);
            }
            return result;
        }
        String prefix=path.isEmpty()?"":path.endsWith("/")?path:path+"/";
        var inventory=inventory(zip);var entries=new LinkedHashMap<String,ArchiveEntryInfo>();
        for(var entry:inventory.getEntries()) {
            if(!entry.getName().startsWith(prefix) || entry.getName().equals(prefix))continue;
            String relative=entry.getName().substring(prefix.length());int slash=relative.indexOf('/');
            if(slash>=0){String folder=prefix+relative.substring(0,slash+1);entries.computeIfAbsent(folder,key->{var info=ArchiveEntryInfo.T.create();info.setName(folder);info.setDirectory(true);info.setSize(-1L);info.setCompressedSize(-1L);return info;});}
            else entries.put(entry.getName(),entry);
        }
        if(!path.isEmpty() && entries.isEmpty() && selected==null)throw new UnsatisfiedMaybeTunneling(Reasons.build(NotFound.T).text("Archive path not found in the bounded inventory").toMaybe());
        var ordered=new ArrayList<>(entries.values());ordered.sort(Comparator.comparing((ArchiveEntryInfo entry)->!entry.getDirectory()).thenComparing(ArchiveEntryInfo::getName));
        int start=Math.min(request.getPageOffset(),ordered.size()),end=(int)Math.min(ordered.size(),(long)start+request.getPageLimit());
        result.setDirectory(true);result.setArchivePath(prefix);result.setEntries(new ArrayList<>(ordered.subList(start,end)));result.setHasMore(end<ordered.size());result.setTruncated(inventory.getTruncated());result.setIgnoredEntries(inventory.getIgnoredEntries());return result;
    }
    private static ArchiveEntryInfo entryInfo(ZipEntry entry){var info=ArchiveEntryInfo.T.create();info.setName(entry.getName());info.setDirectory(entry.isDirectory());info.setSize(entry.getSize());info.setCompressedSize(entry.getCompressedSize());if(entry.getTime()>=0)info.setModifiedAt(new Date(entry.getTime()));info.setCanPreview(!entry.isDirectory() && language(entry.getName())!=null);return info;}
    private ArchiveInventory inventory(ZipFile zip) {
        var result=ArchiveInventory.T.create();var entries=new ArrayList<ArchiveEntryInfo>();var names=new HashSet<String>();var iterator=zip.entries();int count=0,pathChars=0,ignored=0;
        while(iterator.hasMoreElements()) {
            var entry=iterator.nextElement();if(++count>maxEntries || (pathChars+=entry.getName().length())>1048576){result.setTruncated(true);break;}
            if(!safe(entry.getName())){ignored++;continue;}
            if(!names.add(entry.getName()))throw new IllegalArgumentException("Archive contains ambiguous duplicate entry names");
            var info=ArchiveEntryInfo.T.create();info.setName(entry.getName());info.setDirectory(entry.isDirectory());info.setSize(entry.getSize());info.setCompressedSize(entry.getCompressedSize());
            if(entry.getTime()>=0)info.setModifiedAt(new Date(entry.getTime()));info.setCanPreview(!entry.isDirectory() && language(entry.getName())!=null && entry.getSize()<=maxEntry);entries.add(info);
        }
        entries.sort(Comparator.comparing(ArchiveEntryInfo::getName));result.setEntries(entries);result.setIgnoredEntries(ignored);return result;
    }
    private static boolean safe(String name) {
        if(name==null || name.isEmpty() || name.length()>2048 || name.startsWith("/") || name.indexOf('\\')>=0 || name.chars().anyMatch(Character::isISOControl))return false;
        String path=name.endsWith("/")?name.substring(0,name.length()-1):name;
        for(String segment:path.split("/",-1))if(segment.isEmpty() || segment.equals(".") || segment.equals(".."))return false;return true;
    }
    static String language(String name) {
        String leaf=name.substring(name.lastIndexOf('/')+1),lower=leaf.toLowerCase(Locale.ROOT);
        if(lower.equals("manifest.mf") || lower.equals("license") || lower.equals("notice"))return "plaintext";
        int dot=lower.lastIndexOf('.');return dot<0?null:ArtifactBrowser.previewLanguage(lower.substring(dot+1));
    }
    private static void copy(InputStream input,OutputStream output,long limit)throws IOException {
        byte[] buffer=new byte[65536];long total=0;int read;
        while((read=input.read(buffer))!=-1){total+=read;if(total>limit)throw new IllegalArgumentException("Content exceeds the configured inspection limit");output.write(buffer,0,read);}
    }
}

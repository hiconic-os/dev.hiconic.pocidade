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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import dev.hiconic.pocidade.model.api.*;
public final class ChecksumParts {
 static String algorithm(String path){int dot=path.lastIndexOf('.');String a=dot<0?"":path.substring(dot+1);return UpstreamChecksums.ALGORITHMS.contains(a)?a:null;}
 static String base(String path){String a=algorithm(path);return a==null?null:path.substring(0,path.length()-a.length()-1);}
 public static java.util.List<String> algorithms(InventoryPart source){return java.util.List.of("sha256","sha512","sha1","md5").stream().filter(a->source.getChecksums().containsKey(a)||source.getPotential()&&(source.getMetadata()||EffectiveDescriptorService.descriptor(source)&&a.equals("sha256"))).toList();}
 public static InventoryChecksum potential(InventoryPart source,String algorithm){return describe(source,algorithm,false);}
 public static InventoryChecksum file(InventoryPart source,String algorithm){return describe(source,algorithm,true);}
 private static InventoryChecksum describe(InventoryPart source,String algorithm,boolean materialize){
  var result=InventoryChecksum.T.create();
  for(var property:InventoryPart.T.getProperties())if(!Set.of("id","globalId","partition").contains(property.getName()))property.set(result,property.get(source));
  String value=source.getChecksums().get(algorithm);result.setBasePath(source.getPath());result.setAlgorithm(algorithm);result.setValue(value);
  result.setGenerated(true);result.setPotential(!materialize);result.setName(source.getName()+"."+algorithm);result.setPath(source.getPath()+"."+algorithm);result.setClassifier(source.getName());result.setType(algorithm);result.setLiteral(true);
  var address=ArtifactPartAddress.T.create();address.setArtifact(source.getPart().getArtifact());address.setFileName(result.getName());result.setPart(address);
  if(!materialize){result.setSize((long)(switch(algorithm){case "sha512"->129;case "sha256"->65;case "sha1"->41;case "md5"->33;default->throw new IllegalArgumentException("Unknown checksum algorithm");}));result.setChecksums(new HashMap<>());result.setRevision(value==null?null:"checksum:"+algorithm+":"+value);return result;}
  byte[] bytes=(value+"\n").getBytes(StandardCharsets.US_ASCII);result.setSize((long)bytes.length);
  var hashes=new HashMap<String,String>();try{for(String a:UpstreamChecksums.ALGORITHMS)hashes.put(a,HexFormat.of().formatHex(MessageDigest.getInstance(switch(a){case "sha1"->"SHA-1";case "sha256"->"SHA-256";case "sha512"->"SHA-512";default->"MD5";}).digest(bytes)));}catch(Exception e){throw new IllegalStateException(e);}result.setChecksums(hashes);result.setRevision("checksum:"+algorithm+":"+value);return result;
 }
 static void list(Map<String,InventoryEntry> children){
  for(var entry:new ArrayList<>(children.values()))if(entry instanceof InventoryPart part && !(part instanceof InventoryChecksum) && algorithm(part.getName())==null)
   for(String a:algorithms(part))children.put(part.getName()+"."+a,potential(part,a));
 }
}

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
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import com.braintribe.model.generic.reflection.EntityType;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.reason.*;

/** mc's header-first, first-available-sidecar procedure, before any payload storage/commit. */
final class UpstreamChecksums {
 static final List<String> ALGORITHMS=List.of("md5","sha1","sha256","sha512");
 @FunctionalInterface interface Sidecars {byte[] read(String path)throws Exception;}
 record Verification(String algorithm,String expected) {
  void apply(StoredContent target){target.setVerifiedChecksumAlgorithm(algorithm);target.setVerifiedChecksum(expected);target.setChecksumVerifiedAt(new Date());}
 }
 static boolean sidecar(String path){String lower=path.toLowerCase(Locale.ROOT);return ALGORITHMS.stream().anyMatch(a->lower.endsWith("."+a));}
 static boolean verified(StoredContent content){String algorithm=content.getVerifiedChecksumAlgorithm(),hash=content.getVerifiedChecksum();return algorithm!=null&&hash!=null&&hash.equalsIgnoreCase(content.getChecksums().get(algorithm));}
 static Verification assertions(Repository repository,String path,Map<String,String> actual,Map<String,String> assertions){
  Verification selected=null;
  for(String algorithm:List.of("sha256","sha512","sha1","md5")){String expected=assertions.get(path+"."+algorithm);if(expected!=null){var verified=compare(repository,path,algorithm,expected,actual);if(selected==null)selected=verified;}}
  return selected;
 }
 static Verification verify(Repository repository,String path,Map<String,String> actual,Map<String,String> headers,Map<String,String> assertions,Sidecars sidecars)throws Exception{
  var verified=assertions(repository,path,actual,assertions);if(verified!=null){OperationMetrics.count("checksum.inventory",1);return verified;}return verify(repository,path,actual,headers,sidecars);
 }
 static Verification verify(Repository repository,String path,Map<String,String> actual,Map<String,String> headers,Sidecars sidecars)throws Exception{
  if(sidecar(path))return null; // A checksum assertion must not recursively request its own checksum.
  for(String algorithm:ALGORITHMS){String expected=headers.get(algorithm);if(expected!=null){OperationMetrics.count("checksum.header",1);return compare(repository,path,algorithm,expected.trim(),actual);}}
  for(String algorithm:ALGORITHMS){byte[] bytes=sidecars.read(path+"."+algorithm);if(bytes==null)continue;
   if(bytes.length>4096)throw failure(UpstreamChecksumInvalid.T,repository,path,algorithm,null,null,"Upstream checksum file exceeds 4096 bytes");
   String text=new String(bytes,StandardCharsets.US_ASCII).trim();int length=digits(algorithm);var matches=new ArrayList<String>();
   // Accept the plain digest, mc's legacy 'filename digest', and standard 'digest filename'.
   for(String token:text.split("\\s+"))if(token.matches("[a-fA-F0-9]{"+length+"}"))matches.add(token);
   if(matches.size()!=1)throw failure(UpstreamChecksumInvalid.T,repository,path,algorithm,null,null,"Upstream checksum file has no unambiguous hexadecimal digest");
   OperationMetrics.count("checksum.sidecar",1);return compare(repository,path,algorithm,matches.get(0),actual);
  }
  throw failure(UpstreamChecksumUnavailable.T,repository,path,null,null,null,"No upstream checksum header or checksum part is available");
 }
 static Verification compare(Repository repository,String path,String algorithm,String expected,Map<String,String> actual){
  if(!expected.matches("[a-fA-F0-9]{"+digits(algorithm)+"}"))throw failure(UpstreamChecksumInvalid.T,repository,path,algorithm,null,null,"Upstream checksum is not a valid hexadecimal digest");
  String computed=actual.get(algorithm);if(!expected.equalsIgnoreCase(computed))throw failure(UpstreamChecksumMismatch.T,repository,path,algorithm,expected.toLowerCase(Locale.ROOT),computed,"Downloaded content does not match its upstream checksum");
  return new Verification(algorithm,expected.toLowerCase(Locale.ROOT));
 }
 private static int digits(String algorithm){return switch(algorithm){case "md5"->32;case "sha1"->40;case "sha256"->64;case "sha512"->128;default->throw new IllegalArgumentException("Unsupported checksum algorithm");};}
 private static UnsatisfiedMaybeTunneling failure(EntityType<? extends UpstreamChecksumFailure> type,Repository repository,String path,String algorithm,String expected,String actual,String text){var reason=type.create();reason.setRepositoryName(repository.getName());reason.setPath(path);reason.setAlgorithm(algorithm);reason.setExpectedHash(expected);reason.setActualHash(actual);reason.setText(text);return new UnsatisfiedMaybeTunneling(reason.asMaybe());}
}

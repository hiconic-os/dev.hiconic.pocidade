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
import java.security.SecureRandom;
import java.util.*;
import java.util.function.LongSupplier;
import javax.crypto.*;
import javax.crypto.spec.*;
import com.braintribe.gm.model.reason.*;
import dev.hiconic.pocidade.model.reason.InvalidResolutionOperationToken;

/** Opaque, authenticated routing information. A token is never an authorization credential. */
public final class ResolutionOperationTokens {
 public record Owner(String operation,String application,String node,String incarnation,long expiresAt) {}
 private final Map<String,SecretKeySpec> keys; private final String active,audience; private final SecureRandom random=new SecureRandom();
 private final LongSupplier clock; private final boolean ephemeral;
 public ResolutionOperationTokens(Map<String,String> configured,String active,String audience){this(configured,active,audience,System::currentTimeMillis);}
 ResolutionOperationTokens(Map<String,String> configured,String active,String audience,LongSupplier clock){
  this.active=Objects.requireNonNull(active);this.audience=Objects.requireNonNull(audience);this.clock=clock;
  var material=new HashMap<>(configured);ephemeral=material.isEmpty();
  if(ephemeral){byte[] secret=new byte[32];random.nextBytes(secret);material.put(active,Base64.getEncoder().encodeToString(secret));}
  if(material.size()>8||!material.containsKey(active))throw new IllegalArgumentException("Resolution token key ring needs an active key and at most eight keys");
  var parsed=new HashMap<String,SecretKeySpec>();
  material.forEach((id,value)->{if(!id.matches("[A-Za-z0-9_-]{1,32}"))throw new IllegalArgumentException("Invalid resolution key ID");
   byte[] bytes=Base64.getDecoder().decode(value);if(bytes.length!=32)throw new IllegalArgumentException("Resolution token keys must be AES-256 keys");parsed.put(id,new SecretKeySpec(bytes,"AES"));});
  keys=Map.copyOf(parsed);
 }
 public boolean ephemeral(){return ephemeral;}
 public String encode(Owner owner){
  try{var buffer=new ByteArrayOutputStream();try(var out=new DataOutputStream(buffer)){out.writeUTF(owner.operation());out.writeUTF(owner.application());out.writeUTF(owner.node());out.writeUTF(owner.incarnation());out.writeLong(owner.expiresAt());}
   byte[] nonce=new byte[12];random.nextBytes(nonce);var cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,keys.get(active),new GCMParameterSpec(128,nonce));cipher.updateAAD(aad(active));
   byte[] encrypted=cipher.doFinal(buffer.toByteArray()),packet=new byte[nonce.length+encrypted.length];System.arraycopy(nonce,0,packet,0,12);System.arraycopy(encrypted,0,packet,12,encrypted.length);
   return "r1."+active+"."+Base64.getUrlEncoder().withoutPadding().encodeToString(packet);
  }catch(Exception e){throw new IllegalStateException("Cannot encode resolution operation routing token",e);}
 }
 public Maybe<Owner> decode(String token){
  try{if(token==null||token.length()>8192)throw new IllegalArgumentException();String[] fields=token.split("\\.",-1);
   if(fields.length!=3||!fields[0].equals("r1")||!keys.containsKey(fields[1]))throw new IllegalArgumentException();
   byte[] packet=Base64.getUrlDecoder().decode(fields[2]);if(packet.length<29)throw new IllegalArgumentException();
   var cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,keys.get(fields[1]),new GCMParameterSpec(128,packet,0,12));cipher.updateAAD(aad(fields[1]));
   try(var in=new DataInputStream(new ByteArrayInputStream(cipher.doFinal(packet,12,packet.length-12)))){
    var owner=new Owner(in.readUTF(),in.readUTF(),in.readUTF(),in.readUTF(),in.readLong());
    if(in.available()!=0||owner.expiresAt()<=clock.getAsLong()||!UUID.fromString(owner.operation()).toString().equals(owner.operation())
       ||owner.application().isBlank()||owner.node().isBlank()||owner.incarnation().isBlank())throw new IllegalArgumentException();
    return Maybe.complete(owner);
   }
  }catch(Exception e){return Reasons.build(InvalidResolutionOperationToken.T).text("This resolution operation link is invalid or has expired. Start a new resolution.").toMaybe();}
 }
 private byte[] aad(String key){return ("pocidade-resolution-operation/r1/"+key+"/"+audience).getBytes(StandardCharsets.UTF_8);}
}

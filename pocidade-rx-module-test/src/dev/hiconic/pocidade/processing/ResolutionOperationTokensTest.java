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
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

public class ResolutionOperationTokensTest {
 private static String key(int value){byte[] b=new byte[32];Arrays.fill(b,(byte)value);return Base64.getEncoder().encodeToString(b);}
 @Test public void routingIsOpaqueAuthenticatedAndPurposeBound(){
  var clock=new AtomicLong(1000);var codec=new ResolutionOperationTokens(Map.of("a",key(1)),"a","repo-app:access",clock::get);
  var owner=new ResolutionOperationTokens.Owner(UUID.randomUUID().toString(),"private-app","private-node","boot",5000);
  String token=codec.encode(owner);assertEquals(owner,codec.decode(token).get());assertFalse(token.contains("private"));
  assertNotEquals(token,codec.encode(owner));
  char last=token.charAt(token.length()-4);String tampered=token.substring(0,token.length()-4)+(last=='A'?'B':'A')+token.substring(token.length()-3);
  assertTrue(codec.decode(tampered).isUnsatisfied());
  assertTrue(new ResolutionOperationTokens(Map.of("a",key(1)),"a","other-access",clock::get).decode(token).isUnsatisfied());
  assertTrue(new ResolutionOperationTokens(Map.of("a",key(2)),"a","repo-app:access",clock::get).decode(token).isUnsatisfied());
  clock.set(5000);assertTrue(codec.decode(token).isUnsatisfied());
 }
 @Test public void keyRotationKeepsOnlyExplicitlyRetainedKeys(){
  var old=new ResolutionOperationTokens(Map.of("old",key(1)),"old","access");
  var owner=new ResolutionOperationTokens.Owner(UUID.randomUUID().toString(),"app","node","boot",System.currentTimeMillis()+60000);
  String token=old.encode(owner);
  var rotated=new ResolutionOperationTokens(Map.of("old",key(1),"new",key(2)),"new","access");assertEquals(owner,rotated.decode(token).get());assertTrue(rotated.encode(owner).startsWith("r1.new."));
  assertTrue(new ResolutionOperationTokens(Map.of("new",key(2)),"new","access").decode(token).isUnsatisfied());
 }
 @Test public void rejectsMalformedAndUnboundedInputAndWeakKeys(){
  var codec=new ResolutionOperationTokens(Map.of(),"local","access");assertTrue(codec.ephemeral());
  for(String token:Arrays.asList(null,"","r2.local.aa","r1.unknown.aa","x".repeat(9000)))assertTrue(codec.decode(token).isUnsatisfied());
  assertThrows(IllegalArgumentException.class,()->new ResolutionOperationTokens(Map.of("x",Base64.getEncoder().encodeToString(new byte[16])),"x","access"));
 }
}

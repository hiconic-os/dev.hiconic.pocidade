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
package dev.hiconic.pocidade.test;
import com.sun.net.httpserver.HttpExchange;
/** Existing integration fixtures model upstreams which supply a valid checksum header. */
public final class UpstreamFixture {
 public static void respond(HttpExchange exchange,byte[] bytes)throws java.io.IOException{
  if(java.util.List.of("Md5","Sha1","Sha256","Sha512").stream().noneMatch(a->exchange.getResponseHeaders().containsKey("X-Checksum-"+a)))try{exchange.getResponseHeaders().set("X-Checksum-Sha256",java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)));}catch(java.security.GeneralSecurityException e){throw new AssertionError(e);}
  exchange.sendResponseHeaders(200,bytes.length);
 }
 private UpstreamFixture(){}
}

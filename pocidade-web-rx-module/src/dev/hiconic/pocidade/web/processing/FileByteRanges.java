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
package dev.hiconic.pocidade.web.processing;
import java.util.*;
import java.math.BigInteger;
import dev.hiconic.pocidade.model.api.InventoryPart;
import jakarta.servlet.http.*;
/** Single byte ranges (inclusive). Unsupported units and multipart requests use a full 200 response. */
final class FileByteRanges {
 record Selection(long start,long end,boolean unsatisfied){long length(){return end-start+1;}}
 static Selection select(HttpServletRequest request,HttpServletResponse response,InventoryPart file){
  if(!"GET".equals(request.getMethod()))return null;String header=String.join(",",Collections.list(request.getHeaders("Range"))).trim();
  if(header.isEmpty()||header.length()>2048||header.contains(","))return null;int equals=header.indexOf('=');if(equals<0||!header.substring(0,equals).trim().equalsIgnoreCase("bytes"))return null;
  String condition=request.getHeader("If-Range");if(condition!=null&&!matches(request,response,file,condition.trim()))return null;
  String value=header.substring(equals+1).trim();var matcher=java.util.regex.Pattern.compile("([0-9]*)-([0-9]*)").matcher(value);long size=file.getSize();
  if(!matcher.matches()||matcher.group(1).isEmpty()&&matcher.group(2).isEmpty()||size==0)return new Selection(0,0,true);
  if(matcher.group(1).isEmpty()){long count=number(matcher.group(2));return count==0?new Selection(0,0,true):new Selection(Math.max(0,size-count),size-1,false);}
  long start=number(matcher.group(1)),end=matcher.group(2).isEmpty()?size-1:Math.min(number(matcher.group(2)),size-1);return start>=size||end<start?new Selection(0,0,true):new Selection(start,end,false);
 }
 private static boolean matches(HttpServletRequest request,HttpServletResponse response,InventoryPart file,String condition){
  if(condition.startsWith("W/"))return false;if(condition.startsWith("\""))return condition.equals(response.getHeader("ETag"));
  // A mutable file's second-resolution date is not a reliable strong validator. Use its ETag instead.
  if(!file.getImmutable()||file.getCreatedAt()==null)return false;try{long since=request.getDateHeader("If-Range");return since>=0&&since/1000==file.getCreatedAt().getTime()/1000;}catch(IllegalArgumentException badDate){return false;}
 }
 private static long number(String text){return new BigInteger(text).min(BigInteger.valueOf(Long.MAX_VALUE)).longValue();}
 private FileByteRanges(){}
}

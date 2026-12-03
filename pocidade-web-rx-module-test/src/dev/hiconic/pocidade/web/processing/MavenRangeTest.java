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
import static org.junit.Assert.*;
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.*;
import java.util.*;
import org.junit.Test;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import com.braintribe.codec.marshaller.common.BasicConfigurableMarshallerRegistry;
import com.braintribe.model.processing.service.common.eval.ConfigurableServiceRequestEvaluator;
import com.braintribe.model.resource.Resource;
import dev.hiconic.pocidade.model.api.*;
public class MavenRangeTest {
 static final byte[] DATA="0123456789".getBytes(StandardCharsets.US_ASCII);
 static final class Result implements InvocationHandler{
  int status=200;final Map<String,String> headers=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);final ByteArrayOutputStream bytes=new ByteArrayOutputStream();final PrintWriter writer=new PrintWriter(new OutputStreamWriter(bytes,StandardCharsets.UTF_8));
  final HttpServletResponse response=(HttpServletResponse)Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{HttpServletResponse.class},this);
  String text(){writer.flush();return bytes.toString(StandardCharsets.UTF_8);}
  public Object invoke(Object p,Method m,Object[] a){String n=m.getName();if(n.equals("setStatus")){status=(int)a[0];return null;}if(n.equals("getStatus"))return status;
   if(n.equals("setHeader")||n.equals("addHeader")){if(a[1]==null)headers.remove(a[0]);else headers.put((String)a[0],(String)a[1]);return null;}if(n.equals("getHeader"))return headers.get(a[0]);if(n.equals("getHeaders"))return headers.containsKey(a[0])?List.of(headers.get(a[0])):List.of();if(n.equals("getHeaderNames"))return headers.keySet();
   if(n.equals("setDateHeader")){headers.put((String)a[0],DateTimeFormatter.RFC_1123_DATE_TIME.format(Instant.ofEpochMilli((long)a[1]).atZone(ZoneOffset.UTC)));return null;}if(n.equals("setContentLengthLong")||n.equals("setContentLength")){headers.put("Content-Length",a[0].toString());return null;}if(n.equals("setContentType")){headers.put("Content-Type",(String)a[0]);return null;}if(n.equals("getWriter"))return writer;
   if(n.equals("getOutputStream"))return new ServletOutputStream(){public boolean isReady(){return true;}public void setWriteListener(WriteListener l){}public void write(int b){bytes.write(b);}};return empty(m.getReturnType());}
 }
 static Object empty(Class<?> type){if(type==boolean.class)return false;if(type==int.class)return 0;if(type==long.class)return 0L;return null;}
 static HttpServletRequest request(String method,Map<String,String> headers,Map<String,String> parameters){var attributes=new HashMap<String,Object>();var normalized=new TreeMap<String,String>(String.CASE_INSENSITIVE_ORDER);normalized.putAll(headers);
  return (HttpServletRequest)Proxy.newProxyInstance(MavenRangeTest.class.getClassLoader(),new Class<?>[]{HttpServletRequest.class},(p,m,a)->switch(m.getName()){
   case "getMethod"->method;case "getHeader"->normalized.get(a[0]);case "getHeaders"->Collections.enumeration(normalized.containsKey(a[0])?List.of(normalized.get(a[0])):List.of());case "getHeaderNames"->Collections.enumeration(normalized.keySet());
   case "getDateHeader"->{String date=normalized.get(a[0]);if(date==null)yield -1L;try{yield ZonedDateTime.parse(date,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli();}catch(DateTimeException invalid){throw new IllegalArgumentException(invalid);}}
   case "getPathInfo"->"/test/dev/example/lib/1/lib-1.jar";case "getRequestURI"->"/maven/test/dev/example/lib/1/lib-1.jar";case "getContextPath"->"";case "getServletPath"->"/maven";case "getScheme"->"http";case "getServerName"->"localhost";case "getServerPort"->80;
   case "getParameter"->parameters.get(a[0]);case "getParameterNames"->Collections.enumeration(parameters.keySet());case "getParameterValues"->parameters.containsKey(a[0])?new String[]{parameters.get(a[0])}:null;case "getParameterMap"->{var map=new HashMap<String,String[]>();parameters.forEach((k,v)->map.put(k,new String[]{v}));yield map;}
   case "getAttribute"->attributes.get(a[0]);case "setAttribute"->{attributes.put((String)a[0],a[1]);yield null;}case "getCharacterEncoding"->"UTF-8";case "getLocale"->Locale.ROOT;default->empty(m.getReturnType());});
 }
 static final class Fixture{
  final InventoryPart file=InventoryPart.T.create();final MavenRepositoryServlet servlet;int downloads;boolean brokenStream;DownloadRepositoryFile last;
  Fixture()throws Exception{file.setSize(10L);file.setType("jar");file.setRevision("generation");file.setCanDownload(true);file.setImmutable(true);file.setCreatedAt(new Date(System.currentTimeMillis()-120000));file.getChecksums().put("sha256",java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(DATA)));
   var evaluator=new ConfigurableServiceRequestEvaluator();evaluator.setServiceProcessor((context,request)->{if(request instanceof ListRepositoryPath){var inventory=RepositoryInventory.T.create();inventory.setFile(file);return inventory;}if(request instanceof DownloadRepositoryFile download){downloads++;last=download;int start=download.getRangeStart()==null?0:Math.toIntExact(download.getRangeStart()),end=download.getRangeEnd()==null?10:Math.toIntExact(download.getRangeEnd()+1);var bytes=Arrays.copyOfRange(DATA,start,end);var resource=Resource.createTransient(()->{if(brokenStream)throw new IOException("Fixture stream unavailable");return new ByteArrayInputStream(bytes);});resource.setFileSize((long)bytes.length);return resource;}throw new AssertionError(request);});servlet=new MavenRepositoryServlet(()->evaluator,new BasicConfigurableMarshallerRegistry()){@Override public void log(String message,Throwable error){}};
  }
  Result call(String method,Map<String,String> headers)throws Exception{return call(method,headers,Map.of());}
  Result call(String method,Map<String,String> headers,Map<String,String> parameters)throws Exception{var result=new Result();var req=request(method,headers,parameters);if(method.equals("HEAD"))servlet.doHead(req,result.response);else servlet.doGet(req,result.response);return result;}
 }
 @Test public void returnsExactClosedOpenAndSuffixRangesThroughTheApi()throws Exception{for(var pair:Map.of("bytes=2-5","2345","bytes=7-","789","bytes=-3","789","bytes=0-9999999999999999999999999","0123456789").entrySet()){var f=new Fixture();var response=f.call("GET",Map.of("Range",pair.getKey()));assertEquals(206,response.status);assertEquals(pair.getValue(),response.text());assertEquals(String.valueOf(pair.getValue().length()),response.headers.get("Content-Length"));assertEquals("bytes",response.headers.get("Accept-Ranges"));assertNotNull(response.headers.get("Content-Range"));assertEquals(f.file.getChecksums().get("sha256"),response.headers.get("X-Checksum-Sha256"));assertNotNull(f.last.getRangeStart());assertEquals("generation",f.last.getExpectedRevision());}}
 @Test public void reportsUnsatisfiableRangeWithReasonAndTotalLength()throws Exception{for(String range:List.of("bytes=10-","bytes=6-3","bytes=-0","bytes=999999999999999999999-")){var f=new Fixture();var response=f.call("GET",Map.of("Range",range));assertEquals(range,416,response.status);assertEquals("bytes */10",response.headers.get("Content-Range"));assertTrue(response.text().contains("InvalidArgument"));assertEquals(0,f.downloads);assertNull(response.headers.get("X-Checksum-Sha256"));}}
 @Test public void honorsStrongIfRangeAndFallsBackToFullBodyOnMismatch()throws Exception{var f=new Fixture();String etag=f.call("HEAD",Map.of()).headers.get("ETag");for(String validator:List.of(etag,"\"different\"","W/"+etag,"not-a-date")){var response=f.call("GET",Map.of("Range","bytes=3-4","If-Range",validator));assertEquals(validator.equals(etag)?206:200,response.status);assertEquals(validator.equals(etag)?"34":"0123456789",response.text());}String date=f.call("HEAD",Map.of()).headers.get("Last-Modified");assertEquals(206,f.call("GET",Map.of("Range","bytes=3-4","If-Range",date)).status);f.file.setImmutable(false);assertEquals(200,f.call("GET",Map.of("Range","bytes=3-4","If-Range",date)).status);}
 @Test public void ignoresRangesForHeadAndUnsupportedUnitsOrMultipleRanges()throws Exception{var f=new Fixture();var head=f.call("HEAD",Map.of("Range","bytes=2-4"));assertEquals(200,head.status);assertEquals("10",head.headers.get("Content-Length"));assertEquals("",head.text());assertEquals(0,f.downloads);for(String range:List.of("bytes=0-1,3-4","items=0-1")){var response=f.call("GET",Map.of("Range",range));assertEquals(200,response.status);assertEquals("0123456789",response.text());assertNull(response.headers.get("Content-Range"));}}
 @Test public void authorizationAndNotModifiedPrecedeRangeHandling()throws Exception{var f=new Fixture();String etag=f.call("HEAD",Map.of()).headers.get("ETag");assertEquals(304,f.call("GET",Map.of("Range","bytes=99-","If-None-Match",etag)).status);assertEquals(0,f.downloads);f.file.setCanDownload(false);var forbidden=f.call("GET",Map.of("Range","bytes=99-"));assertEquals(403,forbidden.status);assertNull(forbidden.headers.get("Content-Range"));assertEquals(0,f.downloads);}
 @Test public void exposesRangeDocumentationOnTheEndpointHelpPage()throws Exception{var result=new Fixture().call("GET",Map.of(),Map.of("action","help"));assertEquals(200,result.status);assertTrue(result.text().contains("HTTP headers and byte ranges"));assertTrue(result.text().contains("If-Range"));assertTrue(result.text().contains("416"));assertTrue(result.text().contains("COMPLETE file"));}
 @Test public void rangeStreamFailureClearsPartialAndChecksumHeaders()throws Exception{var f=new Fixture();f.brokenStream=true;var response=f.call("GET",Map.of("Range","bytes=2-4"));assertEquals(500,response.status);assertNull(response.headers.get("Content-Range"));assertNull(response.headers.get("X-Checksum-Sha256"));assertTrue(response.text().contains("InternalError"));}
 @Test public void checksumFileLinksAreSeparateFromTheMainPartTable(){
  var part=InventoryPart.T.create();part.setCanDownload(true);part.setClassifier("");var address=ArtifactPartAddress.T.create();address.setArtifact(ArtifactAddress.T.create());part.setPart(address);part.setName("lib-1.jar");part.setPath("dev/example/lib/1/lib-1.jar");part.setType("jar");part.setSize(10L);part.getChecksums().put("sha256","a".repeat(64));
  var inventory=RepositoryInventory.T.create();inventory.setRepositoryName("test");inventory.setPath("dev/example/lib/1/");inventory.setDirectory(true);inventory.getEntries().add(part);
  var endpoint=MavenEndpoint.T.create();String html=MavenRepositoryServlet.html(inventory,"/maven/test/",0,200,endpoint);
  assertTrue(html.contains("<section class=\"checksum-files\""));assertFalse(html.contains("<details"));assertEquals(2,html.split("<table",-1).length-1);assertTrue(html.contains("class=\"inventory-action\""));assertTrue(html.contains("target=\"_blank\""));assertFalse(com.braintribe.devrock.mc.core.commons.HtmlContentParser.extractHrefs(html).stream().anyMatch(href->href.contains("action=")));assertTrue(html.contains("lib-1.jar.sha256"));assertFalse(html.substring(0,html.indexOf("</table>")).contains("lib-1.jar.sha256"));
 }
 @Test public void textPreviewChangesOnlyPresentationAndPreservesRawDownloadHeaders()throws Exception{
  var f=new Fixture();f.file.setType("yaml");var raw=f.call("GET",Map.of());var preview=f.call("GET",Map.of(),Map.of("action","preview"));
  assertEquals(200,preview.status);assertEquals("application/yaml",raw.headers.get("Content-Type"));assertEquals("text/plain;charset=UTF-8",preview.headers.get("Content-Type"));assertEquals("inline",preview.headers.get("Content-Disposition"));assertEquals(raw.text(),preview.text());assertEquals(raw.headers.get("ETag"),preview.headers.get("ETag"));assertEquals(raw.headers.get("X-Checksum-Sha256"),preview.headers.get("X-Checksum-Sha256"));
  assertEquals("text/plain;charset=UTF-8",f.call("HEAD",Map.of(),Map.of("action","preview")).headers.get("Content-Type"));
  var range=f.call("GET",Map.of("Range","bytes=2-4"),Map.of("action","preview"));assertEquals(206,range.status);assertEquals("234",range.text());
  f.file.setType("jar");assertEquals(400,f.call("GET",Map.of(),Map.of("action","preview")).status);
  f.file.setType("pom");assertEquals("application/xml",f.call("GET",Map.of()).headers.get("Content-Type"));
 }
}

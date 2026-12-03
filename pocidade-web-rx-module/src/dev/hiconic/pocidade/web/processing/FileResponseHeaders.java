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
import dev.hiconic.pocidade.model.api.InventoryPart;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Headers describe the exact stored bytes; no payload is read to answer HEAD or a conditional request. */
final class FileResponseHeaders {
    private record Algorithm(String name,int length){}
    private static final Map<String,Algorithm> ALGORITHMS=Map.of(
        "md5",new Algorithm("Md5",32),"sha1",new Algorithm("Sha1",40),
        "sha256",new Algorithm("Sha256",64),"sha512",new Algorithm("Sha512",128));
    private FileResponseHeaders(){}
    static boolean apply(HttpServletRequest request,HttpServletResponse response,InventoryPart file) {
        Map<String,String> hashes=new HashMap<>();
        file.getChecksums().forEach((key,value)->{
            if(key==null || value==null)return;
            String normalized=key.toLowerCase(Locale.ROOT).replace("-","").replace("_","");
            Algorithm algorithm=ALGORITHMS.get(normalized);
            if(algorithm!=null && value.matches("[a-fA-F0-9]{"+algorithm.length+"}"))hashes.put(normalized,value.toLowerCase(Locale.ROOT));
        });
        hashes.forEach((algorithm,value)->response.setHeader("X-Checksum-"+ALGORITHMS.get(algorithm).name,value));
        String etag=null;
        for(String algorithm:List.of("sha256","sha512","sha1","md5"))if(hashes.containsKey(algorithm)){etag="\""+algorithm+":"+hashes.get(algorithm)+"\"";break;}
        if(etag!=null)response.setHeader("ETag",etag);
        long modified=file.getCreatedAt()==null?-1:file.getCreatedAt().getTime();
        if(modified>=0)response.setDateHeader("Last-Modified",modified);
        response.setHeader("Cache-Control",(file.getPubliclyDownloadable()?"public":"private")
            +(file.getImmutable()?", max-age=31536000, immutable":", max-age=0, must-revalidate")+", no-transform");
        String ifNoneMatch=request.getHeader("If-None-Match");
        if(ifNoneMatch!=null) {
            for(String candidate:ifNoneMatch.split(",")) {
                candidate=candidate.trim();if(candidate.startsWith("W/"))candidate=candidate.substring(2).trim();
                if(candidate.equals("*") || etag!=null && candidate.equals(etag))return true;
            }
            return false; // If-None-Match takes precedence over If-Modified-Since, including a non-match.
        }
        try{long since=request.getDateHeader("If-Modified-Since");return modified>=0 && since>=0 && modified/1000<=since/1000;}
        catch(IllegalArgumentException ignored){return false;} // Invalid HTTP dates do not turn a valid download into a client error.
    }
}

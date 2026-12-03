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
/** HTTP media-range quality, specificity and order; an explicit q=0 overrides a wildcard. */
public final class InventoryNegotiation {
    private InventoryNegotiation(){}
    private record Range(String type,double quality,int specificity,int order){}
    public static String select(String header,List<String> formats) {
        if(header==null || header.isBlank())return "text/html";
        List<Range> ranges=new ArrayList<>();int index=0;
        for(String item:header.split(",")) {
            String[] fields=item.trim().toLowerCase(Locale.ROOT).split(";");String type=fields[0].trim();double quality=1;
            if(!type.matches("(?:[a-z0-9!#$&^_.+*-]+)/[a-z0-9!#$&^_.+*-]+"))continue;
            for(int i=1;i<fields.length;i++)if(fields[i].trim().startsWith("q="))try{quality=Double.parseDouble(fields[i].trim().substring(2));}catch(NumberFormatException e){quality=0;}
            if(!Double.isFinite(quality)||quality<0||quality>1)quality=0;
            ranges.add(new Range(type,quality,type.equals("*/*")?0:type.endsWith("/*")?1:2,index++));
        }
        String best=null;double bestQuality=-1;int bestSpecificity=-1,bestOrder=Integer.MAX_VALUE;
        for(String candidate:formats) {
            String type=candidate.split(";",2)[0].trim().toLowerCase(Locale.ROOT);Range match=null;
            for(Range range:ranges)if(range.type.equals("*/*") || range.type.equals(type) || range.type.endsWith("/*") && type.startsWith(range.type.substring(0,range.type.length()-1))) {
                if(match==null || range.specificity>match.specificity)match=range;
            }
            if(match==null || match.quality<=0)continue;
            if(match.quality>bestQuality || match.quality==bestQuality && (match.specificity>bestSpecificity || match.specificity==bestSpecificity && match.order<bestOrder)) {
                best=candidate;bestQuality=match.quality;bestSpecificity=match.specificity;bestOrder=match.order;
            }
        }
        return best;
    }
}

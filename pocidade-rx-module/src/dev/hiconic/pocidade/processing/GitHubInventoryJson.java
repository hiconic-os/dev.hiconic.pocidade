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
import java.util.*;
import com.fasterxml.jackson.core.*;

/** GitHub's unmodeled wire JSON stays outside the repository domain model. */
final class GitHubInventoryJson {
 private static final JsonFactory FACTORY=new JsonFactory();
 static String write(Object value)throws IOException{var out=new StringWriter();try(var g=FACTORY.createGenerator(out)){write(g,value);}return out.toString();}
 private static void write(JsonGenerator g,Object v)throws IOException{
  if(v==null)g.writeNull();else if(v instanceof Map<?,?> m){g.writeStartObject();var keys=new TreeSet<String>();for(var k:m.keySet())keys.add((String)k);for(var k:keys){g.writeFieldName(k);write(g,m.get(k));}g.writeEndObject();}
  else if(v instanceof Collection<?> c){g.writeStartArray();for(var x:c)write(g,x);g.writeEndArray();}
  else if(v instanceof String s)g.writeString(s);else if(v instanceof Boolean b)g.writeBoolean(b);else if(v instanceof Number n)g.writeNumber(n.toString());else throw new IOException("Unsupported GitHub JSON value");
 }
 static Object read(String value)throws IOException{try(var p=FACTORY.createParser(value)){p.nextToken();Object result=read(p,0);if(p.nextToken()!=null)throw new IOException("Trailing GitHub JSON data");return result;}}
 private static Object read(JsonParser p,int depth)throws IOException{
  if(depth>64)throw new IOException("GitHub JSON nesting exceeds limit");
  return switch(p.currentToken()){
   case START_OBJECT->{var m=new LinkedHashMap<String,Object>();while(p.nextToken()!=JsonToken.END_OBJECT){if(p.currentToken()!=JsonToken.FIELD_NAME)throw new IOException("Expected JSON field");String key=p.currentName();p.nextToken();if(m.containsKey(key))throw new IOException("Duplicate GitHub JSON field");m.put(key,read(p,depth+1));}yield m;}
   case START_ARRAY->{var a=new ArrayList<Object>();while(p.nextToken()!=JsonToken.END_ARRAY)a.add(read(p,depth+1));yield a;}
   case VALUE_STRING->p.getText();case VALUE_NUMBER_INT->p.getLongValue();case VALUE_NUMBER_FLOAT->p.getDecimalValue();case VALUE_TRUE->true;case VALUE_FALSE->false;case VALUE_NULL->null;
   default->throw new IOException("Invalid GitHub JSON value");
  };
 }
}

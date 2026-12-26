// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.processing;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.braintribe.codec.marshaller.yaml.YamlMarshaller;
import com.braintribe.gm.model.reason.Reason;
import dev.hiconic.pocidade.model.RepositorySyncItem;

/** Full typed causes in a bounded VARCHAR document, without relational Reason trees or PG LOBs. */
final class SyncTransferFailures {
 static Map<String,String> read(RepositorySyncItem item){
  var result=new LinkedHashMap<String,String>();if(item.getTransferFailures()==null)return result;
  try{var data=(Map<?,?>)GitHubInventoryJson.read(item.getTransferFailures());for(var e:data.entrySet())result.put((String)e.getKey(),(String)e.getValue());return result;}
  catch(IOException e){throw new UncheckedIOException(e);}
 }
 static String reason(Reason reason){var out=new ByteArrayOutputStream();new YamlMarshaller().marshall(out,reason);return out.toString(StandardCharsets.UTF_8);}
 static void write(RepositorySyncItem item,Map<String,String> failures){
  try{String data=failures.isEmpty()?null:GitHubInventoryJson.write(failures);if(data!=null&&data.length()>1048576)throw new IllegalStateException("Transfer failure details exceed the durable document limit; inspect and retry this version");item.setTransferFailures(data);}
  catch(IOException e){throw new UncheckedIOException(e);}
 }
 static List<Reason> reasons(RepositorySyncItem item){var result=new ArrayList<Reason>();for(var yaml:read(item).values()){Object value=new YamlMarshaller().unmarshall(new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8)));if(!(value instanceof Reason reason))throw new IllegalStateException("Invalid persisted transfer failure");result.add(reason);}return result;}
}

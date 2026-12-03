// Licensed under the Apache License, Version 2.0.
package dev.hiconic.pocidade.processing;

import java.io.*;
import java.security.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import com.braintribe.devrock.mc.core.repository.index.*;
import com.braintribe.model.artifact.essential.VersionedArtifactIdentification;
import com.braintribe.model.resource.source.ResourceSource;
import dev.hiconic.pocidade.model.RepositoryUpstreamState;

/** Payload access and bounded immutable catalog materialization; publication remains transactional in the change source. */
final class RepositoryIndexSnapshots {
 record Coordinate(String group,String artifact,String version) {}
 private final ProxyCache storage;
 private final com.github.benmanes.caffeine.cache.Cache<String,List<Coordinate>> catalogs=com.github.benmanes.caffeine.cache.Caffeine.newBuilder().maximumWeight(16*1024*1024).weigher((String key,List<Coordinate> value)->value.stream().mapToInt(c->96+2*(c.group().length()+c.artifact().length()+c.version().length())).sum()).build();
 RepositoryIndexSnapshots(ProxyCache storage){this.storage=storage;}
 ArtifactIndex verify(String repository,byte[] bytes)throws IOException{try(var trace=ResolutionTrace.phase("index.snapshot.verify",repository,"")){return parse(bytes);}}
 ResourceSource store(String repository,byte[] bytes)throws IOException{try(var trace=ResolutionTrace.phase("index.snapshot.store",repository,"")){return storage.storeIndex(bytes);}}
 void release(String repository,ResourceSource source)throws IOException{try(var trace=ResolutionTrace.phase("index.snapshot.delete",repository,"")){storage.deleteIndex(source);}}
 List<Coordinate> coordinates(RepositoryUpstreamState saved)throws IOException{
  String digest=saved.getIndexSha256();var hit=catalogs.getIfPresent(digest);if(hit!=null)return hit;
  try(var trace=ResolutionTrace.phase("index.snapshot.materialize",saved.getKey(),"")){
   byte[] bytes=storage.readIndex(saved.getIndexSource());if(!digest.equals(sha256(bytes)))throw new IOException("Saved artifact-index checksum mismatch");
   var parsed=parse(bytes);var result=new ArrayList<Coordinate>();for(String key:parsed.getArtifacts())if(parsed.get(key).getLastOperation()!=ArtifactIndexOperation.DELETED){var id=VersionedArtifactIdentification.parse(key);result.add(new Coordinate(id.getGroupId(),id.getArtifactId(),id.getVersion()));}
   result.sort(Comparator.comparing(Coordinate::group).thenComparing(Coordinate::artifact).thenComparing(Coordinate::version));var immutable=List.copyOf(result);catalogs.put(digest,immutable);return immutable;
  }
 }
 static String sha256(byte[] bytes){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
 static ArtifactIndex parse(byte[] compressed)throws IOException{
  byte[] bytes;try(var gzip=new GZIPInputStream(new ByteArrayInputStream(compressed))){bytes=gzip.readNBytes(134217729);if(bytes.length>134217728)throw new IOException("Expanded artifact-index exceeds limit");}
  try{return ArtifactIndex.read(new ByteArrayInputStream(bytes),true);}catch(Exception e){throw new IOException("Invalid artifact-index",e);}
 }
}

// Licensed under the Apache License, Version 2.0.
package dev.hiconic.pocidade.client;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;
import dev.hiconic.pocidade.model.api.PreparedFile;
public class DescriptorBatchesTest {
 private PreparedFile file(Long size){var file=PreparedFile.T.create();file.setSize(size);return file;}
 @Test public void smallFilesFollowBytesAndOnlyThenTheEntryGuard(){
  var files=new ArrayList<PreparedFile>();for(int i=0;i<600;i++)files.add(file(700L));
  assertEquals(1,DescriptorBatches.split(files,2048,33554432).size());assertEquals(3,DescriptorBatches.split(files,256,33554432).size());
  assertEquals(List.of(2,1),DescriptorBatches.split(List.of(file(10L),file(10L),file(1L)),2048,20).stream().map(List::size).toList());
 }
 @Test public void unknownSizesReserveMemoryAndOversizeNeverExceedsTheBudget(){
  assertEquals(List.of(2,1),DescriptorBatches.split(List.of(file(null),file(-1L),file(null)),2048,33554432).stream().map(List::size).toList());
  assertThrows(IllegalArgumentException.class,()->DescriptorBatches.split(List.of(file(33554433L)),2048,33554432));
  assertTrue(DescriptorBatches.split(List.of(),2048,33554432).isEmpty());
 }
}

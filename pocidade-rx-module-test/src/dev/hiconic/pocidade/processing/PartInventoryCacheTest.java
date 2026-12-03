// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.processing;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.Test;
import static org.junit.Assert.*;
import dev.hiconic.pocidade.model.api.*;

public class PartInventoryCacheTest {
 private RepositoryInventory inventory(String name){var result=RepositoryInventory.T.create();result.setDirectory(true);var part=InventoryPart.T.create();part.setName(name);part.setSize(1L);part.getChecksums().put("sha256","a".repeat(64));result.getEntries().add(part);return result;}
 @Test public void callerMutationCannotChangeSharedOverviewsAndKeysSeparateScopeGenerationAndArtifact(){
  var cache=new ResolutionModelCaches();var calls=new AtomicInteger();Supplier<RepositoryInventory> load=()->{calls.incrementAndGet();return inventory("original");};
  var first=cache.inventory("scope-a",1,"g:a#1",load);((InventoryPart)first.getEntries().get(0)).setName("changed");
  var second=cache.inventory("scope-a",1,"g:a#1",load);assertEquals("original",second.getEntries().get(0).getName());second.getEntries().clear();
  assertEquals(1,cache.inventory("scope-a",1,"g:a#1",load).getEntries().size());assertEquals(1,calls.get());
  cache.inventory("scope-b",1,"g:a#1",load);cache.inventory("scope-a",2,"g:a#1",load);cache.inventory("scope-a",1,"g:b#1",load);assertEquals(4,calls.get());
 }
 @Test public void exceptionsAreNotCachedAndOrdinaryCacheInvalidationRemovesOverviews(){
  var cache=new ResolutionModelCaches();var calls=new AtomicInteger();
  for(int n=0;n<2;n++)assertThrows(IllegalStateException.class,()->cache.inventory("scope",1,"g:a#1",()->{calls.incrementAndGet();throw new IllegalStateException("retry");}));
  assertEquals(2,calls.get());cache.inventory("scope",1,"g:a#1",()->inventory("before"));cache.invalidate(false);
  assertEquals("after",cache.inventory("scope",1,"g:a#1",()->inventory("after")).getEntries().get(0).getName());
 }
 @Test public void concurrentPurgeDuringFillCannotRepublishAnInvalidatedOverview(){
  var cache=new ResolutionModelCaches();cache.inventory("scope",1,"g:a#1",()->{cache.invalidate(false);return inventory("stale-fill");});
  assertEquals("fresh",cache.inventory("scope",1,"g:a#1",()->inventory("fresh")).getEntries().get(0).getName());
 }
}

// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.processing;

import java.sql.DriverManager;
import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;
import dev.hiconic.pocidade.wire.space.PocidadeRxModuleSpace;

/** Legacy SQL NULL must not reach Hibernate's primitive boolean setter. */
public class DelegatedReadSchemaDefaultsTest {
 @Test public void upgradeDefaultsOnlyNullsAndPreservesExplicitConsent() throws Exception {
  var update=PocidadeRxModuleSpace.delegatedReadDefaultUpdate();assertTrue(update.getStopOnError());
  try(var connection=DriverManager.getConnection("jdbc:h2:mem:delegated-defaults-"+UUID.randomUUID());var sql=connection.createStatement()){
   sql.execute("create table edge (id integer primary key, delegated boolean)");
   sql.execute("insert into edge values (1,null),(2,false),(3,true)");
   // Model mapping resolves these placeholders; exercise the exact production statement.
   String statement=update.getExpression().replace("${TABLE/useDelegatedAccess}","delegated").replace("${TABLE}","edge");
   assertEquals(1,sql.executeUpdate(statement));
   try(var rows=sql.executeQuery("select id,delegated from edge order by id")){
    for(int id=1;id<=3;id++){assertTrue(rows.next());assertEquals(id,rows.getInt(1));assertEquals(id==3,rows.getBoolean(2));assertFalse(rows.wasNull());}assertFalse(rows.next());
   }
   assertEquals(0,sql.executeUpdate(statement));
  }
 }
}

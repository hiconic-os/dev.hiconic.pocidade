// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.processing;
import org.junit.Test;
import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import hiconic.rx.db.module.api.DatabaseContract;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import dev.hiconic.pocidade.model.RepositorySyncJob;
public class SyncDiagnosticsMappingTest extends AbstractRxTest {
 @Test public void diagnosticsAndWarningsUseBoundedCharacterColumns()throws Exception{
  resolveExportContract(AccessContract.class).systemSessionFactory().newSession("pocidade").query().entities(EntityQueryBuilder.from(RepositorySyncJob.T).paging(1,0).done()).list();
  int found=0;try(var c=resolveExportContract(DatabaseContract.class).dataSource("pocidade-db").get().getConnection();var columns=c.getMetaData().getColumns(null,null,null,null)){
   while(columns.next()){String name=columns.getString("COLUMN_NAME");if(!name.equalsIgnoreCase("transferStatistics")&&!name.equalsIgnoreCase("syncWarning")&&!name.equalsIgnoreCase("transferFailures"))continue;found++;assertEquals(java.sql.Types.VARCHAR,columns.getInt("DATA_TYPE"));assertEquals(name.equalsIgnoreCase("transferStatistics")?32768:name.equalsIgnoreCase("transferFailures")?1048576:4096,columns.getInt("COLUMN_SIZE"));}
  }assertEquals(3,found);
 }
}

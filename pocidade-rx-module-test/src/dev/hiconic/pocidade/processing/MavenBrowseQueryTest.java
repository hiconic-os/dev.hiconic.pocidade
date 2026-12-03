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
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import hiconic.rx.db.module.api.DatabaseContract;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import dev.hiconic.pocidade.model.*;

public class MavenBrowseQueryTest extends AbstractRxTest {
 @Test public void physicalCoordinateIndexesExistInMappedDatabase()throws Exception{
  var databases=resolveExportContract(DatabaseContract.class);
  try(var connection=databases.dataSource("pocidade-db").get().getConnection();var query=connection.createStatement()){
   for(var expected:Map.of("IX_POCIDADE_ARTIFACT_COORDINATES",List.of("REPOSITORY","GROUPID","ARTIFACTID","VERSION"),"IX_POCIDADE_NAMED_COORDINATES",List.of("REPOSITORY","GROUPID","ARTIFACTID","VERSION","FILENAME")).entrySet()){
    var columns=new ArrayList<String>();try(var result=query.executeQuery("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.INDEX_COLUMNS WHERE UPPER(INDEX_NAME)='"+expected.getKey()+"' ORDER BY ORDINAL_POSITION")){while(result.next())columns.add(result.getString(1).toUpperCase(Locale.ROOT));}assertEquals(expected.getValue(),columns);
   }
  }
 }
 @Test public void deepPathSelectsItsCoordinatesWithoutScanningSiblingArtifactsAndKeepsGroupAmbiguity(){
  var access=resolveExportContract(AccessContract.class);var session=access.systemSessionFactory().newSession("pocidade");var repo=session.create(Repository.T);repo.setName("query-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);repo.setNature(session.create(NativeNature.T));
  for(String[] gav:List.of(new String[]{"dev.index","library","1.0"},new String[]{"dev.index","library","2.0"},new String[]{"dev.index","sibling","1.0"},new String[]{"dev.index.library","nested","1.0"})){
   var a=session.create(Artifact.T);a.setRepository(repo);a.setGroupId(gav[0]);a.setArtifactId(gav[1]);a.setVersion(gav[2]);
  }session.commit();
  var deep=EntityQueryBuilder.from(Artifact.T).where().conjunction().property("repository.id").eq(repo.getId());MavenPathCandidates.constrain(deep,"dev/index/library/1.0/library-1.0.pom",false);List<Artifact> selected=session.query().entities(deep.close().done()).list();assertEquals(1,selected.size());assertEquals("library",selected.get(0).getArtifactId());assertEquals("1.0",selected.get(0).getVersion());
  var folder=EntityQueryBuilder.from(Artifact.T).where().conjunction().property("repository.id").eq(repo.getId());MavenPathCandidates.constrain(folder,"dev/index/library",false);List<Artifact> candidates=session.query().entities(folder.close().done()).list();assertEquals(3,candidates.size());assertTrue(candidates.stream().anyMatch(a->a.getGroupId().equals("dev.index.library")));
 }
}

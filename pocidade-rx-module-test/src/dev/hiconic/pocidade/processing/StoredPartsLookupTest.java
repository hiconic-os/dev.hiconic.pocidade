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

import static org.junit.Assert.*;
import java.util.UUID;
import org.junit.Test;
import hiconic.rx.test.common.AbstractRxTest;
import hiconic.rx.access.module.api.AccessContract;
import hiconic.rx.db.module.api.DatabaseContract;
import hiconic.rx.hibernate.module.api.HibernateContract;
import hiconic.rx.hibernate.model.configuration.HibernatePersistenceConfiguration;
import dev.hiconic.pocidade.model.*;

public class StoredPartsLookupTest extends AbstractRxTest {
 @Test public void exactMetadataLookupDoesNotHydrateEveryMetadataFileInTheRepository(){
  var access=resolveExportContract(AccessContract.class);var s=access.systemSessionFactory().newSession("pocidade");
  var repo=s.create(NativeRepository.T);repo.setName("lookup-"+UUID.randomUUID());repo.setFormat(PackageFormat.maven);
  RepositoryMetadata wanted=null;
  for(int i=0;i<150;i++){var part=s.create(RepositoryMetadata.T);part.setRepository(repo);part.setGroupId("dev.lookup");part.setArtifactId("lib"+i);part.setFileName("maven-metadata.xml");if(i==73)wanted=part;}
  var plugins=s.create(RepositoryMetadata.T);plugins.setRepository(repo);plugins.setGroupId("org.example.plugins");plugins.setFileName("maven-metadata.xml");
  var versioned=s.create(RepositoryMetadata.T);versioned.setRepository(repo);versioned.setGroupId("dev.lookup");versioned.setArtifactId("release");versioned.setVersion("1.0");versioned.setFileName("maven-metadata.xml");s.commit();
  var domain=access.accessDomains().byId("pocidade");var hibernate=resolveExportContract(HibernateContract.class);var databases=resolveExportContract(DatabaseContract.class);
  var statistics=hibernate.persistence((HibernatePersistenceConfiguration)domain.access(),domain.configuredDataModel(),databases.dataSource("pocidade-db").get()).sessionFactory().getStatistics();boolean enabled=statistics.isStatisticsEnabled();statistics.setStatisticsEnabled(true);
  try{long before=statistics.getEntityLoadCount();var read=access.systemSessionFactory().newSession("pocidade");String path="dev/lookup/lib73/maven-metadata.xml";
   assertEquals((Object)wanted.getId(),StoredParts.find(read,repo,path,MavenPath.parse(path)).getId());
   assertTrue("An exact lookup must not hydrate all same-named metadata records: "+(statistics.getEntityLoadCount()-before),statistics.getEntityLoadCount()-before<10);
   String group="org/example/plugins/maven-metadata.xml";assertEquals((Object)plugins.getId(),StoredParts.find(read,repo,group,MavenPath.parse(group)).getId());
   String release="dev/lookup/release/1.0/maven-metadata.xml";assertEquals((Object)versioned.getId(),StoredParts.find(read,repo,release,MavenPath.parse(release)).getId());
  }finally{statistics.setStatisticsEnabled(enabled);}
 }
}

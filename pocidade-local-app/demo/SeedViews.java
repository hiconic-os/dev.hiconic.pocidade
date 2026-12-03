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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import com.braintribe.codec.marshaller.yaml.YamlMarshaller;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.resource.Resource;
import com.braintribe.model.resource.source.ResourceSource;
import dev.hiconic.pocidade.model.*;
import hiconic.rx.access.module.api.AccessContract;
import hiconic.rx.platform.RxPlatform;
import hiconic.rx.resource.model.api.StoreResourcePayload;

/** Opt-in, idempotent local fixtures. Stop the ordinary app before running against its H2 files. */
public final class SeedViews {
 public static void main(String[] args)throws Exception{
  try(var platform=new RxPlatform(args)){
   var sessions=platform.getWireContext().contract(AccessContract.class).systemSessionFactory();var mutation=new ReentrantLock();var administration=new RepositoryAdministration(()->sessions.newSession("pocidade"),mutation);
   var session=sessions.newSession("pocidade");Repository owner=session.query().entities(EntityQueryBuilder.from(Repository.T).where().property("name").eq("demo-open").done()).first();if(owner==null)throw new IllegalStateException("Run SeedDemo first");
   RepositoryJournal.seed(session);session.commit();
   for(boolean release:List.of(true,false)){
    String name=release?"public-release":"public-development";
    Artifact existing=session.query().entities(EntityQueryBuilder.from(Artifact.T).where().conjunction().property("repository.id").eq(owner.getId()).property("groupId").eq("dev.hiconic.demo.views").property("artifactId").eq(name).property("version").eq("1.0.0").close().done()).first();if(existing!=null)continue;
    var artifact=session.create(Artifact.T);artifact.setRepository(owner);artifact.setGroupId("dev.hiconic.demo.views");artifact.setArtifactId(name);artifact.setVersion("1.0.0");artifact.setState(PublicationState.published);
    String pom="<project>\n  <modelVersion>4.0.0</modelVersion>\n  <groupId>dev.hiconic.demo.views</groupId>\n  <artifactId>"+name+"</artifactId>\n  <version>1.0.0</version>\n  <packaging>pom</packaging>\n</project>\n";
    part(platform,session,artifact,"","pom",pom.getBytes(StandardCharsets.UTF_8));
    var definition=com.braintribe.devrock.model.repositoryview.RepositoryView.T.create();definition.setDisplayName("Public demonstration "+(release?"release":"development"));definition.setImmutable(release);
    if(release){var metadata=com.braintribe.devrock.model.repositoryview.Release.T.create();metadata.setGroupId(artifact.getGroupId());metadata.setArtifactId(name);metadata.setVersion(artifact.getVersion());metadata.setDate(new Date());definition.setRelease(metadata);}
    var repository=com.braintribe.devrock.model.repository.MavenHttpRepository.T.create();repository.setName("published");repository.setUrl("https://unused.invalid/");var filter=com.braintribe.devrock.model.repository.filters.LockArtifactFilter.T.create();filter.getLocks().add("dev.hiconic.public:public-library#1.0.0");repository.setArtifactFilter(filter);definition.getRepositories().add(repository);var out=new ByteArrayOutputStream();new YamlMarshaller().marshall(out,definition);part(platform,session,artifact,"repositoryview","yaml",out.toByteArray());RepositoryJournal.changed(session,owner.getName(),artifact.getGroupId(),name,"1.0.0",false,false);session.commit();
   }
   if(!exists(administration,"demo-open-composite")){var composite=CompositeRepository.T.create();configure(composite,"demo-open-composite");var edge=RepositoryDelegate.T.create();edge.setRepository(administration.get("demo-open"));composite.getDelegates().add(edge);administration.save(composite,true);}
   for(boolean release:List.of(true,false)){
    String name=release?"demo-open-release":"demo-open-development";if(exists(administration,name))continue;var view=ViewRepository.T.create();configure(view,name);view.setBase(administration.get(release?"demo-open":"demo-open-composite"));view.getRepositoryMappings().put("published",view.getBase().getName());view.setQuality(release?ViewQuality.release:ViewQuality.development);view.setDevelopmentMode(!release);view.getViewDependencies().add("dev.hiconic.demo.views:"+(release?"public-release#1.0.0":"public-development#[1,2)"));administration.save(view,true);
   }
   System.out.println("Seeded public release/development ViewRepository fixtures and a CompositeRepository; existing entries preserved.");
  }
 }
 private static boolean exists(RepositoryAdministration admin,String name){return admin.list(PackageFormat.maven,0,200).getRepositories().stream().anyMatch(r->name.equals(r.getName()));}
 private static void configure(Repository repository,String name){repository.setName(name);repository.setFormat(PackageFormat.maven);var rule=RepositoryRule.T.create();rule.setEveryone(true);rule.setEffect(RuleEffect.allow);rule.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));repository.getRules().add(rule);}
 private static void part(RxPlatform platform,PersistenceGmSession session,Artifact artifact,String classifier,String type,byte[] bytes)throws Exception{
  var store=StoreResourcePayload.T.create();store.setDomainId("pocidade");store.setStorageId("pocidade-parts");store.setData(Resource.createTransient(()->new ByteArrayInputStream(bytes)));var source=store.eval(platform.getContract().serviceProcessing().systemEvaluator()).getReasoned().get().getResourceSource();
  var persistent=(ResourceSource)session.create(source.entityType());for(var property:source.entityType().getProperties())if(!Set.of("id","globalId","partition").contains(property.getName()))property.set(persistent,property.get(source));
  var part=session.create(Part.T);part.setArtifact(artifact);part.setClassifier(classifier);part.setType(type);part.setResolvedVersion(artifact.getVersion());part.setSource(persistent);part.setSize((long)bytes.length);part.setCreatedAt(new Date());part.setChecksums(Map.of("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))));
 }
}

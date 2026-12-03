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
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import java.util.jar.*;
import com.braintribe.model.processing.query.fluent.EntityQueryBuilder;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.model.resource.Resource;
import com.braintribe.model.resource.source.FileSystemSource;
import com.braintribe.model.resource.source.SqlSource;
import com.braintribe.model.resource.source.ResourceSource;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.processing.RepositoryAdministration;
import hiconic.rx.access.module.api.AccessContract;
import hiconic.rx.platform.RxPlatform;
import hiconic.rx.resource.model.api.StoreResourcePayload;
import hiconic.rx.resource.model.api.GetResourcePayload;

/** Opt-in local fixture importer. Run only while the normal app is stopped. */
public class SeedDemo {
    private static RxPlatform platform;
    private static PersistenceGmSession session;
    public static void main(String[] args) throws Exception {
        try (var p = new RxPlatform(args)) {
            platform = p;
            var access = p.getWireContext().contract(AccessContract.class);
            var admin = new RepositoryAdministration(() -> access.systemSessionFactory().newSession("pocidade"), new ReentrantLock());
            var releases = NativeRepository.T.create(); var nativeFilter=CoordinateArtifactFilter.T.create(); nativeFilter.setGroupIdPattern(".*"); releases.setContentFilter(nativeFilter); releases.setName("demo-releases"); releases.setDescription("Published demonstration releases");
            var snapshots = NativeRepository.T.create(); snapshots.setName("demo-snapshots"); snapshots.setDescription("Development snapshots and staging examples");
            var proxy = ProxyRepository.T.create(); proxy.setName("demo-central"); proxy.setDescription("Maven Central on-demand caching proxy"); proxy.setUpstreamUrl("https://repo.maven.apache.org/maven2/");
            for (Repository repository : List.of(releases, snapshots, proxy)) {
                repository.setFormat(PackageFormat.maven);
                if (admin.list(PackageFormat.maven, 0, 200).getRepositories().stream().noneMatch(r -> r.getName().equals(repository.getName()))) admin.save(repository, true);
            }
            if (admin.list(PackageFormat.maven, 0, 200).getRepositories().stream().noneMatch(r -> r.getName().equals("demo-public"))) {
                var virtual = VirtualRepository.T.create(); virtual.setName("demo-public"); virtual.setFormat(PackageFormat.maven);
                virtual.setDescription("Ordered union of demo releases and Central proxy");
                virtual.setDelegates(List.of(admin.get("demo-releases"), admin.get("demo-central")).stream().map(repository->{var delegate=RepositoryDelegate.T.create();delegate.setRepository(repository);return delegate;}).toList()); admin.save(virtual, true);
            }
            if(admin.list(PackageFormat.maven,0,200).getRepositories().stream().noneMatch(r->r.getName().equals("demo-curated"))) {
                var curated=VirtualRepository.T.create();curated.setName("demo-curated");curated.setFormat(PackageFormat.maven);curated.setDescription("Filtered native delegates with merged release and snapshot metadata");
                var delegates=new java.util.ArrayList<RepositoryDelegate>();
                for(String[] item:List.of(new String[]{"demo-releases","[1.0,2.0)"},new String[]{"demo-snapshots","1.2.0-SNAPSHOT"})) {
                    var delegate=RepositoryDelegate.T.create();delegate.setRepository(admin.get(item[0]));var filter=CoordinateArtifactFilter.T.create();filter.setArtifactIdPattern("hello-model");filter.setVersionRange(item[1]);delegate.setFilter(filter);delegates.add(delegate);
                }
                curated.setDelegates(delegates);admin.save(curated,true);
            }
            for (String name : List.of("demo-releases", "demo-snapshots", "demo-central", "demo-public", "demo-curated")) {
                Repository repo = admin.get(name);
                if (repo.getRules().stream().noneMatch(rule -> "demo-administrators".equals(rule.getName()))) {
                    var rule = RepositoryRule.T.create(); rule.setName("demo-administrators"); rule.setEffect(RuleEffect.allow);
                    rule.setRoles(Set.of("admin", "repo-admin")); rule.setActions(EnumSet.allOf(RepositoryAction.class));
                    var rules = new ArrayList<RepositoryRule>(); rules.add(rule); rules.addAll(repo.getRules());
                    repo.setRules(rules); admin.save(repo, false);
                }
            }
            if(admin.list(PackageFormat.maven,0,200).getRepositories().stream().noneMatch(r->r.getName().equals("demo-open"))) {
                var open=NativeRepository.T.create();open.setName("demo-open");open.setFormat(PackageFormat.maven);open.setDescription("Public read-only demonstration repository");
                var publicRead=RepositoryRule.T.create();publicRead.setName("demo-anonymous-read");publicRead.setEveryone(true);publicRead.setEffect(RuleEffect.allow);publicRead.setActions(Set.of(RepositoryAction.browse,RepositoryAction.download));
                var administrators=RepositoryRule.T.create();administrators.setName("demo-administrators");administrators.setRoles(Set.of("admin","repo-admin"));administrators.setEffect(RuleEffect.allow);administrators.setActions(EnumSet.allOf(RepositoryAction.class));
                open.setRules(List.of(publicRead,administrators));admin.save(open,true);
            }
            session = access.systemSessionFactory().newSession("pocidade");
            var releaseStore = (Repository) session.query().entities(EntityQueryBuilder.from(Repository.T).where().property(Repository.name).eq("demo-releases").done()).first();
            var snapshotStore = (Repository) session.query().entities(EntityQueryBuilder.from(Repository.T).where().property(Repository.name).eq("demo-snapshots").done()).first();
            for (String[] gav : List.of(
                    new String[]{"dev.hiconic.demo", "hello-model", "1.0.0"},
                    new String[]{"dev.hiconic.demo", "hello-model", "1.1.0"},
                    new String[]{"dev.hiconic.demo", "hello-service", "1.0.0"},
                    new String[]{"dev.hiconic.demo.tools", "model-generator", "1.0.0"},
                    new String[]{"dev.hiconic.demo.tools", "model-generator", "2.0.0-rc.1"},
                    new String[]{"com.example.application", "demo-app", "3.2.0"})) {
                artifact(releaseStore, gav[0], gav[1], gav[2], false);
            }
            artifact(snapshotStore, "dev.hiconic.demo", "hello-model", "1.2.0-SNAPSHOT", false);
            artifact(snapshotStore, "dev.hiconic.demo", "hello-service", "1.1.0-SNAPSHOT", true);
            named(releaseStore,"dev.hiconic.demo","hello-model",null,"maven-metadata.xml",true,
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<metadata>\n  <groupId>dev.hiconic.demo</groupId>\n  <artifactId>hello-model</artifactId>\n  <versioning>\n    <latest>1.1.0</latest>\n    <release>1.1.0</release>\n    <versions><version>1.0.0</version><version>1.1.0</version></versions>\n    <lastUpdated>20261116120000</lastUpdated>\n  </versioning>\n</metadata>\n");
            named(snapshotStore,"dev.hiconic.demo","hello-model","1.2.0-SNAPSHOT","maven-metadata.xml",true,
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<metadata>\n  <groupId>dev.hiconic.demo</groupId>\n  <artifactId>hello-model</artifactId>\n  <version>1.2.0-SNAPSHOT</version>\n  <versioning>\n    <snapshot><localCopy>true</localCopy></snapshot>\n    <lastUpdated>20261116120000</lastUpdated>\n  </versioning>\n</metadata>\n");
            named(releaseStore,"dev.hiconic.demo","hello-model","1.1.0","LICENSE.txt",false,
                "Demonstration artifact\n\nLicensed under the Apache License, Version 2.0.\nThis file demonstrates literal repository filenames.\n");
            var openStore=(Repository)session.query().entities(EntityQueryBuilder.from(Repository.T).where().property(Repository.name).eq("demo-open").done()).first();
            artifact(openStore,"dev.hiconic.public","public-library","1.0.0",false);
            named(openStore,"dev.hiconic.public","public-library",null,"maven-metadata.xml",true,"""
                <?xml version="1.0" encoding="UTF-8"?>
                <metadata>
                  <groupId>dev.hiconic.public</groupId>
                  <artifactId>public-library</artifactId>
                  <versioning>
                    <latest>1.0.0</latest>
                    <release>1.0.0</release>
                    <versions>
                      <version>1.0.0</version>
                    </versions>
                  </versioning>
                </metadata>
                """);
            refreshDemoPoms();
            List<Part> existingParts = session.query().entities(EntityQueryBuilder.from(Part.T).done()).list();
            for (Part part : existingParts) {
                if (!(part.getSource() instanceof FileSystemSource file)) continue;
                if (part instanceof NamedPart || !part.getArtifact().getRepository().getName().startsWith("demo-")) continue;
                var oldBase = java.nio.file.Path.of(System.getProperty("reflex.app.dir"))
                        .resolve("../../../../../runtime/pocidade-local/parts").normalize();
                byte[] data = java.nio.file.Files.readAllBytes(oldBase.resolve(file.getPath()));
                if (data.length != part.getSize() || !HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)).equals(part.getChecksums().get("sha256")))
                    throw new IllegalStateException("Cannot migrate payload with invalid checksum");
                var store = StoreResourcePayload.T.create(); store.setDomainId("pocidade"); store.setStorageId("pocidade-parts");
                store.setData(Resource.createTransient(() -> new ByteArrayInputStream(data)));
                var stored = store.eval(p.getContract().serviceProcessing().systemEvaluator()).getReasoned();
                if (stored.isUnsatisfied()) throw new IllegalStateException(stored.whyUnsatisfied().stringify());
                var locator = (SqlSource) stored.get().getResourceSource();
                var source = session.create(SqlSource.T); source.setBlobId(locator.getBlobId()); source.setUseCase(locator.getUseCase());
                part.setSource(source);
            }
            session.commit();
            List<Part> parts = session.query().entities(EntityQueryBuilder.from(Part.T).done()).list();
            for (Part part : parts) {
                var download = GetResourcePayload.T.create(); download.setDomainId("pocidade"); download.setResourceSource(part.getSource());
                var payload = download.eval(p.getContract().serviceProcessing().systemEvaluator()).getReasoned();
                if (payload.isUnsatisfied()) throw new IllegalStateException(payload.whyUnsatisfied().stringify());
                try (var in = payload.get().getResource().openStream()) {
                    byte[] data = in.readAllBytes();
                    if (data.length != part.getSize() || !HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)).equals(part.getChecksums().get("sha256")))
                        throw new IllegalStateException("Payload checksum mismatch: " + part.getId());
                }
            }
            System.out.println("Verified stored payloads: " + parts.size());
            System.out.println("DEMO READY: public read-only demo-open added; existing records retained");
        }
    }
    private static void named(Repository repo,String group,String artifact,String version,String fileName,boolean metadata,String text) throws Exception {
        var existing=session.query().entities(EntityQueryBuilder.from(NamedPart.T).where().conjunction()
            .property(NamedPart.repository).eq(repo).property(NamedPart.groupId).eq(group).property(NamedPart.artifactId).eq(artifact)
            .property(NamedPart.version).eq(version).property(NamedPart.fileName).eq(fileName).close().done()).list();
        if(!existing.isEmpty())return;
        byte[] data=text.getBytes(StandardCharsets.UTF_8);
        var store=StoreResourcePayload.T.create();store.setDomainId("pocidade");store.setStorageId("pocidade-parts");
        store.setData(Resource.createTransient(()->new ByteArrayInputStream(data)));
        var result=store.eval(platform.getContract().serviceProcessing().systemEvaluator()).getReasoned();
        if(result.isUnsatisfied())throw new IllegalStateException(result.whyUnsatisfied().stringify());
        var locator=(SqlSource)result.get().getResourceSource();var source=session.create(SqlSource.T);source.setBlobId(locator.getBlobId());source.setUseCase(locator.getUseCase());
        NamedPart part=metadata?session.create(RepositoryMetadata.T):session.create(NamedPart.T);
        part.setRepository(repo);part.setGroupId(group);part.setArtifactId(artifact);part.setVersion(version);part.setFileName(fileName);
        part.setSource(source);part.setSize((long)data.length);part.setCreatedAt(new Date());
        part.setChecksums(Map.of("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data))));
    }
    private static void artifact(Repository repository, String group, String name, String version, boolean staging) throws Exception {
        if (!session.query().entities(EntityQueryBuilder.from(Artifact.T).where().conjunction()
                .property(Artifact.repository).eq(repository).property(Artifact.groupId).eq(group)
                .property(Artifact.artifactId).eq(name).property(Artifact.version).eq(version).close().done()).list().isEmpty()) return;
        Artifact artifact = session.create(Artifact.T); artifact.setRepository(repository);
        artifact.setGroupId(group); artifact.setArtifactId(name); artifact.setVersion(version);
        artifact.setState(staging ? PublicationState.staging : PublicationState.published);
        if (!version.contains("SNAPSHOT") && !version.contains("rc")) artifact.setReleaseMarkers(Set.of("demo-release"));
        String pom = pom(group,name,version);
        String resolved = version.endsWith("-SNAPSHOT") ? version.replace("SNAPSHOT", "20261116.120000-1") : version;
        part(artifact, "", "pom", resolved, pom.getBytes(StandardCharsets.UTF_8));
        part(artifact, "", "jar", resolved, archive("README.txt", "Demonstration fixture: "+group+":"+name+"#"+version+"\n"));
        part(artifact, "sources", "jar", resolved, archive("demo/Hello.java", "package demo; public class Hello { public String message() { return \"Hello from Pocidade\"; } }\n"));
    }
    private static String pom(String group,String name,String version) {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <project xmlns="http://maven.apache.org/POM/4.0.0"
                         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
                  <modelVersion>4.0.0</modelVersion>

                  <groupId>%s</groupId>
                  <artifactId>%s</artifactId>
                  <version>%s</version>

                  <description>Local Pocidade demonstration fixture</description>
                </project>
                """.formatted(group,name,version);
    }
    /** Upgrade only unchanged, known flat fixture bytes; never replace edited or uploaded POMs. */
    private static void refreshDemoPoms() throws Exception {
        List<Part> parts=session.query().entities(EntityQueryBuilder.from(Part.T).where().property("type").eq("pom").done()).list();
        for(Part part:parts) {
            if(part instanceof NamedPart || !part.getArtifact().getRepository().getName().startsWith("demo-"))continue;
            Artifact a=part.getArtifact();
            String original="<project><modelVersion>4.0.0</modelVersion><groupId>"+a.getGroupId()+"</groupId><artifactId>"+a.getArtifactId()+"</artifactId><version>"+a.getVersion()+"</version><description>Local Pocidade demonstration fixture</description></project>\n";
            String expected=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original.getBytes(StandardCharsets.UTF_8)));
            if(!expected.equals(part.getChecksums().get("sha256")))continue;
            byte[] bytes=pom(a.getGroupId(),a.getArtifactId(),a.getVersion()).getBytes(StandardCharsets.UTF_8);
            var request=StoreResourcePayload.T.create();request.setStorageId("pocidade-parts");request.setDomainId("pocidade");
            request.setData(Resource.createTransient(()->new ByteArrayInputStream(bytes)));
            var stored=request.eval(platform.getContract().serviceProcessing().systemEvaluator()).getReasoned();
            if(stored.isUnsatisfied())throw new IllegalStateException(stored.whyUnsatisfied().stringify());
            var locator=(SqlSource)stored.get().getResourceSource();var source=session.create(SqlSource.T);source.setBlobId(locator.getBlobId());source.setUseCase(locator.getUseCase());
            part.setSource(source);part.setSize((long)bytes.length);part.setCreatedAt(new Date());
            part.setChecksums(Map.of("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),"sha1",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes))));
        }
    }
    private static byte[] archive(String name, String text) throws IOException {
        var bytes = new ByteArrayOutputStream(); var manifest = new Manifest(); manifest.getMainAttributes().putValue("Manifest-Version", "1.0");
        try (var jar = new JarOutputStream(bytes, manifest)) { jar.putNextEntry(new JarEntry(name)); jar.write(text.getBytes(StandardCharsets.UTF_8)); jar.closeEntry(); }
        return bytes.toByteArray();
    }
    private static void part(Artifact artifact, String classifier, String type, String resolved, byte[] bytes) throws Exception {
        var request = StoreResourcePayload.T.create(); request.setStorageId("pocidade-parts"); request.setDomainId("pocidade");
        request.setData(Resource.createTransient(() -> new ByteArrayInputStream(bytes)));
        var result = request.eval(platform.getContract().serviceProcessing().systemEvaluator()).getReasoned();
        if (result.isUnsatisfied()) throw new IllegalStateException(result.whyUnsatisfied().stringify());
        Part part = session.create(Part.T); part.setArtifact(artifact); part.setClassifier(classifier); part.setType(type); part.setResolvedVersion(resolved);
        // Storage returns an unpersisted locator; create it in this access rather than adopting its transport ID.
        var stored = result.get().getResourceSource();
        ResourceSource source;
        if (stored instanceof SqlSource sql) {
            var target = session.create(SqlSource.T); target.setBlobId(sql.getBlobId()); source = target;
        } else if (stored instanceof FileSystemSource file) {
            var target = session.create(FileSystemSource.T); target.setPath(file.getPath()); source = target;
        } else throw new IllegalStateException("Unsupported demo storage source: " + stored.entityType());
        source.setUseCase(stored.getUseCase());
        part.setSource(source); part.setSize((long)bytes.length); part.setCreatedAt(new Date());
        part.setChecksums(Map.of("sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),
                "sha1", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes))));
    }
}

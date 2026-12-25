# Local demonstration fixtures

`SeedDemo.java` starts the assembled platform, imports fixture data and shuts down.
Stop the running app first: the importer uses the same H2 files and HTTP port.
Run from `pocidade-local-app` after building the application:

```sh
javac -cp 'dist/application/lib/*' -d /tmp/pocidade-demo-classes demo/SeedDemo.java
cd dist/application
java -Dreflex.app.dir="$PWD" -Dreflex.packaged.resources.dir="$PWD/packaged-resources" \
  -cp '/tmp/pocidade-demo-classes:lib/*' SeedDemo
```

The launch environment must provide the password required by the configured users.
The importer retains existing repositories/artifact coordinates. It adds four
`demo-*` repositories and eight artifacts in `dev.hiconic.demo`,
`dev.hiconic.demo.tools` and `com.example.application`, with POM, JAR and sources
parts. JARs are valid demo archives, not published Hiconic application binaries.
The fixtures include released, prerelease, snapshot and staging states. Payloads
are written through StoreResourcePayload into the configured ResourceStorage.
Importing again skips existing coordinates; it does not reset edited fixtures.

`run-local.sh` starts the ordinary app and reads the development password from
`<dev-env>/runtime/pocidade-local/admin-password`. The local user configuration
lives in `dist/application/conf/users-configuration.yaml`. The launcher restores the user configuration from
`<dev-env>/runtime/pocidade-local/users-configuration.yaml` when present.
The runtime files are outside Git; rebuilding may replace assembled configuration. Keep credentials outside
Git. The fixture importer is a local maintenance tool, not a public API endpoint.

Open `/pocidade/` for repository administration and `/tribefire-explorer/?accessId=pocidade`
for the Artifact, Part, RepositoryMetadata and ResourceSource entities. Artifact
browsing, file previews and downloads are available in the custom UI; Maven HTTP GET/HEAD and negotiated directory listings are available under `/maven/`.

When run against the JDBC configuration, the importer also migrates existing
`demo-*` filesystem-backed parts into SQL BLOBs. It checks original hashes first,
updates the Part source locators and then reads all parts back to verify hashes.
Original files and old source records are retained for recovery.


The importer also adds three literal-file fixtures: artifact-level metadata for
`dev.hiconic.demo:hello-model` in demo-releases, version-level metadata for its
`1.2.0-SNAPSHOT` in demo-snapshots, and `LICENSE.txt` in release `1.1.0`.
They use the same SQL BLOB storage and are retained on repeated imports.

Existing prototype databases from before NamedPart need a one-time offline H2 migration
before starting this version. Back up `repository.mv.db` while the app is stopped, then:

```sh
javac -cp 'dist/application/lib/*' -d /tmp/pocidade-demo-classes demo/MigrateNamedParts.java
java -cp '/tmp/pocidade-demo-classes:dist/application/lib/*' MigrateNamedParts /absolute/path/to/db/repository
```

This initialises the Part discriminator and defaults all existing rules to private.
It is idempotent, refuses an absent database, and refuses to migrate nonempty legacy
standalone RepositoryMetadata tables (those require an explicit content migration).
New empty databases need no migration. The local database was backed up before this
migration as `repository.before-named-parts-20261116.mv.db` outside Git.


The importer also creates `demo-open` with an explicit public read-only rule and a
`dev.hiconic.public:public-library#1.0.0` fixture including artifact metadata. Existing
repositories retain their configured rules. Unchanged flat demo POMs are upgraded to
indented XML by matching their original SHA-256; modified POMs are skipped. Superseded
source records and payloads are retained. Stop the app before running the importer.


With the app running, `node demo/CheckHttpHeaders.mjs` verifies checksum headers,
public/private immutable-release caching, mutable snapshot/metadata revalidation,
conditional GET/HEAD and rejection of unauthenticated private-file validators.
It uses the local cortex fixture and does not modify repository data.

With the updated app running, `node demo/CheckResolver.mjs` checks the real Web RPC
roundtrip of a ranged terminal, classpath/transitive modes, reverse browsing to
terminals and opening the existing artifact view in another tab. It uses the local
cortex account and existing demo-releases artifacts without modifying repository
content. The live screenshot is written to `/tmp/pocidade-resolver-live.png`.

Repository-view fixtures can be added separately, with the normal local app stopped:

```sh
./demo/seed-views.sh
```

This reads the same external password/user configuration as run-local.sh, adds the
idempotent demo-open-composite, demo-open-release and demo-open-development endpoints,
and stores their view definitions as artifacts in demo-open. Existing fixtures remain.
The release endpoint is a strict locked view; the development endpoint resolves its
view artifact through a range and opens content outside its defined groups. Both pin
dev.hiconic.public:public-library#1.0.0 within that group.


## Current greenfield dataset (2026-11-22)

The running local app now has an intentionally empty repository database for manual setup. No seed tool runs at normal startup. Existing local users and session storage remain unchanged. The previous demo database, including SQL BLOB content, is preserved under `/home/tryptamic/opt/hiconic-sdk/env/model-build-system/runtime/pocidade-local/datasets/demo-20261122-074607/repository.mv.db`.

Do not run the fixture seeders unless you want demonstration repositories back. Demo-specific checks expecting demo-open/demo-releases will naturally fail on an empty dataset. To switch back, stop the app fully, preserve the current repository database in another dataset directory, copy the archived database to the configured repository.mv.db path, then restart. Do not replace the separate user-sessions database or external user configuration.

### Local authorization checks

The local users configuration provides `cortex` (password `cortex`, roles `admin`
and `repo-admin`) and `viewer` (password `viewer`, no administrative roles).
`viewer` is intended to test the blocked administration entry and server-side
rejections; it does not grant read access to private content.

`repositoryConfigurationAdminRoles` selects the roles that can always repair configuration.
This local configuration explicitly lists `admin` and `repo-admin`; the model default is only
`repo-admin`. Platform administrators are not implicitly added.
They do not automatically receive content access or permission to run sync/import/deletion jobs.
Those require explicit repository rules; shared policy groups take effect only when referenced.
Legacy global rules are migrated once into visible references on existing repositories. New
repositories do not inherit them. The old bootstrap setting `initialRepositoryAdminRoles` is ignored.

An expired session blocks the UI and asks for sign-in. A valid session denied
one operation receives a toast and retains its open tabs and form values.

New proxy repositories accept optional initial credentials in the create form. The create API commits both in one transaction; later secret changes use the confidential credentials dialog. Passwords are not part of repository responses.

Sync imports payloads rather than checksum files. Checksum headers take precedence; a missing header triggers only the first available sidecar fallback. Locally calculated hashes back virtual checksum responses. GitHub reflection HTTP connections are reused per repository/upstream/credentials and closed on worker shutdown. Artifacts remain sequential; payload transfers now share a five-thread worker pool with immediate slot refill. Metadata follows each artifact’s payloads. Downloads use 64-KiB read/write buffers and checkpoint each completed part independently.

Maven GET supports a single HTTP byte range, including suffix/open-ended forms, with If-Range and 206/416 responses. HEAD ignores Range; unsupported units/multiple ranges use a full response. `/maven/?action=help` documents the headers in HTML and modeled JSON/YAML. Proxy misses fetch and verify the whole file before serving a range; checksums describe the complete file. HTTP tests live in `pocidade-web-rx-module-test`; service/storage/parallel transfer tests remain in `pocidade-rx-module-test`.

# Pocidade local app

Java 25. Uses file-backed H2 and a JDBC BLOB ResourceStorage, plus Explorer,
Web API, Web RPC and the Pocidade admin UI. Maven browsing, downloads, on-demand proxy caching and archive inspection are supported.
Maven publishing and transitive resolution remain future work.

Build in dependency order (see root README), then `hc assemble` in this directory.
Run the assembled launch script from its application directory. Defaults bind
127.0.0.1:8097. Persistent data lives in `<dev-env>/runtime/pocidade-local/`, outside Git and the assembled app. A generic CanonicalPath VD resolves the configured relative paths against reflex.app.dir into absolute slash-normalized OS paths. The five parent segments belong solely to this local app configuration: `<dev-env>/git/dev.hiconic.pocidade/pocidade-local-app/dist/application` to `<dev-env>`. The VD has no dev-env knowledge. For IDE launches use the assembled application as reflex.app.dir or adjust the configuration/base explicitly. No H2 relative path depends on the working directory.

- UI: http://127.0.0.1:8097/pocidade/
- Explorer: http://127.0.0.1:8097/tribefire-explorer/?accessId=pocidade#default
  (direct queries for Repositories, Artifacts, Parts, Maven metadata and Global security).
- Web RPC: `/rpc`, domain `pocidade`.
- Web API: `/api/v1/pocidade` (mappings described in the API README).

`resources/conf/pocidade-configuration.yaml` selects accessId, databaseName and
storageId and the concrete ResourceSource model names required by that storage
(`com.braintribe.gm:basic-resource-model` for SqlSource in this JDBC backend). JDBC details use Reflex DatabaseConfiguration; storage details use
ResourceStorageConfiguration. These are references, not duplicate backend configs.
H2 schema updates follow the platform default for local development. A production
migration strategy and a database-backed LockingContract are separate deployment
choices. This local app intentionally uses the singleton lock implementation.

The security module is included. The local app provisions `cortex` / `cortex`
with `admin` and `repo-admin` roles for repository administration and Explorer.
The credentials are local development defaults in `resources/conf/users-configuration.yaml`.

An additional local `repo-admin` user can be provisioned using
`users-configuration.yaml.example` and `POCIDADE_LOCAL_ADMIN_PASSWORD` in the
launch environment. User sessions are persisted in the separate H2 sessions
database under the same external runtime directory. Rebuilding may replace
assembled configuration; keep local overrides separately.

Global/content access rules do not grant the right to
edit their own policy. The underlying access uses role-based Hidden metadata and a model-security aspect;
repo-admin and configured Reflex admin roles can inspect it in Explorer.

For repeatable sample data and the local demo launcher, see [demo/README.md](demo/README.md).

Payloads are stored in `pocidade_payloads` (id + BLOB) in the same `pocidade-db`
H2 database as repository metadata. Parts reference persisted `SqlSource` locators
with a blobId. Payload SQL is handled by the Reflex JDBC ResourceStorage rather
than Hibernate entity BLOB properties.

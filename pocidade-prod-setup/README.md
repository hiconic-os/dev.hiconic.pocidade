# Pocidade production setup

This configuration artifact is an RX setup, not the local demonstration application.
It includes Pocidade, Explorer, Log Reflection, PostgreSQL, S3 storage, JDBC locks,
JDBC messaging and messaging-backed topology/casting. It does not contain H2,
JDBC payload storage, demo repositories or demo users. All replicas must share the
same PostgreSQL database, S3 bucket/prefix and decrypt secret.

`HICONIC-CONF` is assembled by the RX configuration assembler. The explicit
`META-INF/configuration-imports.yaml` contract preserves deployment inputs through
image assembly and requires them at runtime. Do not pass runtime secrets to image
builds. EKS supplies them as container environment variables (Secret/ConfigMap).

| Property | Source | Example / meaning |
| --- | --- | --- |
| DB_DEFAULT_HOST | ConfigMap | PostgreSQL/RDS hostname |
| DB_DEFAULT_PORT | ConfigMap | `5432` |
| DB_DEFAULT_NAME | ConfigMap | `pocidade` |
| DB_DEFAULT_USER | Secret | Database role |
| DB_DEFAULT_PASSWORD | Secret | Database password |
| S3_REGION | ConfigMap | `eu-central-1` |
| S3_STORAGE_BUCKETNAME | ConfigMap | Existing payload bucket |
| S3_STORAGE_KEY_PREFIX | ConfigMap | `pocidade/` (dedicated namespace) |
| S3_ACCESS_KEY | Secret | Access key used by the existing AWS RX connection |
| S3_SECRET_ACCESS_KEY | Secret | Matching secret key |
| TRIBEFIRE_DECRYPT_SECRET | Secret | Stable shared configuration decrypt secret |
| POCIDADE_ADMIN_USER | Secret | Operator-selected administrator login |
| POCIDADE_ADMIN_PASSWORD | Secret | Strong operator-selected password |
| POCIDADE_RESOLUTION_TOKEN_KEY | Secret | Base64 encoding of a cryptographically random 32-byte AES key, shared across replicas |
| POCIDADE_PAYLOAD_CACHE_DIRECTORY | ConfigMap | `/var/cache/pocidade/payloads` |
| POCIDADE_PAYLOAD_CACHE_MAX_BYTES | ConfigMap | `10737418240` (10 GiB per replica) |

All values are required, including the non-secret sizing values. Configuration
imports currently have no default-value property. For PostgreSQL TLS requirements,
override `DB_DEFAULT_URL` in a deployment configuration layer (e.g. append
`?sslmode=verify-full` and provision the trusted CA); the bundled composition uses
host, port and database just like Generali. Use a dedicated database for Pocidade.
Separate pools reserve 20 connections for repository data and 5 each for sessions,
locking and messaging: up to 35 connections per replica. Backend payload accesses
are independently limited to 10 per replica; S3 transfers do not consume DB LOB
connections. Budget the RDS connection limit across replicas.

S3 uses the existing `aws-rx-module` access-key configuration. This setup does not
claim automatic EKS Pod Identity/IRSA credential discovery. Bucket permissions
must allow the application's read/write/delete operations on its prefix. There is
no object-store module or conversion/housekeeping process: Pocidade owns the
stored content and its lifecycle directly.

The cache directory must be writable and replica-local. An `emptyDir` disk volume
is suitable: set its size limit above the admission limit plus transient/in-flight
files, and include logs/runtime overhead in ephemeral-storage requests and limits.
A cache restart is harmless. It is not authoritative storage or a shared lock.
The packaged logs rotate at 50 MB (10 archives per category) and JSON events also
go to stdout. Log Reflection reads the local replica's log files.

Public endpoints stay at `/maven`, `/api/v1/pocidade`, `/rpc`, `/pocidade/` and
`/tribefire-explorer/`. The web server binds port 80 on all interfaces. Terminate
public TLS at the ingress. `/livez` and `/readyz` are RX liveness/readiness probes;
allow enough startup and shutdown time for DB initialization and worker draining.
The initial administrator has `admin`, `repo-admin`, and log-reader roles. The
persistent user service stores users/roles in the `auth` Hibernate access in the
same PostgreSQL database. The access is protected for platform administrators.
Startup provisioning ensures the bootstrap user and its roles without resetting
its password on every restart; other users can be maintained through Explorer.
This setup has no default password.

## Build and rollout in this repository

The normal artifact pipeline publishes `pocidade-prod-setup` together with its
application dependencies. `Build Pocidade production image` is a manual caller of
`rx-image.yaml`. Its default only assembles; `publish=true` additionally builds and
pushes a GHCR image. Both actions are repository-local adaptations of the existing
Proventem RX assembly/publish scripts. Runtime DB/S3 values remain unresolved. The setup combines JDBC locking and
messaging with leadership-via-locking; the local singleton cluster module is
intentionally absent to avoid duplicate provider registrations.
Image names are `ghcr.io/<owner>/<repository>/pocidade:latest` and
`:<resolved-setup-version>-<run-id>-<attempt>`; prefer the latter or a digest.

Image assembly needs `DEVROCK_PIPELINE_UPLOAD_USER` and
`DEVROCK_PIPELINE_UPLOAD_PASSWORD` as repository/organization secrets for Maven
reads, and optional variable `SERVER_BASE_IMAGE`. GHCR publishing uses the
repository's `GITHUB_TOKEN` with package-write permission. The stage repository
configuration resides beside this setup in `stages/prod/`.

`Deploy Pocidade production image` calls `eks-rollout.yaml`. It uses the GitHub
Environment **prod**, AWS OIDC, and the following environment variables:
`AWS_REGION`, `AWS_ROLE_ARN`, `EKS_CLUSTER_NAME`, `KUBE_NAMESPACE`,
`KUBE_DEPLOYMENT`, `KUBE_CONTAINER`. Configure an AWS OIDC trust policy scoped to
this repository/environment and EKS access for that role. The runner must reach
the EKS endpoint. Deployment patches the image of an existing named container and
waits for rollout; it neither creates infrastructure nor copies secrets from CI.
The existing deployment must already mount/import runtime ConfigMap/Secret values,
configure probes, cache volume, resource budgets and termination grace period.
No cluster names, credentials or customer-specific identifiers are embedded here.

## Release prerequisite

The current application still needs the matching Platform release for live-only
unicast, incarnation IDs and canonical-path/configuration assembly. See the root
README. Local assembly can use the installed development libraries. Do not confuse
an assembled image with a validated multi-replica production installation; validate
S3 read/write/delete, DB migrations, worker restart/lease takeover and backups in
the target environment before admitting production data.

The bootstrap user's entity ID is stable (`pocidade-admin`); its login name and
password remain environment inputs. This avoids unresolved generic ID values
during configuration assembly. The application uses the published Web-Security
API; no local peer-transport draft or compatibility pin is required.

Start the baseline with **one replica**. Durable worker coordination and cache
notifications use shared DB locks/messaging, but replica-to-replica live resolution
polling additionally needs the Platform's trusted mTLS peer listener/casting
configuration, peer-CA provisioning and routable certificate identities. Those
security-specific values are not invented by this DB/S3 setup. Enable and validate
that channel before scaling beyond one replica. The shared resolution token key
already avoids accidental per-pod ephemeral keys; it alone does not enable routing.

## Local verification

The setup was installed and assembled through the same local composite-action
script used by CI. The resulting application compiled 16 modeled configurations
with no undeclared variables; all deployment imports remain symbolic. A local
`hc build-image` succeeded as `pocidade-prod-setup:verification`. No runtime secrets
were supplied, no container was started against AWS, and no image was pushed.
These checks validate packaging and configuration closure, not live DB/S3 access.

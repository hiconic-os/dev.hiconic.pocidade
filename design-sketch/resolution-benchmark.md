# Pocidade resolver comparison

Agreed scenario, 2026-11-20. This is a benchmark plan, not a measured performance claim.

## Repository and subject

One virtual Maven repository combines ordered hiconic-os and Maven Central proxy
repositories. hiconic-os advertises artifact-index change information; Central has no
complete index. Both clients address the same virtual repository and use the same
credentials, effective content rules and terminal coordinates.

Use the Pocidade application as the subject, starting with a recorded concrete
application artifact and its normal classpath resolution settings. Preserve a manifest
of the resolved versions and required parts so changing ranges cannot silently turn
this into a comparison of different workloads. Disable/exclude local codebase and inst
substitution for this comparison, identically in both variants.

## Prerequisites

- Complete and test change-source consumption, including artifact-index refresh and
  metadata invalidation. Pocidade exposes changes through its cursor API; no synthetic
  outward artifact-index is required. Delegate artifact-indexes remain change sources.
  An incomplete delegate index must not implicitly exclude unknown Central artifacts.
- Final-part batching in mc (Phase 3), fallback and bounded partial retries are
  implemented locally as of 2026-11-20 (see mc-api/BULK-DOWNLOADS.md). The benchmark
  must still assert that HTTP and API modes request the same parts.
- Publish/install the chosen subject and client versions consistently. Keep upstream
  credentials out of recorded manifests and logs.
- Add timing and request/byte counters at actual transport boundaries.

## Procedure

1. Populate the proxies through a complete resolve and required-part download of the
   subject. A descriptor-only resolve is insufficient to warm JAR/source caches.
2. Confirm that both modes can finish without uncached upstream payload fetches.
   Metadata refresh/change-source traffic must be fixed or recorded separately, not
   silently included in one mode only.
3. Use plain MavenHttpRepository against the virtual Maven endpoint with a fresh,
   dedicated empty client cache and a fresh resolver operation/Wire instance.
4. Use ResolvingMavenHttpRepository against the same virtual repo with another fresh,
   dedicated empty client cache and equivalent resolver settings.
5. Assert equivalent selected coordinates, required-part sets and file hashes; record
   missing/forbidden parts and failures as well. A faster incomplete result is invalid.
6. Repeat in alternating order, preferably at least five measured pairs. Warm the JVM
   and server beforehand without populating the measured client caches. Record versions,
   machine placement, concurrency settings and latency conditions; report medians and
   spread, not only the best run.

## Measurements

Record descriptor/version resolution time, final-part transfer time and total time.
Count Prepare/Bulk/Maven HTTP calls, bytes received, upstream calls/bytes, retries and
failures. Verify that Phase 1/2 reduce descriptor roundtrips and Phase 3 reduces payload
request overhead independently.

The first full comparison runs after Phase 3 and freshness prerequisites. An optional earlier
Phase 1/2-only comparison can use identical POM/metadata work and explicitly exclude final
payload transfer. Keep local-loopback results separate from a runner-to-server scenario:
network latency can dominate the practical benefit.

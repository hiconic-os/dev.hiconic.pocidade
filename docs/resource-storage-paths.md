# Contextual resource storage paths

Pocidade passes an optional directory hint to the generic resource storage API when storing
artifact parts, including conventional parts, literal filenames and metadata. It builds this from
the already normalized Maven address:

```text
storagePath = <repository-name>/<group-path>/<artifact>/<version>
Resource.name = <complete-part-filename>
```

First-level metadata naturally has no version directory. The physical storage applies its own
prefix and key policy. The hint is supplied by the common ResourceSourceAccess entry point
used by uploads, proxy fetches and imports. Analysis results and upstream index snapshots keep
their ordinary generic storage behavior; they are not given fabricated artifact addresses.
Resource metadata supplied by the caller is not mutated while assigning the canonical name.

This works with JDBC storage too: ignoring a hint is valid. Existing S3 sources keep their actual
stored key; no payload rename or data migration is required. New S3 writes can use the configured
key template. Without an explicit template, hinted writes include an upload UUID, preserving
independent payload lifetimes. Bare canonical keys are supported by the S3 expert, but are not
automatically enabled in Pocidade: delayed cleanup, failed transactions and key reuse require
additional lifecycle coordination before that switch is safe.

Publication order for these changes is Resource Storage API (Reflex), AWS configuration/module,
then Pocidade. The new S3 expert needs the API version containing storagePath. No running
application has been redeployed as part of this source change.

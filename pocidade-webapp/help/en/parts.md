<!-- help: parts; revision: 1 -->
# Files and metadata

## Files {#files}

A version lists parts in a compact table; natural order puts the POM first. Classifier and type also represent literal, nonconforming filenames; these are visually distinguished. Selecting a row drives details. Normal file links download the file.

## Preview {#preview}

Text previews include syntax-colored XML. ZIP and JAR previews list archive entries and let you inspect supported text entries or download them individually. Binary entries require download. Large previews and inventories may be truncated with a visible notice.

## Checksums {#checksums}

Checksums appear in file details. MD5, SHA-1, SHA-256 and SHA-512 sidecars are generated from stored hashes rather than stored as duplicate files. Uploaded sidecars assert the base content's checksum. Signatures such as `.asc` remain independent files.

## Maven metadata {#metadata}

Select an unversioned artifact to preview its first-level `maven-metadata.xml`. Version-specific metadata appears with that version's files. Pocidade maintains metadata and incorporates uploaded contributions; composite metadata merges delegates. Metadata is mutable and has different cache behavior from ordinary immutable parts.

---

### Related topics

[Artifact search](search.md) · [Maven HTTP access](maven.md) · [Dependency resolution](resolver.md)

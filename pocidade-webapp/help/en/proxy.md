<!-- help: proxy; revision: 4 -->
# Proxy repositories

## Upstream URL {#upstream}

Set the upstream Maven root URL, not a single artifact URL. Missing files are fetched and cached on demand. Search sees cached and locally uploaded content; it cannot search all unknown upstream files.

Choose **Upstream access** independently of the change source. **Maven HTTP** uses standard Maven access. **GitHub Packages** enables GitHub API reflection; owner and repository must match the Maven URL. **Pocidade API** requires its API endpoint and repository name. The change source determines freshness, not which vendor APIs are available. Existing configurations are migrated; a GitHub URL suggests the matching access type when creating a proxy.

## Upstream credentials {#credentials}

When creating a proxy, optionally enable **Set credentials** and supply a username and password or token. One save creates the repository and credentials atomically. Passwords are never returned by the API. For an existing proxy, use the separate confidential credentials dialog; an empty replacement retains the stored secret. Converting an existing native repository to a proxy still requires saving its nature before configuring credentials.

## Change source {#freshness}

Pocidade upstream access automatically uses its cursor API. Other upstreams can use an artifact-index or ordinary freshness windows. A partial index reports changes without excluding absent artifacts. Sealed metadata skips ordinary refresh.

A complete artifact-index automatically supplies repository responsibility: artifacts absent from it are not requested from that upstream. Cached local publications remain available. Mark a partial index as changes-only; it must not exclude unknown artifacts. Explicit artifact filters can further restrict responsibility.

---

### Related topics

[Sync and takeover](operations.md) · [Content filters](filters.md) · [Maven HTTP access](maven.md)

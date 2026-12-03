<!-- help: maven; revision: 1 -->
# Maven HTTP access

## Repository URLs {#urls}

The Maven root is normally `/maven/<repository>/`; deployment configuration may change it. Use the repository's Browse link for its actual URL. The administration API is separate at `/api/v1/pocidade`; the web application uses Web-RPC.

## Directory browsing {#browsing}

Directories offer HTML browsing with clickable coordinates. Request JSON or YAML through Accept, or try `?accept=application/json`. `?action=help` describes endpoint parameters and methods. Archive browsing uses `action=archive`; ordinary file clicks continue to download.

## Downloads and publication {#downloads}

GET downloads, HEAD returns file headers, PUT publishes to writable native or proxy repositories and OPTIONS lists supported methods. POST and DELETE return 405; delete parts through the administration API. Downloads include available checksum and cache headers. Metadata has shorter freshness than immutable files.

File downloads advertise `Accept-Ranges: bytes`. GET supports a single `Range: bytes=0-1023`, `bytes=1024-` or `bytes=-1024`. A satisfiable range returns 206 with Content-Range and its own Content-Length; an unsatisfiable range returns 416 with `Content-Range: bytes */size` and an InvalidArgument Reason. HEAD ignores Range. A matching strong ETag in If-Range enables partial transfer; otherwise the complete 200 representation is returned. HTTP dates are accepted only for immutable files. Unsupported units and multiple ranges use a full response. Checksum headers describe the complete file, so verify resumed files after assembly. A proxy miss first downloads and verifies the entire file. See `/maven/?action=help` for curl examples and header details.

---

### Related topics

[Repositories](repositories.md) · [Files and metadata](parts.md) · [Access rules](security.md)

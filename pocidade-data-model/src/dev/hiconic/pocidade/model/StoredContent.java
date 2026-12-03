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
/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy at https://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 */
package dev.hiconic.pocidade.model;

import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.annotation.Abstract;
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;
import com.braintribe.model.resource.source.ResourceSource;
import java.util.Date;
import java.util.Map;

/**
 * Repository content backed directly by ResourceSource. No persistent Resource wrapper.
 * Checksums describe the exact resource bytes, not a transformed representation.
 */
@Abstract
public interface StoredContent extends GenericEntity {
    EntityType<StoredContent> T = EntityTypes.T(StoredContent.class);

    /** Null on legacy rows; inferred from repository nature until claimed explicitly. */
    ContentOrigin getOrigin(); void setOrigin(ContentOrigin origin);

    /** Upstream checksum actually compared with these stored bytes; absent on unverified legacy content. */
    String getVerifiedChecksumAlgorithm(); void setVerifiedChecksumAlgorithm(String value);
    String getVerifiedChecksum(); void setVerifiedChecksum(String value);
    Date getChecksumVerifiedAt(); void setChecksumVerifiedAt(Date value);

    String source = "source";

    /** Storage-specific payload locator. */
    @Mandatory
    ResourceSource getSource();
    void setSource(ResourceSource source);

    String size = "size";

    /** Exact payload length in bytes, independent of transport encoding. */
    @Mandatory
    Long getSize();
    void setSize(Long size);

    String checksums = "checksums";

    /** Lowercase algorithm names (e.g. sha256, sha1) to lowercase hexadecimal digests. */
    Map<String, String> getChecksums();
    void setChecksums(Map<String, String> checksums);

    String createdAt = "createdAt";

    /** Time this content record was created. */
    Date getCreatedAt();
    void setCreatedAt(Date createdAt);

    String originUrl = "originUrl";

    /** Optional upstream URL for cached content; excludes embedded credentials. */
    String getOriginUrl();
    void setOriginUrl(String originUrl);

    /** Upstream validators for conditional proxy revalidation; never credentials. */
    String getUpstreamEtag(); void setUpstreamEtag(String upstreamEtag);
    Date getUpstreamLastModified(); void setUpstreamLastModified(Date upstreamLastModified);

    String lastValidatedAt = "lastValidatedAt";

    /** Optional time of the last successful upstream validation; not a download-access counter. */
    Date getLastValidatedAt();
    void setLastValidatedAt(Date lastValidatedAt);
 @com.braintribe.model.generic.annotation.meta.Indexed String getPayloadKey(); void setPayloadKey(String value);
}

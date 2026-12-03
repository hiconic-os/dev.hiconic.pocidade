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
package dev.hiconic.pocidade.model.api;

import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.Map;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.annotation.Abstract;
import com.braintribe.model.generic.annotation.Initializer;
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.eval.EvalContext;
import com.braintribe.model.generic.eval.Evaluator;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;
import com.braintribe.model.service.api.ServiceRequest;
import com.braintribe.model.pagination.HasPagination;
import com.braintribe.model.pagination.Paginated;
import hiconic.rx.webapi.model.annotation.RequestMapping;
import hiconic.rx.webapi.model.meta.HttpRequestMethod;
import dev.hiconic.pocidade.model.PublicationState;

public interface ArtifactPartInfo extends GenericEntity {
    EntityType<ArtifactPartInfo> T = EntityTypes.T(ArtifactPartInfo.class);

    String getFileName();
    void setFileName(String fileName);
    boolean getLiteral();
    void setLiteral(boolean literal);
    boolean getMetadata();
    void setMetadata(boolean metadata);
    String classifier = "classifier";
    @Mandatory
    String getClassifier();
    void setClassifier(String classifier);

    String type = "type";
    @Mandatory
    String getType();
    void setType(String type);

    String resolvedVersion = "resolvedVersion";
    String getResolvedVersion();
    void setResolvedVersion(String resolvedVersion);

    String size = "size";
    Long getSize();
    void setSize(Long size);

    String checksums = "checksums";
    Map<String, String> getChecksums();
    void setChecksums(Map<String, String> checksums);

    /** Repository ingest timestamp; absent for legacy records without a timestamp. */
    Date getCreatedAt();
    void setCreatedAt(Date createdAt);
    String getRevision();
    void setRevision(String revision);
    boolean getCanDownload();
    void setCanDownload(boolean canDownload);
    boolean getCanDelete();
    void setCanDelete(boolean canDelete);
    String getCode();
    void setCode(String code);
    boolean getCanPreview();
    void setCanPreview(boolean canPreview);
 /** Advertised generator output; bytes/revision need not exist until requested. */
 boolean getPotential(); void setPotential(boolean value);
}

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
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.annotation.Abstract;
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;
import com.braintribe.model.generic.eval.EvalContext;
import com.braintribe.model.generic.eval.Evaluator;
import com.braintribe.model.service.api.ServiceRequest;
import com.braintribe.model.resource.Resource;
import hiconic.rx.webapi.model.annotation.RequestMapping;
import hiconic.rx.webapi.model.annotation.ResponseAsResourcePayload;
import hiconic.rx.webapi.model.annotation.ResponseWithDownloadDialog;
import hiconic.rx.webapi.model.meta.HttpRequestMethod;

@RequestMapping(path = "artifacts/part", method = HttpRequestMethod.GET)
@ResponseAsResourcePayload
@ResponseWithDownloadDialog
public interface DownloadArtifactPart extends ArtifactPartRequest {
    EntityType<DownloadArtifactPart> T = EntityTypes.T(DownloadArtifactPart.class);
    /** Optional inventory revision. Reject a changed part rather than returning mismatched checksums and bytes. */
    String getExpectedRevision();
    void setExpectedRevision(String expectedRevision);
    /** Optional inclusive byte bounds, applied through the resource storage API. */
    Long getRangeStart(); void setRangeStart(Long value);
    Long getRangeEnd(); void setRangeEnd(Long value);
    @Override EvalContext<Resource> eval(Evaluator<ServiceRequest> evaluator);
}

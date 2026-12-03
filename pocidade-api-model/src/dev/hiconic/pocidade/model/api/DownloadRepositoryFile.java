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
import com.braintribe.model.generic.reflection.*;
import com.braintribe.model.generic.eval.*;
import com.braintribe.model.resource.Resource;
import com.braintribe.model.service.api.ServiceRequest;
import hiconic.rx.webapi.model.annotation.*;
import hiconic.rx.webapi.model.meta.HttpRequestMethod;
/** Authorized logical file download, including generated virtual metadata and checksum sidecars. */
@RequestMapping(path="file",method=HttpRequestMethod.GET)
@ResponseAsResourcePayload
public interface DownloadRepositoryFile extends ArtifactBrowseRequest {
 EntityType<DownloadRepositoryFile> T=EntityTypes.T(DownloadRepositoryFile.class);
 String getPath(); void setPath(String path);
 Boolean getFile(); void setFile(Boolean file);
 Boolean getFetch(); void setFetch(Boolean fetch);
 String getExpectedRevision(); void setExpectedRevision(String value);
 /** Optional inclusive byte bounds; omitted bounds request the complete file. */
 Long getRangeStart(); void setRangeStart(Long value);
 Long getRangeEnd(); void setRangeEnd(Long value);
 @Override EvalContext<Resource> eval(Evaluator<ServiceRequest> evaluator);
}

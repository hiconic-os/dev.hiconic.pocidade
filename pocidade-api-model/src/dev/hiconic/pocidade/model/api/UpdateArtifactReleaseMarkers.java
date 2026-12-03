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

import com.braintribe.model.generic.eval.EvalContext;
import com.braintribe.model.generic.eval.Evaluator;
import com.braintribe.model.generic.annotation.meta.Mandatory;
import com.braintribe.model.generic.reflection.EntityType;
import com.braintribe.model.generic.reflection.EntityTypes;
import com.braintribe.model.service.api.ServiceRequest;
import dev.hiconic.pocidade.model.Artifact;
import java.util.Set;

@hiconic.rx.webapi.model.annotation.RequestMapping(path = "artifacts/release-markers", method = hiconic.rx.webapi.model.meta.HttpRequestMethod.PUT)
public interface UpdateArtifactReleaseMarkers extends RepositoryAdminRequest {
    EntityType<UpdateArtifactReleaseMarkers> T = EntityTypes.T(UpdateArtifactReleaseMarkers.class);

    String artifact = "artifact";
    @Mandatory
    ArtifactAddress getArtifact();
    void setArtifact(ArtifactAddress artifact);

    String add = "add";
    Set<String> getAdd();
    void setAdd(Set<String> add);

    String remove = "remove";
    Set<String> getRemove();
    void setRemove(Set<String> remove);

    @Override EvalContext<Artifact> eval(Evaluator<ServiceRequest> evaluator);
}

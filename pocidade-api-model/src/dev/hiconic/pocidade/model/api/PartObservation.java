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
import com.braintribe.model.generic.reflection.*;
public interface PartObservation extends GenericEntity {
 EntityType<PartObservation> T=EntityTypes.T(PartObservation.class);
 String getClassifier();void setClassifier(String value);
 String getType();void setType(String value);
 String getFileName();void setFileName(String value);
 boolean getConventional();void setConventional(boolean value);
 /** Planned, transferred or skipped; planning alone does not prove successful download. */
 String getStatus();void setStatus(String value);
 @com.braintribe.model.generic.annotation.Initializer("true") boolean getSelected();void setSelected(boolean value);
 boolean getPresentInTarget();void setPresentInTarget(boolean value);
}

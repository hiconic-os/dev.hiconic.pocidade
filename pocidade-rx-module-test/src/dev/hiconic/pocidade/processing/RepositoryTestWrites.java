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
package dev.hiconic.pocidade.processing;
import dev.hiconic.pocidade.model.*;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
/** Raw fixture writes must record the same durable change as the production repository APIs.
 * Otherwise a physical working set correctly has no way to discover an out-of-band SQL change. */
public final class RepositoryTestWrites {
 public static void changed(PersistenceGmSession session,Part part){RepositoryJournal.changed(session,part,false);}
 public static void changed(PersistenceGmSession session,Artifact a){RepositoryJournal.changed(session,a.getRepository().getName(),a.getGroupId(),a.getArtifactId(),a.getVersion(),false,false);}
}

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
import com.braintribe.model.generic.GenericEntity;
/** Transport controls, decoded from standard headers and URL parameters. Query values override headers. */
public interface MavenEndpoint extends GenericEntity {
 EntityType<MavenEndpoint> T=EntityTypes.T(MavenEndpoint.class);
 MavenEndpointAction getAction(); void setAction(MavenEndpointAction action);
 /** Archive-relative entry or directory. Only used with archive actions; never extends the Maven path. */
 String getArchivePath(); void setArchivePath(String path);
 Boolean getFile(); void setFile(Boolean file);
 java.util.List<String> getAccept(); void setAccept(java.util.List<String> accept);
 Integer getPageOffset(); void setPageOffset(Integer offset);
 Integer getPageLimit(); void setPageLimit(Integer limit);
 String getTimeZone(); void setTimeZone(String zone);
 /** False requests only the local proxy cache. Directories never trigger remote listing. */
 Boolean getFetch(); void setFetch(Boolean fetch);

 String getResolutionScope(); void setResolutionScope(String value);
 /** Explicitly enumerate virtual checksum sidecars; base-part checksum maps are always present. */
 boolean getIncludeChecksums(); void setIncludeChecksums(boolean value);
}

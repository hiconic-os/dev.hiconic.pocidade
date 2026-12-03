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
public interface ArchivePathInventory extends com.braintribe.model.pagination.Paginated {
 EntityType<ArchivePathInventory> T=EntityTypes.T(ArchivePathInventory.class);
 String getArchivePath(); void setArchivePath(String path);
 boolean getDirectory(); void setDirectory(boolean directory);
 ArchiveEntryInfo getEntry(); void setEntry(ArchiveEntryInfo entry);
 java.util.List<ArchiveEntryInfo> getEntries(); void setEntries(java.util.List<ArchiveEntryInfo> entries);
 PartPreview getPreview(); void setPreview(PartPreview preview);
 boolean getTruncated(); void setTruncated(boolean value);
 int getIgnoredEntries(); void setIgnoredEntries(int value);
}

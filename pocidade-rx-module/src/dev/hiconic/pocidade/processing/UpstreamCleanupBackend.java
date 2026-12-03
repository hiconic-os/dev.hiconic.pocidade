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

import java.util.*;
import java.util.function.Consumer;
import dev.hiconic.pocidade.model.Repository;

/** Provider-specific remote work. The durable operation owns selection, authorization and checkpoints. */
interface UpstreamCleanupBackend extends AutoCloseable {
    record Version(String coordinate, String identity, String revision, long parts, long bytes) {}
    @FunctionalInterface interface Factory {
        UpstreamCleanupBackend open(Repository repository, String authorization) throws Exception;
    }
    interface Control extends RepositoryDeletionService.Control {
        boolean stopping();
        default GitHubSyncInventory.Pages pages() { return GitHubSyncInventory.memoryPages(); }
    }
    List<Version> inventory(Control control) throws Exception;
    /** Resolve stable remote identities only for selected versions. No mutation. */
    default Version prepare(Version version) throws Exception { return version; }
    default int batchSize() { return 1; }
    /** A remote source's own index must survive the cleanup that updates it. */
    default boolean protectedVersion(String coordinate) { return false; }
    Set<String> delete(List<Version> versions, String idempotencyKey, String remoteKey,
            Consumer<String> checkpoint, Control control) throws Exception;
    /** Read-only reconciliation after cancellation of a request with an ambiguous outcome. */
    default Set<String> reconcile(List<Version> versions,String remoteKey,Control control) throws Exception { throw new IllegalStateException("Resume the interrupted remote deletion before cancelling it"); }
    /** Idempotently repairs metadata for all already committed remote deletions. */
    void repair(List<Version> deleted, Control control) throws Exception;
    @Override default void close() throws Exception {}
}

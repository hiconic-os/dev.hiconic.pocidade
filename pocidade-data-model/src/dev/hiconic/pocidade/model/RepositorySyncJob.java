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
package dev.hiconic.pocidade.model;
import java.util.*;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.generic.annotation.meta.*;
import com.braintribe.model.generic.reflection.*;
import com.braintribe.gm.model.reason.Reason;
/** Durable sync or verified takeover; identity and checkpoints survive worker/replica changes. */
public interface RepositorySyncJob extends GenericEntity {
 EntityType<RepositorySyncJob> T=EntityTypes.T(RepositorySyncJob.class);
 @Unique @Indexed String getKey(); void setKey(String value);
 @Indexed String getRepositoryName(); void setRepositoryName(String value);
 @Indexed RepositorySyncStatus getStatus(); void setStatus(RepositorySyncStatus value);
 RepositoryOperationKind getKind(); void setKind(RepositoryOperationKind value);
 /** Null on legacy jobs: a historical pause never implies automatic continuation. */
 @Indexed RepositoryOperationIntent getIntent(); void setIntent(RepositoryOperationIntent value);
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getUpstreamWritesStopped(); void setUpstreamWritesStopped(Boolean value);
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getCancelRequested(); void setCancelRequested(Boolean value);
 @com.braintribe.model.generic.annotation.Initializer("0") Integer getVerificationPass(); void setVerificationPass(Integer value);
 Date getCompletedAt(); void setCompletedAt(Date value);
 String getConfigurationFingerprint(); void setConfigurationFingerprint(String value);
 String getSelectionRuleId(); void setSelectionRuleId(String value);
 String getSelectionName(); void setSelectionName(String value);
 String getSelectionFingerprint(); void setSelectionFingerprint(String value);
 /** Frozen operational model document; deliberately opaque to the persistence model. */
 String getSelectionPayload(); void setSelectionPayload(String value);
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getPlanOnly(); void setPlanOnly(Boolean value);
 List<RepositorySyncStep> getSteps(); void setSteps(List<RepositorySyncStep> value);
 int getInventoryArtifacts(); void setInventoryArtifacts(int value);
 int getExcludedArtifacts(); void setExcludedArtifacts(int value);
 String getInventoryRevision(); void setInventoryRevision(String value);
 boolean getCompleteInventory(); void setCompleteInventory(boolean value);
 boolean getCompletePartReflection(); void setCompletePartReflection(boolean value);
 /** Verification contract of this checkpoint; null denotes pre-verification legacy jobs. */
 Integer getChecksumVerificationVersion(); void setChecksumVerificationVersion(Integer value);
 boolean getPlanned(); void setPlanned(boolean value);
 boolean getPauseRequested(); void setPauseRequested(boolean value);
 Date getCreatedAt(); void setCreatedAt(Date value);
 Date getUpdatedAt(); void setUpdatedAt(Date value);
 String getCurrentArtifact(); void setCurrentArtifact(String value);
 String getCurrentPath(); void setCurrentPath(String value);
 int getTotalArtifacts(); void setTotalArtifacts(int value);
 int getCompletedArtifacts(); void setCompletedArtifacts(int value);
 /** Compact cumulative diagnostics; sampled checkpoints, never per-request log entries. */
 @MaxLength(32768) String getTransferStatistics(); void setTransferStatistics(String value);
 @com.braintribe.model.generic.annotation.Initializer("0") Integer getWarningArtifacts(); void setWarningArtifacts(Integer value);
 int getCompletedFiles(); void setCompletedFiles(int value);
 int getSkippedFiles(); void setSkippedFiles(int value);
 /** Complete modeled cause graph as a YAML document; separate from relational reason summaries. */
 String getFailurePayload(); void setFailurePayload(String value);
 Reason getFailure(); void setFailure(Reason value);
 /** Internal fencing token and expiration; no bearer credentials are stored. */
 String getLeaseOwner(); void setLeaseOwner(String value);
 Date getLeaseUntil(); void setLeaseUntil(Date value);
 Set<String> getSkippedMetadataPaths(); void setSkippedMetadataPaths(Set<String> value);
 Set<String> getCompletedMetadataPaths(); void setCompletedMetadataPaths(Set<String> value);
 Set<String> getActorRoles(); void setActorRoles(Set<String> value);
 String getDeletionPlanRevision(); void setDeletionPlanRevision(String value);
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getDeletionLogicalStopped(); void setDeletionLogicalStopped(Boolean value);
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getDeletionConfirmed(); void setDeletionConfirmed(Boolean value);
 @com.braintribe.model.generic.annotation.Initializer("0L") Long getDeletedParts(); void setDeletedParts(Long value);
 @com.braintribe.model.generic.annotation.Initializer("0L") Long getDeletedBytes(); void setDeletedBytes(Long value);
 @com.braintribe.model.generic.annotation.Initializer("0") Integer getTotalPayloads(); void setTotalPayloads(Integer value);
 @com.braintribe.model.generic.annotation.Initializer("0") Integer getReleasedPayloads(); void setReleasedPayloads(Integer value);
 @com.braintribe.model.generic.annotation.Initializer("0") Integer getRetainedPayloads(); void setRetainedPayloads(Integer value);
 /** Legacy null means manual, with no automatic expiry. */
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getAutomatic();void setAutomatic(Boolean value);
 String getScheduleKey();void setScheduleKey(String value);
 Date getScheduledFor();void setScheduledFor(Date value);
 Integer getSuccessRetentionDays();void setSuccessRetentionDays(Integer value);
 Integer getFailureRetentionDays();void setFailureRetentionDays(Integer value);
 Integer getCancelledRetentionDays();void setCancelledRetentionDays(Integer value);
 @Indexed Date getHistoryExpiresAt();void setHistoryExpiresAt(Date value);
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getKeepHistory();void setKeepHistory(Boolean value);
 /** True once committed remote deletions and their indexes are repaired; legacy null is unrecorded. */
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getUpstreamMetadataRepaired();void setUpstreamMetadataRepaired(Boolean value);

 /** True for an explicitly planned upstream cleanup; legacy null means local deletion. */
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getUpstreamDeletion();void setUpstreamDeletion(Boolean value);
 /** A remote mutation may have succeeded even when its reply was lost. Retain recovery state. */
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getUpstreamMutationStarted(); void setUpstreamMutationStarted(Boolean value);
 /** Planning state is nullable for legacy jobs. Selected rows and cursor commit together. */
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getInventoryFrozen();void setInventoryFrozen(Boolean value);
 String getPlanningCursor();void setPlanningCursor(String value);
 @com.braintribe.model.generic.annotation.Initializer("0") Integer getPlanningExamined();void setPlanningExamined(Integer value);
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getWorkDataReleased();void setWorkDataReleased(Boolean value);
 String getWorkCleanupCursor();void setWorkCleanupCursor(String value);
 String getCleanupPolicyPayload();void setCleanupPolicyPayload(String value);
 Long getCleanupJournalSequence();void setCleanupJournalSequence(Long value);
 String getCleanupPolicyName();void setCleanupPolicyName(String value);
 String getDependencyImportPayload();void setDependencyImportPayload(String value);
 String getImportSourceRepository();void setImportSourceRepository(String value);
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getImportPartsPlanned();void setImportPartsPlanned(Boolean value);
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getImportConfirmed();void setImportConfirmed(Boolean value);
 String getImportPlanRevision();void setImportPlanRevision(String value);
 com.braintribe.model.resource.source.ResourceSource getAnalysisSource();void setAnalysisSource(com.braintribe.model.resource.source.ResourceSource value);
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getImportIncomplete();void setImportIncomplete(Boolean value);
 @com.braintribe.model.generic.annotation.Initializer("0") Integer getImportLicenseWarnings();void setImportLicenseWarnings(Integer value);
 @com.braintribe.model.generic.annotation.Initializer("false") Boolean getImportWarningsAcknowledged();void setImportWarningsAcknowledged(Boolean value);
 Long getAnalysisBytes();void setAnalysisBytes(Long value);
 String getAnalysisSha256();void setAnalysisSha256(String value);
 @com.braintribe.model.generic.annotation.Initializer("0") Integer getUnknownLicenseArtifacts();void setUnknownLicenseArtifacts(Integer value);
 java.util.Set<String> getImportExcludedArtifacts();void setImportExcludedArtifacts(java.util.Set<String> value);
 java.util.Set<String> getImportExcludedParts();void setImportExcludedParts(java.util.Set<String> value);
}

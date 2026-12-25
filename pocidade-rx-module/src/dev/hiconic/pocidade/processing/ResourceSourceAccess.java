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

import java.io.*;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import com.braintribe.model.generic.eval.Evaluator;
import com.braintribe.model.resource.Resource;
import com.braintribe.model.resource.source.ResourceSource;
import com.braintribe.model.resourceapi.stream.range.StreamRange;
import com.braintribe.model.service.api.ServiceRequest;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.configuration.PocidadeConfiguration;
import hiconic.rx.resource.model.api.*;

/** Single internal entry to ResourceSource payloads. Authorization belongs to the caller.
 * Cache policy and access budgets do not change repository addresses or storage locators.
 * One instance per replica is shared by the browser, proxy, publisher and reclamation worker.
 */
public final class ResourceSourceAccess implements AutoCloseable {
    @FunctionalInterface interface DependentOperation<T> { T run() throws IOException; }
    private final Supplier<Evaluator<ServiceRequest>> evaluator;
    private final PayloadAccessBudget budget;
    private final PayloadFileCache cache;

    ResourceSourceAccess(PocidadeConfiguration configuration,Supplier<Evaluator<ServiceRequest>> evaluator) {
        this.evaluator=evaluator;
        budget=new PayloadAccessBudget(configuration.getMaxConcurrentPayloadAccesses(),configuration.getPayloadReadWaitSeconds());
        cache=new PayloadFileCache(Path.of(configuration.getPayloadCacheDirectory()),configuration.getPayloadCacheMaxBytes(),
            configuration.getPayloadCacheMaxEntries(),configuration.getPayloadCacheHistoryEntries(),configuration.getPayloadCacheMinimumAccesses(),
            TimeUnit.SECONDS.toNanos(configuration.getPayloadCacheStatisticsHalfLifeSeconds()),configuration.getPayloadCacheAdmissionMarginPercent(),System::nanoTime);
    }

    Resource resource(Part part) { return resource(part,null); }

    Resource resource(Part part,StreamRange range) {
        Repository owner=part instanceof NamedPart named?named.getRepository():part.getArtifact().getRepository();
        ResourceSource source=part.getSource();
        long size=part.getSize();
        String checksum=part.getChecksums().get("sha256");
        String identity=part.getPayloadKey()==null?PayloadReferences.key(source):part.getPayloadKey();
        boolean useCache=!Boolean.FALSE.equals(owner.getUseFileCache());
        Long start=range==null?null:range.getStart(),end=range==null?null:range.getEnd();
        Resource result=Resource.createTransient(()->cache.open(identity,checksum,size,useCache,start,end,()->budget.open(()->{
            var request=GetResourcePayload.T.create();request.setDomainId("pocidade");request.setResourceSource(source);request.setRange(range);
            var response=request.eval(evaluator.get()).getReasoned();
            if(response.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(response);
            InputStream stream=response.get().getResource().openStream();
            if(range!=null&&!Boolean.TRUE.equals(response.get().getRanged())) {
                try{return new com.braintribe.utils.stream.RangeInputStream(stream,start,end+1);}
                catch(RuntimeException | Error e){try{stream.close();}catch(IOException close){e.addSuppressed(close);}throw e;}
            }
            return stream;
        })));
        result.setFileSize(range==null?size:end-start+1);
        return result;
    }

    ResourceSource storePart(Resource data,String storageId,String repository,String partPath) throws IOException {
        String path=MavenInventory.normalize(partPath);int slash=path.lastIndexOf('/');
        if(slash<0||slash==path.length()-1)throw new IllegalArgumentException("Canonical part file path required");
        Resource named=Resource.createTransient(data::openStream);named.setName(path.substring(slash+1));
        named.setFileSize(data.getFileSize());named.setMimeType(data.getMimeType());named.setMd5(data.getMd5());named.setCreated(data.getCreated());
        try(var timing=ResolutionTrace.phase("storage.payload",repository,partPath)){return store(named,storageId,repository+"/"+path.substring(0,slash));}
    }

    ResourceSource store(Resource data,String storageId) throws IOException {return store(data,storageId,null);}
    ResourceSource store(Resource data,String storageId,String storagePath) throws IOException {
        // Storing may consume another ResourceSource as input while its own backend connection is open.
        return budget.dependentAccess(()->budget.access(()->{
            var request=StoreResourcePayload.T.create();request.setDomainId("pocidade");request.setStorageId(storageId);request.setData(data);request.setStoragePath(storagePath);
            var response=request.eval(evaluator.get()).getReasoned();
            if(response.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(response);
            return response.get().getResourceSource();
        }));
    }

    InputStream open(ResourceSource source)throws IOException{return budget.open(()->{var request=GetResourcePayload.T.create();request.setDomainId("pocidade");request.setResourceSource(source);var response=request.eval(evaluator.get()).getReasoned();if(response.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(response);return response.get().getResource().openStream();});}

    void delete(ResourceSource source) throws IOException {
        budget.access(()->{
            var request=DeleteResourcePayload.T.create();request.setDomainId("pocidade");request.setResourceSource(source);
            var response=request.eval(evaluator.get()).getReasoned();
            if(response.isUnsatisfied())throw new UnsatisfiedMaybeTunneling(response);
            return null;
        });
    }

    /** Explicit opt-in for source composition that needs child resources to complete its backend call.
     * Never wrap view resolution, repository delegation or arbitrary HTTP work in this scope.
     * Dependent calls may need additional physical connections; the budget counts independent operations.
     */
    <T> T dependentAccess(DependentOperation<T> operation) throws IOException { return budget.dependentAccess(operation::run); }

    @Override public void close(){cache.close();}
}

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
import java.util.function.Supplier;
import com.braintribe.gm.graphfetching.api.*;
import com.braintribe.gm.graphfetching.api.node.AbstractEntityGraphNode;
import com.braintribe.gm.graphfetching.api.query.FetchQueryFactory;
import com.braintribe.model.generic.GenericEntity;
import com.braintribe.model.processing.meta.oracle.ModelOracle;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import dev.hiconic.pocidade.model.*;

/** Read-only bulk hydration through Hibernate's graph-fetching adapter. Never fetch payload bytes.
 * Keep request sessions single-threaded; collection fetching uses bounded SQL bulks, not giant joins.
 */
public final class RepositoryGraphLoader {
    private record Plans(FetchQueryFactory queries,AbstractEntityGraphNode artifacts,AbstractEntityGraphNode repositories,AbstractEntityGraphNode security,AbstractEntityGraphNode parts,AbstractEntityGraphNode visibilityParts,AbstractEntityGraphNode visibilityNamed){}
    private final Supplier<FetchQueryFactory> queries;
    private final Supplier<ModelOracle> model;
    private volatile Plans plans;
    final AccessPolicyCache accessPolicies=new AccessPolicyCache();
    public RepositoryGraphLoader(Supplier<FetchQueryFactory> queries,Supplier<ModelOracle> model){this.queries=queries;this.model=model;}
    private Plans plans(){
        var value=plans;if(value!=null)return value;
        synchronized(this){if(plans==null){var oracle=model.get();plans=new Plans(queries.get(),
            Fetching.rootNode(Artifact.T,Fetching.node(Artifact.releaseMarkers)),
            Fetching.reachable(Repository.T).polymorphy(oracle).buildPolymorphic(),
            Fetching.reachable(RepositorySecurity.T).polymorphy(oracle).buildPolymorphic(),
            Fetching.reachable(Part.T).polymorphy(oracle).typeExclusion(type->RepositoryNature.T.isAssignableFrom(type)||RepositoryRule.T.isAssignableFrom(type)).buildPolymorphic(),
            Fetching.rootNode(Part.T,Fetching.node("artifact",Fetching.node("repository"))),
            Fetching.rootNode(NamedPart.T,Fetching.node("repository"),Fetching.node("artifact",Fetching.node("repository"))));}return plans;}
    }
    private <E extends GenericEntity> List<E> fetch(PersistenceGmSession session,AbstractEntityGraphNode plan,Collection<E> entities){
        if(entities.isEmpty())return new ArrayList<>();
        var builder=Fetching.build(session,plan).queryFactory(plans().queries()).bulkSize(200).toOneJoinThreshold(8)
            .polymorphicJoin(true).parallelization(FetchParallelization.NONE).maxParallel(1);
        builder.fetch(entities);return new ArrayList<>(entities);
    }
    List<Artifact> artifacts(PersistenceGmSession session,Collection<Artifact> entities){return entities.isEmpty()?new ArrayList<>():fetch(session,plans().artifacts(),entities);}
    List<Repository> repositories(PersistenceGmSession session,Collection<Repository> entities){return entities.isEmpty()?new ArrayList<>():fetch(session,plans().repositories(),entities);}
    List<RepositorySecurity> security(PersistenceGmSession session,Collection<RepositorySecurity> entities){return entities.isEmpty()?new ArrayList<>():fetch(session,plans().security(),entities);}
    <E extends Part> List<E> visibility(PersistenceGmSession session,Collection<E> entities){
        var normal=new ArrayList<E>();var named=new ArrayList<E>();for(var part:entities)(part instanceof NamedPart?named:normal).add(part);
        var result=new ArrayList<E>();
        if(!normal.isEmpty())result.addAll(fetch(session,plans().visibilityParts(),normal));
        if(!named.isEmpty())result.addAll(fetch(session,plans().visibilityNamed(),named));
        return result;
    }
    <E extends Part> List<E> parts(PersistenceGmSession session,Collection<E> entities){return entities.isEmpty()?new ArrayList<>():fetch(session,plans().parts(),entities);}
}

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
import dev.hiconic.pocidade.model.*;

/** Nature is authoritative, including on an entity retaining a historical repository subtype.
 * Legacy interpretation is read-only and exists solely for old records/input contracts. */
public final class RepositoryNatures {
 private RepositoryNatures(){}
 public static RepositoryNature get(Repository repository){
  if(repository.getNature()!=null)return repository.getNature();
  RepositoryNature nature;
  if(repository instanceof ProxyRepository old){var n=ProxyNature.T.create();n.setUpstreamUrl(old.getUpstreamUrl());n.setCredentialReference(old.getCredentialReference());nature=n;}
  else if(repository instanceof NativeRepository)nature=NativeNature.T.create();
  else if(repository instanceof VirtualRepository old){var n=CompositeNature.T.create();n.setDelegates(new ArrayList<>(ArtifactFilters.delegates(old)));return n;}
  else if(repository instanceof ViewRepository old){var n=ViewNature.T.create();n.setBase(old.getBase());n.setViewDependencies(new ArrayList<>(old.getViewDependencies()));n.setQuality(old.getQuality());n.setDevelopmentMode(old.getDevelopmentMode());n.setRefreshSeconds(old.getRefreshSeconds());n.setRepositoryMappings(new LinkedHashMap<>(old.getRepositoryMappings()));return n;}
  else throw new IllegalArgumentException("Repository nature is required: "+repository.getName());
  var old=(StoredRepository)repository;if(nature instanceof UpstreamNature upstream){upstream.setArtifactFilter(old.getContentFilter());upstream.setChangeSource(old.getChangeSource());upstream.setSealed(Boolean.TRUE.equals(old.entityType().getProperty("sealed").get(old)));}return nature;
 }
 public static StoredNature stored(Repository r){return get(r) instanceof StoredNature n?n:null;}
 public static UpstreamNature upstream(Repository r){return get(r) instanceof UpstreamNature n?n:null;}
 public static ProxyNature proxy(Repository r){return get(r) instanceof ProxyNature n?n:null;}
 public static ViewNature view(Repository r){return get(r) instanceof ViewNature n?n:null;}
 public static CompositeNature composite(Repository r){return get(r) instanceof CompositeNature n?n:null;}
 public static String kind(Repository r){var n=get(r);return n instanceof RemoteNature?"remote":n instanceof ProxyNature?"proxy":n instanceof NativeNature?"native":n instanceof CompositeNature?"composite":"view";}
}

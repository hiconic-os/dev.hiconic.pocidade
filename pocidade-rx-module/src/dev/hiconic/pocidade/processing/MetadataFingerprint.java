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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.ResolvedViewFilter;
/** Content inputs plus complete visibility/selection context; no raw credentials or source payloads. */
final class MetadataFingerprint {
 private final StringBuilder text=new StringBuilder();
 private void add(Object value){String s=value==null?null:value.toString();text.append(s==null?-1:s.length()).append(':');if(s!=null)text.append(s);}
 static String of(String path,ArtifactBrowser.Scope scope,List<RepositoryMetadata> sources,List<Artifact> local) {
  var f=new MetadataFingerprint();f.add("metadata-v3");f.add(path);f.add(scope.unrestricted);f.add(scope.virtual);
  f.add(scope.roles.size());for(String role:new TreeSet<>(scope.roles))f.add(role);f.add("roles-end");f.add(scope.policyLibraryRevision);
  f.add(scope.paths.values().stream().mapToInt(List::size).sum());scope.paths.values().stream().flatMap(List::stream).sorted(Comparator.comparingInt(ArtifactBrowser.Scope.Branch::order)).forEach(branch->{f.add(branch.order());f.add(branch.sealed());for(var edge:branch.edges())f.add(edge.getExclusive());f.add("edges-end");f.add(branch.repositories().size());
   for(var repo:branch.repositories()){f.add(repo.getName());f.add(repo.getRevision());f.add(RepositoryNatures.get(repo).entityType().getTypeSignature());f.rules(repo.getRules());}f.add("repositories-end");
   f.add(branch.filters().size());for(var filter:branch.filters())f.filter(filter);f.add("filters-end");});
  f.add("branches-end");f.add(sources.size());for(var source:sources){f.add(source.getRepository().getName());f.add(source.getGroupId());f.add(source.getArtifactId());f.add(source.getVersion());f.add(ArtifactBrowser.revision(source));f.add(source.getOrigin());f.add(MetadataProjection.githubContribution(source));}f.add("sources-end");
  f.add(local.size());local.stream().sorted(Comparator.comparing((Artifact a)->a.getRepository().getName()).thenComparing(Artifact::getVersion)).forEach(a->{f.add(a.getRepository().getName());f.add(a.getGroupId());f.add(a.getArtifactId());f.add(a.getVersion());f.add(a.getState());});
  try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(f.text.toString().getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}
 }
 private void rules(List<RepositoryRule> rules){add(rules.size());for(var r:rules){add(r.getName());add(r.getEffect());add(r.getEveryone());add(r.getRoles().size());for(var role:new TreeSet<>(r.getRoles()))add(role);add("roles-end");add(r.getActions().size());r.getActions().stream().map(Enum::name).sorted().forEach(this::add);add("actions-end");var s=r.getSelector();if(s==null)add(null);else{add("selector");add(s.getGroupIdPattern());add(s.getArtifactIdPattern());add(s.getVersionPattern());add(s.getClassifierPattern());add(s.getTypePattern());}}add("rules-end");}
 private void filter(ArtifactFilter filter){if(filter==null){add(null);return;}if(filter instanceof RuleArtifactFilter rule){add("rule");add(rule.getSource());add(rule.getExpandedSource());}else if(filter instanceof KnownArtifactFilter){add("known");}else if(filter instanceof ResolvedViewFilter v){add("view");add(v.getGeneration());}else if(filter instanceof CoordinateArtifactFilter c){add("coordinate");add(c.getGroupIdPattern());add(c.getArtifactIdPattern());add(c.getVersionRange());add(c.getClassifierPattern());add(c.getTypePattern());}else{var g=(ArtifactFilterGroup)filter;add(g.getOperator());add(g.getOperands().size());for(var child:g.getOperands())filter(child);}}
}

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
import java.util.regex.Pattern;
import com.braintribe.model.version.Version;
import com.braintribe.model.version.VersionExpression;
import com.braintribe.model.generic.manipulation.DeleteMode;
import com.braintribe.model.processing.session.api.persistence.PersistenceGmSession;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.ResolvedViewFilter;
import dev.hiconic.pocidade.model.reason.InvalidArtifactFilter;

/** Three-valued evaluation: a missing coordinate is unknown, never evidence of exclusion.
 * This matters when selecting metadata contributors before their versions are known. */
public final class ArtifactFilters {
 private ArtifactFilters(){}
 public enum Match { yes, no, unknown }
 public static boolean permits(ArtifactFilter filter,RepositoryPolicies.Address address){return evaluate(filter,address)!=Match.no;}
 public static Match evaluate(ArtifactFilter filter,RepositoryPolicies.Address a) {
  if(filter==null)return Match.yes;
  if(filter instanceof RuleArtifactFilter rule)return compileNode(ArtifactRuleCompiler.decode(rule)).apply(a);
  if(filter instanceof ResolvedViewFilter)return compile(filter).apply(a);
  if(filter instanceof CoordinateArtifactFilter c) {
   Match result=Match.yes;
   for(Match value:List.of(regex(c.getGroupIdPattern(),a.groupId()),regex(c.getArtifactIdPattern(),a.artifactId()),
     version(c.getVersionRange(),a.version()),regex(c.getClassifierPattern(),a.classifier()),regex(c.getTypePattern(),a.type()))) {
    if(value==Match.no)return Match.no;if(value==Match.unknown)result=Match.unknown;
   }return result;
  }
  var group=(ArtifactFilterGroup)filter;boolean unknown=false;
  for(var child:group.getOperands()) {
   Match value=evaluate(child,a);
   if(group.getOperator()==FilterOperator.not)return value==Match.yes?Match.no:value==Match.no?Match.yes:Match.unknown;
   if(group.getOperator()==FilterOperator.all && value==Match.no)return Match.no;
   if(group.getOperator()==FilterOperator.any && value==Match.yes)return Match.yes;
   unknown|=value==Match.unknown;
  }
  return unknown?Match.unknown:group.getOperator()==FilterOperator.all?Match.yes:Match.no;
 }
 /** Compile once per repository snapshot, rather than reparsing a range for every metadata version. */
 private static final Map<ResolvedViewFilter,java.util.function.Function<RepositoryPolicies.Address,Match>> viewPredicates=Collections.synchronizedMap(new WeakHashMap<>());
 public static java.util.function.Function<RepositoryPolicies.Address,Match> compile(ArtifactFilter filter) {validate(filter);return compileNode(filter);}
 private static java.util.function.Function<RepositoryPolicies.Address,Match> compileNode(ArtifactFilter filter) {
  if(filter==null)return address->Match.yes;
  if(filter instanceof RuleArtifactFilter rule)return compileNode(ArtifactRuleCompiler.decode(rule));
  if(filter instanceof ResolvedViewFilter view)return viewPredicates.computeIfAbsent(view,ArtifactFilters::compileView);
  if(filter instanceof CoordinateArtifactFilter c) {
   var group=matcher(c.getGroupIdPattern());var artifact=matcher(c.getArtifactIdPattern());var classifier=matcher(c.getClassifierPattern());var type=matcher(c.getTypePattern());
   var range=c.getVersionRange()==null?null:VersionExpression.parse(c.getVersionRange());
   return a->combine(FilterOperator.all,List.of(group.apply(a.groupId()),artifact.apply(a.artifactId()),range==null?Match.yes:a.version()==null?Match.unknown:range.matches(Version.parse(a.version()))?Match.yes:Match.no,classifier.apply(a.classifier()),type.apply(a.type())));
  }
  var group=(ArtifactFilterGroup)filter;var children=group.getOperands().stream().map(ArtifactFilters::compileNode).toList();
  return a->combine(group.getOperator(),children.stream().map(child->child.apply(a)).toList());
 }
 private static java.util.function.Function<RepositoryPolicies.Address,Match> compileView(ResolvedViewFilter view){
   var decoded=view.getDefinition();
   var expert=com.braintribe.devrock.mc.core.filters.ArtifactFilters.forDenotation(decoded);
   return a->{if(a.groupId()==null)return Match.unknown;if(a.artifactId()==null)return expert.matchesGroup(a.groupId())?Match.unknown:Match.no;
    if(a.version()==null)return expert.matches(com.braintribe.model.artifact.essential.ArtifactIdentification.create(a.groupId(),a.artifactId()))?Match.unknown:Match.no;
    var id=com.braintribe.model.artifact.compiled.CompiledArtifactIdentification.parse(a.groupId()+":"+a.artifactId()+"#"+a.version());
    boolean matches=a.type()==null?expert.matches(id):expert.matches(com.braintribe.model.artifact.compiled.CompiledPartIdentification.from(id,com.braintribe.model.artifact.essential.PartIdentification.create(a.classifier(),a.type())));
    return matches?Match.yes:Match.no;};
 }
 private static java.util.function.Function<String,Match> matcher(String expression){if(expression==null)return value->Match.yes;var pattern=Pattern.compile(expression);return value->value==null?Match.unknown:pattern.matcher(value).matches()?Match.yes:Match.no;}
 private static Match combine(FilterOperator op,List<Match> values){if(op==FilterOperator.not)return values.get(0)==Match.yes?Match.no:values.get(0)==Match.no?Match.yes:Match.unknown;boolean unknown=false;for(var value:values){if(op==FilterOperator.all && value==Match.no)return Match.no;if(op==FilterOperator.any && value==Match.yes)return Match.yes;unknown|=value==Match.unknown;}return unknown?Match.unknown:op==FilterOperator.all?Match.yes:Match.no;}
 private static Match regex(String pattern,String value){return pattern==null?Match.yes:value==null?Match.unknown:Pattern.matches(pattern,value)?Match.yes:Match.no;}
 private static Match version(String range,String value){if(range==null)return Match.yes;if(value==null)return Match.unknown;return VersionExpression.parse(range).matches(Version.parse(value))?Match.yes:Match.no;}
 public static void validate(ArtifactFilter filter){validate(filter,Collections.newSetFromMap(new IdentityHashMap<>()),new int[]{0},0,false);}
 public static void validateDominance(ArtifactFilter filter){validate(filter,Collections.newSetFromMap(new IdentityHashMap<>()),new int[]{0},0,true);}
 static Match dominance(ArtifactFilter filter,RepositoryPolicies.Address a,java.util.function.Predicate<RepositoryPolicies.Address> known){
  if(filter instanceof KnownArtifactFilter)return a.groupId()==null||a.artifactId()==null?Match.unknown:known.test(a)?Match.yes:Match.no;
  if(filter instanceof ArtifactFilterGroup group)return combine(group.getOperator(),group.getOperands().stream().map(child->dominance(child,a,known)).toList());
  return evaluate(filter,a);
 }
 private static void validate(ArtifactFilter f,Set<ArtifactFilter> path,int[] count,int depth,boolean dominance) {
  if(f==null)return;if(depth>12 || ++count[0]>128 || !path.add(f))invalid("filter","Filter is cyclic or exceeds the depth/size limit");
  if(f instanceof RuleArtifactFilter rule){ArtifactRuleCompiler.decode(rule);}
  else if(f instanceof KnownArtifactFilter){if(!dominance)invalid("filter","Known artifacts can only be used for dominance, not content exclusion");}
  else if(f instanceof ResolvedViewFilter v){if(v.getDefinition()==null)invalid("definition","Invalid resolved view filter");}
  else if(f instanceof CoordinateArtifactFilter c) {
   for(String key:List.of("groupIdPattern","artifactIdPattern","classifierPattern","typePattern")) {
    String value=c.entityType().getProperty(key).get(c);if(value!=null)try{if(value.length()>512)invalid(key,"Pattern exceeds 512 characters");Pattern.compile(value);}catch(java.util.regex.PatternSyntaxException e){invalid(key,e.getDescription());}
   }
   if(c.getVersionRange()!=null)try{if(c.getVersionRange().length()>512 || c.getVersionRange().isBlank())invalid("versionRange","A version expression is required");VersionExpression.parse(c.getVersionRange());}catch(IllegalArgumentException e){invalid("versionRange","Invalid version expression");}
  } else if(f instanceof ArtifactFilterGroup g) {
   if(g.getOperator()==null || g.getOperands()==null || g.getOperands().stream().anyMatch(Objects::isNull))invalid("operands","Group requires an operator and non-null operands");
   if(g.getOperator()==FilterOperator.not && g.getOperands().size()!=1)invalid("operands","NOT requires exactly one operand");
   for(var child:g.getOperands())validate(child,path,count,depth+1,dominance);
  }else invalid("filter","Unsupported filter type");
  path.remove(f);
 }
 private static void invalid(String field,String text){var r=InvalidArtifactFilter.T.create();r.setField(field);r.setText(text);throw new UnsatisfiedMaybeTunneling(r.asMaybe());}
 public static ArtifactFilter copy(PersistenceGmSession session,ArtifactFilter source) {
  if(source==null)return null;
  if(source instanceof RuleArtifactFilter rule){var target=session.create(RuleArtifactFilter.T);target.setSource(rule.getSource());target.setExpandedSource(rule.getExpandedSource());return target;}
  if(source instanceof ResolvedViewFilter){invalid("filter","Compiled view filters are transient and cannot be stored as repository configuration");}
  if(source instanceof KnownArtifactFilter)return session.create(KnownArtifactFilter.T);
  if(source instanceof ArtifactFilterGroup group){var target=session.create(ArtifactFilterGroup.T);target.setOperator(group.getOperator());target.setOperands(group.getOperands().stream().map(child->copy(session,child)).toList());return target;}
  var target=session.create(CoordinateArtifactFilter.T);var c=(CoordinateArtifactFilter)source;
  target.setGroupIdPattern(c.getGroupIdPattern());target.setArtifactIdPattern(c.getArtifactIdPattern());target.setVersionRange(c.getVersionRange());target.setClassifierPattern(c.getClassifierPattern());target.setTypePattern(c.getTypePattern());return target;
 }
 public static void deleteOwned(PersistenceGmSession session,ArtifactFilter filter){if(filter==null)return;if(filter instanceof ArtifactFilterGroup g)for(var child:g.getOperands())deleteOwned(session,child);session.deleteEntity(filter,DeleteMode.ignoreReferences);}
 /** Compatibility read for the original member list; administration canonicalizes it on save. */
 public static List<RepositoryDelegate> delegates(VirtualRepository repository) {
  if(!repository.getDelegates().isEmpty())return repository.getDelegates();
  return repository.getMembers().stream().map(member->{var d=RepositoryDelegate.T.create();d.setRepository(member);return d;}).toList();
 }
 public static RepositoryPolicies.Address address(Part part) {
  if(part instanceof NamedPart n)return new RepositoryPolicies.Address(n.getGroupId(),n.getArtifactId(),n.getVersion(),n instanceof RepositoryMetadata?null:ArtifactBrowser.classifier(part),n instanceof RepositoryMetadata?null:ArtifactBrowser.type(part));
  var a=part.getArtifact();return new RepositoryPolicies.Address(a.getGroupId(),a.getArtifactId(),a.getVersion(),part.getClassifier(),part.getType());
 }
}

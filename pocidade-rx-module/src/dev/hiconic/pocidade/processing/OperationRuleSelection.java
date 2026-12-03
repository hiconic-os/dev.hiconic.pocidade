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
import java.io.*;
import java.nio.charset.StandardCharsets;
import com.braintribe.codec.marshaller.yaml.YamlMarshaller;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.CompiledRepositoryView;
import dev.hiconic.pocidade.model.rule.*;

/** Family-local latest() evaluation with global, checkpointed view operands. No full selected set is retained. */
final class OperationRuleSelection {
 private final RuleExpression root;private final SelectionRuleService rules;private final OperationPlanStore store;
 private final String repository;private final Set<String> roles;private final RepositoryDeletionService.Control control;
 private final Map<RuleViews,Program> programs=new IdentityHashMap<>();
 private final Map<String,CompiledRepositoryView> cache=new LinkedHashMap<>(16,.75f,true){protected boolean removeEldestEntry(Map.Entry<String,CompiledRepositoryView> entry){return size()>8;}};
 private record Program(String prefix,int count){}
 OperationRuleSelection(String payload,SelectionRuleService rules,OperationPlanStore store,String repository,Set<String> roles,RepositoryDeletionService.Control control)throws Exception{this.root=payload==null?null:SelectionRuleService.decode(payload);this.rules=rules;this.store=store;this.repository=repository;this.roles=roles;this.control=control;if(root!=null)prepare(root);}
 private RuleEvaluator evaluator(Collection<RuleEvaluator.ArtifactKey> family,Map<RuleEvaluator.ArtifactKey,String> witnesses){return new RuleEvaluator(family,id->{throw new IllegalStateException("Frozen rule contains an unresolved reference");},candidates->Set.of()).withViewSelections(view->{var result=new HashSet<RuleEvaluator.ArtifactKey>();var program=programs.get(view);if(program==null)throw new IllegalStateException("View operand has not been prepared");for(int i=0;i<program.count;i++){try{control.check();String key=program.prefix+":"+i;CompiledRepositoryView compiled=cache.get(key);if(compiled==null){String yaml=store.load(key);if(yaml==null)throw new IllegalStateException("View selection checkpoint is missing");if(yaml.equals("empty"))continue;compiled=(CompiledRepositoryView)new YamlMarshaller().unmarshall(new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8)));cache.put(key,compiled);}result.addAll(SelectionRuleService.matchViewSelection(compiled,family,witnesses));}catch(InterruptedException e){Thread.currentThread().interrupt();throw new java.util.concurrent.CancellationException("Selection interrupted");}}return result;}).viewWitness(witnesses::get);}
 SelectionRuleService.EvaluatedSelection family(List<RepositoryPlanningEntry> rows){var ids=rows.stream().map(row->OperationPlanStore.id(row.getCoordinate())).toList();if(root==null)return new SelectionRuleService.EvaluatedSelection(new HashSet<>(ids),id->null);var e=evaluator(ids,new HashMap<>());return new SelectionRuleService.EvaluatedSelection(e.evaluate(root),id->e.explanation(root,id));}
 private void prepare(RuleExpression expression)throws Exception{
  if(expression instanceof RuleBoolean b){for(var child:b.getOperands())prepare(child);return;}
  if(!(expression instanceof RuleViews view))return;prepare(view.getCandidates());String prefix="view:"+SelectionRuleService.digest(RuleLanguage.format(view,id->id));
  String meta=store.load(prefix);var state=meta==null?new HashMap<String,Object>():json(meta);int count=((Number)state.getOrDefault("count",0)).intValue();
  if(Boolean.TRUE.equals(state.get("complete"))){programs.put(view,new Program(prefix,count));return;}
  String after=(String)state.get("cursor");var batch=new ArrayList<RuleEvaluator.ArtifactKey>();int[] part={count};
  store.families(null,rows->{control.check();var ids=rows.stream().map(row->OperationPlanStore.id(row.getCoordinate())).toList();var e=evaluator(ids,new HashMap<>());var candidates=e.evaluate(view.getCandidates()).stream().sorted(Comparator.comparing(RuleEvaluator.ArtifactKey::coordinate)).toList();for(var candidate:candidates){if(after!=null&&candidate.coordinate().compareTo(after)<=0)continue;batch.add(candidate);if(batch.size()==64){compile(view,prefix,part[0]++,batch);batch.clear();}}});
  if(!batch.isEmpty())compile(view,prefix,part[0]++,batch);state=new HashMap<>();state.put("count",part[0]);state.put("complete",true);store.save(prefix,GitHubInventoryJson.write(state));programs.put(view,new Program(prefix,part[0]));
 }
 @SuppressWarnings("unchecked") private static Map<String,Object> json(String text)throws IOException{return (Map<String,Object>)GitHubInventoryJson.read(text);}
 private void compile(RuleViews view,String prefix,int part,List<RuleEvaluator.ArtifactKey> batch)throws Exception{
  control.check();int examined=part*64;control.progress(RepositorySyncPhase.resolvingViewDependencies,examined,0,null);
  var result=rules.compileViewSelection(repository,roles,new LinkedHashSet<>(batch),Objects.requireNonNullElse(view.getQuality(),RuleViewQuality.any),p->{try{control.check();control.progress(RepositorySyncPhase.resolvingViewDependencies,examined,0,p.artifact());}catch(InterruptedException e){Thread.currentThread().interrupt();throw new java.util.concurrent.CancellationException("View preparation interrupted");}});
  String body="empty";if(result!=null){var bytes=new ByteArrayOutputStream();new YamlMarshaller().marshall(bytes,result);body=bytes.toString(StandardCharsets.UTF_8);}
  store.save(prefix+":"+part,body);store.save(prefix,GitHubInventoryJson.write(Map.of("count",part+1,"cursor",batch.get(batch.size()-1).coordinate(),"complete",false)));
  control.progress(RepositorySyncPhase.resolvingViewDependencies,examined+batch.size(),0,null);
 }
}

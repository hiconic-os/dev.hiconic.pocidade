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
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.rule.*;
/** Coordinate-only profile of the shared selection language. Unknown coordinates stay unknown. */
public final class ArtifactRuleCompiler {
 private ArtifactRuleCompiler(){}
 public static ArtifactFilter compile(RuleExpression expression){
  RuleLanguage.validate(expression);
  if(expression instanceof RuleComparison c){
   if(c.getField()==RuleField.classifier||c.getField()==RuleField.type)RuleLanguage.invalid("profile","Part fields are available in access conditions, not repository responsibility filters",1,1);
   var result=CoordinateArtifactFilter.T.create();
   if(c.getField()==RuleField.version){var expressionRange=RuleLanguage.range(c.getValue());String range=expressionRange.asString();if(c.getValue().endsWith("~")){String lower=c.getValue().substring(0,c.getValue().length()-1);var numbers=lower.split("\\.");int last=numbers.length-1;numbers[last]=String.valueOf(Math.addExact(Integer.parseInt(numbers[last]),1));range="["+lower+","+String.join(".",numbers)+")";}result.setVersionRange(range);}
   else {String regex=c.getOperator()==RuleComparisonOperator.is?Pattern.quote(c.getValue()):RuleEvaluator.glob(c.getValue(),c.getField()==RuleField.groupId).pattern();
    if(c.getField()==RuleField.groupId)result.setGroupIdPattern(regex);else result.setArtifactIdPattern(regex);}
   return result;
  }
  if(expression instanceof RuleBoolean b){var result=ArtifactFilterGroup.T.create();result.setOperator(FilterOperator.valueOf(b.getOperator().name()));result.setOperands(b.getOperands().stream().map(ArtifactRuleCompiler::compile).toList());return result;}
  RuleLanguage.invalid("artifact-filter","Artifact filters allow coordinate comparisons and boolean rules only; latest and requiredByViews need a selection universe",1,1);return null;
 }
 static ArtifactFilter decode(RuleArtifactFilter filter){
  String source=filter.getExpandedSource()==null?filter.getSource():filter.getExpandedSource();
  return compile(RuleLanguage.parse(source,name->{RuleLanguage.invalid("reference","Artifact filter references must be expanded by the server",1,1);return null;}));
 }
 static void prepare(ArtifactFilter filter,String repository,Set<String> roles,SelectionRuleService rules){
  if(filter instanceof RuleArtifactFilter rule){
   RuleExpression expression;
   if(rules==null)expression=RuleLanguage.parse(rule.getSource(),name->{RuleLanguage.invalid("reference","Named rules require the repository service",1,1);return null;});
   else expression=SelectionRuleService.decode(rules.capture(null,rule.getSource(),null,repository,roles).payload());
   compile(expression);rule.setExpandedSource(RuleLanguage.format(expression,id->id));
  }else if(filter instanceof ArtifactFilterGroup group)for(var child:group.getOperands())prepare(child,repository,roles,rules);
 }
}

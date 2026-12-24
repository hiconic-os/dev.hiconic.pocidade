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
import java.util.function.Function;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import com.braintribe.model.version.*;

import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.rule.*;
import dev.hiconic.pocidade.model.reason.InvalidSelectionRule;

/** Small selection language. Parsing binds names to stable rule identities. */
public final class RuleLanguage {
 private RuleLanguage() {}
 public static void invalid(String code,String text,int line,int column){var r=InvalidSelectionRule.T.create();r.setCode(code);r.setText(text);r.setLine(line);r.setColumn(column);throw new UnsatisfiedMaybeTunneling(r.asMaybe());}
 private record Token(String value,boolean string,int line,int column){}
 public static RuleExpression parse(String source,Function<String,String> references){return new Parser(source,references).parse();}
 private static final class Parser {
  private final String source;private final Function<String,String> references;private int position,line=1,column=1,depth,nodes;private Token token;
  Parser(String source,Function<String,String> references){this.source=Objects.requireNonNullElse(source,"");this.references=references;if(this.source.length()>65536)invalid("size","Expression exceeds 64 KiB",1,1);next();}
  void advance(){if(source.charAt(position++)=='\n'){line++;column=1;}else column++;}
  void next(){while(position<source.length()){char c=source.charAt(position);if(Character.isWhitespace(c)){advance();continue;}if(c=='/'&&position+1<source.length()&&source.charAt(position+1)=='/'){while(position<source.length()&&source.charAt(position)!='\n')advance();continue;}break;}int l=line,col=column;if(position==source.length()){token=new Token("",false,l,col);return;}char c=source.charAt(position);if(c=='"'){advance();var text=new StringBuilder();boolean closed=false;while(position<source.length()){c=source.charAt(position);advance();if(c=='"'){closed=true;break;}if(c=='\n'||c=='\r')invalid("string","A quoted value cannot contain a literal line break",l,col);if(c=='\\'){if(position>=source.length())break;c=source.charAt(position);advance();c=switch(c){case 'n'->'\n';case 'r'->'\r';case 't'->'\t';case '"'->'"';case '\\'->'\\';default->{invalid("escape","Supported escapes: quote, backslash, n, r, t",line,column-1);yield c;}};}text.append(c);}if(!closed)invalid("string","Unterminated quoted value",l,col);token=new Token(text.toString(),true,l,col);return;}if(c=='('||c==')'||c==','||c==':'){advance();token=new Token(String.valueOf(c),false,l,col);return;}if(c=='@'){advance();var name=new StringBuilder();if(position<source.length()&&source.charAt(position)=='"'){next();if(!token.string)error("Rule name expected");token=new Token("@"+token.value,false,l,col);return;}while(position<source.length()){c=source.charAt(position);if(Character.isLetterOrDigit(c)||c=='_'||c=='-'||c=='.'||c=='/') {name.append(c);advance();}else break;}if(name.isEmpty())invalid("reference","Rule name expected after @",l,col);token=new Token("@"+name,false,l,col);return;}if(Character.isLetter(c)||c=='_'){var text=new StringBuilder();while(position<source.length()){c=source.charAt(position);if(!Character.isLetterOrDigit(c)&&c!='_')break;text.append(c);advance();}token=new Token(text.toString(),false,l,col);return;}invalid("token","Unexpected character: "+c,l,col);}
  boolean eat(String value){if(!token.string&&token.value.equals(value)){next();return true;}return false;}
  void expect(String value){if(!eat(value))error("Expected '"+value+"'");}
  void error(String message){invalid("syntax",message,token.line,token.column);}
  RuleExpression parse(){var result=or();if(!token.value.isEmpty())error("Unexpected token '"+token.value+"'");validate(result);return result;}
  RuleExpression or(){var operands=new ArrayList<RuleExpression>();operands.add(and());while(eat("or"))operands.add(and());return group(RuleBooleanOperator.any,operands);}
  RuleExpression and(){var operands=new ArrayList<RuleExpression>();operands.add(unary());while(eat("and"))operands.add(unary());return group(RuleBooleanOperator.all,operands);}
  RuleExpression group(RuleBooleanOperator op,List<RuleExpression> operands){if(operands.size()==1&&op!=RuleBooleanOperator.not)return operands.get(0);var r=RuleBoolean.T.create();r.setOperator(op);r.setOperands(operands);return r;}
  RuleExpression unary(){if(++depth>32||++nodes>2048)error("Expression exceeds depth/node limits");try{if(eat("not"))return group(RuleBooleanOperator.not,List.of(unary()));if(eat("(")){var r=or();expect(")");return r;}if(!token.string&&token.value.startsWith("@")){String name=token.value.substring(1);String id=references.apply(name);if(id==null)invalid("reference","Unknown or ambiguous rule reference: @"+name,token.line,token.column);next();var r=RuleReference.T.create();r.setRuleId(id);return r;}String name=token.value;next();if(name.equals("latest")){expect("(");String pattern=string();expect(")");var r=RuleLatest.T.create();r.setPattern(pattern);return r;}if(name.equals("requiredByViews")){expect("(");var r=RuleViews.T.create();r.setCandidates(or());if(eat(",")){expect("quality");expect(":");String quality=string();try{r.setQuality(RuleViewQuality.valueOf(quality));}catch(Exception e){error("View quality must be any, release or development");}}expect(")");return r;}RuleField field;try{field=RuleField.valueOf(name);}catch(Exception e){error("Known fields: groupId, artifactId, version, classifier, type; functions: latest, requiredByViews");return null;}RuleComparisonOperator op;try{op=RuleComparisonOperator.valueOf(token.value);}catch(Exception e){error("Expected is, matches or in");return null;}next();String value=string();var r=RuleComparison.T.create();r.setField(field);r.setOperator(op);r.setValue(value);return r;}finally{depth--;}}
  String string(){if(!token.string)error("Quoted value expected");String value=token.value;next();return value;}
 }
 public static void validate(RuleExpression expression){validate(expression,Collections.newSetFromMap(new IdentityHashMap<>()),0,new int[]{0});}
 private static void validate(RuleExpression e,Set<RuleExpression> path,int depth,int[] nodes){if(e==null||depth>32||++nodes[0]>2048||!path.add(e))invalid("structure","Missing, cyclic or excessive expression",1,1);try{if(e instanceof RuleBoolean b){if(b.getOperator()==null||b.getOperands()==null||b.getOperands().isEmpty()||b.getOperands().stream().anyMatch(Objects::isNull)||(b.getOperator()==RuleBooleanOperator.not&&b.getOperands().size()!=1))invalid("operator","Boolean group requires valid operands",1,1);for(var child:b.getOperands())validate(child,path,depth+1,nodes);}else if(e instanceof RuleComparison c){if(c.getField()==null||c.getOperator()==null||c.getValue()==null||c.getValue().length()>512)invalid("comparison","Invalid coordinate comparison",1,1);if(c.getField()==RuleField.version){if(c.getOperator()==RuleComparisonOperator.matches)invalid("comparison","Use version in for version expressions",1,1);var version=range(c.getValue());if(c.getOperator()==RuleComparisonOperator.is&&!(version instanceof Version))invalid("comparison","version is requires an exact version",1,1);}else if(c.getOperator()==RuleComparisonOperator.in)invalid("comparison","Use is or matches for coordinate text",1,1);}else if(e instanceof RuleLatest l){LatestVersionPattern.parse(l.getPattern());}else if(e instanceof RuleReference r){if(r.getRuleId()==null||r.getRuleId().isBlank())invalid("reference","Missing rule identity",1,1);}else if(e instanceof RuleViews v)validate(v.getCandidates(),path,depth+1,nodes);else invalid("type","Unsupported expression type",1,1);}finally{path.remove(e);}}
 static VersionExpression range(String value){if(value==null||value.isBlank()) {invalid("version","Version expression required",1,1);return null;}try{if(value.endsWith("~")){String prefix=value.substring(0,value.length()-1);if(!prefix.matches("[0-9]+(?:\\.[0-9]+){0,2}"))throw new IllegalArgumentException();var numbers=prefix.split("\\.");var f=FuzzyVersion.T.create();f.setMajor(Integer.parseInt(numbers[0]));if(numbers.length>1)f.setMinor(Integer.parseInt(numbers[1]));if(numbers.length>2)f.setRevision(Integer.parseInt(numbers[2]));return f;}var parsed=VersionExpression.parse(value);if(parsed==null)throw new IllegalArgumentException();return parsed;}catch(Exception failure){invalid("version","Invalid version expression: "+value,1,1);return null;}}
 static String quote(String s){return "\""+s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r").replace("\t","\\t")+"\"";}
 public static String format(RuleExpression e,Function<String,String> references){if(e instanceof RuleComparison c)return c.getField().name()+" "+c.getOperator().name()+" "+quote(c.getValue());if(e instanceof RuleLatest l)return "latest("+quote(l.getPattern())+")";if(e instanceof RuleReference r)return "@"+references.apply(r.getRuleId());if(e instanceof RuleViews v)return "requiredByViews(\n"+indent(format(v.getCandidates(),references))+(v.getQuality()==null||v.getQuality()==RuleViewQuality.any?"":",\n  quality: "+quote(v.getQuality().name()))+"\n)";var b=(RuleBoolean)e;if(b.getOperator()==RuleBooleanOperator.not)return "not ("+format(b.getOperands().get(0),references)+")";String separator=b.getOperator()==RuleBooleanOperator.all?"\nand ":"\nor ";return "(\n"+indent(String.join(separator,b.getOperands().stream().map(c->format(c,references)).toList()))+"\n)";}
 private static String indent(String text){return "  "+text.replace("\n","\n  ");}
 static Set<String> references(RuleExpression e){var result=new HashSet<String>();if(e instanceof RuleReference r)result.add(r.getRuleId());else if(e instanceof RuleBoolean b)b.getOperands().forEach(c->result.addAll(references(c)));else if(e instanceof RuleViews v)result.addAll(references(v.getCandidates()));return result;}
}

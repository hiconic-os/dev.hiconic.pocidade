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
import fs from 'node:fs';
import path from 'node:path';
import ts from 'typescript';
import {Marked} from 'marked';
const read=file=>JSON.parse(fs.readFileSync(file,'utf8'));
const messages=read('src/locales/messages.json'),languages=Object.keys(read('src/locales/languages.json')),topics=read('src/help/manifest.json');
const fail=message=>{throw new Error(message)};
const placeholders=value=>[...value.matchAll(/\{\d+\}/g)].map(m=>m[0]).sort().join();
for(const [key,row]of Object.entries(messages)){
 if(row.length!==7||row.some(text=>typeof text!=='string'||!text.trim()))fail(`Incomplete translations: ${key}`);
 for(const text of row)if(placeholders(text)!==placeholders(key))fail(`Changed placeholders: ${key}`);
}
const required=new Set();
function scan(dir){for(const entry of fs.readdirSync(dir,{withFileTypes:true})){const file=path.join(dir,entry.name);if(entry.isDirectory())scan(file);else if(/\.tsx?$/.test(file)){
 const ast=ts.createSourceFile(file,fs.readFileSync(file,'utf8'),ts.ScriptTarget.Latest,true,file.endsWith('.tsx')?ts.ScriptKind.TSX:ts.ScriptKind.TS);
 function visit(node){
  if(ts.isCallExpression(node)&&node.expression.getText(ast)==='t'&&node.arguments[0]&&ts.isStringLiteral(node.arguments[0]))required.add(node.arguments[0].text.trim());
  if(ts.isJsxElement(node)&&node.openingElement.tagName.getText(ast)==='option'&&node.children.some(child=>ts.isJsxExpression(child)&&child.expression&&ts.isCallExpression(child.expression)&&child.expression.expression.getText(ast)==='t')&&!node.openingElement.attributes.properties.some(a=>ts.isJsxAttribute(a)&&a.name.text==='value'))fail(`${file}: translated option needs a canonical value`);
  if(ts.isJsxAttribute(node)&&node.initializer&&ts.isStringLiteral(node.initializer)&&(node.name.text==='data-help'||(node.name.text==='target'&&node.parent.parent.tagName?.getText(ast)==='HelpButton'))){
   const value=node.initializer.text,[id,section]=value.split('#'),topic=topics.find(t=>t.id===id);
   if(!topic||(section&&!topic.sections.some(([key])=>key===section)))fail(`${file}: invalid help context ${value}`);
  }
  ts.forEachChild(node,visit);
 }visit(ast);
}}}scan('src');
for(const topic of topics){required.add(topic.title);topic.sections.forEach(([,title])=>required.add(title));if(new Set(topic.sections.map(([id])=>id)).size!==topic.sections.length)fail(`Duplicate anchors: ${topic.id}`);for(const related of topic.related)if(!topics.some(t=>t.id===related))fail(`Unknown related topic: ${related}`);}
// These labels come from typed data rather than literal t() calls.
for(const key of ['Native','Proxy','Composite','View','native','proxy','composite','view','Terminals','Solutions','Clashes','Unresolved','Incomplete','Filtered','Parents','Imports','Dependencies','Dependers','Dependency','Scope','Type','allow','deny','browse','download','publish','delete','manage','queued','discovering','syncing','verifying','interrupted','paused','failed','cancelled','completed','running','dependency','depender','parent','import','parent depender','import depender'])required.add(key);
for(const key of required)if(!messages[key])fail(`Missing UI translations: ${key}`);
const order=['de','pt','ru','it','fr','sk','es'];const tr=(key,lang)=>lang==='en'?key:messages[key][order.indexOf(lang)];
for(const language of languages){
 const files=fs.readdirSync(`help/${language}`).filter(file=>file.endsWith('.md')).sort();if(files.join()!==topics.map(t=>t.id+'.md').sort().join())fail(`Unexpected help inventory: ${language}`);
 for(const topic of topics){
  const file=`help/${language}/${topic.id}.md`,text=fs.readFileSync(file,'utf8');
  if(!text.startsWith(`<!-- help: ${topic.id}; revision: ${topic.revision} -->\n# ${tr(topic.title,language)}\n`))fail(`Outdated revision or title: ${file}`);
  const headings=[...text.matchAll(/^## (.+) \{#([a-z0-9-]+)\}$/gm)];if(headings.map(m=>m[2]).join()!==topic.sections.map(([id])=>id).join())fail(`Different section structure: ${file}`);
  headings.forEach((m,i)=>{if(m[1]!==tr(topic.sections[i][1],language))fail(`Different section title: ${file}#${m[2]}`)});
  if(text.match(/[a-zA-Z\u0400-\u04ff]{2,}/g)?.length<40)fail(`Empty help topic: ${file}`);
  // Inspect actual Markdown tokens so links in prose, tables and lists are all checked.
  const parser=new Marked({walkTokens(token){if(token.type==='link'){
   const href=token.href,match=href.match(/^(?:\.\/)?([a-z0-9-]+)\.md(?:#([a-z0-9-]+))?$/);
   const target=match?topics.find(t=>t.id===match[1]):href.startsWith('#')?topic:undefined;const anchor=match?.[2]??(href.startsWith('#')?href.slice(1):undefined);
   if(!target&&!/^https?:\/\//.test(href))fail(`Invalid link ${href}: ${file}`);
   if(anchor&&!target.sections.some(([id])=>id===anchor))fail(`Invalid anchor ${href}: ${file}`);
  }}});parser.parse(text);
 }
}
console.log(`Validated ${required.size} UI messages in 8 languages and ${topics.length*languages.length} help pages.`);

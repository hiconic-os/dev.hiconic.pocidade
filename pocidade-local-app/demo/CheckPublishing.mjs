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
// Writes an isolated coordinate into the local demo-open repository. Uses the local Cortex fixture.
import assert from 'node:assert/strict';
import {createHash,randomUUID} from 'node:crypto';
const origin=(process.env.POCIDADE_URL || 'http://127.0.0.1:8097').replace(/\/$/,'');
const credentials='Basic '+Buffer.from('cortex:cortex').toString('base64');
const repository=process.env.POCIDADE_REPOSITORY || 'demo-open';
const artifact='publish-'+randomUUID(),base=`/maven/${encodeURIComponent(repository)}/dev/hiconic/publishing/${artifact}/`,path=`${base}1.0.0/${artifact}-1.0.0.pom`;
const body=`<?xml version="1.0" encoding="UTF-8"?>\n<project>\n  <modelVersion>4.0.0</modelVersion>\n  <groupId>dev.hiconic.publishing</groupId>\n  <artifactId>${artifact}</artifactId>\n  <version>1.0.0</version>\n</project>\n`;
const hashes=Object.fromEntries(['md5','sha1','sha256','sha512'].map(algorithm=>[algorithm,createHash(algorithm).update(body).digest('hex')]));
let checks=0;
const read=(path,options={})=>fetch(origin+path,{...options,headers:{Authorization:credentials,...options.headers}});
const put=(path,body,auth=true,headers={})=>fetch(origin+path,{method:'PUT',headers:{Accept:'application/json',...(auth?{Authorization:credentials}:{}),...headers},body});
let r=await put(path,body,false);assert.equal(r.status,403);assert.match((await r.json())._type,/Forbidden$/);checks++;
r=await put(path,body,true,{'X-Checksum-Sha256':hashes.sha256});assert.equal(r.status,201);for(const [algorithm,hash] of Object.entries(hashes))assert.equal(r.headers.get('x-checksum-'+algorithm),hash);checks++;
r=await put(path,body);assert.equal(r.status,200);checks++;
r=await put(path,'different');assert.equal(r.status,409);assert.match((await r.json())._type,/PublicationConflict$/);checks++;
r=await put(path+'.sha1',hashes.sha1);assert.equal(r.status,201);checks++;
r=await put(path+'.md5','0'.repeat(32));assert.equal(r.status,400);assert.match((await r.json())._type,/InvalidArgument$/);checks++;
r=await read(path);assert.equal(r.status,200);assert.equal(await r.text(),body);for(const [algorithm,hash] of Object.entries(hashes))assert.equal(r.headers.get('x-checksum-'+algorithm),hash);checks++;
r=await read(path,{method:'HEAD'});assert.equal(r.status,200);assert.equal(r.headers.get('x-checksum-sha256'),hashes.sha256);assert.equal((await r.arrayBuffer()).byteLength,0);checks++;
const metadata=`<metadata><groupId>dev.hiconic.publishing</groupId><artifactId>${artifact}</artifactId><versioning><versions><version>2.0.0</version></versions></versioning></metadata>`;
r=await put(base+'maven-metadata.xml',metadata);assert.equal(r.status,201);checks++;
r=await put(base+'maven-metadata.xml.sha1',createHash('sha1').update(metadata).digest('hex'));assert.equal(r.status,200);checks++;
r=await put(base+'maven-metadata.xml','<metadata>');assert.equal(r.status,400);assert.match((await r.json())._type,/InvalidArgument$/);checks++;
r=await read(base+'maven-metadata.xml?fetch=false');assert.equal(r.status,200);const merged=await r.text();assert.match(merged,/<version>1.0.0<\/version>/);assert.match(merged,/<version>2.0.0<\/version>/);checks++;
r=await read(base+'maven-metadata.xml.sha1?fetch=false');assert.equal(r.status,200);assert.equal((await r.text()).trim(),createHash('sha1').update(merged).digest('hex'));checks++;
r=await read(path,{method:'OPTIONS'});assert.equal(r.status,204);assert.equal(r.headers.get('allow'),'GET, HEAD, PUT, OPTIONS');checks++;
console.log(`Verified ${checks} live publishing assertions; artifact dev.hiconic.publishing:${artifact}#1.0.0.`);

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
// Run against the local demo after SeedDemo: node demo/CheckHttpHeaders.mjs [baseUrl]
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
const base=(process.argv[2] || 'http://127.0.0.1:8097').replace(/\/$/,'');
const credentials='Basic '+Buffer.from('cortex:cortex').toString('base64'); // Local fixture user only.
let checks=0;
const request=(path,authorization,headers={},method='GET')=>fetch(base+path,{method,headers:{Accept:'*/*',...(authorization?{Authorization:credentials}:{}),...headers}});
for(const [path,authorization,immutable] of [
 ['/maven/demo-open/dev/hiconic/public/public-library/1.0.0/public-library-1.0.0.pom',false,true],
 ['/maven/demo-releases/dev/hiconic/demo/hello-model/1.1.0/hello-model-1.1.0.pom',true,true],
 ['/maven/demo-releases/dev/hiconic/demo/hello-model/1.1.0/LICENSE.txt',true,true],
 ['/maven/demo-snapshots/dev/hiconic/demo/hello-model/1.2.0-SNAPSHOT/hello-model-1.2.0-20261116.120000-1.pom',true,false],
 ['/maven/demo-open/dev/hiconic/public/public-library/maven-metadata.xml',false,false],
 ['/maven/demo-snapshots/dev/hiconic/demo/hello-model/1.2.0-SNAPSHOT/maven-metadata.xml',true,false],
]) {
 const response=await request(path,authorization);assert.equal(response.status,200,path);
 const bytes=Buffer.from(await response.arrayBuffer());
 for(const [algorithm,length] of [['md5',32],['sha1',40],['sha256',64],['sha512',128]]) {
  const value=response.headers.get('X-Checksum-'+algorithm);
  if(value!==null){assert.match(value,new RegExp(`^[0-9a-f]{${length}}$`));assert.equal(value,createHash(algorithm).update(bytes).digest('hex'));checks++;}
 }
 assert.equal(response.headers.get('x-checksum-sha256'),createHash('sha256').update(bytes).digest('hex'));checks++;
 const etag=response.headers.get('etag'),modified=response.headers.get('last-modified'),cache=response.headers.get('cache-control');
 assert.equal(etag,'"sha256:'+createHash('sha256').update(bytes).digest('hex')+'"');if(path.endsWith('/maven-metadata.xml'))assert.equal(modified,null);else assert.ok(Number.isFinite(Date.parse(modified)));checks++;
 assert.match(cache,authorization || path.endsWith('/maven-metadata.xml')?/^private\b/:/^public\b/);
 assert.equal(cache.includes('immutable'),immutable);assert.ok(cache.includes(immutable?'max-age=31536000':'max-age=0, must-revalidate'));checks++;
 const head=await request(path,authorization,{},'HEAD');assert.equal(head.status,200);assert.equal(Number(head.headers.get('content-length')),bytes.length);assert.equal((await head.arrayBuffer()).byteLength,0);
 for(const header of ['etag','last-modified','cache-control','x-checksum-sha256','x-checksum-sha1'])assert.equal(head.headers.get(header),response.headers.get(header));checks++;
 for(const headers of [{'If-None-Match':etag},{'If-None-Match':'"different", W/'+etag},{'If-None-Match':'*'},...(modified?[{'If-Modified-Since':modified}]:[])]) {
  const conditional=await request(path,authorization,headers);assert.equal(conditional.status,304,path+JSON.stringify(headers));assert.equal((await conditional.arrayBuffer()).byteLength,0);assert.equal(conditional.headers.get('etag'),etag);assert.equal(conditional.headers.get('cache-control'),cache);checks++;
 }
 const conditionalHead=await request(path,authorization,{'If-None-Match':etag},'HEAD');assert.equal(conditionalHead.status,304);assert.equal((await conditionalHead.arrayBuffer()).byteLength,0);checks++;
 for(const headers of [{'If-None-Match':'"different"','If-Modified-Since':'Wed, 01 Jan 2031 00:00:00 GMT'},{'If-Modified-Since':'Thu, 01 Jan 1970 00:00:00 GMT'},{'If-Modified-Since':'not a date'}]) {
  const fresh=await request(path,authorization,headers);assert.equal(fresh.status,200);assert.deepEqual(Buffer.from(await fresh.arrayBuffer()),bytes);checks++;
 }
 if(authorization) {
  const denied=await request(path,false,{'If-None-Match':etag});assert.equal(denied.status,401);assert.match(denied.headers.get('cache-control'),/no-store/);assert.equal(denied.headers.get('etag'),null);assert.equal(denied.headers.get('x-checksum-sha256'),null);await denied.arrayBuffer();checks++;
 }
}
for(const path of ['/maven/demo-open/dev/','/maven/demo-open/missing-file']) {
 const response=await request(path,false,{Accept:'application/json'});assert.match(response.headers.get('cache-control'),/no-store/);assert.equal(response.headers.get('etag'),null);assert.equal(response.headers.get('x-checksum-sha256'),null);await response.arrayBuffer();checks++;
}
console.log(`Verified ${checks} checksum/cache assertions across public/private releases, literal files, snapshots and metadata.`);

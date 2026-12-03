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

import java.util.Arrays;
import com.braintribe.model.processing.query.fluent.JunctionBuilder;

/** Preserve ambiguous group/artifact boundaries without loading all artifacts in each ancestor group. */
final class MavenPathCandidates {
    static void constrain(JunctionBuilder<?> builder,String path,boolean named) {
        if(path.isEmpty())return;
        String[] segments=path.split("/");
        var alternatives=builder.disjunction();
        String dotted=path.replace('/','.').replace("*","\\*").replace("?","\\?");
        alternatives.property("groupId").like(dotted+".*");
        // At most artifact, version and one filename can follow a complete group path.
        for(int groupLength=Math.max(1,segments.length-3);groupLength<=segments.length;groupLength++) {
            int remaining=segments.length-groupLength;
            var branch=alternatives.conjunction();
            branch.property("groupId").eq(String.join(".",Arrays.copyOf(segments,groupLength)));
            if(!named) {
                if(remaining>=1)branch.property("artifactId").eq(segments[groupLength]);
                if(remaining>=2)branch.property("version").eq(segments[groupLength+1]);
            } else if(remaining==1) {
                var fileOrArtifact=branch.disjunction();
                fileOrArtifact.property("artifactId").eq(segments[groupLength]);
                fileOrArtifact.conjunction().property("artifactId").eq(null).property("fileName").eq(segments[groupLength]).close();
                fileOrArtifact.close();
            } else if(remaining>=2) {
                branch.property("artifactId").eq(segments[groupLength]);
                if(remaining==2) {
                    var fileOrVersion=branch.disjunction();fileOrVersion.property("version").eq(segments[groupLength+1]);
                    fileOrVersion.conjunction().property("version").eq(null).property("fileName").eq(segments[groupLength+1]).close();
                    fileOrVersion.close();
                } else branch.property("version").eq(segments[groupLength+1]).property("fileName").eq(segments[groupLength+2]);
            }
            branch.close();
        }
        alternatives.close();
    }
}

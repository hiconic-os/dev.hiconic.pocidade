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

import java.util.Locale;
import java.util.function.Predicate;

/** Repository names are flat identifiers. Only * and ? have special meaning. */
final class RepositoryNamePatterns {
    private RepositoryNamePatterns() {}
    static boolean wildcard(String value){return value!=null&&(value.indexOf('*')>=0||value.indexOf('?')>=0);}
    static Predicate<String> scope(String value){
        if(value==null||value.isBlank())return name->true;
        if(value.length()>200)throw new IllegalArgumentException("Repository filter exceeds 200 characters");
        if(!wildcard(value))return value::equals;
        var pattern=RuleEvaluator.glob(value.replaceAll("\\*+","*"),false);return name->pattern.matcher(name).matches();
    }
    static Predicate<String> search(String value){
        if(value==null||value.isBlank()||wildcard(value))return scope(value);
        if(value.length()>200)throw new IllegalArgumentException("Repository filter exceeds 200 characters");
        String needle=value.toLowerCase(Locale.ROOT);return name->name.toLowerCase(Locale.ROOT).contains(needle);
    }
}

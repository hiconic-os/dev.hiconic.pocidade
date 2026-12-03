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
import com.braintribe.model.version.*;
/** Concrete intervals or families of numeric fuzzy intervals; never lexical version ordering. */
final class LatestVersionPattern {
 private final VersionExpression range;private final String[] components;
 private LatestVersionPattern(VersionExpression range,String[] components){this.range=range;this.components=components;}
 static LatestVersionPattern parse(String expression){if(expression==null||expression.isBlank()||expression.length()>512){RuleLanguage.invalid("latest","latest requires a version expression or pattern",1,1);return null;}if(expression.equals("~"))return new LatestVersionPattern(null,null);if(!expression.contains("#"))return new LatestVersionPattern(RuleLanguage.range(expression),null);if(!expression.matches("(?:#|[0-9]+)(?:\\.(?:#|[0-9]+)){0,2}~")){RuleLanguage.invalid("latest","Placeholders currently support numeric patterns such as #~ and #.#~",1,1);return null;}var components=expression.substring(0,expression.length()-1).split("\\.");for(String component:components)if(!component.equals("#"))try{Integer.parseInt(component);}catch(NumberFormatException e){RuleLanguage.invalid("latest","Numeric version component exceeds its supported range",1,1);}return new LatestVersionPattern(null,components);}
 String bucket(Version version){if(components==null)return range==null||range.matches(version)?"all":null;int[] values={version.getMajor(),Objects.requireNonNullElse(version.getMinor(),0),Objects.requireNonNullElse(version.getRevision(),0)};var fuzzy=FuzzyVersion.T.create();for(int i=0;i<components.length;i++){int value=components[i].equals("#")?values[i]:Integer.parseInt(components[i]);fuzzy.writeNumericField(i,value);}return fuzzy.matches(version)?fuzzy.asShortNotation():null;}
}

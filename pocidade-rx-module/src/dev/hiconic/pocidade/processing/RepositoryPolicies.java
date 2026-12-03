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

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import com.braintribe.gm.model.reason.UnsatisfiedMaybeTunneling;
import dev.hiconic.pocidade.model.reason.InvalidRepositoryRule;
import dev.hiconic.pocidade.model.*;

/** Ordered full-match rules. No implicit deny precedence or selector specificity. */
public final class RepositoryPolicies {
    private RepositoryPolicies() {}
    public record Address(String groupId, String artifactId, String version, String classifier, String type) {}
    public record Decision(boolean allowed, String ruleName) {}

    public static Decision decide(List<RepositoryRule> global, List<RepositoryRule> local,
            Set<String> roles, RepositoryAction action, Address address) {
        Decision decision = new Decision(false, null);
        for (List<RepositoryRule> rules : List.of(global == null ? List.<RepositoryRule>of() : global,
                local == null ? List.<RepositoryRule>of() : local)) {
            for (RepositoryRule rule : rules) {
                if (rule.getRoles() == null || rule.getActions() == null || !rule.getActions().contains(action)
                        || (!rule.getEveryone() && rule.getRoles().stream().noneMatch(roles::contains)) || !matches(rule.getSelector(), address))
                    continue;
                decision = new Decision(rule.getEffect() == RuleEffect.allow, rule.getName());
            }
        }
        return decision;
    }

    private static void invalid(RepositoryRule rule, String field, String pattern, String text) {
        InvalidRepositoryRule reason = InvalidRepositoryRule.T.create();
        reason.setRuleName(rule == null ? null : rule.getName()); reason.setField(field); reason.setPattern(pattern); reason.setText(text);
        UnsatisfiedMaybeTunneling.tunnel(reason);
    }
    public static boolean matches(ContentSelector s, Address a) {
        return s == null || (matches(s.getGroupIdPattern(), a.groupId())
                && matches(s.getArtifactIdPattern(), a.artifactId()) && matches(s.getVersionPattern(), a.version())
                && matches(s.getClassifierPattern(), a.classifier()) && matches(s.getTypePattern(), a.type()));
    }
    private static boolean matches(String pattern, String value) {
        return pattern == null || value != null && Pattern.matches(pattern, value);
    }
    public static void validate(List<RepositoryRule> rules) {
        if (rules == null) return;
        for (RepositoryRule rule : rules) {
            if(rule==null)invalid(null,"rule",null,"A rule is required");
            if(rule.getEffect()==null)invalid(rule,"effect",null,"Rule effect is required");
            if(rule.getRoles()==null || (!rule.getEveryone() && rule.getRoles().isEmpty()) || rule.getRoles().stream().anyMatch(r->r==null || r.isBlank()))invalid(rule,"roles",null,"Rules require nonblank roles or an explicit everyone audience");
            if(rule.getActions()==null || rule.getActions().isEmpty() || rule.getActions().stream().anyMatch(java.util.Objects::isNull))invalid(rule,"actions",null,"At least one valid action is required");
            ContentSelector s = rule.getSelector();
            if (s != null) for (String pattern : new String[]{s.getGroupIdPattern(), s.getArtifactIdPattern(),
                    s.getVersionPattern(), s.getClassifierPattern(), s.getTypePattern()}) {
                if (pattern != null) {
                    if (pattern.length() > 512) invalid(rule, "selector", pattern, "Pattern exceeds 512 characters");
                    try { Pattern.compile(pattern); }
                    catch (PatternSyntaxException e) { invalid(rule, "selector", pattern, e.getDescription()); }
                }
            }
        }
    }
}

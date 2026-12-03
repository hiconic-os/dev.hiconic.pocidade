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
package dev.hiconic.pocidade.test;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.processing.RepositoryPolicies;
import dev.hiconic.pocidade.processing.RepositoryPolicies.Address;

public class RepositoryPoliciesTest {
    private RepositoryRule rule(RuleEffect effect, String group) {
        RepositoryRule r = RepositoryRule.T.create(); r.setEffect(effect); r.setName(effect.name());
        r.setRoles(Set.of("developer", "ci")); r.setActions(Set.of(RepositoryAction.download, RepositoryAction.browse));
        if (group != null) { ContentSelector s = ContentSelector.T.create(); s.setGroupIdPattern(group); r.setSelector(s); }
        return r;
    }
    @Test public void lastMatchingRuleWinsIncludingLocalAllow() {
        var deny = rule(RuleEffect.deny, null); var allow = rule(RuleEffect.allow, "dev\\.hiconic(?:\\..+)?");
        var address = new Address("dev.hiconic.tools", "compiler", "1.0", "", "jar");
        assertTrue(RepositoryPolicies.decide(List.of(deny), List.of(allow), Set.of("ci"), RepositoryAction.download, address).allowed());
        assertFalse(RepositoryPolicies.decide(List.of(allow), List.of(deny), Set.of("ci"), RepositoryAction.download, address).allowed());
        assertFalse(RepositoryPolicies.decide(List.of(allow), List.of(), Set.of("reader"), RepositoryAction.download, address).allowed());
    }
    @Test public void fullMatchesAndEmptyClassifierAreDistinctFromAny() {
        var r = rule(RuleEffect.allow, "dev\\.hiconic"); r.getSelector().setClassifierPattern("");
        assertTrue(RepositoryPolicies.matches(r.getSelector(), new Address("dev.hiconic", "x", "1", "", "jar")));
        assertFalse(RepositoryPolicies.matches(r.getSelector(), new Address("dev.hiconic.tools", "x", "1", "", "jar")));
        assertFalse(RepositoryPolicies.matches(r.getSelector(), new Address("dev.hiconic", "x", "1", "sources", "jar")));
        assertFalse(RepositoryPolicies.matches(r.getSelector(), new Address("dev.hiconic", "x", "1", null, null)));
    }
}

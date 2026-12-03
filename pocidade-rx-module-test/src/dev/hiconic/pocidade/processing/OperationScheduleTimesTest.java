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
import org.junit.Test;import static org.junit.Assert.*;import java.time.*;import java.util.*;import dev.hiconic.pocidade.model.*;
public class OperationScheduleTimesTest {
 private RepositoryOperationSchedule daily(String time){var s=RepositoryOperationSchedule.T.create();s.setFrequency(ScheduleFrequency.daily);s.setLocalTime(time);s.setTimeZone("Europe/Berlin");s.setSuccessRetentionDays(30);s.setFailureRetentionDays(90);s.setCancelledRetentionDays(30);return s;}
 @Test public void springGapMovesForward(){var s=daily("02:30");assertEquals(Instant.parse("2026-03-29T01:30:00Z"),OperationScheduleTimes.next(s,Date.from(Instant.parse("2026-03-28T23:00:00Z"))).toInstant());}
 @Test public void autumnOverlapRunsOncePerCalendarDay(){var s=daily("02:30");var first=OperationScheduleTimes.next(s,Date.from(Instant.parse("2026-10-24T23:00:00Z")));assertEquals(Instant.parse("2026-10-25T00:30:00Z"),first.toInstant());assertEquals(Instant.parse("2026-10-26T01:30:00Z"),OperationScheduleTimes.next(s,first).toInstant());}
 @Test public void weeklyUsesLocalWeekdayAndStrictlyFutureTime(){var s=daily("09:00");s.setFrequency(ScheduleFrequency.weekly);s.setWeekdays(Set.of(1,5));assertEquals(Instant.parse("2026-11-27T08:00:00Z"),OperationScheduleTimes.next(s,Date.from(Instant.parse("2026-11-23T08:00:00Z"))).toInstant());}
 @Test public void intervalHasElapsedTimeSemantics(){var s=daily("02:00");s.setFrequency(ScheduleFrequency.interval);s.setIntervalMinutes(60);assertEquals(Instant.parse("2026-03-29T01:30:00Z"),OperationScheduleTimes.next(s,Date.from(Instant.parse("2026-03-29T00:30:00Z"))).toInstant());}
 @Test public void missedIntervalsKeepTheirCadence(){var s=daily("02:00");s.setFrequency(ScheduleFrequency.interval);s.setIntervalMinutes(60);assertEquals(Instant.parse("2026-11-23T14:00:00Z"),OperationScheduleTimes.afterOccurrence(s,Date.from(Instant.parse("2026-11-23T10:00:00Z")),Date.from(Instant.parse("2026-11-23T13:24:00Z"))).toInstant());}
 @Test public void invalidSettingsFailBeforePersistence(){var s=daily("02:00");s.setTimeZone("not/a-zone");assertThrows(IllegalArgumentException.class,()->OperationScheduleTimes.validate(s));s.setTimeZone("UTC");s.setSuccessRetentionDays(0);assertThrows(IllegalArgumentException.class,()->OperationScheduleTimes.validate(s));s.setSuccessRetentionDays(30);s.setFrequency(ScheduleFrequency.weekly);assertThrows(IllegalArgumentException.class,()->OperationScheduleTimes.validate(s));}
}

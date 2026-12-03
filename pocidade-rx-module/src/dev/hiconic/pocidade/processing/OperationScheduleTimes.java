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
import java.time.*;
import java.util.*;
import dev.hiconic.pocidade.model.*;
/** Calendar times resolve gaps forward and choose one occurrence on overlap days. */
final class OperationScheduleTimes {
 static void validate(RepositoryOperationSchedule s){
  if(s.getFrequency()==null)throw new IllegalArgumentException("Choose a schedule frequency");
  if(s.getTimeZone()==null||s.getTimeZone().isBlank())throw new IllegalArgumentException("Time zone is required");
  try{ZoneId.of(s.getTimeZone());}catch(DateTimeException error){throw new IllegalArgumentException("Invalid time zone: "+s.getTimeZone(),error);}
  if(s.getFrequency()==ScheduleFrequency.interval){if(s.getIntervalMinutes()==null||s.getIntervalMinutes()<1||s.getIntervalMinutes()>525600)throw new IllegalArgumentException("Interval must be 1..525600 minutes");}
  else{if(s.getLocalTime()==null)throw new IllegalArgumentException("Local time is required");try{LocalTime.parse(s.getLocalTime());}catch(DateTimeException error){throw new IllegalArgumentException("Invalid local time",error);}if(s.getFrequency()==ScheduleFrequency.weekly&&(s.getWeekdays()==null||s.getWeekdays().isEmpty()||s.getWeekdays().stream().anyMatch(v->v==null||v<1||v>7)))throw new IllegalArgumentException("Choose weekdays from Monday (1) to Sunday (7)");}
  for(int days:new int[]{s.getSuccessRetentionDays(),s.getFailureRetentionDays(),s.getCancelledRetentionDays()})if(days<1||days>36500)throw new IllegalArgumentException("History retention must be 1..36500 days");
 }
 static Date afterOccurrence(RepositoryOperationSchedule s,Date due,Date now){if(s.getFrequency()!=ScheduleFrequency.interval)return next(s,now);validate(s);long step=s.getIntervalMinutes()*60000L;long jumps=Math.max(1,Math.floorDiv(now.getTime()-due.getTime(),step)+1);return new Date(due.getTime()+jumps*step);}
 static Date next(RepositoryOperationSchedule s,Date after){validate(s);var instant=after.toInstant();if(s.getFrequency()==ScheduleFrequency.interval)return Date.from(instant.plusSeconds(s.getIntervalMinutes()*60L));var zone=ZoneId.of(s.getTimeZone());var date=instant.atZone(zone).toLocalDate();var time=LocalTime.parse(s.getLocalTime());for(int i=0;i<9;i++){var day=date.plusDays(i);if(s.getFrequency()==ScheduleFrequency.weekly&&!s.getWeekdays().contains(day.getDayOfWeek().getValue()))continue;var candidate=day.atTime(time).atZone(zone).toInstant();if(candidate.isAfter(instant))return Date.from(candidate);}throw new IllegalArgumentException("No next schedule occurrence");}
}

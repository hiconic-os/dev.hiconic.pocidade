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
import com.braintribe.gm.model.reason.*;
import com.braintribe.gm.model.reason.essential.InternalError;
import com.braintribe.gm.model.reason.essential.InvalidArgument;
/** Adds exception context without flattening an existing modeled cause graph. */
final class FailureReasons {
 static Reason from(Throwable error){return from(error,Collections.newSetFromMap(new IdentityHashMap<>()));}
 private static Reason from(Throwable error,Set<Throwable> seen){
  if(!seen.add(error)){var cycle=InternalError.T.create();cycle.setText("Repeated exception cause: "+error.getClass().getSimpleName());return cycle;}
  if(error instanceof UnsatisfiedMaybeTunneling tunneled)return tunneled.getMaybe().whyUnsatisfied();
  if(error instanceof ReasonException reason)return reason.getReason();
  Reason reason=error instanceof IllegalArgumentException?InvalidArgument.T.create():InternalError.T.create();reason.setText(error.getClass().getSimpleName()+": "+Objects.toString(error.getMessage(),"Unexpected internal failure"));
  if(error.getCause()!=null)reason.getReasons().add(from(error.getCause(),seen));for(Throwable suppressed:error.getSuppressed())reason.getReasons().add(from(suppressed,seen));return reason;
 }
}

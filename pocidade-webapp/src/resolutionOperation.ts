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
import type {ResolutionReason,ResolveResult} from './resolution';
export interface ResolutionPhase {name:string;startedAt:bigint;finishedAt:bigint;completed:bigint;activity:string;}
export interface ResolutionOperation {token:string;state:string;revision:bigint;unchanged:boolean;startedAt:bigint;expiresAt:bigint;request?:any;phases:ResolutionPhase[];failure?:ResolutionReason;}
export const finishedResolution=(state:string)=>['completed','cancelled','failed'].includes(state);

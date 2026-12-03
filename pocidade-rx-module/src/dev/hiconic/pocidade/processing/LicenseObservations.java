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
import com.braintribe.model.artifact.compiled.CompiledArtifact;
import dev.hiconic.pocidade.model.ImportLicenseExpectation;
import dev.hiconic.pocidade.model.api.*;
/** Conservative declaration-based catalog. No remote URL fetch, legal approval or guessed AND/OR. */
public final class LicenseObservations {
 private record Known(String id,LicenseCategory category){}
 private static final Map<String,Known> aliases=new HashMap<>();
 static{
  add("Apache-2.0",LicenseCategory.permissive,"Apache License, Version 2.0","The Apache Software License, Version 2.0","Apache License 2.0","Apache 2.0","apache.org/licenses/license-2.0","apache.org/licenses/license-2.0.txt");
  add("MIT",LicenseCategory.permissive,"MIT License","The MIT License","opensource.org/licenses/mit");
  add("BSD-2-Clause",LicenseCategory.permissive,"BSD 2-Clause License","opensource.org/licenses/bsd-2-clause");
  add("BSD-3-Clause",LicenseCategory.permissive,"BSD 3-Clause License","The BSD 3-Clause License","opensource.org/licenses/bsd-3-clause");
  add("ISC",LicenseCategory.permissive,"ISC License");add("0BSD",LicenseCategory.permissive,"Zero-Clause BSD");add("Zlib",LicenseCategory.permissive,"zlib License");add("CC0-1.0",LicenseCategory.permissive,"CC0 1.0 Universal");add("Unlicense",LicenseCategory.permissive,"The Unlicense");
  for(String id:List.of("MPL-2.0","MPL-1.1","EPL-1.0","EPL-2.0","CDDL-1.0","CDDL-1.1","GPL-2.0-only","GPL-2.0-or-later","GPL-3.0-only","GPL-3.0-or-later","LGPL-2.1-only","LGPL-2.1-or-later","LGPL-3.0-only","LGPL-3.0-or-later","AGPL-3.0-only","AGPL-3.0-or-later"))add(id,LicenseCategory.copyleft);
  add("MPL-2.0",LicenseCategory.copyleft,"Mozilla Public License Version 2.0","Mozilla Public License 2.0","mozilla.org/mpl/2.0");
  add("EPL-2.0",LicenseCategory.copyleft,"Eclipse Public License 2.0","eclipse.org/legal/epl-2.0");
  add("EPL-1.0",LicenseCategory.copyleft,"Eclipse Public License 1.0","eclipse.org/legal/epl-v10.html");
 }
 private LicenseObservations(){}
 private static String norm(String value){return Objects.toString(value,"").trim().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ").replaceFirst("^https?://","").replaceFirst("^www\\.","").replaceAll("/+$","");}
 private static void add(String id,LicenseCategory category,String...names){var known=new Known(id,category);aliases.put(norm(id),known);aliases.put("spdx.org/licenses/"+id.toLowerCase(Locale.ROOT)+".html",known);for(String name:names)aliases.put(norm(name),known);}
 public static LicenseObservation classify(String name,String url,String declaredBy){
  var result=LicenseObservation.T.create();result.setName(name);result.setUrl(url);result.setDeclaredBy(declaredBy);var fromName=aliases.get(norm(name));var fromUrl=aliases.get(norm(url));Known known=fromName!=null?fromName:fromUrl;boolean conflict=fromName!=null&&fromUrl!=null&&!fromName.id().equals(fromUrl.id());
  LicenseCategory category=known==null||conflict?LicenseCategory.unknown:known.category();
  String combined=norm(name)+" "+norm(url);
  if(known==null){if(combined.matches(".*(?:non-commercial|noncommercial|by-nc).*"))category=LicenseCategory.restricted;else if(norm(name).equals("proprietary")||norm(name).equals("commercial license"))category=LicenseCategory.proprietary;
   else if(combined.matches(".*(?:gnu\\.org/licenses/(?:old-licenses/)?(?:lesser|lgpl|gpl|agpl)[-/.]|gnu (?:lesser |affero )?general public license).*"))category=LicenseCategory.copyleft;}
  if(norm(name).isEmpty()&&norm(url).isEmpty())category=LicenseCategory.missing;
  if(known!=null&&!conflict)result.setIdentifier(known.id());result.setCategory(category);result.setKey(result.getIdentifier()!=null?"spdx:"+result.getIdentifier():category==LicenseCategory.missing?"missing":"declared:"+norm(name)+"|"+norm(url));return result;
 }
 public static List<LicenseObservation> of(CompiledArtifact artifact){
  var seen=new HashSet<String>();while(artifact!=null&&seen.add(artifact.asString())){
   var result=new LinkedHashMap<String,LicenseObservation>();
   if(artifact.getOrigin()!=null)for(var license:artifact.getOrigin().getLicenses())if(license.getName()!=null&&!license.getName().isBlank()||license.getUrl()!=null&&!license.getUrl().isBlank()){var observation=classify(license.getName(),license.getUrl(),artifact.asString());result.putIfAbsent(observation.getKey(),observation);}
   if(!result.isEmpty())return new ArrayList<>(result.values());artifact=artifact.getParentSolution()==null?null:artifact.getParentSolution().getSolution();
  }return List.of(classify(null,null,null));
 }
 public static List<LicenseObservation> fromJson(String json){try{if(json!=null&&GitHubInventoryJson.read(json) instanceof List<?> values){var result=new ArrayList<LicenseObservation>();for(var value:values)if(value instanceof Map<?,?> map)result.add(classify((String)map.get("name"),(String)map.get("url"),(String)map.get("declaredBy")));if(!result.isEmpty())return result;}}catch(java.io.IOException invalid){throw new java.io.UncheckedIOException("Invalid saved license observations",invalid);}return List.of(classify(null,null,null));}
 public static boolean warning(List<LicenseObservation> observations,ImportLicenseExpectation expectation){return observations.stream().anyMatch(l->switch(expectation==null?ImportLicenseExpectation.any:expectation){case any->l.getCategory()==LicenseCategory.missing||l.getCategory()==LicenseCategory.unknown;case openSource->l.getCategory()!=LicenseCategory.permissive&&l.getCategory()!=LicenseCategory.copyleft;case permissive->l.getCategory()!=LicenseCategory.permissive;});}
 public static List<ArtifactInspection> inspect(com.braintribe.model.artifact.analysis.AnalysisArtifactResolution graph){var result=new ArrayList<ArtifactInspection>();for(var artifact:graph.getSolutions()){var value=ArtifactInspection.T.create();var coordinate=ArtifactCoordinates.T.create();coordinate.setGroupId(artifact.getGroupId());coordinate.setArtifactId(artifact.getArtifactId());coordinate.setVersion(artifact.getVersion());value.setArtifact(coordinate);value.setLicenses(of(artifact.getOrigin()));result.add(value);}return result;}
}

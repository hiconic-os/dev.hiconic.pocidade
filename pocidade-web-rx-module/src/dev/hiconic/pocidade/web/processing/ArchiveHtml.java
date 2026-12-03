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
package dev.hiconic.pocidade.web.processing;
import java.util.*;
import dev.hiconic.pocidade.model.api.*;
/** Introspection UI only. All archive access and path selection come from the modeled API. */
final class ArchiveHtml {
 private static String e(String value){return MavenRepositoryServlet.escape(Objects.toString(value,""));}
 private static void button(StringBuilder out,String path,String label,boolean download){out.append("<button type=\"button\" ").append(download?"data-entry-download":"data-archive-path").append("=\"").append(e(path)).append("\">").append(e(label)).append("</button>");}
 static String render(String repository,String filePath,ArchivePathInventory inventory,int offset,int limit) {
  String name=filePath.substring(filePath.lastIndexOf('/')+1),path=inventory.getArchivePath();
  var out=new StringBuilder("<!doctype html><html lang=\"en\"><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\"><title>").append(e(name)).append(" · archive</title><style>")
   .append("body{font:15px system-ui,sans-serif;color:#263c33;background:white;max-width:1280px;margin:24px auto;padding:0 24px}header{border-bottom:1px solid #e2e9e4;padding-bottom:14px;display:flex;gap:20px;align-items:center;flex-wrap:wrap}h1{font-size:22px;margin:0}small,.muted{color:#738078}button{font:inherit;background:none;border:0;padding:0;color:#246748;cursor:pointer}button:hover,button:focus-visible{text-decoration:underline;text-underline-offset:3px}nav{margin:18px 0}nav span{color:#b8beba;margin:0 8px}table{border-collapse:collapse;width:max-content;max-width:100%}th,td{text-align:left;vertical-align:baseline;padding:7px 18px 7px 0;border-bottom:1px solid #e2e9e4}th{font-size:12px;color:#738078}.name,pre{font-family:ui-monospace,monospace}svg{width:17px;height:17px;vertical-align:middle;margin-right:8px;color:#397354}pre{white-space:pre-wrap;overflow-wrap:anywhere;border:1px solid #e2e9e4;border-radius:7px;padding:16px;max-height:65vh;overflow:auto;font-size:13px;line-height:1.5}footer{margin-top:24px}.actions{display:flex;gap:18px}</style><header><h1>")
   .append(e(name)).append("</h1><small>").append(e(repository)).append(" · Archive inspection</small><div class=\"actions\"><button type=\"button\" data-repository>Repository</button><button type=\"button\" data-original-download>Download archive</button></div></header><nav aria-label=\"Archive path\">");
  button(out,"","archive root",false);String accumulated="";String[] segments=Objects.toString(path,"").split("/");
  for(int i=0;i<segments.length;i++){if(segments[i].isEmpty())continue;boolean directory=inventory.getDirectory() || i<segments.length-1;accumulated+=segments[i]+(directory?"/":"");out.append("<span>/</span>");button(out,accumulated,segments[i],false);}
  out.append("</nav>");
  if(inventory.getDirectory()) {
   out.append("<table><thead><tr><th>Name</th><th>Size</th><th>Modified</th><th>Actions</th></tr></thead><tbody>");
   for(var entry:inventory.getEntries()) {
    String relative=entry.getName().substring(path.length());var icon=entry.getDirectory()?InventoryFolder.T.create():InventoryPart.T.create();icon.setName(relative);
    if(icon instanceof InventoryPart part){int dot=relative.lastIndexOf('.');part.setType(dot>=0?relative.substring(dot+1).toLowerCase(Locale.ROOT):"");part.setClassifier("");}
    out.append("<tr><td class=\"name\">").append(InventoryIcons.icon(icon));button(out,entry.getName(),relative,false);out.append("</td><td>").append(entry.getSize()<0?"—":entry.getSize()+" B").append("</td><td>");
    if(entry.getModifiedAt()!=null)out.append("<time data-instant=\"").append(entry.getModifiedAt().toInstant()).append("\">").append(e(entry.getModifiedAt().toInstant().toString())).append("</time>");else out.append("—");
    out.append("</td><td>");if(!entry.getDirectory())button(out,entry.getName(),"Download",true);out.append("</td></tr>");
   }
   out.append("</tbody></table><p class=\"actions\">");if(offset>0)out.append("<button type=\"button\" data-page=\"").append(Math.max(0,offset-limit)).append("\">Previous</button>");if(inventory.getHasMore())out.append("<button type=\"button\" data-page=\"").append(offset+inventory.getEntries().size()).append("\">Next</button>");out.append("</p>");
  }else {
   var entry=inventory.getEntry();out.append("<div class=\"actions\"><strong class=\"name\">").append(e(entry.getName())).append("</strong><small>").append(entry.getSize()).append(" B</small>");button(out,entry.getName(),"Download entry",true);out.append("</div>");
   if(inventory.getPreview()!=null){var preview=inventory.getPreview();out.append("<pre><code>").append(e(preview.getText())).append("</code></pre>");if(preview.getTruncated())out.append("<p class=\"muted\">Preview truncated; download the entry for its full contents.</p>");}
   else out.append("<p class=\"muted\">No text preview is available. Download the entry to inspect it.</p>");
  }
  if(inventory.getTruncated())out.append("<p class=\"muted\">Archive inventory is limited by the configured inspection bounds.</p>");
  if(inventory.getIgnoredEntries()>0)out.append("<p class=\"muted\">").append(inventory.getIgnoredEntries()).append(" unsafe entry paths omitted.</p>");
  out.append("<footer><small>Pocidade · Read-only archive inspection</small></footer><script>document.addEventListener('click',event=>{const b=event.target.closest('button');if(!b)return;const u=new URL(location.href);u.searchParams.delete('pageOffset');")
   .append("if(b.hasAttribute('data-archive-path')){u.searchParams.set('action','archive');u.searchParams.set('archivePath',b.dataset.archivePath);}")
   .append("else if(b.hasAttribute('data-entry-download')){u.searchParams.set('action','archiveDownload');u.searchParams.set('archivePath',b.dataset.entryDownload);}")
   .append("else if(b.hasAttribute('data-original-download')){u.searchParams.delete('action');u.searchParams.delete('archivePath');}")
   .append("else if(b.hasAttribute('data-repository')){u.pathname=u.pathname.substring(0,u.pathname.lastIndexOf('/')+1);u.searchParams.delete('action');u.searchParams.delete('archivePath');}")
   .append("else if(b.hasAttribute('data-page'))u.searchParams.set('pageOffset',b.dataset.page);else return;location.assign(u);});")
   .append("const zone=new URL(location.href).searchParams.get('timeZone')||Intl.DateTimeFormat().resolvedOptions().timeZone;const dates=new Intl.DateTimeFormat(navigator.language,{dateStyle:'medium',timeStyle:'medium',timeZone:zone});for(const time of document.querySelectorAll('time'))time.textContent=dates.format(new Date(time.dataset.instant));</script></html>");return out.toString();
 }
}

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

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.*;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.*;
import com.braintribe.model.version.Version;

/** Read/modify/write only the Maven version list. Unknown metadata extensions survive. */
final class UpstreamMetadata {
    static Document parse(byte[] bytes) throws Exception {
        var factory=DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities",false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
        factory.setXIncludeAware(false);factory.setExpandEntityReferences(false);
        var builder=factory.newDocumentBuilder();builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler());
        var document=builder.parse(new ByteArrayInputStream(bytes));
        if(!"metadata".equals(document.getDocumentElement().getNodeName()))throw new IllegalArgumentException("Expected Maven metadata");
        return document;
    }
    static List<String> versions(byte[] bytes) throws Exception {
        var root=parse(bytes).getDocumentElement();var versioning=child(root,"versioning");var versions=child(versioning,"versions");
        var result=new ArrayList<String>();if(versions!=null)for(Node n=versions.getFirstChild();n!=null;n=n.getNextSibling())if(n instanceof Element e&&e.getTagName().equals("version"))result.add(e.getTextContent().trim());
        return result;
    }
    static byte[] remove(byte[] bytes,Set<String> deleted) throws Exception {
        var document=parse(bytes);var versioning=child(document.getDocumentElement(),"versioning");
        if(versioning==null)throw new IllegalArgumentException("Maven metadata has no versioning section");
        var list=child(versioning,"versions");if(list==null)throw new IllegalArgumentException("Maven metadata has no version list");
        var remaining=new TreeSet<String>((a,b)->{int order=Version.parse(a).compareTo(Version.parse(b));return order==0?a.compareTo(b):order;});
        for(Node n=list.getFirstChild();n!=null;){Node next=n.getNextSibling();if(n instanceof Element e&&e.getTagName().equals("version")){String value=e.getTextContent().trim();if(deleted.contains(value))list.removeChild(e);else remaining.add(value);}n=next;}
        set(versioning,"latest",remaining.isEmpty()?null:remaining.last());
        set(versioning,"release",remaining.stream().filter(v->!v.toUpperCase(Locale.ROOT).endsWith("-SNAPSHOT")).reduce((a,b)->b).orElse(null));
        set(versioning,"lastUpdated",DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(ZoneOffset.UTC).format(Instant.now()));
        return bytes(document);
    }
    static byte[] add(byte[] bytes,String group,String artifact,String version) throws Exception {
        Document document;if(bytes==null){document=DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();var root=document.createElement("metadata");document.appendChild(root);set(root,"groupId",group);set(root,"artifactId",artifact);var v=document.createElement("versioning");root.appendChild(v);v.appendChild(document.createElement("versions"));}else document=parse(bytes);
        var versioning=child(document.getDocumentElement(),"versioning");if(versioning==null)throw new IllegalArgumentException("Index metadata has no versioning section");var list=child(versioning,"versions");if(list==null)throw new IllegalArgumentException("Index metadata has no version list");
        if(!versions(bytes(document)).contains(version)){var entry=document.createElement("version");entry.setTextContent(version);list.appendChild(entry);}set(versioning,"latest",version);set(versioning,"release",version);set(versioning,"lastUpdated",DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(ZoneOffset.UTC).format(Instant.now()));return bytes(document);
    }
    private static Element child(Element parent,String name){if(parent==null)return null;for(Node n=parent.getFirstChild();n!=null;n=n.getNextSibling())if(n instanceof Element e&&e.getTagName().equals(name))return e;return null;}
    private static void set(Element parent,String name,String value){var element=child(parent,name);if(value==null){if(element!=null)parent.removeChild(element);return;}if(element==null){element=parent.getOwnerDocument().createElement(name);parent.appendChild(element);}element.setTextContent(value);}
    private static byte[] bytes(Document document) throws Exception {var factory=TransformerFactory.newInstance();factory.setFeature(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING,true);var transform=factory.newTransformer();transform.setOutputProperty(OutputKeys.ENCODING,"UTF-8");transform.setOutputProperty(OutputKeys.INDENT,"yes");var out=new ByteArrayOutputStream();transform.transform(new DOMSource(document),new StreamResult(out));return out.toByteArray();}
}

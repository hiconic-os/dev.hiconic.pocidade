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

import java.net.URI;
import dev.hiconic.pocidade.model.*;

/** Protocol dispatch is explicit. Inference is confined to legacy input migration. */
final class RepositoryUpstreams {
 private RepositoryUpstreams(){}
 static RepositoryUpstreamAccess access(UpstreamNature proxy){
  return proxy.getUpstreamAccess()!=null?proxy.getUpstreamAccess():legacy(proxy);
 }
 static RepositoryUpstreamAccess legacy(UpstreamNature proxy){
  var location=GitHubSyncInventory.location(proxy.getUpstreamUrl());
  if(location!=null){var access=GitHubUpstreamAccess.T.create();access.setOwner(location.owner());access.setRepository(location.repository());return access;}
  if(proxy.getChangeSource() instanceof PocidadeApiChangeSource api){var access=PocidadeUpstreamAccess.T.create();access.setEndpointUrl(api.getEndpointUrl());String name=api.getRepositoryName();if(name==null){String path=URI.create(proxy.getUpstreamUrl()).getPath().replaceAll("/+$","");name=path.substring(path.lastIndexOf('/')+1);}access.setRepositoryName(name);return access;}
  return MavenUpstreamAccess.T.create();
 }
 static void validate(UpstreamNature proxy){
  var access=access(proxy);
  require(!(proxy.getChangeSource() instanceof PocidadeApiChangeSource)||access instanceof PocidadeUpstreamAccess,"Pocidade change source requires Pocidade upstream access");
  if(access instanceof GitHubUpstreamAccess github){
   var location=GitHubSyncInventory.location(proxy.getUpstreamUrl());
   require(location!=null,"GitHub access requires a GitHub Packages Maven endpoint");
   require(location.owner().equalsIgnoreCase(github.getOwner())&&location.repository().equalsIgnoreCase(github.getRepository()),"GitHub API owner/repository must match the Maven endpoint");
  }else if(access instanceof PocidadeUpstreamAccess api){
   require(api.getEndpointUrl()!=null,"Pocidade API endpoint required");var uri=URI.create(api.getEndpointUrl());
   require(("http".equals(uri.getScheme())||"https".equals(uri.getScheme()))&&uri.getHost()!=null&&uri.getRawUserInfo()==null&&uri.getRawQuery()==null&&uri.getRawFragment()==null,"Pocidade API endpoint must be an HTTP(S) URL without credentials, query or fragment");
   require(api.getRepositoryName()!=null&&api.getRepositoryName().matches("[A-Za-z0-9][A-Za-z0-9._-]{0,99}"),"Pocidade upstream repository name required");
   if(proxy.getChangeSource() instanceof PocidadeApiChangeSource feed)require(api.getEndpointUrl().equals(feed.getEndpointUrl())&&(feed.getRepositoryName()==null||api.getRepositoryName().equals(feed.getRepositoryName())),"Pocidade change source must address the configured upstream API repository");
  }else require(access.entityType().equals(MavenUpstreamAccess.T),"Unsupported upstream access type");
 }
 private static void require(boolean value,String message){if(!value)throw new IllegalArgumentException(message);}
}

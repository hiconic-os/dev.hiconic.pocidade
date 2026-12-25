// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.processing;

import java.util.*;
import com.braintribe.logging.Logger;
import com.braintribe.model.processing.service.api.ServiceRequestContext;
import com.braintribe.model.processing.service.common.context.UserSessionAspect;
import dev.hiconic.pocidade.model.api.*;
import dev.hiconic.pocidade.model.RepositoryAction;

/** Audit failed requests, not ordinary nonmatches while filtering an inventory. */
final class AccessPolicyAudit {
 private static final Logger log=Logger.getLogger(AccessPolicyAudit.class);
 private AccessPolicyAudit(){}
 static void configurationChanged(ServiceRequestContext context,PocidadeRequest request,ArtifactBrowser browser){
  if(!(request instanceof CreateRepository||request instanceof UpdateRepository||request instanceof DeleteRepository||request instanceof UpdateProxyAuthentication||request instanceof SaveAccessPolicy||request instanceof DeleteAccessPolicy))return;
  var user=context==null?null:context.findOrNull(UserSessionAspect.class);var roles=user==null?Set.<String>of():user.getEffectiveRoles();
  String actor=user==null||user.getUser()==null?"internal":user.getUser().getName();
  Object target=value(request,"name");Object repository=value(request,"repository");if(repository instanceof dev.hiconic.pocidade.model.Repository repo)target=repo.getName();
  if(request instanceof SaveAccessPolicy save)target=save.getPolicy()==null?null:save.getPolicy().getPolicyId();if(request instanceof DeleteAccessPolicy delete)target=delete.getPolicyId();
  log.info("Repository configuration changed; actor="+safe(actor)+" request="+request.entityType().getShortName()+" target="+safe(target)+" configurationAdministrator="+(browser!=null&&browser.configurationAdministrator(roles)));
 }
 static void denied(ServiceRequestContext context,PocidadeRequest request,ArtifactBrowser browser){
  var user=context==null?null:context.findOrNull(UserSessionAspect.class);
  String actor=user==null||user.getUser()==null?"anonymous":user.getUser().getName();
  var reference=UUID.randomUUID().toString();
  var repository=request.entityType().findProperty("repositoryName");Object target=repository==null?null:repository.get(request);
  log.warn("Repository access denied; reference="+reference+" actor="+safe(actor)+" request="+request.entityType().getShortName()+" repository="+safe(target));
  if(log.isDebugEnabled()){
   log.debug("Repository access denial context; reference="+reference+" roles="+safe(user==null?Set.of():new TreeSet<>(user.getEffectiveRoles())));
   if(browser!=null&&target instanceof String repositoryName)try{
    var probe=InspectAccessPolicy.T.create();probe.setRepositoryName(repositoryName);probe.setRoles(user==null?Set.of():user.getEffectiveRoles());String kind=request.entityType().getShortName();
    probe.setAction(kind.startsWith("Delete")?RepositoryAction.delete:kind.startsWith("Publish")?RepositoryAction.publish:kind.contains("Download")||kind.contains("Resolve")||kind.contains("Preview")?RepositoryAction.download:RepositoryAction.browse);
    Object path=value(request,"path");if(path instanceof String text&&!text.isBlank()){var address=MavenPath.parse(text);probe.setGroupId(address.group());probe.setArtifactId(address.artifact());probe.setVersion(address.version());probe.setClassifier(address.classifier());probe.setType(address.type());}
    for(var step:browser.accessPolicies().inspect(probe,Set.of("admin")).getEntries())log.debug("Repository access decision; reference="+reference+" path="+safe(step.getPath())+" result="+safe(step.getResult())+" explanation="+safe(step.getExplanation())+" policy="+safe(step.getPolicyId())+" revision="+step.getRevision());
   }catch(RuntimeException unavailable){log.debug("Repository access trace unavailable; reference="+reference+" error="+unavailable.getClass().getSimpleName());}
  }
 }
 private static Object value(PocidadeRequest request,String name){var property=request.entityType().findProperty(name);return property==null?null:property.get(request);}
 private static String safe(Object value){String text=Objects.toString(value,"").replaceAll("[\\r\\n\\t]"," ");return text.substring(0,Math.min(text.length(),512));}
}

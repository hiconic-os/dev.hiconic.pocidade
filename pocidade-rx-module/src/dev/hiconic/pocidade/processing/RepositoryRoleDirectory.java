// SPDX-License-Identifier: Apache-2.0
package dev.hiconic.pocidade.processing;
import java.util.*;
import java.util.function.*;
import com.braintribe.model.user.Role;
import dev.hiconic.pocidade.model.*;
import dev.hiconic.pocidade.model.api.*;
/** Administrative catalog checks only. The hot authorization path never consults this directory. */
final class RepositoryRoleDirectory {
 private Supplier<List<Role>> provider=()->{throw new UnsupportedOperationException("Role directory unavailable");};
 void setProvider(Supplier<List<Role>> value){provider=Objects.requireNonNull(value);}
 private SortedMap<String,Role> snapshot(){var result=new TreeMap<String,Role>();for(var role:provider.get())if(role!=null&&role.getName()!=null&&!role.getName().isBlank())result.putIfAbsent(role.getName(),role);return result;}
 RepositoryRolePage page(ListRepositoryRoles request){
  if(request.getOffset()<0||request.getLimit()<1||request.getLimit()>200||request.getNames().size()>200)throw new IllegalArgumentException("Role page offset/limit or name selection exceeds limits");
  var result=RepositoryRolePage.T.create();SortedMap<String,Role> roles;try{roles=snapshot();}catch(UnsupportedOperationException unavailable){return result;}
  result.setAvailable(true);String query=Objects.toString(request.getQuery(),"").toLowerCase(Locale.ROOT);
  var matches=roles.values().stream().filter(role->request.getNames().isEmpty()?role.getName().toLowerCase(Locale.ROOT).contains(query):request.getNames().contains(role.getName())).skip(request.getOffset()).limit(request.getLimit()+1L).toList();
  result.setHasMore(matches.size()>request.getLimit());for(var role:matches.stream().limit(request.getLimit()).toList()){var item=RepositoryRole.T.create();item.setName(role.getName());item.setRoleId(role.getId());result.getRoles().add(item);}return result;
 }
 void validate(AccessPolicyNode root,Function<String,NamedAccessPolicy> lookup){
  var required=new HashSet<String>();collect(root,lookup,new HashSet<>(),required,0);if(required.isEmpty())return;
  SortedMap<String,Role> known;try{known=snapshot();}catch(UnsupportedOperationException unavailable){throw new IllegalArgumentException("Role directory unavailable; use explicit manual role bindings after reviewing the warning");}
  required.removeAll(known.keySet());if(!required.isEmpty())throw new IllegalArgumentException("Unknown roles require explicit manual confirmation: "+String.join(", ",new TreeSet<>(required)));
 }
 private void collect(AccessPolicyNode node,Function<String,NamedAccessPolicy> lookup,Set<String> seen,Set<String> required,int depth){
  if(node==null||depth>32)throw new IllegalArgumentException("Invalid role binding tree");
  if(node instanceof AccessRule rule){if(!rule.getRoles().containsAll(rule.getManualRoles()))throw new IllegalArgumentException("Manual roles must belong to the selected audience");if(!rule.getEveryone())for(var name:rule.getRoles())if(!rule.getManualRoles().contains(name))required.add(name);}
  else if(node instanceof AccessPolicySequence group)for(var child:group.getPolicies())collect(child,lookup,seen,required,depth+1);
  else if(node instanceof AccessPolicyReference ref){if(!seen.add(ref.getPolicyId()))return;var target=lookup.apply(ref.getPolicyId());if(target==null)throw new IllegalArgumentException("Referenced access policy is missing");collect(target.getPolicy(),lookup,seen,required,depth+1);}
 }
}

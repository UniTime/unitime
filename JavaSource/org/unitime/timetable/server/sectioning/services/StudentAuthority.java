/*
 * Licensed to The Apereo Foundation under one or more contributor license
 * agreements. See the NOTICE file distributed with this work for
 * additional information regarding copyright ownership.
 *
 * The Apereo Foundation licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except in
 * compliance with the License. You may obtain a copy of the License at:
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *
 * See the License for the specific language governing permissions and
 * limitations under the License.
 * 
*/
package org.unitime.timetable.server.sectioning.services;

import org.unitime.timetable.model.Roles;
import org.unitime.timetable.security.Qualifiable;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.UserAuthority;
import org.unitime.timetable.security.UserContext;
import org.unitime.timetable.security.authority.OtherAuthority;
import org.unitime.timetable.security.context.AnonymousUserContext;

public class StudentAuthority implements OtherAuthority {
	private String iRole = null;
	private boolean iAllowNoRole = false;
	private Qualifiable[] iFilter = null;

	protected StudentAuthority(SessionContext context, Qualifiable... filter) {
		UserContext user = context.getUser();
		iFilter = filter;
		if (user != null && user.getCurrentAuthority() != null) {
			iRole = user.getCurrentAuthority().getRole();
			iAllowNoRole = true;
			authorities: for (UserAuthority authority: user.getAuthorities()) {
				for (Qualifiable q: filter)
					if (!authority.hasQualifier(q)) continue authorities;
				if (Roles.ROLE_STUDENT.equals(authority.getRole())) {
					iAllowNoRole = false;
					break authorities;
				}
			}
		} else if (user != null && user instanceof AnonymousUserContext) {
			iRole = Roles.ROLE_ANONYMOUS;
			iAllowNoRole = true;
		}
	}

	@Override
	public boolean isMatch(UserAuthority authority) {
		if (iRole == null) return false;
		
		for (Qualifiable q: iFilter)
			if (!authority.hasQualifier(q)) return false;
		
		// allow current role
		if (iRole.equals(authority.getRole())) return true;
		
		// allow student role
		if (Roles.ROLE_STUDENT.equals(authority.getRole())) return true;
		
		// allow no role (when no matching student role was found)
		if (iAllowNoRole && (Roles.ROLE_NONE.equals(authority.getRole()) || Roles.ROLE_ANONYMOUS.equals(authority.getRole()))) return true;
		
		return false;
	}
}
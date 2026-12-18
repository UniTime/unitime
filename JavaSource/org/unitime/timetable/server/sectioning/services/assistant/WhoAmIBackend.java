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
package org.unitime.timetable.server.sectioning.services.assistant;

import org.unitime.timetable.defaults.SessionAttribute;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.server.UniTimePrincipal;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SectioningServices.WhoAmIRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.WhoAmIResponse;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.UserContext;
import org.unitime.timetable.security.context.AnonymousUserContext;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(WhoAmIRequest.class)
public class WhoAmIBackend extends SectioningBackend implements GwtRpcImplementation<WhoAmIRequest, WhoAmIResponse> {
	@Override
	public WhoAmIResponse execute(WhoAmIRequest request, SessionContext context) {
		return new WhoAmIResponse().forValue(whoAmI());
	}
	
	protected String whoAmI() throws SectioningException, PageAccessException {
		UniTimePrincipal principal = (UniTimePrincipal)getSessionContext().getAttribute(SessionAttribute.OnlineSchedulingUser);
		if (principal != null) return principal.getName();
		UserContext user = getSessionContext().getUser();
		if (user == null || user instanceof AnonymousUserContext) return null;
		return (user.getName() == null ? user.getUsername() : user.getName());
	}

}
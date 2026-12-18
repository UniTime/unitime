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
package org.unitime.timetable.server.sectioning.services.advising;

import java.util.List;

import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.DegreePlanInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.SectioningServices.ListDegreePlansRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ListDegreePlansResponse;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.basic.GetDegreePlans;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.CourseMatcher;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(ListDegreePlansRequest.class)
public class ListDegreePlansBackend extends SectioningBackend implements GwtRpcImplementation<ListDegreePlansRequest, ListDegreePlansResponse> {
	@Override
	public ListDegreePlansResponse execute(ListDegreePlansRequest request, SessionContext context) {
		return new ListDegreePlansResponse().forValue(listDegreePlans(request.getCx()));
	}
	
	protected List<DegreePlanInterface> listDegreePlans(StudentSectioningContext cx) throws SectioningException, PageAccessException {
		checkContext(cx);
		if (cx.getStudentId() == null)
			throw new PageAccessException(MSG.exceptionNoStudent());
		if (!cx.getStudentId().equals(getStudentId(cx.getSessionId()))) {
			if (!getSessionContext().hasPermissionAnySession(cx.getSessionId(), Right.AdvisorCourseRequests))
				getSessionContext().checkPermissionAnySession(cx.getSessionId(), Right.StudentSchedulingAdvisor);
		}
		
		OnlineSectioningServer server = null;
		if (!cx.isOnline()) {
			server = getStudentSolver();
			if (server == null) 
				throw new SectioningException(MSG.exceptionNoSolver());
		} else {
			server = getServerInstance(cx.getSessionId(), true);
			if (server == null)
				throw new SectioningException(MSG.exceptionNoServerForSession());
		}
		
		CourseMatcher matcher = getCourseMatcher(cx, server);
		return server.execute(server.createAction(GetDegreePlans.class).forStudent(cx.getStudentId()).withMatcher(matcher), currentUser(cx));
	}
}
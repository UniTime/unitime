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

import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CourseRequestInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.WaitListMode;
import org.unitime.timetable.gwt.shared.SectioningServices.GetAdvisorRequestsRequest;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.advisors.AdvisorGetCourseRequests;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(GetAdvisorRequestsRequest.class)
public class GetAdvisorRequestsBackend extends AssistantBackend implements GwtRpcImplementation<GetAdvisorRequestsRequest, CourseRequestInterface> {
	@Override
	public CourseRequestInterface execute(GetAdvisorRequestsRequest request, SessionContext context) {
		return getAdvisorRequests(request.getCx());
	}
	
	public CourseRequestInterface getAdvisorRequests(StudentSectioningContext cx) throws SectioningException, PageAccessException {
		checkContext(cx);
		if (cx.getStudentId() == null)
			throw new PageAccessException(MSG.exceptionNoStudent());
		OnlineSectioningServer server = getServerInstance(cx.getSessionId() == null ? canEnroll(cx) : cx.getSessionId(), true);
		if (server == null) throw new SectioningException(MSG.exceptionNoAcademicSession());
		
		CourseRequestInterface ret = server.execute(server.createAction(AdvisorGetCourseRequests.class).forStudent(cx.getStudentId()).checkDemands(false), currentUser(cx));
		try {
			String advWlMode = ApplicationProperty.AdvisorRecommendationsWaitListMode.value(server.getAcademicSession());
			if ("Student".equalsIgnoreCase(advWlMode))
				ret.setWaitListMode(StudentDAO.getInstance().get(cx.getStudentId()).getWaitListMode());
			else
				ret.setWaitListMode(WaitListMode.valueOf(advWlMode));
		} catch (Exception e) {
			ret.setWaitListMode(WaitListMode.None);
		}
		return ret;
	}
}
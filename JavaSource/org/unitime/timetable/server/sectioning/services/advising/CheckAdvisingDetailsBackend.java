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

import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.CheckCoursesResponse;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.AdvisingStudentDetails;
import org.unitime.timetable.gwt.shared.SectioningServices.CheckAdvisingDetailsRequest;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.advisors.AdvisorCourseRequestsValidate;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(CheckAdvisingDetailsRequest.class)
public class CheckAdvisingDetailsBackend extends SectioningBackend implements GwtRpcImplementation<CheckAdvisingDetailsRequest, CheckCoursesResponse> {
	@Override
	public CheckCoursesResponse execute(CheckAdvisingDetailsRequest request, SessionContext context) {
		return checkAdvisingDetails(request.getDetails());
	}
	
	protected CheckCoursesResponse checkAdvisingDetails(AdvisingStudentDetails details) throws SectioningException, PageAccessException {
		getSessionContext().checkPermissionAnySession(details.getSessionId(), Right.AdvisorCourseRequests);
		
		OnlineSectioningServer server = getServerInstance(details.getSessionId(), true);
		if (server == null) throw new SectioningException(MSG.exceptionNoServerForSession());
		
		return server.execute(server.createAction(AdvisorCourseRequestsValidate.class).withDetails(details), currentUser());
	}

}
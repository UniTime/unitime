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
package org.unitime.timetable.server.sectioning.services.specreg;

import java.util.Collection;

import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.SectioningServices.ListVariableTitleCoursesRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ListVariableTitleCoursesResponse;
import org.unitime.timetable.gwt.shared.SpecialRegistrationInterface.VariableTitleCourseInfo;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningHelper;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.custom.Customization;
import org.unitime.timetable.onlinesectioning.custom.VariableTitleCourseProvider;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(ListVariableTitleCoursesRequest.class)
public class ListVariableTitleCoursesBackend extends SectioningBackend implements GwtRpcImplementation<ListVariableTitleCoursesRequest, ListVariableTitleCoursesResponse> {
	@Override
	public ListVariableTitleCoursesResponse execute(ListVariableTitleCoursesRequest request, SessionContext context) {
		return new ListVariableTitleCoursesResponse().forValue(listVariableTitleCourses(
				request.getCx(), request.getQuery(), request.getLimit()
				));
	}
	
	protected Collection<VariableTitleCourseInfo> listVariableTitleCourses(StudentSectioningContext cx, String query, int limit) throws SectioningException, PageAccessException {
		checkContext(cx);
		if (cx.getSessionId() == null) throw new PageAccessException(MSG.exceptionNoAcademicSession());
		if (cx.getStudentId() == null) throw new PageAccessException(MSG.exceptionNoStudent());
		getSessionContext().checkPermissionAnyAuthority(cx.getStudentId(), "Student", Right.StudentSchedulingCanEnroll);
		
		OnlineSectioningServer server = getServerInstance(cx.getSessionId(), false);
		if (server == null) throw new SectioningException(MSG.exceptionNoServerForSession());
		if (!server.getAcademicSession().isSectioningEnabled() || !Customization.VariableTitleCourseProvider.hasProvider())
			throw new SectioningException(MSG.exceptionNotSupportedFeature());

		VariableTitleCourseProvider provider = Customization.VariableTitleCourseProvider.getProvider();
		OnlineSectioningHelper helper = new OnlineSectioningHelper(SessionDAO.getInstance().getSession(), currentUser(cx));
		
		return provider.getVariableTitleCourses(query, limit, cx.getStudentId(), server, helper);
	}
}
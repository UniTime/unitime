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
package org.unitime.timetable.server.sectioning.services.finder;

import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.SectioningServices.RetrieveCourseDetailsRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.RetrieveCourseDetailsResponse;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.dao.CourseOfferingDAO;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.onlinesectioning.AcademicSessionInfo;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.model.XCourseId;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(RetrieveCourseDetailsRequest.class)
public class RetrieveCourseDetailsBackend extends SectioningBackend implements GwtRpcImplementation<RetrieveCourseDetailsRequest, RetrieveCourseDetailsResponse> {
	@Override
	public RetrieveCourseDetailsResponse execute(RetrieveCourseDetailsRequest request, SessionContext context) {
		return new RetrieveCourseDetailsResponse().forValue(retrieveCourseDetails(request.getCx(), request.getCourse()));
	}
	
	protected String retrieveCourseDetails(StudentSectioningContext cx, String course) throws SectioningException, PageAccessException {
		checkContext(cx);
		OnlineSectioningServer server = getServerInstance(cx.getSessionId(), false); 
		if (server == null) {
			CourseOffering courseOffering = lookupCourse(CourseOfferingDAO.getInstance().getSession(), cx.getSessionId(), null, course, null);
			if (courseOffering == null) throw new SectioningException(MSG.exceptionCourseDoesNotExist(course));
			return getCourseDetailsProvider().getDetails(
					new AcademicSessionInfo(courseOffering.getSubjectArea().getSession()),
					courseOffering.getSubjectAreaAbbv(), courseOffering.getCourseNbr());
		} else {
			XCourseId c = server.getCourse(course);
			if (c == null) {
				if (course.indexOf(' ') >= 0) {
					return getCourseDetailsProvider().getDetails(
							new AcademicSessionInfo(SessionDAO.getInstance().get(cx.getSessionId())),
							course.substring(0, course.indexOf(' ')), course.substring(course.indexOf(' ') + 1));
				}
				throw new SectioningException(MSG.exceptionCourseDoesNotExist(course));
			}
			return server.getCourseDetails(c.getCourseId());
		}
	}
}
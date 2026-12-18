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
package org.unitime.timetable.server.sectioning.services.deprecated;

import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SectioningServices.RetrieveCourseOfferingIdRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.RetrieveCourseOfferingIdResponse;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.dao.CourseOfferingDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.model.XCourseId;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@Deprecated
@GwtRpcImplements(RetrieveCourseOfferingIdRequest.class)
public class RetrieveCourseOfferingIdBackend extends SectioningBackend implements GwtRpcImplementation<RetrieveCourseOfferingIdRequest, RetrieveCourseOfferingIdResponse> {
	@Override
	public RetrieveCourseOfferingIdResponse execute(RetrieveCourseOfferingIdRequest request, SessionContext context) {
		return new RetrieveCourseOfferingIdResponse().forValue(retrieveCourseOfferingId(request.getSessionId(), request.getCourse()));
	}
	
	protected Long retrieveCourseOfferingId(Long sessionId, String course) throws SectioningException, PageAccessException {
		OnlineSectioningServer server = getServerInstance(sessionId, false); 
		if (server == null) {
			CourseOffering courseOffering = lookupCourse(CourseOfferingDAO.getInstance().getSession(), sessionId, null, course, null);
			if (courseOffering == null) throw new SectioningException(MSG.exceptionCourseDoesNotExist(course));
			return courseOffering.getUniqueId();
		} else {
			XCourseId c = server.getCourse(course);
			if (c == null) throw new SectioningException(MSG.exceptionCourseDoesNotExist(course));
			return c.getCourseId();
		}
	}
}
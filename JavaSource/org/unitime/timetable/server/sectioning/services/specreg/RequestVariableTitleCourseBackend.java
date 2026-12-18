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

import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SpecialRegistrationInterface.VariableTitleCourseRequest;
import org.unitime.timetable.gwt.shared.SpecialRegistrationInterface.VariableTitleCourseResponse;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.custom.Customization;
import org.unitime.timetable.onlinesectioning.specreg.SpecialRegistrationRequestVariableTitleCourse;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(VariableTitleCourseRequest.class)
public class RequestVariableTitleCourseBackend extends SectioningBackend implements GwtRpcImplementation<VariableTitleCourseRequest, VariableTitleCourseResponse> {
	@Override
	public VariableTitleCourseResponse execute(VariableTitleCourseRequest request, SessionContext context) {
		checkContext(request);
		if (request.getSessionId() == null) throw new PageAccessException(MSG.exceptionNoAcademicSession());
		if (request.getStudentId() == null) throw new PageAccessException(MSG.exceptionNoStudent());
		getSessionContext().checkPermissionAnyAuthority(request.getStudentId(), "Student", Right.StudentSchedulingCanEnroll);
		
		OnlineSectioningServer server = getServerInstance(request.getSessionId(), false);
		if (server == null) throw new SectioningException(MSG.exceptionNoServerForSession());
		if (!server.getAcademicSession().isSectioningEnabled() || !Customization.VariableTitleCourseProvider.hasProvider())
			throw new SectioningException(MSG.exceptionNotSupportedFeature());
		
		return server.execute(server.createAction(SpecialRegistrationRequestVariableTitleCourse.class).withRequest(request), currentUser());
	}
}
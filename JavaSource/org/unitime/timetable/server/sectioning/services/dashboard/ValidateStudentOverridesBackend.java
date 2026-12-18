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
package org.unitime.timetable.server.sectioning.services.dashboard;

import java.util.List;

import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SectioningServices.ValidateStudentOverridesRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ValidateStudentOverridesResponse;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.custom.CustomCourseRequestsValidationHolder;
import org.unitime.timetable.onlinesectioning.custom.CustomWaitListValidationHolder;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;

@GwtRpcImplements(ValidateStudentOverridesRequest.class)
public class ValidateStudentOverridesBackend extends DashboardBackend implements GwtRpcImplementation<ValidateStudentOverridesRequest, ValidateStudentOverridesResponse> {
	@Override
	public ValidateStudentOverridesResponse execute(ValidateStudentOverridesRequest request, SessionContext context) {
		return new ValidateStudentOverridesResponse().forValue(validateStudentOverrides(request.getStudentIds()));
	}
	
	protected Boolean validateStudentOverrides(List<Long> studentIds) throws SectioningException, PageAccessException {
		OnlineSectioningServer server = getServerInstance(getStatusPageSessionId(), true);
		if (server == null) throw new SectioningException(MSG.exceptionNoServerForSession());
		
		getSessionContext().checkPermission(server.getAcademicSession(), Right.StudentSchedulingValidateStudentOverrides);
		
		Boolean r1 = server.execute(server.createAction(CustomCourseRequestsValidationHolder.Validate.class).forStudents(studentIds), currentUser());
		
		Boolean r2 = server.execute(server.createAction(CustomWaitListValidationHolder.Validate.class).forStudents(studentIds), currentUser());
		
		return r1 || r2;
	}
}
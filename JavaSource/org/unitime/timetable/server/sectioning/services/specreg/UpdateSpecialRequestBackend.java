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
import org.unitime.timetable.gwt.shared.SpecialRegistrationInterface.UpdateSpecialRegistrationRequest;
import org.unitime.timetable.gwt.shared.SpecialRegistrationInterface.UpdateSpecialRegistrationResponse;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.specreg.SpecialRegistrationUpdate;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(UpdateSpecialRegistrationRequest.class)
public class UpdateSpecialRequestBackend extends SectioningBackend implements GwtRpcImplementation<UpdateSpecialRegistrationRequest, UpdateSpecialRegistrationResponse> {
	@Override
	public UpdateSpecialRegistrationResponse execute(UpdateSpecialRegistrationRequest request, SessionContext context) {
		return updateSpecialRequest(request);
	}
	
	protected UpdateSpecialRegistrationResponse updateSpecialRequest(UpdateSpecialRegistrationRequest request) throws SectioningException, PageAccessException {
		checkContext(request);
		if (request.getSessionId() == null) throw new PageAccessException(MSG.exceptionNoAcademicSession());
		if (request.getStudentId() == null) throw new PageAccessException(MSG.exceptionNoStudent());
		if (request.isPreReg())
			getSessionContext().checkPermissionOtherAuthority(request.getSessionId(), "Session", Right.CourseRequests, getStudentAuthority(request.getSessionId()));
		else
			getSessionContext().checkPermissionOtherAuthority(request.getSessionId(), "Session", Right.SchedulingAssistant, getStudentAuthority(request.getSessionId()));
		
		OnlineSectioningServer server = getServerInstance(request.getSessionId(), true);
		if (server == null) throw new SectioningException(MSG.exceptionNoServerForSession());

		return server.execute(server.createAction(SpecialRegistrationUpdate.class).withRequest(request), currentUser());
	}
}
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

import org.unitime.timetable.ApplicationProperties;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.StudentSchedulingPreferencesInterface;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.SectioningServices.GetStudentSchedulingPreferencesRequest;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.basic.GetStudentPreferences;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(GetStudentSchedulingPreferencesRequest.class)
public class GetStudentSchedulingPreferencesBackend extends SectioningBackend implements GwtRpcImplementation<GetStudentSchedulingPreferencesRequest, StudentSchedulingPreferencesInterface> {
	@Override
	public StudentSchedulingPreferencesInterface execute(GetStudentSchedulingPreferencesRequest request, SessionContext context) {
		return getStudentSchedulingPreferences(request.getCx());
	}
	
	protected StudentSchedulingPreferencesInterface getStudentSchedulingPreferences(StudentSectioningContext cx) throws SectioningException, PageAccessException {
		checkContext(cx);
		if (cx.getStudentId() == null) throw new PageAccessException(MSG.exceptionNoStudent());
		OnlineSectioningServer server = getServerInstance(cx.getSessionId(), false);
		if (server != null) {
			return server.execute(server.createAction(GetStudentPreferences.class).forStudent(cx.getStudentId()), currentUser(cx));
		} else {
			StudentSchedulingPreferencesInterface ret = new StudentSchedulingPreferencesInterface();
			ApplicationProperties.setSessionId(cx.getSessionId());
			ret.setAllowClassDates(ApplicationProperty.OnlineSchedulingStudentPreferencesDatesAllowed.isTrue());
			ret.setAllowRequireOnline(ApplicationProperty.OnlineSchedulingStudentPreferencesReqOnlineAllowed.isTrue());
			ret.setCustomNote(ApplicationProperty.OnlineSchedulingStudentPreferencesNote.value());
			Student student = (cx.getStudentId() == null ? null : StudentDAO.getInstance().get(cx.getStudentId()));
			if (student != null) {
				ret.setClassModality(student.getPreferredClassModality());
				ret.setScheduleGaps(student.getPreferredScheduleGaps());
				ret.setClassDateFrom(student.getClassStartDate());
				ret.setClassDateTo(student.getClassEndDate());
			}
			return ret;
		}
	}
}
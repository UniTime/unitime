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

import org.hibernate.SessionFactory;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.StudentSchedulingPreferencesInterface;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.SectioningServices.SetStudentSchedulingPreferencesRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.SetStudentSchedulingPreferencesResponse;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.updates.ChangeStudentPreferences;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(SetStudentSchedulingPreferencesRequest.class)
public class SetStudentSchedulingPreferencesBackend extends SectioningBackend implements GwtRpcImplementation<SetStudentSchedulingPreferencesRequest, SetStudentSchedulingPreferencesResponse> {
	@Override
	public SetStudentSchedulingPreferencesResponse execute(SetStudentSchedulingPreferencesRequest request, SessionContext context) {
		return new SetStudentSchedulingPreferencesResponse().forValue(setStudentSchedulingPreferences(request.getCx(), request.getPreferences()));
	}
	
	protected Boolean setStudentSchedulingPreferences(StudentSectioningContext cx, StudentSchedulingPreferencesInterface preferences) throws SectioningException, PageAccessException {
		checkContext(cx);
		if (cx.getStudentId() == null) throw new SectioningException(MSG.exceptionNoStudent());
		OnlineSectioningServer server = getServerInstance(cx.getSessionId(), true);
		if (server != null) {
			server.execute(server.createAction(ChangeStudentPreferences.class).forStudent(cx.getStudentId()).withPreferences(preferences), currentUser(cx));
		} else { 
			Student student = StudentDAO.getInstance().get(cx.getStudentId());
			if (student != null) {
				student.setPreferredClassModality(preferences.getClassModality());
				student.setPreferredScheduleGaps(preferences.getScheduleGaps());
				student.setClassStartDate(preferences.getClassDateFrom());
				student.setClassEndDate(preferences.getClassDateTo());
				StudentDAO.getInstance().getSession().merge(student);
				StudentDAO.getInstance().getSession().flush();
			}
		}
		try {
	        SessionFactory hibSessionFactory = SessionDAO.getInstance().getSession().getSessionFactory();
	        hibSessionFactory.getCache().evictEntityData(Student.class, cx.getStudentId());
        } catch (Exception e) {
        	sLog.warn("Failed to evict cache: " + e.getMessage());
        }
		return false;
	}
}
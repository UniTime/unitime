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
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentInfo;
import org.unitime.timetable.gwt.shared.SectioningServices.GetStudentInfoRequest;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;
import org.unitime.timetable.util.NameFormat;

@GwtRpcImplements(GetStudentInfoRequest.class)
public class GetStudentInfoBackend extends SectioningBackend implements GwtRpcImplementation<GetStudentInfoRequest, StudentInfo> {
	@Override
	public StudentInfo execute(GetStudentInfoRequest request, SessionContext context) {
		return getStudentInfo(request.getStudentId());
	}
	
	protected StudentInfo getStudentInfo(Long studentId) throws SectioningException, PageAccessException {
		Student student = StudentDAO.getInstance().get(studentId);
		if (student == null)  throw new SectioningException(MSG.exceptionNoStudent());
		
		getSessionContext().checkPermissionAnySession(student.getSession(), Right.AdvisorCourseRequests);

		Long sessionId = student.getSession().getUniqueId();
		
		StudentInfo ret = new StudentInfo();
		ret.setSessionId(sessionId);
		ret.setStudentId(student.getUniqueId());
		ret.setStudentName(student.getName(NameFormat.LAST_FIRST_MIDDLE.reference()));
		ret.setStudentExternalId(student.getExternalUniqueId());
		ret.setStudentEmail(student.getEmail());
		ret.setSessionName(student.getSession().getLabel());
		
		return ret;
	}
}
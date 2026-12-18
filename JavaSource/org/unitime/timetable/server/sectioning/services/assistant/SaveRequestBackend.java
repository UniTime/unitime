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

import org.springframework.security.access.AccessDeniedException;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CourseRequestInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck.EligibilityFlag;
import org.unitime.timetable.gwt.shared.SectioningServices.SaveRequestRequest;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningHelper;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.custom.CustomCriticalCoursesHolder;
import org.unitime.timetable.onlinesectioning.custom.CriticalCoursesProvider.CriticalCourses;
import org.unitime.timetable.onlinesectioning.model.XStudentId;
import org.unitime.timetable.onlinesectioning.updates.SaveStudentRequests;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;

@GwtRpcImplements(SaveRequestRequest.class)
public class SaveRequestBackend extends AssistantBackend implements GwtRpcImplementation<SaveRequestRequest, CourseRequestInterface> {
	@Override
	public CourseRequestInterface execute(SaveRequestRequest request, SessionContext context) {
		return saveRequest(request.getRequest());
	}
	
	protected CourseRequestInterface saveRequest(CourseRequestInterface request) throws SectioningException, PageAccessException {
		checkContext(request);
		if (request.getStudentId() == null) throw new PageAccessException(MSG.exceptionNoStudent());
		getSessionContext().checkPermissionAnyAuthority(request.getStudentId(), "Student", Right.StudentSchedulingCanRegister);
		EligibilityCheck last = getLastEligibilityCheck(request);
		if (last != null && !last.hasFlag(EligibilityFlag.CAN_REGISTER))
			throw new SectioningException(last.hasMessage() ? last.getMessage() : MSG.exceptionInsufficientPrivileges());
		
		OnlineSectioningServer server = getServerInstance(request.getAcademicSessionId(), true);
		Long studentId = request.getStudentId();
		if (studentId == null)
			throw new PageAccessException(MSG.exceptionEnrollNotStudent(SessionDAO.getInstance().get(request.getAcademicSessionId()).getLabel()));
		if (!studentId.equals(getStudentId(request.getAcademicSessionId())))
			getSessionContext().hasPermissionAnySession(request.getAcademicSessionId(), Right.StudentSchedulingAdvisor);
		if (server != null) {
			return server.execute(server.createAction(SaveStudentRequests.class).forStudent(studentId).withRequest(request).withCustomValidation(true), currentUser(request));
		} else {
			org.hibernate.Session hibSession = StudentDAO.getInstance().getSession();
			try {
				Student student = StudentDAO.getInstance().get(studentId, hibSession);
				if (student == null) throw new SectioningException(MSG.exceptionBadStudentId());
				OnlineSectioningHelper helper = new OnlineSectioningHelper(hibSession, currentUser(request));
				CriticalCourses critical = null;
				try {
					if (CustomCriticalCoursesHolder.hasProvider())
						critical = CustomCriticalCoursesHolder.getProvider().getCriticalCourses(getServerInstance(request.getAcademicSessionId(), true), helper, new XStudentId(student, helper));
				} catch (Exception e) {
					helper.warn("Failed to lookup critical courses: " + e.getMessage(), e);
				}
				SaveStudentRequests.saveRequest(null, helper, student, request, true, critical);
				hibSession.persist(student);
				hibSession.flush();
				return request;
			} catch (AccessDeniedException e) {
				throw e;
			} catch (PageAccessException e) {
				throw e;
			} catch (SectioningException e) {
				throw e;
			} catch (Exception e) {
				sLog.error(e.getMessage(), e);
				throw new SectioningException(MSG.exceptionUnknown(e.getMessage()), e);
			} finally {
				hibSession.close();
			}
		}
	}
}
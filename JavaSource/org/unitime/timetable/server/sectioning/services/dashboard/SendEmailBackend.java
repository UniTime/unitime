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

import java.util.Set;

import org.springframework.security.access.AccessDeniedException;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SectioningServices.SendEmailRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.SendEmailResponse;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.updates.StudentEmail;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.util.NameFormat;

@GwtRpcImplements(SendEmailRequest.class)
public class SendEmailBackend extends DashboardBackend implements GwtRpcImplementation<SendEmailRequest, SendEmailResponse> {
	@Override
	public SendEmailResponse execute(SendEmailRequest request, SessionContext context) {
		return new SendEmailResponse().forValue(sendEmail(
				request.getSessionId(),
				request.getStudentId(),
				request.getSubject(),
				request.getMessage(),
				request.getCc(),
				request.getCourseRequests(),
				request.getClassSchedule(), 
				request.getAdvisorRequests(),
				request.getOptional(),
				request.getSourceOperation()
				));
	}
	
	protected Boolean sendEmail(Long sessionId, Long studentId, String subject, String message, String cc, Boolean courseRequests, Boolean classSchedule, Boolean advisorRequests, Boolean optional, String sourceOperation) throws SectioningException, PageAccessException {
		try {
			if (sessionId == null) sessionId = getStatusPageSessionId();
			
			OnlineSectioningServer server = getServerInstance(sessionId, true);
			if (server == null) throw new SectioningException(MSG.exceptionNoServerForSession());
			getSessionContext().checkPermissionAnySession(server.getAcademicSession(), Right.StudentSchedulingEmailStudent);
			
			if (!getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdmin) &&
					getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdvisor) &&
					!getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyAllStudents)) {
					getSessionContext().checkPermission(Right.StudentSchedulingAdvisorCanModifyMyStudents);
					Set<Long> myStudentIds = getMyStudents(sessionId);
					if (!myStudentIds.contains(studentId)) {
						Student student = StudentDAO.getInstance().get(studentId);
						throw new PageAccessException(SEC_MSG.permissionCheckFailed(Right.StudentSchedulingEmailStudent.toString(),
								(student == null ? studentId.toString() : student.getName(NameFormat.LAST_FIRST_MIDDLE.reference()))));
					}
				}
			
			StudentEmail email = server.createAction(StudentEmail.class).forStudent(studentId);
			if (courseRequests != null && classSchedule != null && advisorRequests != null) {
				email.overridePermissions(courseRequests, classSchedule, advisorRequests);
				if (advisorRequests && !courseRequests && !classSchedule)
					email.includeAdvisorRequestsPDF();
			}
			if (sourceOperation != null) email.fromAction(sourceOperation);
			email.setCC(cc);
			email.setEmailSubject(subject == null || subject.isEmpty() ?
					(classSchedule ? MSG.defaulSubject() : courseRequests ? MSG.defaulSubjectCourseRequests() : advisorRequests ? MSG.defaulSubjectAdvisorRequests() : MSG.defaulSubjectOther())
					: subject);
			email.setOptional(optional);
			email.setMessage(message);
			return server.execute(email, currentUser());
		} catch (AccessDeniedException e) {
			throw e;
		} catch (PageAccessException e) {
			throw e;
		} catch (SectioningException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new SectioningException(MSG.exceptionUnknown(e.getMessage()), e);
		}
	}
}
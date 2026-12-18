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

import org.springframework.security.access.AccessDeniedException;
import org.unitime.timetable.gwt.client.sectioning.SectioningStatusFilterBox.SectioningStatusFilterRpcRequest;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SectioningServices.FindEnrollmentsRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.FindEnrollmentsResponse;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.dao.CourseOfferingDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.server.DatabaseServer;
import org.unitime.timetable.onlinesectioning.status.FindEnrollmentAction;
import org.unitime.timetable.onlinesectioning.status.db.DbFindEnrollmentAction;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;

@GwtRpcImplements(FindEnrollmentsRequest.class)
public class FindEnrollmentsBackend extends DashboardBackend implements GwtRpcImplementation<FindEnrollmentsRequest, FindEnrollmentsResponse> {
	@Override
	public FindEnrollmentsResponse execute(FindEnrollmentsRequest request, SessionContext context) {
		return new FindEnrollmentsResponse().forValue(findEnrollments(
				request.getOnline(), request.getQuery(), request.getFilter(),
				request.getCourseId(), request.getClassId()
				));
	}
	
	protected List<org.unitime.timetable.gwt.shared.ClassAssignmentInterface.Enrollment> findEnrollments(
			boolean online, String query, SectioningStatusFilterRpcRequest filter, Long courseId, Long classId)
			throws SectioningException, PageAccessException {
		try {
			if (filter != null && sessionContext.isAuthenticated()) {
				filter.setOption("user", sessionContext.getUser().getExternalUserId());
				if (sessionContext.getUser().getCurrentAuthority() != null)
					filter.setOption("role", sessionContext.getUser().getCurrentAuthority().getRole());
			}
			CourseOffering course = CourseOfferingDAO.getInstance().get(courseId);
			if (course == null)
				throw new SectioningException(MSG.validationUnknownCourseNotExists());
			getSessionContext().checkPermission(course.getInstructionalOffering(), Right.OfferingEnrollments);
			if (online) {
				Long sessionId = getStatusPageSessionId();
				getSessionContext().checkPermission(sessionId, Right.SchedulingDashboard);
				
				OnlineSectioningServer server = getServerInstance(sessionId, true);
				if (server == null)
					throw new SectioningException(MSG.exceptionBadSession());
				
				if (getSessionContext().isAuthenticated())
					getSessionContext().getUser().setProperty("SectioningStatus.LastStatusQuery", query);
				
				if (server instanceof DatabaseServer) {
					return server.execute(server.createAction(DbFindEnrollmentAction.class).withParams(
							query, courseId, classId, 
							query.matches("(?i:.*consent:[ ]?(todo|\\\"to do\\\").*)") ? getApprovableCourses(sessionId).contains(courseId): false,
							sessionContext.hasPermission(Right.EnrollmentsShowExternalId),
							sessionContext.hasPermission(Right.CourseRequests),
							sessionContext.hasPermission(Right.SchedulingAssistant),
							getMyStudents(sessionId)).withFilter(filter)
							.withPermissions(getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdmin),
									getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdvisor),
									getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyMyStudents),
									getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyAllStudents),
									getSessionContext().hasPermission(Right.StudentSchedulingChangeStudentStatus) || getSessionContext().hasPermission(Right.StudentSchedulingEmailStudent)),
							currentUser());
				}
				
				return server.execute(server.createAction(FindEnrollmentAction.class).withParams(
						query, courseId, classId, 
						query.matches("(?i:.*consent:[ ]?(todo|\\\"to do\\\").*)") ? getApprovableCourses(sessionId).contains(courseId): false,
						sessionContext.hasPermission(Right.EnrollmentsShowExternalId),
						sessionContext.hasPermission(Right.CourseRequests),
						sessionContext.hasPermission(Right.SchedulingAssistant),
						getMyStudents(sessionId)).withFilter(filter)
						.withPermissions(getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdmin),
								getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdvisor),
								getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyMyStudents),
								getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyAllStudents),
								getSessionContext().hasPermission(Right.StudentSchedulingChangeStudentStatus) || getSessionContext().hasPermission(Right.StudentSchedulingEmailStudent)),
						currentUser());
			} else {
				getSessionContext().checkPermission(Right.StudentSectioningSolverDashboard);
				OnlineSectioningServer server = getStudentSolver();
				if (server == null) 
					throw new SectioningException(MSG.exceptionNoSolver());
				
				if (getSessionContext().isAuthenticated())
					getSessionContext().getUser().setProperty("SectioningStatus.LastStatusQuery", query);
				
				return server.execute(server.createAction(FindEnrollmentAction.class).withParams(
						query, courseId, classId, false,
						sessionContext.hasPermission(Right.EnrollmentsShowExternalId), false, true,
						getMyStudents(server.getAcademicSession().getUniqueId())).withFilter(filter)
						.withPermissions(getSessionContext().hasPermissionAnySession(server.getAcademicSession().getUniqueId(), Right.StudentSchedulingAdmin),
								getSessionContext().hasPermissionAnySession(server.getAcademicSession().getUniqueId(), Right.StudentSchedulingAdvisor),
								getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyMyStudents),
								getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyAllStudents),
								getSessionContext().hasPermission(Right.StudentSchedulingChangeStudentStatus) || getSessionContext().hasPermission(Right.StudentSchedulingEmailStudent)),
						currentUser());
			}
		} catch (AccessDeniedException e) {
			throw e;
		} catch (PageAccessException e) {
			throw e;
		} catch (SectioningException e) {
			throw e;
		} catch  (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new SectioningException(MSG.exceptionUnknown(e.getMessage()), e);
		}
	}
}
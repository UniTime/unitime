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
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SectioningServices.FindStudentInfosRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.FindStudentInfosResponse;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.server.DatabaseServer;
import org.unitime.timetable.onlinesectioning.status.FindStudentInfoAction;
import org.unitime.timetable.onlinesectioning.status.db.DbFindStudentInfoAction;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;

@GwtRpcImplements(FindStudentInfosRequest.class)
public class FindStudentInfosBackend extends DashboardBackend implements GwtRpcImplementation<FindStudentInfosRequest, FindStudentInfosResponse> {
	@Override
	public FindStudentInfosResponse execute(FindStudentInfosRequest request, SessionContext context) {
		return new FindStudentInfosResponse().forValue(findStudentInfos(
				request.getOnline(), request.getQuery(), request.getFilter()
				));
	}
	
	protected List<ClassAssignmentInterface.StudentInfo> findStudentInfos(boolean online, String query, SectioningStatusFilterRpcRequest filter) throws SectioningException, PageAccessException {
		try {
			if (filter != null && sessionContext.isAuthenticated()) {
				filter.setOption("user", sessionContext.getUser().getExternalUserId());
				if (sessionContext.getUser().getCurrentAuthority() != null)
					filter.setOption("role", sessionContext.getUser().getCurrentAuthority().getRole());
			}
			if (online) {
				Long sessionId = getStatusPageSessionId();
				getSessionContext().checkPermission(sessionId, Right.SchedulingDashboard);
				
				OnlineSectioningServer server = getServerInstance(sessionId, true);
				if (server == null)
					throw new SectioningException(MSG.exceptionBadSession());
				
				if (server instanceof DatabaseServer) {
					return server.execute(server.createAction(DbFindStudentInfoAction.class).withParams(
							query,
							getCoordinatingCourses(sessionId),
							query.matches("(?i:.*consent:[ ]?(todo|\\\"to do\\\").*)") ? getApprovableCourses(sessionId) : null,
									getMyStudents(sessionId),
							getSubjectAreas(),
							sessionContext.hasPermission(Right.EnrollmentsShowExternalId),
							sessionContext.hasPermission(Right.CourseRequests),
							sessionContext.hasPermission(Right.SchedulingAssistant))
							.withFilter(filter)
							.withPermissions(getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdmin),
									getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdvisor),
									getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyMyStudents),
									getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyAllStudents),
									getSessionContext().hasPermission(Right.StudentSchedulingChangeStudentStatus) || getSessionContext().hasPermission(Right.StudentSchedulingEmailStudent)),
							currentUser()
					);
				}
				
				return server.execute(server.createAction(FindStudentInfoAction.class).withParams(
						query,
						getCoordinatingCourses(sessionId),
						query.matches("(?i:.*consent:[ ]?(todo|\\\"to do\\\").*)") ? getApprovableCourses(sessionId) : null,
						getMyStudents(sessionId),
						getSubjectAreas(),
						sessionContext.hasPermission(Right.EnrollmentsShowExternalId),
						sessionContext.hasPermission(Right.CourseRequests),
						sessionContext.hasPermission(Right.SchedulingAssistant))
						.withFilter(filter)
						.withPermissions(getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdmin),
								getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdvisor),
								getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyMyStudents),
								getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyAllStudents),
								getSessionContext().hasPermission(Right.StudentSchedulingChangeStudentStatus) || getSessionContext().hasPermission(Right.StudentSchedulingEmailStudent)),
						currentUser()
				);
			} else {
				getSessionContext().checkPermission(Right.StudentSectioningSolverDashboard);
				OnlineSectioningServer server = getStudentSolver();
				if (server == null) 
					throw new SectioningException(MSG.exceptionNoSolver());

				return server.execute(server.createAction(FindStudentInfoAction.class).withParams(query, null, null, getMyStudents(server.getAcademicSession().getUniqueId()), getSubjectAreas(),
						sessionContext.hasPermission(Right.EnrollmentsShowExternalId), false, true).withFilter(filter)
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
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
import org.unitime.timetable.defaults.CommonValues;
import org.unitime.timetable.defaults.UserProperty;
import org.unitime.timetable.gwt.client.sectioning.SectioningStatusFilterBox.SectioningStatusFilterRpcRequest;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.EnrollmentInfo;
import org.unitime.timetable.gwt.shared.SectioningServices.FindEnrollmentInfosRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.FindEnrollmentInfosResponse;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.server.DatabaseServer;
import org.unitime.timetable.onlinesectioning.status.FindEnrollmentInfoAction;
import org.unitime.timetable.onlinesectioning.status.db.DbFindEnrollmentInfoAction;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;

@GwtRpcImplements(FindEnrollmentInfosRequest.class)
public class FindEnrollmentInfosBackend extends DashboardBackend implements GwtRpcImplementation<FindEnrollmentInfosRequest, FindEnrollmentInfosResponse> {
	@Override
	public FindEnrollmentInfosResponse execute(FindEnrollmentInfosRequest request, SessionContext context) {
		return new FindEnrollmentInfosResponse().forValue(findEnrollmentInfos(
				request.getOnline(),
				request.getQuery(),
				request.getFilter(),
				request.getCourseId()));
	}
	
	protected List<EnrollmentInfo> findEnrollmentInfos(boolean online, String query, SectioningStatusFilterRpcRequest filter, Long courseId) throws SectioningException, PageAccessException {
		try {
			if (filter != null && sessionContext.isAuthenticated()) {
				filter.setOption("user", sessionContext.getUser().getExternalUserId());
				if (sessionContext.getUser().getCurrentAuthority() != null)
					filter.setOption("role", sessionContext.getUser().getCurrentAuthority().getRole());
			}
			if (online) {
				final Long sessionId = getStatusPageSessionId();
				getSessionContext().checkPermission(sessionId, Right.SchedulingDashboard);
				
				OnlineSectioningServer server = getServerInstance(sessionId, true);
				if (server == null)
					throw new SectioningException(MSG.exceptionBadSession());
				
				if (server instanceof DatabaseServer) {
					return server.execute(server.createAction(DbFindEnrollmentInfoAction.class).withParams(
							query,
							courseId,
							getCoordinatingCourses(sessionId),
							query.matches("(?i:.*consent:[ ]?(todo|\\\"to do\\\").*)") ? getApprovableCourses(sessionId) : null,
							getMyStudents(sessionId),
							getSubjectAreas())
							.showUnmatchedClasses(CommonValues.Yes.eq(UserProperty.StudentDashboardShowUnmatchedClasses.get(sessionContext.getUser())))
							.showUnmatchedCourses(CommonValues.Yes.eq(UserProperty.StudentDashboardShowUnmatchedCourses.get(sessionContext.getUser())))
							.withFilter(filter), currentUser()
					);	
				}
							
				return server.execute(server.createAction(FindEnrollmentInfoAction.class).withParams(
						query,
						courseId,
						getCoordinatingCourses(sessionId),
						query.matches("(?i:.*consent:[ ]?(todo|\\\"to do\\\").*)") ? getApprovableCourses(sessionId) : null,
						getMyStudents(sessionId),
						getSubjectAreas())
						.showUnmatchedClasses(CommonValues.Yes.eq(UserProperty.StudentDashboardShowUnmatchedClasses.get(sessionContext.getUser())))
						.withFilter(filter), currentUser()
				);				
			} else {
				getSessionContext().checkPermission(Right.StudentSectioningSolverDashboard);
				OnlineSectioningServer server = getStudentSolver();
				if (server == null) 
					throw new SectioningException(MSG.exceptionNoSolver());

				return server.execute(server.createAction(FindEnrollmentInfoAction.class)
						.withParams(query, courseId, null, null, getMyStudents(server.getAcademicSession().getUniqueId()), getSubjectAreas())
						.showUnmatchedClasses(CommonValues.Yes.eq(UserProperty.StudentDashboardShowUnmatchedClasses.get(sessionContext.getUser())))
						.withFilter(filter), currentUser());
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
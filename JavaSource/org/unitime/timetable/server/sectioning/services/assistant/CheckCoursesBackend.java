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
import org.unitime.timetable.gwt.shared.CourseRequestInterface.CheckCoursesResponse;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.RequestedCourse;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck.EligibilityFlag;
import org.unitime.timetable.gwt.shared.SectioningServices.CheckCoursesRequest;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.dao.CourseOfferingDAO;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.basic.CheckCourses;
import org.unitime.timetable.onlinesectioning.custom.CustomCourseRequestsValidationHolder;
import org.unitime.timetable.onlinesectioning.model.XCourse;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.CourseMatcher;

@GwtRpcImplements(CheckCoursesRequest.class)
public class CheckCoursesBackend extends AssistantBackend implements GwtRpcImplementation<CheckCoursesRequest, CheckCoursesResponse> {
	@Override
	public CheckCoursesResponse execute(CheckCoursesRequest request, SessionContext context) {
		return checkCourses(request.getRequest());
	}
	
	protected CheckCoursesResponse checkCourses(CourseRequestInterface request) throws SectioningException, PageAccessException {
		try {
			checkContext(request);
			if (request.getAcademicSessionId() == null) throw new SectioningException(MSG.exceptionNoAcademicSession());
			
			if (!request.isOnline()) {
				OnlineSectioningServer server = getStudentSolver();
				if (server == null) 
					throw new SectioningException(MSG.exceptionNoSolver());
				return server.execute(server.createAction(CheckCourses.class).forRequest(request), currentUser(request));
			}
			
			if (!request.isSectioning()) {
				if (request.getStudentId() == null) throw new PageAccessException(MSG.exceptionNoStudent());
				getSessionContext().checkPermissionAnyAuthority(request.getStudentId(), "Student", Right.StudentSchedulingCanRegister);
				EligibilityCheck last = getLastEligibilityCheck(request);
				if (last != null && !last.hasFlag(EligibilityFlag.CAN_REGISTER))
					throw new SectioningException(last.hasMessage() ? last.getMessage() : MSG.exceptionInsufficientPrivileges());
			}
			
			OnlineSectioningServer server = getServerInstance(request.getAcademicSessionId(), false);
			if (server == null) {
				if (!request.isSectioning() && CustomCourseRequestsValidationHolder.hasProvider()) {
					OnlineSectioningServer dummy = getServerInstance(request.getAcademicSessionId(), true);
					return dummy.execute(dummy.createAction(CheckCourses.class).forRequest(request).withMatcher(getCourseMatcher(request, server)).withCustomValidation(true), currentUser(request));
				}
				org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
				CheckCoursesResponse response = new CheckCoursesResponse();
				CourseMatcher matcher = getCourseMatcher(request, server);
				for (CourseRequestInterface.Request cr: request.getCourses()) {
					if (cr.hasRequestedCourse()) {
						for (RequestedCourse rc: cr.getRequestedCourse())
							if (rc.isCourse() && lookupCourse(hibSession, request.getAcademicSessionId(), request.getStudentId(), rc, matcher) == null) {
								response.addError(rc.getCourseId(), rc.getCourseName(), "NOT_FOUND", MSG.validationCourseNotExists(rc.getCourseName()));
								response.setErrorMessage(MSG.validationCourseNotExists(rc.getCourseName()));
							}
					}
				}
				for (CourseRequestInterface.Request cr: request.getAlternatives()) {
					if (cr.hasRequestedCourse()) {
						for (RequestedCourse rc: cr.getRequestedCourse())
							if (rc.isCourse() && lookupCourse(hibSession, request.getAcademicSessionId(), request.getStudentId(), rc, matcher) == null) {
								response.addError(rc.getCourseId(), rc.getCourseName(), "NOT_FOUND", MSG.validationCourseNotExists(rc.getCourseName()));
								response.setErrorMessage(MSG.validationCourseNotExists(rc.getCourseName()));
							}
					}
				}
				return response;
			} else {
				return server.execute(server.createAction(CheckCourses.class).forRequest(request).withMatcher(getCourseMatcher(request, server)).withCustomValidation(!request.isSectioning()), currentUser(request));
			}
		} catch (AccessDeniedException e) {
			throw e;
		} catch (PageAccessException e) {
			throw e;
		} catch (SectioningException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new SectioningException(MSG.exceptionSectioningFailed(e.getMessage()), e);
		}
	}
	
	protected CourseOffering lookupCourse(org.hibernate.Session hibSession, Long sessionId, Long studentId, RequestedCourse rc, CourseMatcher courseMatcher) {
		if (rc.hasCourseId()) {
			CourseOffering co = CourseOfferingDAO.getInstance().get(rc.getCourseId(), hibSession);
			if (courseMatcher != null && !courseMatcher.match(new XCourse(co))) return null;
			return co;
		}
		if (rc.hasCourseName())
			return lookupCourse(hibSession, sessionId, studentId, rc.getCourseName(), courseMatcher);
		return null;
	}	
}
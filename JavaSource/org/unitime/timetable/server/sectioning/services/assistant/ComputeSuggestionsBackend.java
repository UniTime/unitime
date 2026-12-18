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

import java.util.Collection;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface;
import org.unitime.timetable.gwt.shared.CourseRequestInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.ClassAssignment;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.CourseAssignment;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck;
import org.unitime.timetable.gwt.shared.SectioningServices.ComputeSuggestionsRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ComputeSuggestionsResponse;
import org.unitime.timetable.model.FixedCreditUnitConfig;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.model.XCourseId;
import org.unitime.timetable.onlinesectioning.solver.ComputeSuggestionsAction;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;

@GwtRpcImplements(ComputeSuggestionsRequest.class)
public class ComputeSuggestionsBackend extends AssistantBackend implements GwtRpcImplementation<ComputeSuggestionsRequest, ComputeSuggestionsResponse> {
	@Override
	public ComputeSuggestionsResponse execute(ComputeSuggestionsRequest request, SessionContext context) {
		return new ComputeSuggestionsResponse().forValue(computeSuggestions(
				request.getRequest(),
				request.getCurrentAssignment(),
				request.getSelectedAssignment(),
				request.getFilter()));
	}
	
	protected Collection<ClassAssignmentInterface> computeSuggestions(CourseRequestInterface request, Collection<ClassAssignmentInterface.ClassAssignment> currentAssignment, int selectedAssignmentIndex, String filter) throws SectioningException, PageAccessException {
		try {
			checkContext(request);
			if (!request.isOnline()) {
				OnlineSectioningServer server = getStudentSolver();
				if (server == null) 
					throw new SectioningException(MSG.exceptionNoSolver());
				
				ClassAssignmentInterface.ClassAssignment selectedAssignment = null;
				if (selectedAssignmentIndex >= 0) {
					selectedAssignment = ((List<ClassAssignmentInterface.ClassAssignment>)currentAssignment).get(selectedAssignmentIndex);
				} else if (request.getLastCourse() != null) {
					XCourseId course = server.getCourse(request.getLastCourse().getCourseId(), request.getLastCourse().getCourseName());
					if (course == null) throw new SectioningException(MSG.exceptionCourseDoesNotExist(request.getLastCourse().getCourseName()));
					selectedAssignment = new ClassAssignmentInterface.ClassAssignment();
					selectedAssignment.setCourseId(course.getCourseId());
				}
				
				Collection<ClassAssignmentInterface> ret = server.execute(server.createAction(ComputeSuggestionsAction.class).forRequest(request).withAssignment(currentAssignment).withSelection(selectedAssignment).withFilter(filter), currentUser(request));
				if (ret != null) {
					for (ClassAssignmentInterface ca: ret)
						ca.setCanEnroll(request.getStudentId() != null);
				}
				return ret;
			}
			
			OnlineSectioningServer server = getServerInstance(request.getAcademicSessionId(), true);
			if (server == null) throw new SectioningException(MSG.exceptionNoServerForSession());
			ClassAssignmentInterface.ClassAssignment selectedAssignment = null;
			if (selectedAssignmentIndex >= 0) {
				selectedAssignment = ((List<ClassAssignmentInterface.ClassAssignment>)currentAssignment).get(selectedAssignmentIndex);
			} else if (request.getLastCourse() != null) {
				XCourseId course = server.getCourse(request.getLastCourse().getCourseId(), request.getLastCourse().getCourseName());
				if (course == null) throw new SectioningException(MSG.exceptionCourseDoesNotExist(request.getLastCourse().getCourseName()));
				selectedAssignment = new ClassAssignmentInterface.ClassAssignment();
				selectedAssignment.setCourseId(course.getCourseId());
			}
			Collection<ClassAssignmentInterface> ret = server.execute(server.createAction(ComputeSuggestionsAction.class)
					.forRequest(request).withAssignment(currentAssignment).withSelection(selectedAssignment).withFilter(filter)
					.withCanRequire(request.getStudentId() == null || getSessionContext().hasPermissionAnyAuthority(request.getStudentId(), "Student", Right.StudentSchedulingCanRequirePreferences)),
					currentUser(request));
			if (ret != null) {
				boolean canEnroll = server.getAcademicSession().isSectioningEnabled() && request.getStudentId() != null;
				for (ClassAssignmentInterface ca: ret)
					ca.setCanEnroll(canEnroll);
			}
			EligibilityCheck last = getLastEligibilityCheck(request);
			if (ret != null && last != null && last.hasCreditHours())
				for (ClassAssignmentInterface suggestion: ret)
					for (CourseAssignment ca: suggestion.getCourseAssignments())
						for (ClassAssignment a: ca.getClassAssignments()) {
							Float credit = last.getCreditHour(a);
							a.setCreditHour(credit);
							if (credit != null) a.setCredit(FixedCreditUnitConfig.formatCredit(credit));
						}
			return ret;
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
}
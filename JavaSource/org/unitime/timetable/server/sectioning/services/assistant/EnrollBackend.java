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

import java.util.List;

import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface;
import org.unitime.timetable.gwt.shared.CourseRequestInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.ClassAssignment;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.CourseAssignment;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck.EligibilityFlag;
import org.unitime.timetable.gwt.shared.SectioningServices.EnrollRequest;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.updates.EnrollStudent;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.solver.studentsct.BatchEnrollStudent;

@GwtRpcImplements(EnrollRequest.class)
public class EnrollBackend extends AssistantBackend implements GwtRpcImplementation<EnrollRequest, ClassAssignmentInterface> {
	@Override
	public ClassAssignmentInterface execute(EnrollRequest request, SessionContext context) {
		return enroll(request.getRequest(), request.getCurrentAssignment());
	}
	
	protected ClassAssignmentInterface enroll(CourseRequestInterface request, List<ClassAssignmentInterface.ClassAssignment> currentAssignment) throws SectioningException, PageAccessException {
		checkContext(request);
		if (request.getStudentId() == null) throw new PageAccessException(MSG.exceptionNoStudent());
		
		Long sessionId = canEnroll(request);
		if (!request.getAcademicSessionId().equals(sessionId))
			throw new SectioningException(MSG.exceptionBadSession());
		
		EligibilityCheck last = getLastEligibilityCheck(request);

		if (!request.isOnline()) {
			OnlineSectioningServer server = getStudentSolver();
			if (server == null) 
				throw new SectioningException(MSG.exceptionNoSolver());

			return server.execute(server.createAction(BatchEnrollStudent.class).forStudent(request.getStudentId())
					.withRequest(request).withAssignment(currentAssignment)
					.withWaitListCheck(last != null && last.hasFlag(EligibilityFlag.WAIT_LIST_VALIDATION)), currentUser(request));
		}
		
		OnlineSectioningServer server = getServerInstance(request.getAcademicSessionId(), false);
		if (server == null) throw new SectioningException(MSG.exceptionBadStudentId());
		if (!server.getAcademicSession().isSectioningEnabled())
			throw new SectioningException(MSG.exceptionNotSupportedFeature());
		
		ClassAssignmentInterface ret = server.execute(server.createAction(EnrollStudent.class).forStudent(request.getStudentId())
				.withRequest(request).withAssignment(currentAssignment)
				.withWaitListCheck(last != null && last.hasFlag(EligibilityFlag.WAIT_LIST_VALIDATION)), currentUser(request));
		
		if (ret != null && last != null) {
			for (CourseAssignment ca: ret.getCourseAssignments())
				for (ClassAssignment a: ca.getClassAssignments()) {
					if (a.getGradeMode() != null)
						last.addGradeMode(a.getExternalId(), a.getGradeMode().getCode(), a.getGradeMode().getLabel(), a.getGradeMode().isHonor());
					if (a.getCreditHour() != null)
						last.addCreditHour(a.getExternalId(), a.getCreditHour());
				}
			last.setCurrentCredit(ret.getCurrentCredit());
		}
		
		return ret;
	}
}
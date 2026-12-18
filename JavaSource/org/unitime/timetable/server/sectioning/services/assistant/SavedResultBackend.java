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

import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.ClassAssignment;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.CourseAssignment;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.GradeMode;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.WaitListMode;
import org.unitime.timetable.gwt.shared.SectioningServices.SavedResultRequest;
import org.unitime.timetable.model.FixedCreditUnitConfig;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.basic.GetAssignment;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(SavedResultRequest.class)
public class SavedResultBackend extends AssistantBackend implements GwtRpcImplementation<SavedResultRequest, ClassAssignmentInterface> {
	@Override
	public ClassAssignmentInterface execute(SavedResultRequest request, SessionContext context) {
		return savedResult(request.getCx());
	}
	
	protected ClassAssignmentInterface savedResult(StudentSectioningContext cx) throws SectioningException, PageAccessException {
		checkContext(cx);
		if (cx.isOnline()) {
			OnlineSectioningServer server = getServerInstance(cx.getSessionId() == null ? canEnroll(cx) : cx.getSessionId(), false);
			ClassAssignmentInterface ret = server.execute(server.createAction(GetAssignment.class).forStudent(cx.getStudentId()), currentUser(cx));
			
			EligibilityCheck last = getLastEligibilityCheck(cx);
			if (ret != null && last != null && last.hasGradeModes())
				for (CourseAssignment ca: ret.getCourseAssignments())
					for (ClassAssignment a: ca.getClassAssignments()) {
						GradeMode m = last.getGradeMode(a);
						if (m != null) a.setGradeMode(m);
					}
			if (ret != null && last != null && last.hasCreditHours())
				for (CourseAssignment ca: ret.getCourseAssignments())
					for (ClassAssignment a: ca.getClassAssignments()) {
						Float credit = last.getCreditHour(a);
						a.setCreditHour(credit);
						if (credit != null) a.setCredit(FixedCreditUnitConfig.formatCredit(credit));
					}
			
			return ret;
		} else {
			OnlineSectioningServer server = getStudentSolver();
			if (server == null) 
				throw new SectioningException(MSG.exceptionNoSolver());
			
			ClassAssignmentInterface ret = server.execute(server.createAction(GetAssignment.class).forStudent(cx.getStudentId()).withWaitListMode(WaitListMode.NoSubs), currentUser(cx));
			if (ret != null)
				ret.setCanEnroll(cx.getStudentId() != null);
			
			return ret;
		}
	}
}
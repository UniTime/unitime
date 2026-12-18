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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.CourseAssignment;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.Request;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.SectioningServices.GetCoursesFromRequestRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.GetCoursesFromRequestResponse;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.InstrOfferingConfig;
import org.unitime.timetable.model.OverrideType;
import org.unitime.timetable.model.dao.CourseOfferingDAO;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.basic.ListCourseOfferings;
import org.unitime.timetable.onlinesectioning.server.DatabaseServer;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(GetCoursesFromRequestRequest.class)
public class GetCoursesFromRequestBackend extends SectioningBackend implements GwtRpcImplementation<GetCoursesFromRequestRequest, GetCoursesFromRequestResponse> {
	@Override
	public GetCoursesFromRequestResponse execute(GetCoursesFromRequestRequest request, SessionContext context) {
		return new GetCoursesFromRequestResponse().forValue(getCoursesFromRequest(request.getCx(), request.getQuery()));
	}
	
	protected Collection<CourseAssignment> getCoursesFromRequest(StudentSectioningContext cx, Request query) throws SectioningException, PageAccessException {
		checkContext(cx);
		if (cx.getSessionId()==null) throw new SectioningException(MSG.exceptionNoAcademicSession());
		
		OnlineSectioningServer server = getServerInstance(cx.getSessionId(), false);
		
		if (server == null || server instanceof DatabaseServer) {
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			List<OverrideType> overrides = hibSession.createQuery("from OverrideType order by label", OverrideType.class).setCacheable(true).list();
			
			ArrayList<ClassAssignmentInterface.CourseAssignment> results = new ArrayList<ClassAssignmentInterface.CourseAssignment>();
			
			for (Long courseId: query.getCourseIds()) {
				CourseOffering c = CourseOfferingDAO.getInstance().get(courseId);
				if (c == null) continue;
				CourseAssignment course = new CourseAssignment();
				course.setCourseId(c.getUniqueId());
				course.setSubject(c.getSubjectAreaAbbv());
				course.setCourseNbr(c.getCourseNbr());
				course.setTitle(c.getTitle());
				course.setNote(c.getScheduleBookNote());
				if (c.getCredit() != null) {
					course.setCreditText(c.getCredit().creditText());
					course.setCreditAbbv(c.getCredit().creditAbbv());
				}
				course.setTitle(c.getTitle());
				course.setHasUniqueName(true);
				course.setHasCrossList(c.getInstructionalOffering().hasCrossList());
				course.setCanWaitList(c.getInstructionalOffering().effectiveWaitList());
				course.setParentCourseId(c.getParentOffering() == null ? null : c.getParentOffering().getUniqueId());
				if (overrides != null && !overrides.isEmpty()) {
					for (OverrideType override: overrides)
						if (!c.getDisabledOverrides().contains(override))
							course.addOverride(override.getReference(), override.getLabel());
				}
				boolean unlimited = false;
				int courseLimit = 0;
				for (Iterator<InstrOfferingConfig> i = c.getInstructionalOffering().getInstrOfferingConfigs().iterator(); i.hasNext(); ) {
					InstrOfferingConfig cfg = i.next();
					if (cfg.isUnlimitedEnrollment()) unlimited = true;
					if (cfg.getLimit() != null) courseLimit += cfg.getLimit();
				}
				if (c.getReservation() != null)
					courseLimit = c.getReservation();
	            if (courseLimit >= 9999) unlimited = true;
				course.setLimit(unlimited ? -1 : courseLimit);
				course.setProjected(c.getProjectedDemand());
				course.setEnrollment(c.getEnrollment());
				course.setLastLike(c.getDemand());
				results.add(course);
				for (InstrOfferingConfig config: c.getInstructionalOffering().getInstrOfferingConfigs()) {
					if (config.getEffectiveInstructionalMethod() != null)
						course.addInstructionalMethod(config.getEffectiveInstructionalMethod().getUniqueId(), config.getEffectiveInstructionalMethod().getLabel());
					else
						course.setHasNoInstructionalMethod(true);
				}
			}
			return results;
		} else {
			Collection<ClassAssignmentInterface.CourseAssignment> results = null;
			try {
				results = server.execute(server.createAction(ListCourseOfferings.class).forRequest(query).forStudent(cx.getStudentId()), currentUser(cx));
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
			return results;
		}
	}
}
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
package org.unitime.timetable.server.curricula;

import java.util.ArrayList;
import java.util.Iterator;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.CourseAssignment;
import org.unitime.timetable.gwt.shared.CurriculumServices.ListCourseOfferingsRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.ListCourseOfferingsResponse;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.DepartmentStatusType;
import org.unitime.timetable.model.InstrOfferingConfig;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.permissions.Permission.PermissionDepartment;

@GwtRpcImplements(ListCourseOfferingsRequest.class)
public class ListCourseOfferingsBackend extends CurriculumBackend implements GwtRpcImplementation<ListCourseOfferingsRequest, ListCourseOfferingsResponse> {
	@Autowired PermissionDepartment permissionDepartment;
	
	@Override
	@PreAuthorize("checkPermission('CurriculumView') or checkPermission('Reservations')")
	public ListCourseOfferingsResponse execute(ListCourseOfferingsRequest request, SessionContext context) {
		try {
			String query = request.getQuery();
			Integer limit = request.getLimit();
			boolean includeNotOffered = request.getIncludeNotOffered();
			boolean checkDepartment = request.getCheckDepartment();
			sLog.debug("listCourseOfferings(query='" + query + "', limit=" + limit + ")");
			Long s0 = System.currentTimeMillis();
			ArrayList<ClassAssignmentInterface.CourseAssignment> results = new ArrayList<ClassAssignmentInterface.CourseAssignment>();
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			Long sessionId = getAcademicSessionId(context);
			try {
				for (CourseOffering c: hibSession.createQuery(
						"select c from CourseOffering c where " + (includeNotOffered ? "" : "c.instructionalOffering.notOffered = false and ") +
						"c.subjectArea.session.uniqueId = :sessionId and (" +
						"lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr) like :q || '%' or lower(c.courseNbr) like :q || '%' " +
						(query.length()>2 ? "or lower(c.title) like '%' || :q || '%'" : "") + ") " +
						"order by case " +
						"when lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr) like :q || '%' then 0 else 1 end," + // matches on course name first
						"c.subjectArea.subjectAreaAbbreviation, c.courseNbr", CourseOffering.class)
						.setParameter("q", query.toLowerCase())
						.setParameter("sessionId", sessionId)
						.setCacheable(true).setMaxResults(limit == null || limit < 0 || checkDepartment? Integer.MAX_VALUE : limit).list()) {
					if (checkDepartment && !permissionDepartment.check(context.getUser(), c.getDepartment(), DepartmentStatusType.Status.OwnerLimitedEdit, DepartmentStatusType.Status.ManagerLimitedEdit))
						continue;
					CourseAssignment course = new CourseAssignment();
					course.setCourseId(c.getUniqueId());
					course.setSubject(c.getSubjectAreaAbbv());
					course.setCourseNbr(c.getCourseNbr());
					course.setNote(c.getScheduleBookNote());
					course.setTitle(c.getTitle());
					if (c.getCredit() != null) {
						course.setCreditText(c.getCredit().creditText());
						course.setCreditAbbv(c.getCredit().creditAbbv());
					}
					course.setHasUniqueName(true);
					course.setHasCrossList(c.getInstructionalOffering().hasCrossList());
					course.setCanWaitList(c.getInstructionalOffering().effectiveWaitList());
					course.setParentCourseId(c.getParentOffering() == null ? null : c.getParentOffering().getUniqueId());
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
				}
			} finally {
				hibSession.close();
			}
			sLog.debug("Found " + results.size() + " course offerings  (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return new ListCourseOfferingsResponse().forValue(results);
		} catch (PageAccessException e) {
			throw e;
		} catch (CurriculaException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new CurriculaException(e.getMessage());
		}
	}
}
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
package org.unitime.timetable.server.reservation;

import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.ReservationException;
import org.unitime.timetable.gwt.shared.ReservationServices.GetOfferingByCourseNameRequest;
import org.unitime.timetable.gwt.shared.ReservationServices.GetOfferingByCourseNameResponse;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.dao.ReservationDAO;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(GetOfferingByCourseNameRequest.class)
public class GetOfferingByCourseNameBackend extends ReservationBackend implements GwtRpcImplementation<GetOfferingByCourseNameRequest, GetOfferingByCourseNameResponse> {
	@Override
	@PreAuthorize("checkPermission('Reservations')")
	public GetOfferingByCourseNameResponse execute(GetOfferingByCourseNameRequest request, SessionContext context) {
		try {
			org.hibernate.Session hibSession = ReservationDAO.getInstance().getSession();
			try {
				String courseName = request.getCourse();
				CourseOffering co = getCourse(hibSession, courseName, context);
				if (co == null) { throw new ReservationException(MESSAGES.errorCourseDoesNotExist(courseName)); }
				return new GetOfferingByCourseNameResponse().forValue(convert(co.getInstructionalOffering(), co.getUniqueId(), context, hibSession));
			} finally {
				hibSession.close();
			}
		} catch (PageAccessException e) {
			throw e;
		} catch (ReservationException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new ReservationException(e.getMessage());
		}
	}
	
	private CourseOffering getCourse(org.hibernate.Session hibSession, String courseName, SessionContext context) {
		for (CourseOffering co: hibSession.createQuery(
				"select c from CourseOffering c where " +
				"c.subjectArea.session.uniqueId = :sessionId and " +
				"lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr) = :course", CourseOffering.class)
				.setParameter("course", courseName.toLowerCase())
				.setParameter("sessionId", getAcademicSessionId(context))
				.setCacheable(true).setMaxResults(1).list()) {
			return co;
		}
		return null;
	}
}
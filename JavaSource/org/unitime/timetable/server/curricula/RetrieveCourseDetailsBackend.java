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

import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumServices.RetrieveCourseDetailsRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.RetrieveCourseDetailsResponse;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.onlinesectioning.AcademicSessionInfo;
import org.unitime.timetable.onlinesectioning.custom.CourseDetailsProvider;
import org.unitime.timetable.onlinesectioning.custom.DefaultCourseDetailsProvider;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(RetrieveCourseDetailsRequest.class)
public class RetrieveCourseDetailsBackend extends CurriculumBackend implements GwtRpcImplementation<RetrieveCourseDetailsRequest, RetrieveCourseDetailsResponse> {
	private CourseDetailsProvider iCourseDetailsProvider;
	
	@Override
	@PreAuthorize("checkPermission('CurriculumView') or checkPermission('Reservations')")
	public RetrieveCourseDetailsResponse execute(RetrieveCourseDetailsRequest request, SessionContext context) {
		try {
			String course = request.getCourse();
			sLog.debug("retrieveCourseDetails(course='" + course + "')");
			Long s0 = System.currentTimeMillis();
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			try {
				CourseOffering courseOffering = getCourse(hibSession, course, getAcademicSessionId(context));
				if (courseOffering == null) throw new CurriculaException(MESSAGES.errorCourseDoesNotExist(course));
				String details = getCourseDetailsProvider().getDetails(
						new AcademicSessionInfo(courseOffering.getSubjectArea().getSession()),
						courseOffering.getSubjectAreaAbbv(), courseOffering.getCourseNbr());
				sLog.debug("Details of length " + details.length() + " retrieved (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
				return new RetrieveCourseDetailsResponse().forValue(details);
			} finally {
				hibSession.close();
			}
		} catch (PageAccessException e) {
			throw e;
		} catch (CurriculaException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new CurriculaException(e.getMessage());
		}
	}
	
	private CourseDetailsProvider getCourseDetailsProvider() {
		if (iCourseDetailsProvider == null) {
			try {
				String providerClass = ApplicationProperty.CustomizationCourseDetails.value();
				if (providerClass != null)
					iCourseDetailsProvider = (CourseDetailsProvider)Class.forName(providerClass).getDeclaredConstructor().newInstance();
			} catch (Exception e) {
				sLog.warn("Failed to initialize course detail provider: " + e.getMessage());
				iCourseDetailsProvider = new DefaultCourseDetailsProvider();
			}
		}
		return iCourseDetailsProvider;
	}
}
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
package org.unitime.timetable.server.sectioning.services.advising;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.client.GwtRpcResponseList;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.AcademicSessionProvider;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SectioningServices.GetStudentSessionsRequest;
import org.unitime.timetable.model.Session;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentAreaClassificationMajor;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.AcademicSessionInfo;
import org.unitime.timetable.onlinesectioning.custom.ExternalTermProvider;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(GetStudentSessionsRequest.class)
public class GetStudentSessionsBackend extends SectioningBackend implements GwtRpcImplementation<GetStudentSessionsRequest, GwtRpcResponseList<AcademicSessionProvider.AcademicSessionInfo>> {
	@Override
	public GwtRpcResponseList<AcademicSessionProvider.AcademicSessionInfo> execute(GetStudentSessionsRequest request, SessionContext context) {
		return getStudentSessions(request.getStudentExternalId());
	}
	
	protected GwtRpcResponseList<AcademicSessionProvider.AcademicSessionInfo> getStudentSessions(String studentExternalId) throws SectioningException, PageAccessException {
		GwtRpcResponseList<AcademicSessionProvider.AcademicSessionInfo> ret = new GwtRpcResponseList<AcademicSessionProvider.AcademicSessionInfo>();
		ExternalTermProvider extTerm = getExternalTermProvider();
		Set<Long> sessionIds = new HashSet<Long>();
		boolean preferStudentCampus = ApplicationProperty.StudentSchedulingPreferStudentCampus.isTrue();
		for (Student student: StudentDAO.getInstance().getSession().createQuery(
				"from Student where externalUniqueId = :id", Student.class)
				.setParameter("id", studentExternalId).setCacheable(true).list()) {
			Session session = student.getSession();
			if (session.getStatusType().isTestSession()) continue;
			if (session.getStatusType().canPreRegisterStudents() || session.getStatusType().canOnlineSectionStudents()) {
				if (!getSessionContext().hasPermissionAnySession(session, Right.AdvisorCourseRequests)) continue;
				AcademicSessionInfo info = new AcademicSessionInfo(session);
				String primaryCampus = null;
				if (preferStudentCampus) {
					StudentAreaClassificationMajor primary = student.getPrimaryAreaClasfMajor();
					primaryCampus = (primary == null || primary.getCampus() == null ? null : primary.getCampus().getReference());
				}
				ret.add(new AcademicSessionProvider.AcademicSessionInfo(
						session.getUniqueId(),
						session.getAcademicYear(), session.getAcademicTerm(), session.getAcademicInitiative(), session.effectiveCampus(),
						MSG.sessionName(session.getAcademicYear(), session.getAcademicTerm(), session.getAcademicInitiative()),
						session.getSessionBeginDateTime()
						)
						.setExternalCampus(extTerm == null ? null : extTerm.getExternalCampus(info))
						.setExternalTerm(extTerm == null ? null : extTerm.getExternalTerm(info))
						.setPrimary(preferStudentCampus && matchPrimaryCampus(session, primaryCampus))
						);
				sessionIds.add(session.getUniqueId());
			}
		}
		for (Student student: StudentDAO.getInstance().getSession().createQuery(
				"from Student s where s.externalUniqueId = :id and s.advisorCourseRequests is not empty", Student.class)
				.setParameter("id", studentExternalId)
				.setCacheable(true).list()) {
			Session session = student.getSession();
			if (session.getStatusType().isTestSession()) continue;
			if (sessionIds.contains(session.getUniqueId())) continue;
			if (!getSessionContext().hasPermissionAnySession(session, Right.AdvisorCourseRequests)) continue;
			AcademicSessionInfo info = new AcademicSessionInfo(session);
			String primaryCampus = null;
			if (preferStudentCampus) {
				StudentAreaClassificationMajor primary = student.getPrimaryAreaClasfMajor();
				primaryCampus = (primary == null || primary.getCampus() == null ? null : primary.getCampus().getReference());
			}
			ret.add(new AcademicSessionProvider.AcademicSessionInfo(
					session.getUniqueId(),
					session.getAcademicYear(), session.getAcademicTerm(), session.getAcademicInitiative(), session.effectiveCampus(),
					MSG.sessionName(session.getAcademicYear(), session.getAcademicTerm(), session.getAcademicInitiative()),
					session.getSessionBeginDateTime()
					)
					.setExternalCampus(extTerm == null ? null : extTerm.getExternalCampus(info))
					.setExternalTerm(extTerm == null ? null : extTerm.getExternalTerm(info))
					.setPrimary(preferStudentCampus && matchPrimaryCampus(session, primaryCampus))
					);
		}
		Collections.sort(ret);
		return ret;
	}
}
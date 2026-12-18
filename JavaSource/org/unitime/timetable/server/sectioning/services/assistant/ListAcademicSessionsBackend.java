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

import java.util.Collections;

import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.defaults.SessionAttribute;
import org.unitime.timetable.gwt.command.client.GwtRpcResponseList;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.server.UniTimePrincipal;
import org.unitime.timetable.gwt.shared.AcademicSessionProvider;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SectioningServices.ListAcademicSessionsRequest;
import org.unitime.timetable.model.Session;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentAreaClassificationMajor;
import org.unitime.timetable.model.StudentSectioningStatus;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.AcademicSessionInfo;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.custom.ExternalTermProvider;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(ListAcademicSessionsRequest.class)
public class ListAcademicSessionsBackend extends SectioningBackend implements GwtRpcImplementation<ListAcademicSessionsRequest, GwtRpcResponseList<AcademicSessionProvider.AcademicSessionInfo>> {
	@Override
	public GwtRpcResponseList<AcademicSessionProvider.AcademicSessionInfo> execute(ListAcademicSessionsRequest request, SessionContext context) {
		return listAcademicSessions(request.getSectioning());
	}
	
	public GwtRpcResponseList<AcademicSessionProvider.AcademicSessionInfo> listAcademicSessions(boolean sectioning) throws SectioningException, PageAccessException {
		GwtRpcResponseList<AcademicSessionProvider.AcademicSessionInfo> ret = new GwtRpcResponseList<AcademicSessionProvider.AcademicSessionInfo>();
		ExternalTermProvider extTerm = getExternalTermProvider();
		UniTimePrincipal principal = (UniTimePrincipal)getSessionContext().getAttribute(SessionAttribute.OnlineSchedulingUser);
		boolean preferStudentCampus = ApplicationProperty.StudentSchedulingPreferStudentCampus.isTrue();
		boolean mixModes = ApplicationProperty.StudentSchedulingSessionsMixModes.isTrue();
		if (sectioning || mixModes) {
			for (String s: solverServerService.getOnlineStudentSchedulingContainer().getSolvers()) {
				OnlineSectioningServer server = solverServerService.getOnlineStudentSchedulingContainer().getSolver(s);
				if (server == null || !server.isReady()) continue;
				Session session = SessionDAO.getInstance().get(Long.valueOf(s));
				AcademicSessionInfo info = server.getAcademicSession();
				String primaryCampus = null;
				if (principal != null) {
					Long studentId = principal.getStudentId(session.getUniqueId());
					if (studentId == null) continue;
					Student student = StudentDAO.getInstance().get(studentId);
					if (student == null) continue;
					if (preferStudentCampus) {
						StudentAreaClassificationMajor primary = student.getPrimaryAreaClasfMajor();
						primaryCampus = (primary == null || primary.getCampus() == null ? null : primary.getCampus().getReference());
					}
					StudentSectioningStatus status = student.getEffectiveStatus();
					if (status != null && !status.hasOption(StudentSectioningStatus.Option.enabled)
						&& (!getSessionContext().hasPermissionAnySession(session, Right.StudentSchedulingAdmin) || !status.hasOption(StudentSectioningStatus.Option.admin))
						&& (!getSessionContext().hasPermissionAnySession(session, Right.StudentSchedulingAdvisor) || !status.hasOption(StudentSectioningStatus.Option.advisor))
						) continue;
				} else {
					if (!getSessionContext().hasPermissionOtherAuthority(session, Right.SchedulingAssistant, getStudentAuthority(session))) continue;
					Long studentId = getStudentId(session.getUniqueId());
					if (studentId == null && !sectioning) continue;
					if (preferStudentCampus) {
						if (studentId != null) {
							Student student = StudentDAO.getInstance().get(studentId);
							StudentAreaClassificationMajor primary = (student == null ? null : student.getPrimaryAreaClasfMajor());
							primaryCampus = (primary == null || primary.getCampus() == null ? null : primary.getCampus().getReference());
						}
					}
				}
				ret.add(new AcademicSessionProvider.AcademicSessionInfo(
						session.getUniqueId(),
						session.getAcademicYear(), session.getAcademicTerm(), session.getAcademicInitiative(), session.effectiveCampus(),
						MSG.sessionName(session.getAcademicYear(), session.getAcademicTerm(), session.getAcademicInitiative()),
						session.getSessionBeginDateTime())
						.setExternalCampus(extTerm == null ? null : extTerm.getExternalCampus(info))
						.setExternalTerm(extTerm == null ? null : extTerm.getExternalTerm(info))
						.setPrimary(preferStudentCampus && matchPrimaryCampus(session, primaryCampus))
						.setSectioning(true)
						);
			}
		}
		if (!sectioning || mixModes) {
			for (Session session: SessionDAO.getInstance().findAll()) {
				if (session.getStatusType().isTestSession()) continue;
				if (session.getStatusType().canPreRegisterStudents()) {
					AcademicSessionInfo info = new AcademicSessionInfo(session);
					String primaryCampus = null;
					if (principal != null) {
						Long studentId = principal.getStudentId(session.getUniqueId());
						if (studentId == null) continue;
						Student student = StudentDAO.getInstance().get(studentId);
						if (student == null) continue;
						if (preferStudentCampus) {
							StudentAreaClassificationMajor primary = student.getPrimaryAreaClasfMajor();
							primaryCampus = (primary == null || primary.getCampus() == null ? null : primary.getCampus().getReference());
						}
						StudentSectioningStatus status = student.getEffectiveStatus();
						if (status != null && !status.hasOption(StudentSectioningStatus.Option.regenabled)
							&& (!getSessionContext().hasPermissionAnySession(session, Right.StudentSchedulingAdmin) || !status.hasOption(StudentSectioningStatus.Option.regadmin))
							&& (!getSessionContext().hasPermissionAnySession(session, Right.StudentSchedulingAdvisor) || !status.hasOption(StudentSectioningStatus.Option.regadvisor))
							) continue;
					} else {
						if (!getSessionContext().hasPermissionOtherAuthority(session, Right.CourseRequests, getStudentAuthority(session))) continue;
						Long studentId = getStudentId(session.getUniqueId());
						if (studentId == null && sectioning) continue;
						if (preferStudentCampus) {
							if (studentId != null) {
								Student student = StudentDAO.getInstance().get(studentId);
								StudentAreaClassificationMajor primary = (student == null ? null : student.getPrimaryAreaClasfMajor());
								primaryCampus = (primary == null || primary.getCampus() == null ? null : primary.getCampus().getReference());
							}
						}
					}
					ret.add(new AcademicSessionProvider.AcademicSessionInfo(
							session.getUniqueId(),
							session.getAcademicYear(), session.getAcademicTerm(), session.getAcademicInitiative(), session.effectiveCampus(),
							MSG.sessionName(session.getAcademicYear(), session.getAcademicTerm(), session.getAcademicInitiative()),
							session.getSessionBeginDateTime()
							)
							.setExternalCampus(extTerm == null ? null : extTerm.getExternalCampus(info))
							.setExternalTerm(extTerm == null ? null : extTerm.getExternalTerm(info))
							.setOnline(false)
							.setPrimary(preferStudentCampus && matchPrimaryCampus(session, primaryCampus))
							.setSectioning(false)
							);
				}
			}
		}
		if (ret.isEmpty()) {
			throw new SectioningException(MSG.exceptionNoSuitableAcademicSessions());
		}
		Collections.sort(ret);
		return ret;
	}
}
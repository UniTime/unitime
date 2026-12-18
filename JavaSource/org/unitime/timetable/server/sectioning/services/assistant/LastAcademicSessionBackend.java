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

import org.unitime.timetable.defaults.SessionAttribute;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.AcademicSessionProvider;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SectioningServices.LastAcademicSessionRequest;
import org.unitime.timetable.model.Session;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.onlinesectioning.AcademicSessionInfo;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.custom.ExternalTermProvider;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(LastAcademicSessionRequest.class)
public class LastAcademicSessionBackend extends SectioningBackend implements GwtRpcImplementation<LastAcademicSessionRequest, AcademicSessionProvider.AcademicSessionInfo> {
	@Override
	public AcademicSessionProvider.AcademicSessionInfo execute(LastAcademicSessionRequest request, SessionContext context) {
		return lastAcademicSession(request.getSectioning());
	}
	
	protected AcademicSessionProvider.AcademicSessionInfo lastAcademicSession(boolean sectioning) throws SectioningException, PageAccessException {
		if (getSessionContext().isHttpSessionNew()) throw new PageAccessException(MSG.exceptionUserNotLoggedIn());
		Long sessionId = (Long)getSessionContext().getAttribute(SessionAttribute.OnlineSchedulingLastSession);
		if (sessionId == null) throw new SectioningException(MSG.exceptionNoAcademicSession());
		ExternalTermProvider extTerm = getExternalTermProvider();
		if (sectioning) {
			OnlineSectioningServer server = getServerInstance(sessionId, false);
			if (server == null) throw new SectioningException(MSG.exceptionNoServerForSession());
			AcademicSessionInfo s = server.getAcademicSession();
			if (s == null) throw new SectioningException(MSG.exceptionNoServerForSession());
			if (getSessionContext().getAttribute(SessionAttribute.OnlineSchedulingUser) == null)
				getSessionContext().checkPermissionOtherAuthority(s, Right.SchedulingAssistant, getStudentAuthority(s));
			return new AcademicSessionProvider.AcademicSessionInfo(
					s.getUniqueId(),
					s.getYear(), s.getTerm(), s.getCampus(), s.getSchedulingCampus(),
					MSG.sessionName(s.getYear(), s.getTerm(), s.getCampus()),
					s.getSessionBeginDate())
					.setExternalCampus(extTerm == null ? null : extTerm.getExternalCampus(s))
					.setExternalTerm(extTerm == null ? null : extTerm.getExternalTerm(s))
					.setSectioning(true);
		} else {
			Session session = SessionDAO.getInstance().get(sessionId);
			if (session == null || session.getStatusType().isTestSession())
				throw new SectioningException(MSG.exceptionNoSuitableAcademicSessions());
			if (!session.getStatusType().canPreRegisterStudents())
				throw new SectioningException(MSG.exceptionNoServerForSession());
			AcademicSessionInfo info = new AcademicSessionInfo(session);
			if (getSessionContext().getAttribute(SessionAttribute.OnlineSchedulingUser) == null)
				getSessionContext().checkPermissionOtherAuthority(session, Right.CourseRequests, getStudentAuthority(session));
			return new AcademicSessionProvider.AcademicSessionInfo(
					session.getUniqueId(),
					session.getAcademicYear(), session.getAcademicTerm(), session.getAcademicInitiative(), session.effectiveCampus(),
					MSG.sessionName(session.getAcademicYear(), session.getAcademicTerm(), session.getAcademicInitiative()),
					session.getSessionBeginDateTime())
					.setExternalCampus(extTerm == null ? null : extTerm.getExternalCampus(info))
					.setExternalTerm(extTerm == null ? null : extTerm.getExternalTerm(info))
					.setSectioning(false);
		}
	}
}
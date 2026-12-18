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

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.AdvisorNote;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.SectioningServices.LastAdvisorNotesRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.LastAdvisorNotesResponse;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.dao.AdvisorCourseRequestDAO;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(LastAdvisorNotesRequest.class)
public class LastAdvisorNotesBackend extends SectioningBackend implements GwtRpcImplementation<LastAdvisorNotesRequest, LastAdvisorNotesResponse> {
	@Override
	public LastAdvisorNotesResponse execute(LastAdvisorNotesRequest request, SessionContext context) {
		return new LastAdvisorNotesResponse().forValue(lastAdvisorNotes(request.getCx()));
	}
	
	protected List<AdvisorNote> lastAdvisorNotes(StudentSectioningContext cx) throws SectioningException, PageAccessException {
		checkContext(cx);
		getSessionContext().checkPermissionAnySession(cx.getAcademicSessionId(), Right.AdvisorCourseRequests);
		
		if (!ApplicationProperty.AdvisorCourseRequestsLastNotes.isTrue()) return null;
		
		List<AdvisorNote> ret = new ArrayList<AdvisorNote>();
		String defaultNote = ApplicationProperty.AdvisorCourseRequestsDefaultNote.valueOfSession(cx.getAcademicSessionId());
		Student student = (cx.getStudentId() == null ? null : StudentDAO.getInstance().get(cx.getStudentId()));
		
		List<Object[]> notes = AdvisorCourseRequestDAO.getInstance().getSession().createQuery(
				"select replace(acr.notes, acr.student.pin, '$PIN$'), count(acr), max(acr.timestamp) " +
				"from AdvisorCourseRequest acr where acr.priority = -1 and acr.changedBy = :externalId and acr.student.session.uniqueId = :sessionId " +
				"group by replace(acr.notes, acr.student.pin, '$PIN$') " +
				"order by max(acr.timestamp) desc", Object[].class)
				.setParameter("externalId", sessionContext.getUser().getExternalUserId())
				.setParameter("sessionId", cx.getAcademicSessionId())
				.setCacheable(false).setMaxResults(50).list();
		for (Object[] o: notes) {
			String note = (String)o[0];
			Integer count = ((Number)o[1]).intValue();
			Date ts = (Date)o[2];
			if (note == null || note.isEmpty()) continue;
			String dispNote = note;
			if (defaultNote != null && note.contains(defaultNote))
				dispNote = note.replace(defaultNote, "\u2026");
			if (defaultNote != null && note.contains(defaultNote.replace("\r", "")))
				dispNote = note.replace(defaultNote.replace("\r", ""), "\u2026");
			AdvisorNote an = new AdvisorNote();
			an.setCount(count);
			an.setDisplayString(dispNote.replace("$PIN$", "XXXXXX"));
			an.setReplaceString(note.replace("$PIN$", student == null || student.getPin() == null ? "XXXXXX" : student.getPin()));
			an.setTimeStamp(ts);
			ret.add(an);
		}
		
		return ret;
	}
}
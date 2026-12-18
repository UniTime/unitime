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
package org.unitime.timetable.server.sectioning.services.dashboard;

import org.springframework.security.access.AccessDeniedException;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SectioningServices.ChangeCriticalOverrideRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ChangeCriticalOverrideResponse;
import org.unitime.timetable.model.CourseDemand;
import org.unitime.timetable.model.dao.CourseDemandDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.updates.ReloadStudent;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(ChangeCriticalOverrideRequest.class)
public class ChangeCriticalOverrideBackend extends SectioningBackend implements GwtRpcImplementation<ChangeCriticalOverrideRequest, ChangeCriticalOverrideResponse> {
	@Override
	public ChangeCriticalOverrideResponse execute(ChangeCriticalOverrideRequest request, SessionContext context) {
		return new ChangeCriticalOverrideResponse().forValue(changeCriticalOverride(
				request.getStudentId(), request.getCourseId(), request.getCritical()
				));
	}
	
	protected Integer changeCriticalOverride(Long studentId, Long courseId, Integer critical) throws SectioningException, PageAccessException {
		getSessionContext().checkPermission(studentId, Right.StudentSchedulingChangeCriticalOverride);
		
		try {
			
			org.hibernate.Session hibSession = CourseDemandDAO.getInstance().getSession();
			CourseDemand cd = hibSession.createQuery(
					"select cr.courseDemand from CourseRequest cr where cr.courseOffering.uniqueId = :courseId and cr.courseDemand.student.uniqueId = :studentId", CourseDemand.class
					).setParameter("studentId", studentId).setParameter("courseId", courseId).setMaxResults(1).uniqueResult();
			if (cd == null) return null;
			
			cd.setCriticalOverride(critical);
			hibSession.persist(cd);
			hibSession.flush();
			
			OnlineSectioningServer server = getServerInstance(cd.getStudent().getSession().getUniqueId(), false);
			if (server != null)
				server.execute(server.createAction(ReloadStudent.class).forStudents(studentId), currentUser());
			
			return cd.getEffectiveCritical().ordinal();
		} catch (AccessDeniedException e) {
			throw e;
		} catch (PageAccessException e) {
			throw e;
		} catch (SectioningException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new SectioningException("Failed to update critical status: " + e.getMessage(), e);
		}
	}
}
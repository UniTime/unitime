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

import java.util.List;
import java.util.Set;

import org.hibernate.SessionFactory;
import org.springframework.security.access.AccessDeniedException;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SectioningServices.ChangeStatusRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ChangeStatusResponse;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.updates.ChangeStudentStatus;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.util.NameFormat;

@GwtRpcImplements(ChangeStatusRequest.class)
public class ChangeStatusBackend extends DashboardBackend implements GwtRpcImplementation<ChangeStatusRequest, ChangeStatusResponse> {
	@Override
	public ChangeStatusResponse execute(ChangeStatusRequest request, SessionContext context) {
		return new ChangeStatusResponse().forValue(changeStatus(
				request.getStudentIds(), request.getNote(), request.getStatus()
				));
	}
	
	protected Set<Long> changeStatus(List<Long> studentIds, String note, String ref) throws SectioningException, PageAccessException {
		try {
			OnlineSectioningServer server = getServerInstance(getStatusPageSessionId(), true);
			if (server == null) throw new SectioningException(MSG.exceptionNoServerForSession());
			getSessionContext().checkPermission(server.getAcademicSession(), Right.StudentSchedulingChangeStudentStatus);
			if (!getSessionContext().hasPermissionAnySession(getStatusPageSessionId(), Right.StudentSchedulingAdmin) &&
				getSessionContext().hasPermissionAnySession(getStatusPageSessionId(), Right.StudentSchedulingAdvisor) &&
				!getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyAllStudents)) {
				getSessionContext().checkPermission(Right.StudentSchedulingAdvisorCanModifyMyStudents);
				Set<Long> myStudentIds = getMyStudents(getStatusPageSessionId());
				for (Long studentId: studentIds) {
					if (!myStudentIds.contains(studentId)) {
						Student student = StudentDAO.getInstance().get(studentId);
						throw new PageAccessException(SEC_MSG.permissionCheckFailed(Right.StudentSchedulingChangeStudentStatus.toString(),
								(student == null ? studentId.toString() : student.getName(NameFormat.LAST_FIRST_MIDDLE.reference()))));
					}
				}
			}
			Set<Long> ret = server.execute(server.createAction(ChangeStudentStatus.class).forStudents(studentIds).withStatus(ref).withNote(note), currentUser());
			try {
		        SessionFactory hibSessionFactory = SessionDAO.getInstance().getSession().getSessionFactory();
		        for (Long studentId: studentIds)
		        	hibSessionFactory.getCache().evictEntityData(Student.class, studentId);
	        } catch (Exception e) {
	        	sLog.warn("Failed to evict cache: " + e.getMessage());
	        }
			return ret;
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
	}
}
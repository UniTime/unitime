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

import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.SectioningProperties;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentGroupInfo;
import org.unitime.timetable.gwt.shared.SectioningServices.GetPropertiesRequest;
import org.unitime.timetable.model.Session;
import org.unitime.timetable.model.StudentGroup;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.model.dao.StudentGroupDAO;
import org.unitime.timetable.onlinesectioning.custom.Customization;
import org.unitime.timetable.onlinesectioning.custom.StudentEmailProvider;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(GetPropertiesRequest.class)
public class GetPropertiesBackend extends SectioningBackend implements GwtRpcImplementation<GetPropertiesRequest, SectioningProperties> {
	@Override
	public SectioningProperties execute(GetPropertiesRequest request, SessionContext context) {
		return getProperties(request.getSessionId());
	}
	
	protected SectioningProperties getProperties(Long sessionId) throws SectioningException, PageAccessException {
		SectioningProperties properties = new SectioningProperties();
		properties.setAdmin(getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdmin));
		properties.setAdvisor(getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdvisor));
		if (sessionId == null && getSessionContext().getUser() != null)
			sessionId = getSessionContext().getUser().getCurrentAcademicSessionId();
		properties.setSessionId(sessionId);
		if (sessionId != null) {
			Session session = SessionDAO.getInstance().get(sessionId);
			properties.setChangeLog(properties.isAdmin() && getServerInstance(sessionId, true) != null);
			properties.setMassCancel(getSessionContext().hasPermission(sessionId, Right.StudentSchedulingMassCancel));
			properties.setEmail(getSessionContext().hasPermission(sessionId, Right.StudentSchedulingEmailStudent));
			properties.setChangeStatus(getSessionContext().hasPermission(sessionId, Right.StudentSchedulingChangeStudentStatus));
			properties.setRequestUpdate(getSessionContext().hasPermission(sessionId, Right.StudentSchedulingRequestStudentUpdate));
			properties.setReloadStudent(getSessionContext().hasPermission(sessionId, Right.StudentSchedulingReloadStudent));
			properties.setCheckStudentOverrides(getSessionContext().hasPermission(sessionId, Right.StudentSchedulingCheckStudentOverrides));
			properties.setValidateStudentOverrides(getSessionContext().hasPermission(sessionId, Right.StudentSchedulingValidateStudentOverrides));
			properties.setRecheckCriticalCourses(getSessionContext().hasPermission(sessionId, Right.StudentSchedulingRecheckCriticalCourses));
			properties.setAdvisorCourseRequests(getSessionContext().hasPermission(sessionId, Right.AdvisorCourseRequests) && session != null && 
					(session.getStatusType().canPreRegisterStudents() || session.getStatusType().canOnlineSectionStudents()));
			properties.setReleasePins(getSessionContext().hasPermission(sessionId, Right.StudentSchedulingCanReleasePin));
			properties.setRetrievePins(Customization.StudentPinsProvider.hasProvider());
			if (properties.isEmail() && Customization.StudentEmailProvider.hasProvider()) {
				StudentEmailProvider email = Customization.StudentEmailProvider.getProvider();
				properties.setEmailOptionalToggleCaption(email.getToggleCaptionIfOptional());
				properties.setEmailOptionalToggleDefault(email.isOptionCheckedByDefault());
			}
			if (getSessionContext().hasPermission(sessionId, Right.StudentSchedulingChangeStudentGroup))
				for (StudentGroup g: StudentGroupDAO.getInstance().getSession().createQuery(
						"from StudentGroup g where g.type.advisorsCanSet = true and g.session.uniqueId = :sessionId order by g.groupAbbreviation", StudentGroup.class
						).setParameter("sessionId", sessionId).setCacheable(true).list()) {
					properties.addEditableGroup(new StudentGroupInfo(g.getUniqueId(), g.getGroupAbbreviation(), g.getGroupName(), g.getType() == null ? null: g.getType().getReference()));
				}
		}
		return properties;
	}
}
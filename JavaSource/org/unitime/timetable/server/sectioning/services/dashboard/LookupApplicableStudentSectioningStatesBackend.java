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

import org.unitime.timetable.gwt.command.client.GwtRpcResponseList;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentStatusInfo;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentStatusInfos;
import org.unitime.timetable.gwt.shared.SectioningServices.LookupApplicableStudentSectioningStatesRequest;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(LookupApplicableStudentSectioningStatesRequest.class)
public class LookupApplicableStudentSectioningStatesBackend extends DashboardBackend implements GwtRpcImplementation<LookupApplicableStudentSectioningStatesRequest, GwtRpcResponseList<StudentStatusInfo>> {
	@Override
	public GwtRpcResponseList<StudentStatusInfo> execute(LookupApplicableStudentSectioningStatesRequest request, SessionContext context) {
		return lookupApplicableStudentSectioningStates(request.getStudentIds());
	}
	
	protected GwtRpcResponseList<StudentStatusInfo> lookupApplicableStudentSectioningStates(Set<Long> studentIds) throws SectioningException, PageAccessException {
		StudentStatusInfos infos = lookupStudentSectioningStates();
		if (infos.isEmpty()) return infos;
		if (infos.isRestrictedStatusChange() || infos.isSameTypeCheck()) {
			List<String> refs = SessionDAO.getInstance().getSession().createQuery(
					"select distinct t.reference " +
					"from Student s left outer join s.sectioningStatus t where s.uniqueId in :studentIds",
					String.class).setParameterList("studentIds", studentIds).list();
			GwtRpcResponseList<StudentStatusInfo> ret = new GwtRpcResponseList<StudentStatusInfo>();
			for (StudentStatusInfo newStatus: infos) {
				for (String ref: refs) {
					if (infos.canSetStatus(ref == null ? "" : ref, newStatus)) {
						ret.add(newStatus);
						break;
					}
				}
			}
			return ret;
		} else {
			return infos;
		}
	}
}
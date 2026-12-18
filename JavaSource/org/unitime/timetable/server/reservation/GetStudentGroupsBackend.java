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

import java.util.ArrayList;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.ReservationException;
import org.unitime.timetable.gwt.shared.ReservationInterface;
import org.unitime.timetable.gwt.shared.ReservationServices.GetStudentGroupsRequest;
import org.unitime.timetable.gwt.shared.ReservationServices.GetStudentGroupsResponse;
import org.unitime.timetable.model.StudentGroup;
import org.unitime.timetable.model.dao.ReservationDAO;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(GetStudentGroupsRequest.class)
public class GetStudentGroupsBackend extends ReservationBackend implements GwtRpcImplementation<GetStudentGroupsRequest, GetStudentGroupsResponse> {
	@Override
	@PreAuthorize("checkPermission('Reservations')")
	public GetStudentGroupsResponse execute(GetStudentGroupsRequest request, SessionContext context) {
		try {
			List<ReservationInterface.IdName> results = new ArrayList<ReservationInterface.IdName>();
			org.hibernate.Session hibSession = ReservationDAO.getInstance().getSession();
			try {
				for (StudentGroup sg: hibSession.createQuery(
						"select g from StudentGroup g where g.session.uniqueId = :sessionId order by g.groupName", StudentGroup.class)
						.setParameter("sessionId", getAcademicSessionId(context)).setCacheable(true).list()) {
					ReservationInterface.IdName group = new ReservationInterface.IdName();
					group.setId(sg.getUniqueId());
					group.setName(sg.getGroupAbbreviation());
					group.setAbbv(sg.getGroupName());
					group.setLimit(sg.getStudents().size());
					results.add(group);
				}
			} finally {
				hibSession.close();
			}
			return new GetStudentGroupsResponse().forValue(results);
		} catch (PageAccessException e) {
			throw e;
		} catch (ReservationException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new ReservationException(e.getMessage());
		}
	}
}
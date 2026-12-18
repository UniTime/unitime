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

import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.SectioningAction;
import org.unitime.timetable.gwt.shared.SectioningServices.ChangeLogRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ChangeLogResponse;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.server.DatabaseServer;
import org.unitime.timetable.onlinesectioning.status.FindOnlineSectioningLogAction;
import org.unitime.timetable.onlinesectioning.status.db.DbFindOnlineSectioningLogAction;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;

@GwtRpcImplements(ChangeLogRequest.class)
public class ChangeLogBackend extends DashboardBackend implements GwtRpcImplementation<ChangeLogRequest, ChangeLogResponse> {
	@Override
	public ChangeLogResponse execute(ChangeLogRequest request, SessionContext context) {
		return new ChangeLogResponse().forValue(changeLog(request.getQuery()));
	}
	
	protected List<SectioningAction> changeLog(String query) throws SectioningException, PageAccessException {
		Long sessionId = getStatusPageSessionId();
		getSessionContext().checkPermission(sessionId, Right.SchedulingDashboard);
		OnlineSectioningServer server = getServerInstance(sessionId, true);
		if (server == null) throw new SectioningException(MSG.exceptionNoServerForSession());
		if (server instanceof DatabaseServer)
			return server.execute(server.createAction(DbFindOnlineSectioningLogAction.class).forQuery(query, sessionContext.hasPermission(Right.EnrollmentsShowExternalId)), currentUser());
		return server.execute(server.createAction(FindOnlineSectioningLogAction.class).forQuery(query, sessionContext.hasPermission(Right.EnrollmentsShowExternalId)), currentUser());
	}
}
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
import org.unitime.timetable.gwt.shared.SectioningServices.GetChangeLogMessageRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.GetChangeLogMessageResponse;
import org.unitime.timetable.model.dao.OnlineSectioningLogDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningLog;
import org.unitime.timetable.onlinesectioning.status.FindOnlineSectioningLogAction;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

import com.google.protobuf.InvalidProtocolBufferException;

@GwtRpcImplements(GetChangeLogMessageRequest.class)
public class GetChangeLogMessageBackend extends SectioningBackend implements GwtRpcImplementation<GetChangeLogMessageRequest, GetChangeLogMessageResponse> {
	@Override
	public GetChangeLogMessageResponse execute(GetChangeLogMessageRequest request, SessionContext context) {
		return new GetChangeLogMessageResponse().forValue(getChangeLogMessage(request.getLogId()));
	}
	
	protected String getChangeLogMessage(Long logId) throws SectioningException, PageAccessException {
		getSessionContext().checkPermission(Right.SchedulingDashboard);
		org.unitime.timetable.model.OnlineSectioningLog log = OnlineSectioningLogDAO.getInstance().get(logId);
		if (log != null) {
			try {
				OnlineSectioningLog.Action action = OnlineSectioningLog.Action.parseFrom(log.getAction());
				if (action != null) {
					return FindOnlineSectioningLogAction.getHTML(action);
				} else {
					throw new SectioningException("Failed to load log message: Log message has no details.");
				}
			} catch (InvalidProtocolBufferException e) {
				throw new SectioningException("Failed to parse log message: " + e.getMessage(), e);
			}
		} else {
			throw new SectioningException("Failed to load log message: Log message does not exist.");
		}
	}
}
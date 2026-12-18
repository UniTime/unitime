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

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SectioningServices.GetChangeLogTextsRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.GetChangeLogTextsResponse;
import org.unitime.timetable.model.dao.OnlineSectioningLogDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningLog;
import org.unitime.timetable.onlinesectioning.OnlineSectioningLogger;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

import com.google.protobuf.InvalidProtocolBufferException;

@GwtRpcImplements(GetChangeLogTextsRequest.class)
public class GetChangeLogTextsBackend extends SectioningBackend implements GwtRpcImplementation<GetChangeLogTextsRequest, GetChangeLogTextsResponse> {
	@Override
	public GetChangeLogTextsResponse execute(GetChangeLogTextsRequest request, SessionContext context) {
		return new GetChangeLogTextsResponse().forValue(getChangeLogTexts(request.getLogIds()));
	}
	
	protected Map<Long, String> getChangeLogTexts(Collection<Long> logIds) throws SectioningException, PageAccessException {
		getSessionContext().checkPermission(Right.SchedulingDashboard);
		Map<Long, String> ret = new HashMap<Long, String>();
		for (Object[] o: OnlineSectioningLogDAO.getInstance().getSession().createQuery(
				"select uniqueId, action from OnlineSectioningLog where uniqueId in :logIds", Object[].class
				).setParameterList("logIds", logIds, Long.class).list()) {
			Long id = (Long)o[0];
			try {
				OnlineSectioningLog.Action action = OnlineSectioningLog.Action.parseFrom((byte[])o[1]);
				String message = OnlineSectioningLogger.getMessage(action);
				if (message != null && !message.isEmpty())
					ret.put(id, message);
			} catch (InvalidProtocolBufferException e) {
			}
		}
		return ret;
	}
}
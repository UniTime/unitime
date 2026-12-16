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
package org.unitime.timetable.server.snapshot;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.client.GwtRpcException;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.LimitAndProjectionSnapshotServices.GetCurrentSnapshotDateRequest;
import org.unitime.timetable.gwt.shared.LimitAndProjectionSnapshotServices.GetCurrentSnapshotDateResponse;
import org.unitime.timetable.model.Session;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.UserContext;

@GwtRpcImplements(GetCurrentSnapshotDateRequest.class)
public class GetCurrentSnapshotDateBackend implements GwtRpcImplementation<GetCurrentSnapshotDateRequest, GetCurrentSnapshotDateResponse> {
	protected static Log sLog = LogFactory.getLog(GetCurrentSnapshotDateBackend.class);

	@Override
	@PreAuthorize("checkPermission('LimitAndProjectionSnapshot')")
	public GetCurrentSnapshotDateResponse execute(GetCurrentSnapshotDateRequest request, SessionContext context) {
		try {
			Session session = null;
			if (getAcademicSessionId(context) != null) {
				session = SessionDAO.getInstance().get(getAcademicSessionId(context));			
			} else if (context.getUser() != null && context.getUser().getCurrentAcademicSessionId() != null) {
				session = SessionDAO.getInstance().get(context.getUser().getCurrentAcademicSessionId());
			}
			
			return new GetCurrentSnapshotDateResponse(session.getCurrentSnapshotDate());
		} catch (PageAccessException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new GwtRpcException(e.getMessage(), e);
		}
	}
	
	private Long getAcademicSessionId(SessionContext context) throws PageAccessException {
		UserContext user = context.getUser();
		if (user == null) throw new PageAccessException(
				context.isHttpSessionNew() ? "Your timetabling session has expired. Please log in again." : "Login is required to use this page.");
		if (user.getCurrentAuthority() == null)
			throw new PageAccessException("Insufficient user privileges.");
		Long sessionId = user.getCurrentAcademicSessionId();
		if (sessionId == null) throw new PageAccessException("No academic session is selected.");
		return sessionId;
	}
}
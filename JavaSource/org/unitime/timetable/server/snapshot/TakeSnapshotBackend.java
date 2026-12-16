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

import java.util.Date;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.client.GwtRpcException;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.LimitAndProjectionSnapshotServices.TakeSnapshotRequest;
import org.unitime.timetable.gwt.shared.LimitAndProjectionSnapshotServices.TakeSnapshotResponse;
import org.unitime.timetable.model.Session;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.util.PopulateProjectedDemandSnapshotData;

@GwtRpcImplements(TakeSnapshotRequest.class)
public class TakeSnapshotBackend implements GwtRpcImplementation<TakeSnapshotRequest, TakeSnapshotResponse> {
	protected static Log sLog = LogFactory.getLog(TakeSnapshotBackend.class);

	@Override
	@PreAuthorize("checkPermission('LimitAndProjectionSnapshotSave')")
	public TakeSnapshotResponse execute(TakeSnapshotRequest request, SessionContext context) {
		try {
			Session session = SessionDAO.getInstance().get(context.getUser().getCurrentAcademicSessionId());
			Date snapshotDate = null;
			
			if (session != null) {
				PopulateProjectedDemandSnapshotData ppdsd = new PopulateProjectedDemandSnapshotData();
				snapshotDate = ppdsd.populateProjectedDemandDataFor(session);
			}
			return new TakeSnapshotResponse(snapshotDate);
		} catch (PageAccessException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new GwtRpcException(e.getMessage(), e);
		}
	}
}



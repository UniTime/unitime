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

import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.ReservationException;
import org.unitime.timetable.gwt.shared.ReservationServices.GetOfferingRequest;
import org.unitime.timetable.gwt.shared.ReservationServices.GetOfferingResponse;
import org.unitime.timetable.model.InstructionalOffering;
import org.unitime.timetable.model.dao.InstructionalOfferingDAO;
import org.unitime.timetable.model.dao.ReservationDAO;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(GetOfferingRequest.class)
public class GetOfferingBackend extends ReservationBackend implements GwtRpcImplementation<GetOfferingRequest, GetOfferingResponse> {
	@Override
	@PreAuthorize("checkPermission('Reservations')")
	public GetOfferingResponse execute(GetOfferingRequest request, SessionContext context) {
		try {
			Long offeringId = request.getOfferingId();
			Long courseId = request.getCourseId();
			org.hibernate.Session hibSession = ReservationDAO.getInstance().getSession();
			try {
				InstructionalOffering io = InstructionalOfferingDAO.getInstance().get(offeringId, hibSession);
				if (io == null) { throw new ReservationException(MESSAGES.errorOfferingDoesNotExist(offeringId == null ? "null" : offeringId.toString())); }
				return new GetOfferingResponse().forValue(convert(io, courseId, context, hibSession));
			} finally {
				hibSession.close();
			}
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
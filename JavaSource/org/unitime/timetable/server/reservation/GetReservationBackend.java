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
import org.springframework.security.core.parameters.P;
import org.unitime.timetable.defaults.UserProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.ReservationException;
import org.unitime.timetable.gwt.shared.ReservationInterface;
import org.unitime.timetable.gwt.shared.ReservationServices.GetReservationRequest;
import org.unitime.timetable.gwt.shared.ReservationServices.GetReservationResponse;
import org.unitime.timetable.model.Reservation;
import org.unitime.timetable.model.dao.ReservationDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;

@GwtRpcImplements(GetReservationRequest.class)
public class GetReservationBackend extends ReservationBackend implements GwtRpcImplementation<GetReservationRequest, GetReservationResponse> {
	@Override
	@PreAuthorize("checkPermission(#request.reservationId, 'Reservation', 'ReservationEdit')")
	public GetReservationResponse execute(@P("request") GetReservationRequest request, SessionContext context) {
		try {
			Long reservationId = request.getReservationId();
			org.hibernate.Session hibSession = ReservationDAO.getInstance().getSession();
			ReservationInterface r;
			try {
				Reservation reservation = ReservationDAO.getInstance().get(reservationId, hibSession);
				if (reservation == null)
					throw new ReservationException("Reservation not found.");
				r = convert(reservation, UserProperty.NameFormat.get(context.getUser()), context, hibSession);
				r.setEditable(context.hasPermission(reservation, Right.ReservationEdit));
				if (r instanceof ReservationInterface.OverrideReservation) {
					ReservationInterface.OverrideReservation o = (ReservationInterface.OverrideReservation)r;
					if (o.getType() != null && !o.getType().isEditable())
						r.setEditable(false);
				}
			} finally {
				hibSession.close();
			}
			return new GetReservationResponse().forValue(r);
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
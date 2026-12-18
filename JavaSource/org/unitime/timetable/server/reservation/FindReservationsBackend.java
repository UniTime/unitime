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
import java.util.Collections;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.defaults.UserProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.ReservationException;
import org.unitime.timetable.gwt.shared.ReservationInterface;
import org.unitime.timetable.gwt.shared.ReservationServices.FindReservationsRequest;
import org.unitime.timetable.gwt.shared.ReservationServices.FindReservationsResponse;
import org.unitime.timetable.model.Reservation;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;

@GwtRpcImplements(FindReservationsRequest.class)
public class FindReservationsBackend extends ReservationBackend implements GwtRpcImplementation<FindReservationsRequest, FindReservationsResponse> {
	@Override
	@PreAuthorize("checkPermission('Reservations')")
	public FindReservationsResponse execute(FindReservationsRequest request, SessionContext context) {
		try {
			ReservationInterface.ReservationFilterRpcRequest filter = request.getFilter();
			List<ReservationInterface> results = new ArrayList<ReservationInterface>();
			context.setAttribute("Reservations.LastFilter", filter.toQueryString());
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			String nameFormat = UserProperty.NameFormat.get(context.getUser());
			try {
				for (Reservation reservation: ReservationFilterBackend.reservations(filter, context)) {
					ReservationInterface r = convert(reservation, nameFormat, context, hibSession);
					r.setEditable(context.hasPermission(reservation, Right.ReservationEdit));
					if (r instanceof ReservationInterface.OverrideReservation) {
						ReservationInterface.OverrideReservation o = (ReservationInterface.OverrideReservation)r;
						if (o.getType() != null && !o.getType().isEditable())
							r.setEditable(false);
					}
					results.add(r);
				}
			} finally {
				hibSession.close();
			}
			Collections.sort(results);
			return new FindReservationsResponse().forValue(results);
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
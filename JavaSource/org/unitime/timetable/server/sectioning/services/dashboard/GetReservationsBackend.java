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

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.ReservationServices;
import org.unitime.timetable.gwt.shared.ReservationServices.GetReservationsResponse;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.SectioningServices.GetReservationsRequest;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.status.GetReservationsAction;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;
import org.unitime.timetable.solver.studentsct.StudentSolverProxy;

@GwtRpcImplements(GetReservationsRequest.class)
public class GetReservationsBackend extends SectioningBackend implements GwtRpcImplementation<GetReservationsRequest, ReservationServices.GetReservationsResponse> {
	protected @Autowired ApplicationContext applicationContext;
	
	@Override
	public GetReservationsResponse execute(GetReservationsRequest request, SessionContext context) {
		boolean online = request.getOnline();
		Long offeringId = request.getOfferingId();
		if (online) {
			sessionContext.checkPermission(Right.Reservations);
			OnlineSectioningServer server = getServerInstance(sessionContext.getUser().getCurrentAcademicSessionId(), true);
			if (server != null)
				return new GetReservationsResponse().forValue(server.execute(server.createAction(GetReservationsAction.class).forOfferingId(offeringId), currentUser()));
			GwtRpcImplementation<ReservationServices.GetReservationsRequest, GetReservationsResponse> service = (GwtRpcImplementation<ReservationServices.GetReservationsRequest, GetReservationsResponse>)applicationContext.getBean(ReservationServices.GetReservationsRequest.class.getName());
			return service.execute(new ReservationServices.GetReservationsRequest(offeringId), sessionContext);
		} else {
			StudentSolverProxy server = getStudentSolver();
			if (server == null) 
				throw new SectioningException(MSG.exceptionNoSolver());
			return new GetReservationsResponse().forValue(server.getReservations(offeringId));
		}
	}
}
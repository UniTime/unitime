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
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.ReservationException;
import org.unitime.timetable.gwt.shared.ReservationServices.DeleteRequest;
import org.unitime.timetable.gwt.shared.ReservationServices.DeleteResponse;
import org.unitime.timetable.interfaces.ExternalCourseOfferingReservationEditAction;
import org.unitime.timetable.model.ChangeLog;
import org.unitime.timetable.model.InstructionalOffering;
import org.unitime.timetable.model.Reservation;
import org.unitime.timetable.model.StudentSectioningQueue;
import org.unitime.timetable.model.dao.ReservationDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.UserContext;

@GwtRpcImplements(DeleteRequest.class)
public class DeleteBackend extends ReservationBackend implements GwtRpcImplementation<DeleteRequest, DeleteResponse> {
	@Override
	@PreAuthorize("checkPermission(#request.reservationId, 'Reservation', 'ReservationDelete')")
	public DeleteResponse execute(@P("request") DeleteRequest request, SessionContext context) {
		try {
			Long reservationId = request.getReservationId();
			org.hibernate.Session hibSession = ReservationDAO.getInstance().getSession();
			UserContext user = context.getUser();
			try {
				Reservation reservation = ReservationDAO.getInstance().get(reservationId, hibSession);
				if (reservation == null)
					return new DeleteResponse().forValue(false);
				InstructionalOffering offering = reservation.getInstructionalOffering();
				offering.getReservations().remove(reservation);
				hibSession.remove(reservation);
				hibSession.merge(offering);
				if (permissionOfferingLockNeeded.check(user, offering))
					StudentSectioningQueue.offeringChanged(hibSession, user, offering.getSession().getUniqueId(), offering.getUniqueId());
				hibSession.flush();
				
				String className = ApplicationProperty.ExternalActionCourseOfferingReservationEdit.value();
		    	if (className != null && !className.trim().isEmpty()){
		    		ExternalCourseOfferingReservationEditAction editAction = (ExternalCourseOfferingReservationEditAction) Class.forName(className).getDeclaredConstructor().newInstance();
		    		editAction.performExternalCourseOfferingReservationEditAction(offering, hibSession);
		    	}
		    	
		    	ChangeLog.addChange(
		        		hibSession,
		                context,
		                offering,
		                ChangeLog.Source.RESERVATION,
		                ChangeLog.Operation.DELETE,
		                offering.getControllingCourseOffering().getSubjectArea(),
		                offering.getDepartment());
		    	hibSession.flush();
			} finally {
				hibSession.close();
			}
			return new DeleteResponse().forValue(true);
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
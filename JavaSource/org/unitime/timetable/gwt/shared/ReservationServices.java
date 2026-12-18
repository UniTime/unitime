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
package org.unitime.timetable.gwt.shared;

import java.util.List;

import org.unitime.timetable.gwt.command.client.GwtRpcRequest;
import org.unitime.timetable.gwt.command.client.GwtRpcResp;

public class ReservationServices {
	public static class GetOfferingRequest implements GwtRpcRequest<GetOfferingResponse> {
		Long iOfferingId;
		Long iCourseId;
		public GetOfferingRequest() {}
		public GetOfferingRequest(Long offeringId, Long courseId) { iOfferingId = offeringId; iCourseId = courseId; }
		public Long getOfferingId() { return iOfferingId; }
		public void setOfferingId(Long offeringId) { iOfferingId = offeringId; }
		public Long getCourseId() { return iCourseId; }
		public void setCourseId(Long courseId) { iCourseId = courseId; }
	}

	public static class GetOfferingResponse extends GwtRpcResp<ReservationInterface.Offering> {}

	public static class GetOfferingByCourseNameRequest implements GwtRpcRequest<GetOfferingByCourseNameResponse> {
		String iCourse;
		public GetOfferingByCourseNameRequest() {}
		public GetOfferingByCourseNameRequest(String course) { iCourse = course; }
		public String getCourse() { return iCourse; }
		public void setCourse(String course) { iCourse = course; }
	}

	public static class GetOfferingByCourseNameResponse extends GwtRpcResp<ReservationInterface.Offering> {}

	public static class GetAreasRequest implements GwtRpcRequest<GetAreasResponse> {
		public GetAreasRequest() {}
	}

	public static class GetAreasResponse extends GwtRpcResp<List<ReservationInterface.Area>> {}

	public static class GetStudentGroupsRequest implements GwtRpcRequest<GetStudentGroupsResponse> {
		public GetStudentGroupsRequest() {}
	}

	public static class GetStudentGroupsResponse extends GwtRpcResp<List<ReservationInterface.IdName>> {}

	public static class GetCurriculaRequest implements GwtRpcRequest<GetCurriculaResponse> {
		Long iOfferingId;
		public GetCurriculaRequest() {}
		public GetCurriculaRequest(Long offeringId) { iOfferingId = offeringId; }
		public Long getOfferingId() { return iOfferingId; }
		public void setOfferingId(Long offeringId) { iOfferingId = offeringId; }
	}

	public static class GetCurriculaResponse extends GwtRpcResp<List<ReservationInterface.Curriculum>> {}

	public static class GetReservationRequest implements GwtRpcRequest<GetReservationResponse> {
		Long iReservationId;
		public GetReservationRequest() {}
		public GetReservationRequest(Long reservationId) { iReservationId = reservationId; }
		public Long getReservationId() { return iReservationId; }
		public void setReservationId(Long reservationId) { iReservationId = reservationId; }
	}

	public static class GetReservationResponse extends GwtRpcResp<ReservationInterface> {}

	public static class GetReservationsRequest implements GwtRpcRequest<GetReservationsResponse> {
		Long iOfferingId;
		public GetReservationsRequest() {}
		public GetReservationsRequest(Long offeringId) { iOfferingId = offeringId; }
		public Long getOfferingId() { return iOfferingId; }
		public void setOfferingId(Long offeringId) { iOfferingId = offeringId; }
	}

	public static class GetReservationsResponse extends GwtRpcResp<List<ReservationInterface>> {}

	public static class SaveRequest implements GwtRpcRequest<SaveResponse> {
		ReservationInterface iReservation;
		public SaveRequest() {}
		public SaveRequest(ReservationInterface reservation) { iReservation = reservation; }
		public ReservationInterface getReservation() { return iReservation; }
		public void setReservation(ReservationInterface reservation) { iReservation = reservation; }
	}

	public static class SaveResponse extends GwtRpcResp<Long> {}

	public static class DeleteRequest implements GwtRpcRequest<DeleteResponse> {
		Long iReservationId;
		public DeleteRequest() {}
		public DeleteRequest(Long reservationId) { iReservationId = reservationId; }
		public Long getReservationId() { return iReservationId; }
		public void setReservationId(Long reservationId) { iReservationId = reservationId; }
	}

	public static class DeleteResponse extends GwtRpcResp<Boolean> {}

	public static class CanAddReservationRequest implements GwtRpcRequest<CanAddReservationResponse> {
		public CanAddReservationRequest() {}
	}

	public static class CanAddReservationResponse extends GwtRpcResp<Boolean> {}

	public static class LastReservationFilterRequest implements GwtRpcRequest<LastReservationFilterResponse> {
		public LastReservationFilterRequest() {}
	}

	public static class LastReservationFilterResponse extends GwtRpcResp<String> {}

	public static class FindReservationsRequest implements GwtRpcRequest<FindReservationsResponse> {
		ReservationInterface.ReservationFilterRpcRequest iFilter;
		public FindReservationsRequest() {}
		public FindReservationsRequest(ReservationInterface.ReservationFilterRpcRequest filter) { iFilter = filter; }
		public ReservationInterface.ReservationFilterRpcRequest getFilter() { return iFilter; }
		public void setFilter(ReservationInterface.ReservationFilterRpcRequest filter) { iFilter = filter; }
	}

	public static class FindReservationsResponse extends GwtRpcResp<List<ReservationInterface>> {}
}

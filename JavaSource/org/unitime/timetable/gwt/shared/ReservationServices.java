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
import org.unitime.timetable.gwt.command.client.GwtRpcResponse;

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

	public static class GetOfferingResponse implements GwtRpcResponse {
		ReservationInterface.Offering iValue;
		public GetOfferingResponse() {}
		public GetOfferingResponse(ReservationInterface.Offering value) { iValue = value; }
		public ReservationInterface.Offering getValue() { return iValue; }
		public void setValue(ReservationInterface.Offering value) { iValue = value; }
	}

	public static class GetOfferingByCourseNameRequest implements GwtRpcRequest<GetOfferingByCourseNameResponse> {
		String iCourse;
		public GetOfferingByCourseNameRequest() {}
		public GetOfferingByCourseNameRequest(String course) { iCourse = course; }
		public String getCourse() { return iCourse; }
		public void setCourse(String course) { iCourse = course; }
	}

	public static class GetOfferingByCourseNameResponse implements GwtRpcResponse {
		ReservationInterface.Offering iValue;
		public GetOfferingByCourseNameResponse() {}
		public GetOfferingByCourseNameResponse(ReservationInterface.Offering value) { iValue = value; }
		public ReservationInterface.Offering getValue() { return iValue; }
		public void setValue(ReservationInterface.Offering value) { iValue = value; }
	}

	public static class GetAreasRequest implements GwtRpcRequest<GetAreasResponse> {
		public GetAreasRequest() {}
	}

	public static class GetAreasResponse implements GwtRpcResponse {
		List<ReservationInterface.Area> iValue;
		public GetAreasResponse() {}
		public GetAreasResponse(List<ReservationInterface.Area> value) { iValue = value; }
		public List<ReservationInterface.Area> getValue() { return iValue; }
		public void setValue(List<ReservationInterface.Area> value) { iValue = value; }
	}

	public static class GetStudentGroupsRequest implements GwtRpcRequest<GetStudentGroupsResponse> {
		public GetStudentGroupsRequest() {}
	}

	public static class GetStudentGroupsResponse implements GwtRpcResponse {
		List<ReservationInterface.IdName> iValue;
		public GetStudentGroupsResponse() {}
		public GetStudentGroupsResponse(List<ReservationInterface.IdName> value) { iValue = value; }
		public List<ReservationInterface.IdName> getValue() { return iValue; }
		public void setValue(List<ReservationInterface.IdName> value) { iValue = value; }
	}

	public static class GetCurriculaRequest implements GwtRpcRequest<GetCurriculaResponse> {
		Long iOfferingId;
		public GetCurriculaRequest() {}
		public GetCurriculaRequest(Long offeringId) { iOfferingId = offeringId; }
		public Long getOfferingId() { return iOfferingId; }
		public void setOfferingId(Long offeringId) { iOfferingId = offeringId; }
	}

	public static class GetCurriculaResponse implements GwtRpcResponse {
		List<ReservationInterface.Curriculum> iValue;
		public GetCurriculaResponse() {}
		public GetCurriculaResponse(List<ReservationInterface.Curriculum> value) { iValue = value; }
		public List<ReservationInterface.Curriculum> getValue() { return iValue; }
		public void setValue(List<ReservationInterface.Curriculum> value) { iValue = value; }
	}

	public static class GetReservationRequest implements GwtRpcRequest<GetReservationResponse> {
		Long iReservationId;
		public GetReservationRequest() {}
		public GetReservationRequest(Long reservationId) { iReservationId = reservationId; }
		public Long getReservationId() { return iReservationId; }
		public void setReservationId(Long reservationId) { iReservationId = reservationId; }
	}

	public static class GetReservationResponse implements GwtRpcResponse {
		ReservationInterface iValue;
		public GetReservationResponse() {}
		public GetReservationResponse(ReservationInterface value) { iValue = value; }
		public ReservationInterface getValue() { return iValue; }
		public void setValue(ReservationInterface value) { iValue = value; }
	}

	public static class GetReservationsRequest implements GwtRpcRequest<GetReservationsResponse> {
		Long iOfferingId;
		public GetReservationsRequest() {}
		public GetReservationsRequest(Long offeringId) { iOfferingId = offeringId; }
		public Long getOfferingId() { return iOfferingId; }
		public void setOfferingId(Long offeringId) { iOfferingId = offeringId; }
	}

	public static class GetReservationsResponse implements GwtRpcResponse {
		List<ReservationInterface> iValue;
		public GetReservationsResponse() {}
		public GetReservationsResponse(List<ReservationInterface> value) { iValue = value; }
		public List<ReservationInterface> getValue() { return iValue; }
		public void setValue(List<ReservationInterface> value) { iValue = value; }
	}

	public static class SaveRequest implements GwtRpcRequest<SaveResponse> {
		ReservationInterface iReservation;
		public SaveRequest() {}
		public SaveRequest(ReservationInterface reservation) { iReservation = reservation; }
		public ReservationInterface getReservation() { return iReservation; }
		public void setReservation(ReservationInterface reservation) { iReservation = reservation; }
	}

	public static class SaveResponse implements GwtRpcResponse {
		Long iValue;
		public SaveResponse() {}
		public SaveResponse(Long value) { iValue = value; }
		public Long getValue() { return iValue; }
		public void setValue(Long value) { iValue = value; }
	}

	public static class DeleteRequest implements GwtRpcRequest<DeleteResponse> {
		Long iReservationId;
		public DeleteRequest() {}
		public DeleteRequest(Long reservationId) { iReservationId = reservationId; }
		public Long getReservationId() { return iReservationId; }
		public void setReservationId(Long reservationId) { iReservationId = reservationId; }
	}

	public static class DeleteResponse implements GwtRpcResponse {
		Boolean iValue;
		public DeleteResponse() {}
		public DeleteResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}

	public static class CanAddReservationRequest implements GwtRpcRequest<CanAddReservationResponse> {
		public CanAddReservationRequest() {}
	}

	public static class CanAddReservationResponse implements GwtRpcResponse {
		Boolean iValue;
		public CanAddReservationResponse() {}
		public CanAddReservationResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}

	public static class LastReservationFilterRequest implements GwtRpcRequest<LastReservationFilterResponse> {
		public LastReservationFilterRequest() {}
	}

	public static class LastReservationFilterResponse implements GwtRpcResponse {
		String iValue;
		public LastReservationFilterResponse() {}
		public LastReservationFilterResponse(String value) { iValue = value; }
		public String getValue() { return iValue; }
		public void setValue(String value) { iValue = value; }
	}

	public static class FindReservationsRequest implements GwtRpcRequest<FindReservationsResponse> {
		ReservationInterface.ReservationFilterRpcRequest iFilter;
		public FindReservationsRequest() {}
		public FindReservationsRequest(ReservationInterface.ReservationFilterRpcRequest filter) { iFilter = filter; }
		public ReservationInterface.ReservationFilterRpcRequest getFilter() { return iFilter; }
		public void setFilter(ReservationInterface.ReservationFilterRpcRequest filter) { iFilter = filter; }
	}

	public static class FindReservationsResponse implements GwtRpcResponse {
		List<ReservationInterface> iValue;
		public FindReservationsResponse() {}
		public FindReservationsResponse(List<ReservationInterface> value) { iValue = value; }
		public List<ReservationInterface> getValue() { return iValue; }
		public void setValue(List<ReservationInterface> value) { iValue = value; }
	}
}

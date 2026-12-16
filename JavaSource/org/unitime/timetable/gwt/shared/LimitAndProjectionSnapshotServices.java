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

import java.util.Date;

import org.unitime.timetable.gwt.command.client.GwtRpcRequest;
import org.unitime.timetable.gwt.command.client.GwtRpcResponse;

public class LimitAndProjectionSnapshotServices {
	public static class CanTakeSnapshotRequest implements GwtRpcRequest<CanTakeSnapshotResponse> {
		public CanTakeSnapshotRequest() {}
	}

	public static class CanTakeSnapshotResponse implements GwtRpcResponse {
		Boolean iValue;
		public CanTakeSnapshotResponse() {}
		public CanTakeSnapshotResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}
	public static class GetCurrentSnapshotDateRequest implements GwtRpcRequest<GetCurrentSnapshotDateResponse> {
		public GetCurrentSnapshotDateRequest() {}
	}

	public static class GetCurrentSnapshotDateResponse implements GwtRpcResponse {
		Date iValue;
		public GetCurrentSnapshotDateResponse() {}
		public GetCurrentSnapshotDateResponse(Date value) { iValue = value; }
		public Date getValue() { return iValue; }
		public void setValue(Date value) { iValue = value; }
	}
	public static class TakeSnapshotRequest implements GwtRpcRequest<TakeSnapshotResponse> {
		public TakeSnapshotRequest() {}
	}

	public static class TakeSnapshotResponse implements GwtRpcResponse {
		Date iValue;
		public TakeSnapshotResponse() {}
		public TakeSnapshotResponse(Date value) { iValue = value; }
		public Date getValue() { return iValue; }
		public void setValue(Date value) { iValue = value; }
	}
}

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
package org.unitime.timetable.gwt.client.widgets;

import org.unitime.timetable.gwt.command.client.GwtRpcResp;

import com.google.gwt.user.client.rpc.AsyncCallback;

/**
 * @author Tomas Muller
 */
public interface DataProvider<S,T> {
	
	public void getData(S source, AsyncCallback<T> callback);

	public abstract static class AbstractDateProvider<S, T, U extends GwtRpcResp<T>> implements DataProvider<S,T> {

		@Override
		public void getData(S source, final AsyncCallback<T> callback) {
			execute(source, new AsyncCallback<U>() {
				@Override
				public void onFailure(Throwable t) {
					callback.onFailure(t);
				}

				@Override
				public void onSuccess(U response) {
					callback.onSuccess(response == null ? null : response.getValue());
				}
			});
		}
		
		public abstract void execute(S source, AsyncCallback<U> callback);
	}
}

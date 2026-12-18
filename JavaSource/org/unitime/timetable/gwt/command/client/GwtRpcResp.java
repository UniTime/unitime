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
package org.unitime.timetable.gwt.command.client;

public class GwtRpcResp<T> implements GwtRpcResponse {
	private T iValue;
	
	public GwtRpcResp() {}
	public GwtRpcResp(T value) { iValue = value; }
	
	public T getValue() { return iValue; }
	public void setValue(T value) { iValue = value; }
	@SuppressWarnings("unchecked")
	public <X extends GwtRpcResp<T>> X forValue(T value) { iValue = value; return (X)this; }
}

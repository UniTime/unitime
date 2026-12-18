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
package org.unitime.timetable.server.curricula;

import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.defaults.SessionAttribute;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculumServices.LastCurriculaFilterRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.LastCurriculaFilterResponse;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(LastCurriculaFilterRequest.class)
public class LastCurriculaFilterBackend extends CurriculumBackend implements GwtRpcImplementation<LastCurriculaFilterRequest, LastCurriculaFilterResponse> {
	@Override
	@PreAuthorize("checkPermission('CurriculumView')")
	public LastCurriculaFilterResponse execute(LastCurriculaFilterRequest request, SessionContext context) {
		sLog.debug("lastCurriculaFilter()");
		Long s0 = System.currentTimeMillis();
		String filter = (String)context.getAttribute(SessionAttribute.CurriculaLastFilter);
		if (filter == null)
			filter = "department:Managed";
		sLog.debug("Last filter is '" + filter + "'  (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
		return new LastCurriculaFilterResponse().forValue(filter);
	}
}
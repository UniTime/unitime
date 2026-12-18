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
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumServices.FindCurriculaForACourseRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.FindCurriculaForACourseResponse;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(FindCurriculaForACourseRequest.class)
public class FindCurriculaForACourseBackend extends CurriculumBackend implements GwtRpcImplementation<FindCurriculaForACourseRequest, FindCurriculaForACourseResponse> {
	@Override
	@PreAuthorize("checkPermission('CurriculumView') or checkPermission('Reservations')")
	public FindCurriculaForACourseResponse execute(FindCurriculaForACourseRequest request, SessionContext context) {
		try {
			return new FindCurriculaForACourseResponse().forValue(findCurriculaForACourse(request.getCourseName(), getAcademicSessionId(context)));
		} catch (PageAccessException e) {
			throw e;
		} catch (CurriculaException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new CurriculaException(e.getMessage());
		}
	}	
}
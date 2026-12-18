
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

import java.util.TreeSet;

import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumInterface.DepartmentInterface;
import org.unitime.timetable.gwt.shared.CurriculumServices.LoadDepartmentsRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.LoadDepartmentsResponse;
import org.unitime.timetable.model.Department;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(LoadDepartmentsRequest.class)
public class LoadDepartmentsBackend extends CurriculumBackend implements GwtRpcImplementation<LoadDepartmentsRequest, LoadDepartmentsResponse> {
	@Override
	@PreAuthorize("checkPermission('CurriculumView')")
	public LoadDepartmentsResponse execute(LoadDepartmentsRequest request, SessionContext context) {
		try {
			sLog.debug("loadDepartments()");
			Long s0 = System.currentTimeMillis();
			TreeSet<DepartmentInterface> results = new TreeSet<DepartmentInterface>();
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			try {
				for (Department d: Department.getUserDepartments(context.getUser())) {
					DepartmentInterface di = new DepartmentInterface();
					di.setId(d.getUniqueId());
					di.setCode(d.getDeptCode());
					di.setAbbv(d.getAbbreviation());
					di.setName(d.getName());
					results.add(di);
				}
			} finally {
				hibSession.close();
			}
			sLog.debug("Loaded " + results.size() + " departments (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return new LoadDepartmentsResponse().forValue(results);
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

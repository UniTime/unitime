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

import java.text.DecimalFormat;
import java.util.Iterator;
import java.util.TreeSet;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.defaults.SessionAttribute;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.server.Query;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.CurriculumInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicAreaInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.DepartmentInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.MajorInterface;
import org.unitime.timetable.gwt.shared.CurriculumServices.FindCurriculaRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.FindCurriculaResponse;
import org.unitime.timetable.model.Curriculum;
import org.unitime.timetable.model.Department;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.util.Constants;

@GwtRpcImplements(FindCurriculaRequest.class)
public class FindCurriculaBackend extends CurriculumBackend implements GwtRpcImplementation<FindCurriculaRequest, FindCurriculaResponse> {
	private static Log sLog = LogFactory.getLog(FindCurriculaBackend.class);
	private static DecimalFormat sDF = new DecimalFormat("0.0");
	
	@Override
	@PreAuthorize("checkPermission('CurriculumView')")
	public FindCurriculaResponse execute(FindCurriculaRequest request, SessionContext context) {
		try {
			sLog.debug("findCurricula(request.getFilter()='" + request.getFilter() +"')");
			Long s0 = System.currentTimeMillis();
			TreeSet<CurriculumInterface> results = new TreeSet<CurriculumInterface>();
			context.setAttribute(SessionAttribute.CurriculaLastFilter, request.getFilter().toQueryString());
			boolean hasSnapshotData = hasSnapshotData(CurriculumDAO.getInstance().getSession(), getAcademicSessionId(context));
			for (Curriculum c: CurriculumFilterBackend.curricula(context.getUser().getCurrentAcademicSessionId(), request.getFilter().getOptions(), new Query(request.getFilter().getText()), -1, null, Department.getUserDepartments(context.getUser()))) {
				CurriculumInterface ci = new CurriculumInterface();
				ci.setId(c.getUniqueId());
				ci.setAbbv(c.getAbbv());
				ci.setName(c.getName());
				ci.setEditable(context.hasPermission(c, Right.CurriculumEdit));
				ci.setMultipleMajors(c.isMultipleMajors());
				ci.setSessionHasSnapshotData(hasSnapshotData);
				DepartmentInterface di = new DepartmentInterface();
				di.setId(c.getDepartment().getUniqueId());
				di.setAbbv(c.getDepartment().getAbbreviation());
				di.setCode(c.getDepartment().getDeptCode());
				di.setName(c.getDepartment().getName());
				ci.setDepartment(di);
				AcademicAreaInterface ai = new AcademicAreaInterface();
				ai.setId(c.getAcademicArea().getUniqueId());
				ai.setAbbv(c.getAcademicArea().getAcademicAreaAbbreviation());
				ai.setName(Constants.curriculaToInitialCase(c.getAcademicArea().getTitle()));
				ci.setAcademicArea(ai);
				for (Iterator<PosMajor> i = c.getMajors().iterator(); i.hasNext(); ) {
					PosMajor major = i.next();
					MajorInterface mi = new MajorInterface();
					mi.setId(major.getUniqueId());
					mi.setCode(major.getCode());
					mi.setName(Constants.curriculaToInitialCase(major.getName()));
					ci.addMajor(mi);
				}
				results.add(ci);
			}
			sLog.debug("Found " + results.size() + " curricula (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return new FindCurriculaResponse().forValue(results);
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

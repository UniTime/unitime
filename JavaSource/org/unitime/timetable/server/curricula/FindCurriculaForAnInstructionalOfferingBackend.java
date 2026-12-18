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

import java.util.Iterator;
import java.util.TreeSet;

import org.cpsolver.ifs.util.ToolBox;
import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.CurriculumInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicAreaInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumServices.FindCurriculaForACourseResponse;
import org.unitime.timetable.gwt.shared.CurriculumServices.FindCurriculaForAnInstructionalOfferingRequest;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.InstructionalOffering;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.model.dao.InstructionalOfferingDAO;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(FindCurriculaForAnInstructionalOfferingRequest.class)
public class FindCurriculaForAnInstructionalOfferingBackend extends CurriculumBackend implements GwtRpcImplementation<FindCurriculaForAnInstructionalOfferingRequest, FindCurriculaForACourseResponse> {
	@Override
	@PreAuthorize("checkPermission('CurriculumView')")
	public FindCurriculaForACourseResponse execute(FindCurriculaForAnInstructionalOfferingRequest request, SessionContext context) {
		try {
			Long offeringId = request.getOfferingId();
			sLog.debug("findCurriculaForAnOffering(offeringId='" + offeringId + "')");
			Long s0 = System.currentTimeMillis();
			
			Long sessionId = getAcademicSessionId(context);
			TreeSet<AcademicClassificationInterface> academicClassifications = loadAcademicClassifications(sessionId);
			TreeSet<AcademicAreaInterface> academicAreas = loadAcademicAreas(sessionId);

			TreeSet<CurriculumInterface> results = null;
			
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			try {
				InstructionalOffering offering = InstructionalOfferingDAO.getInstance().get(offeringId, hibSession);
				if (offering == null) throw new CurriculaException(MESSAGES.errorOfferingDoesNotExist(offeringId == null ? "null" : offeringId.toString()));
				
				for (Iterator<CourseOffering> i = offering.getCourseOfferings().iterator(); i.hasNext(); ) {
					CourseOffering courseOffering = i.next();
					if (results == null) {
						results = loadCurriculaForACourse(hibSession, academicClassifications, academicAreas, courseOffering);
					} else {
						TreeSet<CurriculumInterface> curricula = loadCurriculaForACourse(hibSession, academicClassifications, academicAreas, courseOffering);
						curricula: for (CurriculumInterface curriculum: curricula) {
							for (CurriculumInterface result: results) {
								if (ToolBox.equals(curriculum.getId(), result.getId()) && ToolBox.equals(curriculum.getAcademicArea().getId(), result.getAcademicArea().getId())) {
									if (curriculum.hasClassifications())
										for (CurriculumClassificationInterface cc: curriculum.getClassifications()) result.addClassification(cc);
									result.addCourse(curriculum.getCourses().first());
									continue curricula;
								}
							}
							results.add(curriculum);
						}
					}
				}
			} finally {
				hibSession.close();
			}
			sLog.debug("Found " + results.size() + " curricula (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return new FindCurriculaForACourseResponse().forValue(results);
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
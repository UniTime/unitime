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
package org.unitime.timetable.server.reservation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.ReservationException;
import org.unitime.timetable.gwt.shared.ReservationInterface;
import org.unitime.timetable.gwt.shared.ReservationServices.GetCurriculaRequest;
import org.unitime.timetable.gwt.shared.ReservationServices.GetCurriculaResponse;
import org.unitime.timetable.model.AcademicClassification;
import org.unitime.timetable.model.Curriculum;
import org.unitime.timetable.model.CurriculumClassification;
import org.unitime.timetable.model.CurriculumCourse;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.dao.ReservationDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.util.Constants;

@GwtRpcImplements(GetCurriculaRequest.class)
public class GetCurriculaBackend extends ReservationBackend implements GwtRpcImplementation<GetCurriculaRequest, GetCurriculaResponse> {
	@Override
	@PreAuthorize("checkPermission('Reservations')")
	public GetCurriculaResponse execute(GetCurriculaRequest request, SessionContext context) {
		try {
			Long offeringId = request.getOfferingId();
			List<ReservationInterface.Curriculum> results = new ArrayList<ReservationInterface.Curriculum>();
			org.hibernate.Session hibSession = ReservationDAO.getInstance().getSession();
			try {
				for (Curriculum c : hibSession.createQuery(
						"select distinct c.classification.curriculum from CurriculumCourse c where c.course.instructionalOffering.uniqueId = :offeringId ", Curriculum.class)
						.setParameter("offeringId", offeringId).setCacheable(true).list()) {

					ReservationInterface.Curriculum curriculum = new ReservationInterface.Curriculum();
					curriculum.setAbbv(c.getAbbv());
					curriculum.setId(c.getUniqueId());
					curriculum.setName(c.getName());
					
					ReservationInterface.IdName area = new ReservationInterface.IdName();
					area.setAbbv(c.getAcademicArea().getAcademicAreaAbbreviation());
					area.setId(c.getAcademicArea().getUniqueId());
					area.setName(Constants.curriculaToInitialCase(c.getAcademicArea().getTitle()));
					curriculum.setArea(area);
					
					int limit = 0;
					for (CurriculumClassification cc: c.getClassifications()) {
						AcademicClassification classification = cc.getAcademicClassification();
						ReservationInterface.IdName clasf = new ReservationInterface.IdName();
						clasf.setId(classification.getUniqueId());
						clasf.setName(Constants.curriculaToInitialCase(classification.getName()));
						clasf.setAbbv(classification.getCode());
						clasf.setLimit(0);
						curriculum.getClassifications().add(clasf);
						for (CurriculumCourse cr: cc.getCourses())
							if (cr.getCourse().getInstructionalOffering().getUniqueId().equals(offeringId)) {
								limit += Math.round(cr.getPercShare() * cc.getNrStudents());
								clasf.setLimit(clasf.getLimit() + Math.round(cr.getPercShare() * cc.getNrStudents()));
							}
					}
					curriculum.setLimit(limit);
					Collections.sort(curriculum.getMajors());					
					
					for (PosMajor major: c.getMajors()) {
						ReservationInterface.IdName mj = new ReservationInterface.IdName();
						mj.setId(major.getUniqueId());
						mj.setAbbv(major.getCode());
						mj.setName(Constants.curriculaToInitialCase(major.getName()));
						curriculum.getMajors().add(mj);
					}
					Collections.sort(curriculum.getMajors());					
					
					results.add(curriculum);
				}
			} finally {
				hibSession.close();
			}
			Collections.sort(results);
			return new GetCurriculaResponse().forValue(results);
		} catch (PageAccessException e) {
			throw e;
		} catch (ReservationException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new ReservationException(e.getMessage());
		}
	}
}
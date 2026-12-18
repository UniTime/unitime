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
import org.unitime.timetable.gwt.shared.ReservationServices.GetAreasRequest;
import org.unitime.timetable.gwt.shared.ReservationServices.GetAreasResponse;
import org.unitime.timetable.model.AcademicArea;
import org.unitime.timetable.model.AcademicClassification;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.PosMajorConcentration;
import org.unitime.timetable.model.PosMinor;
import org.unitime.timetable.model.dao.ReservationDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.util.Constants;

@GwtRpcImplements(GetAreasRequest.class)
public class GetAreasBackend extends ReservationBackend implements GwtRpcImplementation<GetAreasRequest, GetAreasResponse> {
	@Override
	@PreAuthorize("checkPermission('Reservations')")
	public GetAreasResponse execute(GetAreasRequest request, SessionContext context) {
		try {
			List<ReservationInterface.Area> results = new ArrayList<ReservationInterface.Area>();
			org.hibernate.Session hibSession = ReservationDAO.getInstance().getSession();
			try {
				List<ReservationInterface.IdName> classifications = new ArrayList<ReservationInterface.IdName>();
				for (AcademicClassification classification: hibSession.createQuery(
						"select c from AcademicClassification c where c.session.uniqueId = :sessionId order by c.code, c.name", AcademicClassification.class)
						.setParameter("sessionId", getAcademicSessionId(context)).setCacheable(true).list()) {
					ReservationInterface.IdName clasf = new ReservationInterface.IdName();
					clasf.setId(classification.getUniqueId());
					clasf.setName(Constants.curriculaToInitialCase(classification.getName()));
					clasf.setAbbv(classification.getCode());
					classifications.add(clasf);
				}
				for (AcademicArea area: hibSession.createQuery(
						"select a from AcademicArea a where a.session.uniqueId = :sessionId order by a.academicAreaAbbreviation, a.title", AcademicArea.class)
						.setParameter("sessionId", getAcademicSessionId(context)).setCacheable(true).list()) {
					ReservationInterface.Area curriculum = new ReservationInterface.Area();
					curriculum.setAbbv(area.getAcademicAreaAbbreviation());
					curriculum.setId(area.getUniqueId());
					curriculum.setName(Constants.curriculaToInitialCase(area.getTitle()));
					for (PosMajor major: area.getPosMajors()) {
						ReservationInterface.IdName mj = new ReservationInterface.IdName();
						mj.setId(major.getUniqueId());
						mj.setAbbv(major.getCode());
						mj.setName(Constants.curriculaToInitialCase(major.getName()));
						mj.setParentId(area.getUniqueId());
						curriculum.getMajors().add(mj);
						for (PosMajorConcentration conc: major.getConcentrations()) {
							ReservationInterface.IdName cc = new ReservationInterface.IdName();
							cc.setId(conc.getUniqueId());
							cc.setAbbv(conc.getCode());
							cc.setName(Constants.curriculaToInitialCase(conc.getName()));
							cc.setParentId(conc.getMajor().getUniqueId());
							curriculum.getConcentrations().add(cc);
						}
					}
					for (PosMinor minor: area.getPosMinors()) {
						ReservationInterface.IdName mj = new ReservationInterface.IdName();
						mj.setId(minor.getUniqueId());
						mj.setAbbv(minor.getCode());
						mj.setName(Constants.curriculaToInitialCase(minor.getName()));
						mj.setParentId(area.getUniqueId());
						curriculum.getMinors().add(mj);
					}
					Collections.sort(curriculum.getMajors());
					Collections.sort(curriculum.getMinors());
					Collections.sort(curriculum.getConcentrations());
					curriculum.getClassifications().addAll(classifications);
					results.add(curriculum);
				}
			} finally {
				hibSession.close();
			}
			return new GetAreasResponse().forValue(results);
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
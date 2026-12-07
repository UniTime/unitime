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

import java.util.HashSet;
import java.util.Iterator;
import java.util.List;

import org.hibernate.Transaction;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.parameters.P;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.CurriculumInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumServices.SaveClassificationsRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.SaveClassificationsResponse;
import org.unitime.timetable.model.ChangeLog;
import org.unitime.timetable.model.Curriculum;
import org.unitime.timetable.model.CurriculumClassification;
import org.unitime.timetable.model.ChangeLog.Operation;
import org.unitime.timetable.model.ChangeLog.Source;
import org.unitime.timetable.model.dao.AcademicClassificationDAO;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(SaveClassificationsRequest.class)
public class SaveClassificationsBackend extends CurriculumBackend implements GwtRpcImplementation<SaveClassificationsRequest, SaveClassificationsResponse> {
	@Override
	@PreAuthorize("checkPermission(#request.curricula, 'Curriculum', 'CurriculumEdit')")
	public SaveClassificationsResponse execute(@P("request") SaveClassificationsRequest request, SessionContext context) {
		try {
			List<CurriculumInterface> curricula = request.getCurricula();
			sLog.debug("saveClassifications()");
			Long s0 = System.currentTimeMillis();
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			Transaction tx = null;
			try {
				tx = hibSession.beginTransaction();
				
				int ord = 0;
				for (CurriculumInterface curriculum: curricula) {
					Curriculum c = CurriculumDAO.getInstance().get(curriculum.getId(), hibSession);
					if (c == null) continue;
					
					HashSet<CurriculumClassification> remove = new HashSet<CurriculumClassification>(c.getClassifications());
					
					clasf: for (CurriculumClassificationInterface clasf: curriculum.getClassifications()) {
						if (clasf.getExpected() == null) continue;
						
						for (Iterator<CurriculumClassification> i = c.getClassifications().iterator(); i.hasNext();) {
							CurriculumClassification cl = i.next();
							if (cl.getAcademicClassification().getUniqueId().equals(clasf.getAcademicClassification().getId())) {
								cl.setNrStudents(clasf.getExpected());
								remove.remove(cl);
								hibSession.merge(cl);
								continue clasf;
							}
						}
						
						CurriculumClassification cl = new CurriculumClassification();
						cl.setAcademicClassification(AcademicClassificationDAO.getInstance().get(clasf.getAcademicClassification().getId()));
						cl.setName(clasf.getAcademicClassification().getCode());
						cl.setNrStudents(clasf.getExpected());
						cl.setOrd(ord++);
						cl.setCurriculum(c);
						c.getClassifications().add(cl);
						hibSession.persist(cl);
					}
					
					for (CurriculumClassification cl: remove) {
						c.getClassifications().remove(cl);
						cl.setCurriculum(null);
						hibSession.remove(cl);
					}
					
					ChangeLog.addChange(hibSession,
							context,
							c,
							c.getAbbv(),
							Source.CUR_CLASF_EDIT, 
							Operation.UPDATE,
							null,
							c.getDepartment());

					hibSession.merge(c);
				}
				hibSession.flush();
				tx.commit(); tx = null;
			} finally {
				try {
					if (tx != null && tx.isActive()) {
						tx.rollback();
					}
				} catch (Exception e) {}
				hibSession.close();
			}
			sLog.debug("Saved classifications for " + curricula.size() + " curricula (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return new SaveClassificationsResponse();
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
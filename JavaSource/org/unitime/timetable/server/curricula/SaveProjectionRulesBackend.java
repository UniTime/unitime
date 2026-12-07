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

import java.util.HashMap;
import java.util.Map;

import org.hibernate.Transaction;
import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicAreaInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.MajorInterface;
import org.unitime.timetable.gwt.shared.CurriculumServices.SaveProjectionRulesRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.SaveProjectionRulesResponse;
import org.unitime.timetable.model.AcademicArea;
import org.unitime.timetable.model.AcademicClassification;
import org.unitime.timetable.model.ChangeLog;
import org.unitime.timetable.model.CurriculumProjectionRule;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.ChangeLog.Operation;
import org.unitime.timetable.model.ChangeLog.Source;
import org.unitime.timetable.model.dao.AcademicAreaDAO;
import org.unitime.timetable.model.dao.AcademicClassificationDAO;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.model.dao.PosMajorDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;

@GwtRpcImplements(SaveProjectionRulesRequest.class)
public class SaveProjectionRulesBackend extends CurriculumBackend implements GwtRpcImplementation<SaveProjectionRulesRequest, SaveProjectionRulesResponse> {
	@Override
	@PreAuthorize("checkPermission('CurriculumProjectionRulesEdit')")
	public SaveProjectionRulesResponse execute(SaveProjectionRulesRequest request, SessionContext context) {
		HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> rules = request.getRules();
		sLog.debug("saveProjectionRules()");
		long s0 = System.currentTimeMillis();
		try {
			if (!context.hasPermission(Right.CurriculumProjectionRulesEdit))
				throw new CurriculaException(MESSAGES.authenticationInsufficient());

			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			Transaction tx = null;
			try {
				tx = hibSession.beginTransaction();
				Long sessionId = getAcademicSessionId(context);
				
				for (CurriculumProjectionRule rule: hibSession.createQuery(
						"select r from CurriculumProjectionRule r where academicArea.session.uniqueId=:sessionId", CurriculumProjectionRule.class)
						.setParameter("sessionId", sessionId).setCacheable(true).list()) {
					
					ChangeLog.addChange(hibSession,
							context,
							rule,
							rule.getAcademicArea().getAcademicAreaAbbreviation() + (rule.getMajor() == null ? "" : "/" + rule.getMajor().getCode()) + " " + rule.getAcademicClassification().getCode() + ": " + sDF.format(100.0 * rule.getProjection()) + "%",
							Source.CUR_PROJ_RULES, 
							Operation.DELETE,
							null,
							null);

					hibSession.remove(rule);
				}
				
				for (Map.Entry<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> a: rules.entrySet()) {
					AcademicArea area = null;
					for (Map.Entry<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>> b: a.getValue().entrySet()) {
						PosMajor major = null;
						for (Map.Entry<AcademicClassificationInterface, Number[]> c: b.getValue().entrySet()) {
							if (c.getValue()[1].intValue() <= 0 || c.getValue()[0] == null) continue;
							
							if (area == null)
								area = AcademicAreaDAO.getInstance().get(a.getKey().getId(), hibSession);
							if (b.getKey().getId() >= 0 && major == null)
								major = PosMajorDAO.getInstance().get(b.getKey().getId());
							AcademicClassification clasf = AcademicClassificationDAO.getInstance().get(c.getKey().getId());
							
							CurriculumProjectionRule r = new CurriculumProjectionRule();
							r.setAcademicArea(area);
							r.setMajor(major);
							r.setAcademicClassification(clasf);
							r.setProjection(c.getValue()[0].floatValue());
							hibSession.persist(r);	
							
							ChangeLog.addChange(hibSession,
									context,
									r,
									area.getAcademicAreaAbbreviation() + (major == null ? "" : "/" + major.getCode()) + " " + clasf.getCode() + ": " +
									sDF.format(100.0 * r.getProjection()) + "%",
									Source.CUR_PROJ_RULES, 
									Operation.CREATE,
									null,
									null);
						}
					}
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
			sLog.debug("Curriculum projection rules saved (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return new SaveProjectionRulesResponse();
		} catch (PageAccessException e) {
			throw e;
		} catch (CurriculaException e) {
			throw e;
		} catch  (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new CurriculaException(e.getMessage());
		}
	}
}
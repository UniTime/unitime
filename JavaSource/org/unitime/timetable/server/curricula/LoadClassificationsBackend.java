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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumServices.LoadClassificationsRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.LoadClassificationsResponse;
import org.unitime.timetable.model.Curriculum;
import org.unitime.timetable.model.CurriculumClassification;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(LoadClassificationsRequest.class)
public class LoadClassificationsBackend extends CurriculumBackend implements GwtRpcImplementation<LoadClassificationsRequest, LoadClassificationsResponse> {
	private static Log sLog = LogFactory.getLog(FindCurriculaBackend.class);
	private static DecimalFormat sDF = new DecimalFormat("0.0");

	@Override
	@PreAuthorize("checkPermission('CurriculumView')")
	public LoadClassificationsResponse execute(LoadClassificationsRequest request, SessionContext context) {
		try {
			List<Long> curriculumIds = request.getCurriculumIds();
			sLog.debug("loadClassifications(curriculumIds=" + curriculumIds + ")");
			Long s0 = System.currentTimeMillis();
			if (curriculumIds == null || curriculumIds.isEmpty()) return new LoadClassificationsResponse().forValue(new ArrayList<CurriculumClassificationInterface>());
			
			List<CurriculumClassificationInterface> results = new ArrayList<CurriculumClassificationInterface>();
			
			Long sessionId = getAcademicSessionId(context);
			TreeSet<AcademicClassificationInterface> academicClassifications = loadAcademicClassifications(sessionId);

			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			boolean hasSnapshotData = hasSnapshotData(hibSession, sessionId);;
			try {
				for (Long curriculumId: curriculumIds) {
					Curriculum c = CurriculumDAO.getInstance().get(curriculumId, hibSession);
					if (c == null) throw new CurriculaException(MESSAGES.errorCurriculumDoesNotExist(curriculumId == null ? "null" : curriculumId.toString()));
					
					Hashtable<String,HashMap<String, Float>> rules = getRules(hibSession, c.getAcademicArea().getUniqueId());
					Hashtable<String,HashMap<String, Float>> snapshotRules = null;
					if (hasSnapshotData) {
						snapshotRules = getSnapshotRules(hibSession, c.getAcademicArea().getUniqueId(), sessionId);
					}
					
					Hashtable<Long, Integer> clasf2enrl = loadClasf2enrl(hibSession, c);
					
					Hashtable<Long, Integer> clasf2req = loadClasf2req(hibSession, c);
					
					Hashtable<String, Hashtable<String, Integer>> clasfMajor2ll = loadClasfMajor2ll(hibSession, c);
					
					TreeSet<CurriculumClassification> classifications = new TreeSet<CurriculumClassification>(c.getClassifications());
					for (CurriculumClassification clasf: classifications) {
						CurriculumClassificationInterface cfi = new CurriculumClassificationInterface();
						cfi.setId(clasf.getUniqueId());
						cfi.setName(clasf.getName());
						cfi.setCurriculumId(c.getUniqueId());
						int lastLike = 0;
						float proj = 0;
						float snapshotProj = 0;
						Hashtable<String, Integer> major2ll = clasfMajor2ll.get(clasf.getAcademicClassification().getCode());
						if (major2ll != null) {
							if (c.isMultipleMajors() && c.getMajors().size() > 1) {
								double rule = 1.0f;
								double snapshotRule = 1.0f;
								for (PosMajor m: c.getMajors()) {
									rule *= getProjection(rules, m.getCode(), clasf.getAcademicClassification().getCode());
									if(hasSnapshotData){
										snapshotRule *= getSnapshotProjection(snapshotRules, m.getCode(), clasf.getAcademicClassification().getCode());
									}
								}
								for (Integer ll: major2ll.values())
									lastLike += ll;
								proj = (float) (Math.pow(rule, 1.0 / c.getMajors().size()) * lastLike);
								if(hasSnapshotData) {
									snapshotProj = (float) (Math.pow(snapshotRule, 1.0 / c.getMajors().size()) * lastLike);
								}
							} else {
								for (Map.Entry<String,Integer> m2l: major2ll.entrySet()) {
									lastLike += m2l.getValue();
									proj += getProjection(rules, m2l.getKey(), clasf.getAcademicClassification().getCode()) * m2l.getValue();
									if (hasSnapshotData){
										snapshotProj += getSnapshotProjection(snapshotRules, m2l.getKey(), clasf.getAcademicClassification().getCode()) * m2l.getValue();
									}
								}
							}
						}
						cfi.setLastLike(lastLike == 0 ? null : lastLike);
						cfi.setProjection(Math.round(proj) == 0 ? null : Math.round(proj));
						cfi.setExpected(clasf.getNrStudents());
						
						cfi.setSessionHasSnapshotData(hasSnapshotData);
						if (hasSnapshotData) {
							cfi.setSnapshotProjection(Math.round(snapshotProj) == 0 ? null : Math.round(snapshotProj));
							cfi.setSnapshotExpected(clasf.getSnapshotNrStudents());
						}
						cfi.setEnrollment(clasf2enrl.get(clasf.getAcademicClassification().getUniqueId()));
						cfi.setRequested(clasf2req.get(clasf.getAcademicClassification().getUniqueId()));
						AcademicClassificationInterface aci = new AcademicClassificationInterface();
						aci.setId(clasf.getAcademicClassification().getUniqueId());
						aci.setName(clasf.getAcademicClassification().getName());
						aci.setCode(clasf.getAcademicClassification().getCode());
						cfi.setAcademicClassification(aci);
						results.add(cfi);
						academicClassifications.remove(aci);
					}

					if (!academicClassifications.isEmpty()) {
						for (AcademicClassificationInterface clasf: academicClassifications) {
							CurriculumClassificationInterface cfi = new CurriculumClassificationInterface();
							cfi.setName(clasf.getCode());
							cfi.setCurriculumId(c.getUniqueId());
							int lastLike = 0;
							float proj = 0;
							float snapshotProj = 0;
							Hashtable<String, Integer> major2ll = clasfMajor2ll.get(clasf.getCode());
							if (major2ll != null) {
								if (c.isMultipleMajors() && major2ll.size() > 1) {
									double rule = 1.0f;
									double snapshotRule = 1.0f;
									for (PosMajor m: c.getMajors()){
										rule *= getProjection(rules, m.getCode(), clasf.getCode());
										if (hasSnapshotData){
											snapshotRule *= getSnapshotProjection(snapshotRules, m.getCode(), clasf.getCode());
										}
									}
									for (Integer ll: major2ll.values())
										lastLike += ll;
									proj = (float) (Math.pow(rule, 1.0 / c.getMajors().size()) * lastLike);
									if (hasSnapshotData){
										snapshotProj = (float) (Math.pow(snapshotRule, 1.0 / c.getMajors().size()) * lastLike);
									}
								}
								for (Map.Entry<String,Integer> m2l: major2ll.entrySet()) {
									lastLike += m2l.getValue();
									proj += getProjection(rules, m2l.getKey(), clasf.getCode()) * m2l.getValue();
									if (hasSnapshotData){
										snapshotProj += getSnapshotProjection(snapshotRules, m2l.getKey(), clasf.getCode()) * m2l.getValue();
									}
								}
							}
							cfi.setLastLike(lastLike == 0 ? null : lastLike);
							cfi.setProjection(Math.round(proj) == 0 ? null : Math.round(proj));
							cfi.setEnrollment(clasf2enrl.get(clasf.getId()));
							cfi.setRequested(clasf2req.get(clasf.getId()));
							
							cfi.setSessionHasSnapshotData(hasSnapshotData);
							if (hasSnapshotData){
								cfi.setSnapshotProjection(Math.round(snapshotProj) == 0 ? null : Math.round(snapshotProj));
							} else {
								cfi.setSnapshotProjection(null);
							}
							AcademicClassificationInterface aci = new AcademicClassificationInterface();
							aci.setId(clasf.getId());
							aci.setName(clasf.getName());
							aci.setCode(clasf.getCode());
							cfi.setAcademicClassification(aci);
							results.add(cfi);
						}
					}
				}
			} finally {
				hibSession.close();
			}
			sLog.debug("Loaded " + results.size() + " classifications (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return new LoadClassificationsResponse().forValue(results);
		} catch (PageAccessException e) {
			throw e;
		} catch (CurriculaException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new CurriculaException(e.getMessage());
		}
	}

	protected Long getAcademicSessionId(SessionContext context) {
		return context.getUser().getCurrentAcademicSessionId();
	}
}
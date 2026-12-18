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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.TreeSet;

import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicAreaInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.MajorInterface;
import org.unitime.timetable.gwt.shared.CurriculumServices.LoadProjectionRulesRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.LoadProjectionRulesResponse;
import org.unitime.timetable.model.AcademicArea;
import org.unitime.timetable.model.CurriculumProjectionRule;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.UserContext;
import org.unitime.timetable.util.Constants;

@GwtRpcImplements(LoadProjectionRulesRequest.class)
public class LoadProjectionRulesBackend extends CurriculumBackend implements GwtRpcImplementation<LoadProjectionRulesRequest, LoadProjectionRulesResponse> {
	@Override
	@PreAuthorize("checkPermission('CurriculumProjectionRulesDetail')")
	public LoadProjectionRulesResponse execute(LoadProjectionRulesRequest request, SessionContext context) {
		sLog.debug("loadProjectionRules()");
		Long s0 = System.currentTimeMillis();
		try {
			UserContext user = context.getUser();
			if (user == null) throw new PageAccessException(
					context.isHttpSessionNew() ? MESSAGES.authenticationExpired() : MESSAGES.authenticationRequired());

			HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> rules = new HashMap<AcademicAreaInterface, HashMap<MajorInterface,HashMap<AcademicClassificationInterface, Number[]>>>();
			
			Long sessionId = getAcademicSessionId(context);
			
			TreeSet<AcademicAreaInterface> areas = loadAcademicAreas(sessionId);
			
			TreeSet<AcademicClassificationInterface> classifications = loadAcademicClassifications(sessionId);
			
			MajorInterface dummyMajor = new MajorInterface();
			dummyMajor.setId(-1l);
			dummyMajor.setCode("");
			
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			try {
				Hashtable<String, Hashtable<String, Hashtable<String, Integer>>> areaMajorClasf2ll = loadAreaMajorClasf2ll(hibSession, sessionId);
				
				Hashtable <Long, MajorInterface> majorLookup = new Hashtable<Long, MajorInterface>();
				Hashtable<Long, List<MajorInterface>> majors = new Hashtable<Long, List<MajorInterface>>();
				for (PosMajor major: hibSession.createQuery(
						"select m from PosMajor m where m.session.uniqueId=:sessionId", PosMajor.class).
						setParameter("sessionId", sessionId).setCacheable(true).list()) {
					MajorInterface mi = new MajorInterface();
					mi.setId(major.getUniqueId());
					mi.setCode(major.getCode());
					mi.setName(Constants.curriculaToInitialCase(major.getName()));
					majorLookup.put(mi.getId(), mi);
					for (Iterator<AcademicArea> i = major.getAcademicAreas().iterator(); i.hasNext(); ) {
						AcademicArea a = i.next();
						List<MajorInterface> majorsOfArea = majors.get(a.getUniqueId());
						if (majorsOfArea == null) {
							majorsOfArea = new ArrayList<MajorInterface>();
							majors.put(a.getUniqueId(), majorsOfArea);
						}
						majorsOfArea.add(mi);
					}
				}
			
				Hashtable <Long, AcademicClassificationInterface> clasfLookup = new Hashtable<Long, AcademicClassificationInterface>();
				for (AcademicClassificationInterface clasf: classifications) {
					clasfLookup.put(clasf.getId(), clasf);
				}

				Hashtable <Long, AcademicAreaInterface> areaLookup = new Hashtable<Long, AcademicAreaInterface>();
				for (AcademicAreaInterface area: areas) {
					areaLookup.put(area.getId(), area);
					HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>> rules4area = rules.get(area);
					if (rules4area == null) {
						rules4area = new HashMap<MajorInterface, HashMap<AcademicClassificationInterface,Number[]>>();
						rules.put(area, rules4area);
					}
					Hashtable<String, Hashtable<String, Integer>> majorClasf2ll = areaMajorClasf2ll.get(area.getAbbv());
					HashMap<AcademicClassificationInterface, Number[]> rules4default = new HashMap<AcademicClassificationInterface, Number[]>();
					rules4area.put(dummyMajor, rules4default);
					for (AcademicClassificationInterface clasf: classifications) {
						int ll = 0;
						if (majorClasf2ll!=null) {
							for (Hashtable<String,Integer> clasf2ll: majorClasf2ll.values()) {
								Integer lastLike = clasf2ll.get(clasf.getCode());
								if (lastLike != null) ll += lastLike;
							}
						}
						rules4default.put(clasf, new Number[] { null, Integer.valueOf(ll) });
					}
					List<MajorInterface> majorsOfArea = majors.get(area.getId());
					if (majorsOfArea != null)
						for (MajorInterface major: majorsOfArea) {
							Hashtable<String,Integer> clasf2ll = (majorClasf2ll == null ? null : majorClasf2ll.get(major.getCode()));
							HashMap<AcademicClassificationInterface, Number[]> rules4major = new HashMap<AcademicClassificationInterface, Number[]>();
							rules4area.put(major, rules4major);
							for (AcademicClassificationInterface clasf: classifications) {
								Integer lastLike = (clasf2ll == null ? null : clasf2ll.get(clasf.getCode()));
								rules4major.put(clasf, new Number[] { null, Integer.valueOf(lastLike == null ? 0 : lastLike) });
							}
						}
				}
				
				for (CurriculumProjectionRule rule: hibSession.createQuery(
						"select r from CurriculumProjectionRule r where r.academicArea.session.uniqueId=:sessionId", CurriculumProjectionRule.class)
						.setParameter("sessionId", sessionId).setCacheable(true).list()) {
					try {
						rules.get(areaLookup.get(rule.getAcademicArea().getUniqueId()))
						.get(rule.getMajor() == null ? dummyMajor : majorLookup.get(rule.getMajor().getUniqueId()))
						.get(clasfLookup.get(rule.getAcademicClassification().getUniqueId()))[0] = rule.getProjection();
					} catch (NullPointerException e) {}
				}
			} finally {
				hibSession.close();
			}
			sLog.debug("Curriculum projection rules loaded (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return new LoadProjectionRulesResponse().forValue(rules);
		} catch (PageAccessException e) {
			throw e;
		} catch (CurriculaException e) {
			throw e;
		} catch  (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new CurriculaException(e.getMessage());
		}
	}
	
	protected Hashtable<String, Hashtable<String, Hashtable<String, Integer>>> loadAreaMajorClasf2ll(org.hibernate.Session hibSession, Long sessionId) {
		Hashtable<String, Hashtable<String, Hashtable<String, Integer>>> area2major2clasf2ll = new Hashtable<String, Hashtable<String,Hashtable<String,Integer>>>();
		for (Object[] o : hibSession.createQuery(
				"select a.academicAreaAbbreviation, m.code, f.code, sum(ac.weight) from Student s " +
				"inner join s.areaClasfMajors ac inner join ac.academicClassification f inner join ac.academicArea a " +
				"inner join ac.major m " +
				"where s.uniqueId in (select x.student.uniqueId from LastLikeCourseDemand x where x.subjectArea.session.uniqueId = :sessionId) " +
				"group by a.academicAreaAbbreviation, m.code, f.code", Object[].class)
				.setParameter("sessionId", sessionId)
				.setCacheable(true).list()) {
			String area = (String)o[0];
			String major = (String)o[1];
			String clasf = (String)o[2];
			int students = Math.round(((Number)o[3]).floatValue());
			Hashtable<String, Hashtable<String, Integer>> majorClasf2ll = area2major2clasf2ll.get(area);
			if (majorClasf2ll == null) {
				majorClasf2ll = new Hashtable<String, Hashtable<String,Integer>>();
				area2major2clasf2ll.put(area, majorClasf2ll);
			}
			Hashtable<String, Integer> clasf2ll = majorClasf2ll.get(major);
			if (clasf2ll == null) {
				clasf2ll = new Hashtable<String, Integer>();
				majorClasf2ll.put(major, clasf2ll);
			}
			clasf2ll.put(clasf, students);
		}
		return area2major2clasf2ll;
	}
}
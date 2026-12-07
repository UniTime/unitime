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
import java.util.HashSet;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.hibernate.Transaction;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumServices.UpdateCurriculaByProjectionsRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.UpdateCurriculaByProjectionsResponse;
import org.unitime.timetable.model.AcademicClassification;
import org.unitime.timetable.model.ChangeLog;
import org.unitime.timetable.model.Curriculum;
import org.unitime.timetable.model.CurriculumClassification;
import org.unitime.timetable.model.CurriculumCourse;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.ChangeLog.Operation;
import org.unitime.timetable.model.ChangeLog.Source;
import org.unitime.timetable.model.dao.CourseOfferingDAO;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;

@GwtRpcImplements(UpdateCurriculaByProjectionsRequest.class)
public class UpdateCurriculaByProjectionsBackend extends CurriculumBackend implements GwtRpcImplementation<UpdateCurriculaByProjectionsRequest, UpdateCurriculaByProjectionsResponse> {
	@Override
	public UpdateCurriculaByProjectionsResponse execute(UpdateCurriculaByProjectionsRequest request, SessionContext context) {
		boolean updateCurriculumCourses = request.getUpdateCurriculumCourses();
		Set<Long> curriculumIds = request.getCurriculumIds();
		sLog.debug("updateCurriculaByProjections(curricula=" + curriculumIds + ", updateCurriculumCourses=" + updateCurriculumCourses + ")");
		long s0 = System.currentTimeMillis();
		try {
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			Transaction tx = null;
			try {
				tx = hibSession.beginTransaction();
				Long sessionId = getAcademicSessionId(context);

				List<Curriculum> curricula = null;
				if (curriculumIds == null) {
					curricula = findAllCurricula(hibSession, getAcademicSessionId(context));
				} else {
					curricula = new ArrayList<Curriculum>();
					for (Long id: curriculumIds)
						curricula.add(CurriculumDAO.getInstance().get(id, hibSession));
				}
				
				for (Curriculum c: curricula) {
					if (c == null || !context.hasPermission(c, Right.CurriculumEdit)) continue;
					
					List<AcademicClassification> classifications = hibSession.createQuery(
							"select c from AcademicClassification c where c.session.uniqueId = :sessionId", AcademicClassification.class)
							.setParameter("sessionId", sessionId).setCacheable(true).list();
					
					Hashtable<String,HashMap<String, Float>> rules = getRules(hibSession, c.getAcademicArea().getUniqueId());
					
					Hashtable<String, Hashtable<String, Integer>> clasfMajor2ll = loadClasfMajor2ll(hibSession, c);
					
					int totalProjection = 0;
					for (AcademicClassification acadClasf: classifications) {

						float proj = 0.0f;
						Hashtable<String, Integer> major2ll = clasfMajor2ll.get(acadClasf.getCode());

						if (major2ll != null) {
							if (c.isMultipleMajors() && c.getMajors().size() > 1) {
								double rule = 1.0f;
								for (PosMajor m: c.getMajors()) {
									rule *= getProjection(rules, m.getCode(), acadClasf.getCode());
								}
								for (Integer ll: major2ll.values())
									proj += (float) Math.pow(rule, 1.0 / c.getMajors().size()) * ll;
							} else {
								for (Map.Entry<String, Integer> entry: major2ll.entrySet()) {
									proj += getProjection(rules, entry.getKey(), acadClasf.getCode()) * entry.getValue();
								}
							}
						}
						
						CurriculumClassification clasf = null;
						for (CurriculumClassification f: c.getClassifications()) {
							if (f.getAcademicClassification().equals(acadClasf)) { clasf = f; break; }
						}
						
						if (clasf == null && Math.round(proj) <= 0) continue;
						
						if (clasf == null) {
							clasf = new CurriculumClassification();
							clasf.setAcademicClassification(acadClasf);
							clasf.setCourses(new HashSet<CurriculumCourse>());
							clasf.setCurriculum(c);
							c.getClassifications().add(clasf);
							clasf.setName(acadClasf.getCode());
							clasf.setOrd(c.getClassifications().size());
						}
						
						clasf.setNrStudents(Math.round(proj));
						totalProjection += Math.round(proj);
						
						if (clasf.getUniqueId() == null)
							hibSession.persist(clasf);
						else
							hibSession.merge(clasf);
					}
					
					if (updateCurriculumCourses) {
						
						float totalShareLimit = ApplicationProperty.CurriculumLastLikeDemandsTotalShareLimit.floatValue();
						float shareLimit = ApplicationProperty.CurriculumLastLikeDemandsShareLimit.floatValue();
						int enrollmentLimit = ApplicationProperty.CurriculumLastLikeDemandsEnrollmentLimit.intValue();

						Hashtable<String, Hashtable<String, Hashtable<Long, Integer>>> clasfMajorCourse2ll = loadClasfMajorCourse2ll(hibSession, c);
						
						Hashtable<Long, Float> courseTotals = new Hashtable<Long, Float>();
						for (Map.Entry<String, Hashtable<String, Hashtable<Long, Integer>>> clasf: clasfMajorCourse2ll.entrySet()) {
							if (c.isMultipleMajors() && c.getMajors().size() > 1) {
								double rule = 1.0;
								for (PosMajor m: c.getMajors())
									rule *= getProjection(rules, m.getCode(), clasf.getKey());
								rule = Math.pow(rule, 1.0 / c.getMajors().size());
								for (Hashtable<Long, Integer> courses: clasf.getValue().values()) {
									for (Map.Entry<Long, Integer> course: courses.entrySet()) {
										Float total = courseTotals.get(course.getKey());
										courseTotals.put(course.getKey(), (float)(rule * course.getValue()) + (total == null ? 0.0f : total));
									}
								}
							} else {
								for (Map.Entry<String, Hashtable<Long, Integer>> major: clasf.getValue().entrySet()) {
									for (Map.Entry<Long, Integer> course: major.getValue().entrySet()) {
										Float total = courseTotals.get(course.getKey());
										courseTotals.put(course.getKey(), getProjection(rules, major.getKey(), clasf.getKey()) * course.getValue() + (total == null ? 0.0f: total));
									}
								}
							}
						}
						
						for (CurriculumClassification clasf: c.getClassifications()) {
							Hashtable<String, Hashtable<Long, Integer>> majorCourse2ll = clasfMajorCourse2ll.get(clasf.getAcademicClassification().getCode());
							
							if (majorCourse2ll == null || clasf.getNrStudents() == 0) {
								for (CurriculumCourse course: clasf.getCourses()) {
									course.setPercShare(0.0f);
									hibSession.merge(course);
								}
								continue;
							}
							
							HashSet<Long> remainingCourses = new HashSet<Long>();
							for (Hashtable<Long, Integer> x: majorCourse2ll.values())
								remainingCourses.addAll(x.keySet());
							
							for (CurriculumCourse course: clasf.getCourses()) {
								float proj = 0.0f;
								if (c.isMultipleMajors() && c.getMajors().size() > 1) {
									double rule = 1.0;
									for (PosMajor m: c.getMajors())
										rule *= getProjection(rules, m.getCode(), clasf.getAcademicClassification().getCode());
									rule = Math.pow(rule, 1.0 / c.getMajors().size());
									for (Map.Entry<String, Hashtable<Long, Integer>> entry: majorCourse2ll.entrySet()) {
										Integer lastLike = entry.getValue().get(course.getCourse().getUniqueId());
										if (lastLike != null)
											proj += rule * lastLike;
									}
								} else {
									for (Map.Entry<String, Hashtable<Long, Integer>> entry: majorCourse2ll.entrySet()) {
										Integer lastLike = entry.getValue().get(course.getCourse().getUniqueId());
										proj += getProjection(rules, entry.getKey(), clasf.getAcademicClassification().getCode()) * (lastLike == null ? 0 : lastLike);
									}
								}
								course.setPercShare(proj / clasf.getNrStudents());
								remainingCourses.remove(course.getCourse().getUniqueId());
								
								hibSession.merge(course);
							}
							
							for (Long courseId: remainingCourses) {
								Float courseTotal = courseTotals.get(courseId);
								float totalShare = (courseTotal == null ? 0.0f : courseTotal) / totalProjection;
								
								if (totalShare < totalShareLimit) continue;
								
								float proj = 0.0f;
								if (c.isMultipleMajors() && c.getMajors().size() > 1) {
									double rule = 1.0;
									for (PosMajor m: c.getMajors())
										rule *= getProjection(rules, m.getCode(), clasf.getAcademicClassification().getCode());
									rule = Math.pow(rule, 1.0 / c.getMajors().size());
									for (Map.Entry<String, Hashtable<Long, Integer>> entry: majorCourse2ll.entrySet()) {
										Integer lastLike = entry.getValue().get(courseId);
										if (lastLike != null)
											proj += rule * lastLike;
									}
								} else {
									for (Map.Entry<String, Hashtable<Long, Integer>> entry: majorCourse2ll.entrySet()) {
										Integer lastLike = entry.getValue().get(courseId);
										proj += getProjection(rules, entry.getKey(), clasf.getAcademicClassification().getCode()) * (lastLike == null ? 0 : lastLike);
									}
								}
								float share = proj / clasf.getNrStudents();
								
								if (share <= 0.0f || Math.round(proj) < enrollmentLimit || share < shareLimit) continue;
								
								CurriculumCourse course = new CurriculumCourse();
								course.setClassification(clasf);
								clasf.getCourses().add(course);
								course.setOrd(clasf.getCourses().size());
								course.setCourse(CourseOfferingDAO.getInstance().get(courseId, hibSession));
								course.setPercShare(share);
								
								hibSession.persist(course);
							}
						}
					}
					
					ChangeLog.addChange(hibSession,
							context,
							c,
							c.getAbbv(),
							Source.CURRICULA, 
							Operation.UPDATE,
							null,
							c.getDepartment());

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
			sLog.debug("Curricula update (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return new UpdateCurriculaByProjectionsResponse();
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
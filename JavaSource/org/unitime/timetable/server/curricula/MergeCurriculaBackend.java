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
import java.util.Comparator;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.hibernate.Transaction;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.parameters.P;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumServices.MergeCurriculaRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.MergeCurriculaResponse;
import org.unitime.timetable.model.ChangeLog;
import org.unitime.timetable.model.Curriculum;
import org.unitime.timetable.model.CurriculumClassification;
import org.unitime.timetable.model.CurriculumCourse;
import org.unitime.timetable.model.CurriculumCourseGroup;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.ChangeLog.Operation;
import org.unitime.timetable.model.ChangeLog.Source;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.util.Constants;

@GwtRpcImplements(MergeCurriculaRequest.class)
public class MergeCurriculaBackend extends CurriculumBackend implements GwtRpcImplementation<MergeCurriculaRequest, MergeCurriculaResponse> {
	@Override
	@PreAuthorize("checkPermission(#request.curriculumIds, 'Curriculum', 'CurriculumMerge')")
	public MergeCurriculaResponse execute(@P("request") MergeCurriculaRequest request, SessionContext context) {
		try {
			Set<Long> curriculumIds = request.getCurriculumIds();
			sLog.debug("mergeCurricula(curriculumIds=" + curriculumIds + ")");
			Long s0 = System.currentTimeMillis();
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			Transaction tx = null;
			try {
				tx = hibSession.beginTransaction();
				
				Curriculum mergedCurriculum = new Curriculum();
				mergedCurriculum.setMajors(new HashSet());
				mergedCurriculum.setClassifications(new HashSet());
				
				int clasfOrd = 0, courseOrd = 0, cidx = 0;
				Hashtable<Long, CurriculumCourseGroup> groups = new Hashtable<Long, CurriculumCourseGroup>();
				
				ArrayList<Curriculum> merged = new ArrayList<Curriculum>();
				
				Boolean multipleMajors = null;
				boolean hasSnapshotData = hasSnapshotData(hibSession, getAcademicSessionId(context));
				for (Long curriculumId: curriculumIds) {
					if (curriculumId == null) 
						throw new CurriculaException(MESSAGES.errorCannotMergeUnsavedCurriculum());
					
					Curriculum curriculum = CurriculumDAO.getInstance().get(curriculumId, hibSession);
					if (curriculum == null) throw new CurriculaException(MESSAGES.errorCurriculumDoesNotExist(curriculumId.toString()));
					if (multipleMajors == null) multipleMajors = curriculum.isMultipleMajors();
					
					cidx++;
						
					if (mergedCurriculum.getAcademicArea() == null) {
						mergedCurriculum.setAcademicArea(curriculum.getAcademicArea());
					} else if (!mergedCurriculum.getAcademicArea().equals(curriculum.getAcademicArea()))
						throw new CurriculaException(MESSAGES.errorCannotMergeDifferentAcademicAreas());

					if (mergedCurriculum.getDepartment() == null) {
						mergedCurriculum.setDepartment(curriculum.getDepartment());
					} else if (!mergedCurriculum.getDepartment().equals(curriculum.getDepartment()))
						throw new CurriculaException(MESSAGES.errorCannotMergeDifferentDepartments());
						
					mergedCurriculum.getMajors().addAll(curriculum.getMajors());
					
					for (Iterator<CurriculumClassification> i = curriculum.getClassifications().iterator(); i.hasNext(); ) {
						CurriculumClassification clasf = i.next();
						CurriculumClassification mergedClasf = null;
						for (Iterator<CurriculumClassification> j = mergedCurriculum.getClassifications().iterator(); j.hasNext(); ) {
							CurriculumClassification x = j.next();
							if (x.getAcademicClassification().equals(clasf.getAcademicClassification())) {
								mergedClasf = x; break;
							}
						}
						
						if (mergedClasf == null) {
							mergedClasf = new CurriculumClassification();
							mergedClasf.setCurriculum(mergedCurriculum);
							mergedClasf.setAcademicClassification(clasf.getAcademicClassification());
							mergedClasf.setCourses(new HashSet());
							mergedClasf.setName(clasf.getName());
							mergedClasf.setOrd(clasfOrd++);
							mergedClasf.setNrStudents(0);
							mergedCurriculum.getClassifications().add(mergedClasf);
						} else {
							if (!mergedClasf.getName().equals(clasf.getName()))
								mergedClasf.setName(clasf.getAcademicClassification().getCode());
						}
						
						List<CurriculumCourse> remainingMergedCourses = new ArrayList<CurriculumCourse>(mergedClasf.getCourses());
						
						for (Iterator<CurriculumCourse> j = clasf.getCourses().iterator(); j.hasNext(); ) {
							CurriculumCourse course = j.next();
							CurriculumCourse mergedCourse = null;
							for (Iterator<CurriculumCourse> k = remainingMergedCourses.iterator(); k.hasNext(); ) {
								CurriculumCourse x = k.next();
								if (x.getCourse().equals(course.getCourse())) {
									mergedCourse = x;
									k.remove();
									break;
								}
							}
							
							if (mergedCourse == null) {
								mergedCourse = new CurriculumCourse();
								mergedCourse.setClassification(mergedClasf);
								mergedCourse.setCourse(course.getCourse());
								mergedCourse.setPercShare(0f);
								mergedCourse.setOrd(courseOrd++);
								mergedCourse.setGroups(new HashSet());
								mergedClasf.getCourses().add(mergedCourse);
							}
							
							mergedCourse.setPercShare(
									(mergedCourse.getPercShare() * mergedClasf.getNrStudents() +
									(course.getPercShare() == null || clasf.getNrStudents() == null ? 0f : course.getPercShare() * clasf.getNrStudents())) / 
									(mergedClasf.getNrStudents() + (clasf.getNrStudents() == null ? 0 : clasf.getNrStudents()))
									);
							
							if (hasSnapshotData && mergedCourse.getSnapshotPercShare() != null && mergedClasf.getSnapshotNrStudents() != null) {
								mergedCourse.setSnapshotPercShare(
										(mergedCourse.getSnapshotPercShare() * mergedClasf.getSnapshotNrStudents()
												+ (course.getSnapshotPercShare() == null
														|| clasf.getSnapshotNrStudents() == null ? 0f
																: course.getSnapshotPercShare()
																		* clasf.getSnapshotNrStudents()))
												/ (mergedClasf.getSnapshotNrStudents()
														+ (clasf.getSnapshotNrStudents() == null ? 0
																: clasf.getSnapshotNrStudents())));
							}

							for (Iterator<CurriculumCourseGroup> k = course.getGroups().iterator(); k.hasNext(); ) {
								CurriculumCourseGroup group = k.next();
								CurriculumCourseGroup mergedGroup = groups.get(group.getUniqueId());
								if (mergedGroup == null) {
									mergedGroup = new CurriculumCourseGroup();
									mergedGroup.setColor(null);
									mergedGroup.setType(group.getType());
									mergedGroup.setName(group.getName() + " " + cidx);
									mergedGroup.setCurriculum(mergedCurriculum);
									groups.put(group.getUniqueId(), mergedGroup);
								}
								
								mergedCourse.getGroups().add(mergedGroup);
							}
						}
						
						for (CurriculumCourse mergedCourse: remainingMergedCourses) {
							if (clasf.getNrStudents() != null && clasf.getNrStudents() > 0) {
								mergedCourse.setPercShare(
										(mergedCourse.getPercShare() * mergedClasf.getNrStudents()) / 
										(mergedClasf.getNrStudents() + clasf.getNrStudents())
										);
								if (hasSnapshotData && mergedCourse.getSnapshotPercShare() != null) {
									mergedCourse.setSnapshotPercShare((mergedCourse.getSnapshotPercShare()
											* mergedClasf.getSnapshotNrStudents())
											/ (mergedClasf.getSnapshotNrStudents() + clasf.getSnapshotNrStudents()));
								}
							}
						}
						
						mergedClasf.setNrStudents(mergedClasf.getNrStudents() + (clasf.getNrStudents() == null ? 0 : clasf.getNrStudents()));
						
					}
					
					merged.add(curriculum);
				}
				
				if (mergedCurriculum.getAcademicArea() != null) {
					String abbv = mergedCurriculum.getAcademicArea().getAcademicAreaAbbreviation();
					String name = Constants.curriculaToInitialCase(mergedCurriculum.getAcademicArea().getTitle());
					
					TreeSet<PosMajor> majors = new TreeSet<PosMajor>(new Comparator<PosMajor>() {
						public int compare(PosMajor m1, PosMajor m2) {
							return m1.getCode().compareToIgnoreCase(m2.getCode());
						}
					});
					majors.addAll(mergedCurriculum.getMajors());
					
					for (PosMajor m: majors) {
						if (abbv.indexOf('/') < 0) {
							abbv += "/"; name += " / ";
						} else {
							abbv += ","; name += ", ";
						}
						abbv += m.getCode();
						name += Constants.curriculaToInitialCase(m.getName());
					}

					if (abbv.length() > 20) abbv = abbv.substring(0, 20);
					mergedCurriculum.setAbbv(abbv);
					
					if (name.length() > 60) name = name.substring(0, 60);
					mergedCurriculum.setName(name);
					
					mergedCurriculum.setMultipleMajors(multipleMajors);
					
					hibSession.persist(mergedCurriculum);
					
					for (CurriculumCourseGroup g: groups.values())
						hibSession.persist(g);
				}
				
				for (Curriculum curriculum: merged) {
					ChangeLog.addChange(hibSession,
							context,
							curriculum,
							curriculum.getAbbv() + " &rarr; " + mergedCurriculum.getAbbv(),
							Source.CURRICULA, 
							Operation.MERGE,
							null,
							curriculum.getDepartment());
					
					hibSession.remove(curriculum);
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
			sLog.debug("Merged " + curriculumIds.size() + " curricula (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return new MergeCurriculaResponse();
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
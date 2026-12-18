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
import java.util.Hashtable;
import java.util.Iterator;

import org.hibernate.Transaction;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.parameters.P;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.CurriculumInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CourseInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumCourseGroupInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumCourseInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.MajorInterface;
import org.unitime.timetable.gwt.shared.CurriculumServices.SaveCurriculumRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.SaveCurriculumResponse;
import org.unitime.timetable.model.ChangeLog;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.Curriculum;
import org.unitime.timetable.model.CurriculumClassification;
import org.unitime.timetable.model.CurriculumCourse;
import org.unitime.timetable.model.CurriculumCourseGroup;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.ChangeLog.Operation;
import org.unitime.timetable.model.ChangeLog.Source;
import org.unitime.timetable.model.dao.AcademicAreaDAO;
import org.unitime.timetable.model.dao.AcademicClassificationDAO;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.model.dao.DepartmentDAO;
import org.unitime.timetable.model.dao.PosMajorDAO;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(SaveCurriculumRequest.class)
public class SaveCurriculumBackend extends CurriculumBackend implements GwtRpcImplementation<SaveCurriculumRequest, SaveCurriculumResponse> {
	@Override
	@PreAuthorize("(#request.curriculum.id != null and checkPermission(#request.curriculum.id, 'Curriculum', 'CurriculumEdit')) or (#request.curriculum.id == null and checkPermission(#request.curriculum.department.id, 'Department', 'CurriculumAdd'))")
	public SaveCurriculumResponse execute(@P("request") SaveCurriculumRequest request, SessionContext context) {
		try {
			CurriculumInterface curriculum = request.getCurriculum();
			sLog.debug("saveCurriculum(curriculum=" + curriculum.getId() + ")");
			Long s0 = System.currentTimeMillis();
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			Transaction tx = null;
			try {
				tx = hibSession.beginTransaction();
				
				Hashtable<String, CourseOffering> courses = new Hashtable<String, CourseOffering>();
				if (curriculum.hasCourses())
					for (CourseInterface course: curriculum.getCourses()) {
						CourseOffering courseOffering = getCourse(hibSession, course.getCourseName(), getAcademicSessionId(context));
						if (courseOffering == null) throw new CurriculaException(MESSAGES.errorCourseDoesNotExist(course.getCourseName()));
						courses.put(course.getCourseName(), courseOffering);
					}
			
				Curriculum c = null;
				if (curriculum.getId() != null) {
					c = CurriculumDAO.getInstance().get(curriculum.getId(), hibSession);
					if (c == null) throw new CurriculaException(MESSAGES.errorCurriculumDoesNotExist(curriculum.getId().toString()));
				} else {
					c = new Curriculum();
				}
				c.setAbbv(curriculum.getAbbv());
				c.setName(curriculum.getName());
				c.setMultipleMajors(curriculum.isMultipleMajors());
				c.setAcademicArea(AcademicAreaDAO.getInstance().get(curriculum.getAcademicArea().getId(), hibSession));
				c.setDepartment(DepartmentDAO.getInstance().get(curriculum.getDepartment().getId(), hibSession));
				if (c.getMajors() == null) {
					c.setMajors(new HashSet());
					if (curriculum.hasMajors()) 
						for (MajorInterface m: curriculum.getMajors()) {
							c.getMajors().add(PosMajorDAO.getInstance().get(m.getId(), hibSession));
						}
				} else {
					HashSet<PosMajor> remove = new HashSet<PosMajor>(c.getMajors());
					if (curriculum.hasMajors()) 
						majors: for (MajorInterface m: curriculum.getMajors()) {
							for (Iterator<PosMajor> i = c.getMajors().iterator(); i.hasNext();) {
								PosMajor major = i.next();
								if (major.getUniqueId().equals(m.getId())) {
									remove.remove(major); continue majors;
								}
							}
							c.getMajors().add(PosMajorDAO.getInstance().get(m.getId(), hibSession));
						}
					if (!remove.isEmpty())
						c.getMajors().removeAll(remove);
				}
				if (c.getUniqueId() == null)
					hibSession.persist(c);
				else
					hibSession.merge(c);

				Hashtable<Long, CurriculumClassification> classifications = new Hashtable<Long, CurriculumClassification>();
				Hashtable<String, CurriculumCourseGroup> groups = new Hashtable<String, CurriculumCourseGroup>();
				HashSet<CurriculumCourse> remaining = new HashSet<CurriculumCourse>();
				HashSet<CurriculumCourseGroup> remainingGroups = new HashSet<CurriculumCourseGroup>();
				int ord = 0;
				if (c.getClassifications() == null) {
					c.setClassifications(new HashSet());
					for (CurriculumClassificationInterface clasf: curriculum.getClassifications()) {
						CurriculumClassification cl = new CurriculumClassification();
						cl.setAcademicClassification(AcademicClassificationDAO.getInstance().get(clasf.getAcademicClassification().getId()));
						cl.setName(clasf.getName().isEmpty() ? clasf.getAcademicClassification().getCode() : clasf.getName());
						cl.setNrStudents(clasf.getExpected());
						cl.setCurriculum(c);
						cl.setOrd(ord++);
						c.getClassifications().add(cl);
						classifications.put(cl.getAcademicClassification().getUniqueId(), cl);
						hibSession.persist(cl);
					}
				} else {
					HashSet<CurriculumClassification> remove = new HashSet<CurriculumClassification>(c.getClassifications());
					clasf: for (CurriculumClassificationInterface clasf: curriculum.getClassifications()) {
						for (Iterator<CurriculumClassification> i = c.getClassifications().iterator(); i.hasNext();) {
							CurriculumClassification cl = i.next();
							if (cl.getAcademicClassification().getUniqueId().equals(clasf.getAcademicClassification().getId())) {
								cl.setName(clasf.getName().isEmpty() ? clasf.getAcademicClassification().getCode() : clasf.getName());
								cl.setNrStudents(clasf.getExpected());
								remove.remove(cl);
								classifications.put(cl.getAcademicClassification().getUniqueId(), cl);
								for (Iterator<CurriculumCourse> j = cl.getCourses().iterator(); j.hasNext();) {
									CurriculumCourse cc = j.next();
									for (Iterator<CurriculumCourseGroup> k = cc.getGroups().iterator(); k.hasNext(); ) {
										CurriculumCourseGroup g = k.next();
										groups.put(g.getName(), g);
										remainingGroups.add(g);
									}
									remaining.add(cc);
								}
								hibSession.merge(cl);
								continue clasf;
							}
						}
						CurriculumClassification cl = new CurriculumClassification();
						cl.setAcademicClassification(AcademicClassificationDAO.getInstance().get(clasf.getAcademicClassification().getId()));
						cl.setName(clasf.getName().isEmpty() ? clasf.getAcademicClassification().getCode() : clasf.getName());
						cl.setNrStudents(clasf.getExpected());
						cl.setOrd(ord++);
						cl.setCurriculum(c);
						c.getClassifications().add(cl);
						classifications.put(cl.getAcademicClassification().getUniqueId(), cl);
						hibSession.persist(cl);
					}
					if (!remove.isEmpty()) {
						for (CurriculumClassification cl: remove) {
							for (Iterator<CurriculumCourse> j = cl.getCourses().iterator(); j.hasNext();) {
								CurriculumCourse cc = j.next();
								for (Iterator<CurriculumCourseGroup> k = cc.getGroups().iterator(); k.hasNext(); ) {
									CurriculumCourseGroup g = k.next();
									groups.put(g.getName(), g);
									remainingGroups.add(g);
								}
								remaining.add(cc);
							}
							c.getClassifications().remove(cl);
							cl.setCurriculum(null);
							hibSession.remove(cl);
						}
					}
				}

				if (curriculum.hasCourses())
					for (CourseInterface course: curriculum.getCourses()) {
						CourseOffering courseOffering = courses.get(course.getCourseName());
						for (CurriculumCourseInterface cc: course.getCurriculumCourses()) {
							if (cc == null) continue;
							CurriculumClassification clasf = classifications.get(cc.getCurriculumClassificationId());
							if (clasf == null) continue;
							CurriculumCourse cx = null;
							if (clasf.getCourses() == null) {
								clasf.setCourses(new HashSet());
							} else {
								for (Iterator<CurriculumCourse> i = clasf.getCourses().iterator(); i.hasNext();) {
									CurriculumCourse x = i.next();
									if (x.getCourse().equals(courseOffering)) {
										x.setPercShare(cc.getShare());
										remaining.remove(x);
										cx = x;
										break;
									}
								}
							}
							if (cx == null) {
								cx = new CurriculumCourse();
								clasf.getCourses().add(cx);
								cx.setClassification(clasf);
								cx.setCourse(courseOffering);
								cx.setPercShare(cc.getShare());
								cx.setOrd(ord++);
							}
							if (course.hasGroups()) {
								if (cx.getGroups() == null) cx.setGroups(new HashSet());
								HashSet<CurriculumCourseGroup> delete = new HashSet<CurriculumCourseGroup>(cx.getGroups());
								for (CurriculumCourseGroupInterface gr: course.getGroups()) {
									CurriculumCourseGroup g = groups.get(gr.getName());
									if (g == null) {
										g = new CurriculumCourseGroup();
										g.setName(gr.getName());
										g.setColor(gr.getColor());
										g.setType(gr.getType());
										g.setCurriculum(c);
										groups.put(g.getName(), g);
										hibSession.persist(g);
									} else {
										g.setName(gr.getName());
										g.setColor(gr.getColor());
										g.setType(gr.getType());
										hibSession.merge(g);
										remainingGroups.remove(g);
									}
									if (!delete.remove(g)) {
										cx.getGroups().add(g);
									}
								}
								if (!delete.isEmpty()) {
									cx.getGroups().removeAll(delete);
								}
							} else if (cx.getGroups() != null && !cx.getGroups().isEmpty()) {
								cx.getGroups().clear();
							}
							if (cx.getUniqueId() == null)
								hibSession.persist(cx);
							else
								hibSession.merge(cx);
						}
					}
				
				if (!remaining.isEmpty()) {
					for (CurriculumCourse cc: remaining) {
						cc.getClassification().getCourses().remove(cc);
						cc.setClassification(null);
						cc.getGroups().clear();
						hibSession.remove(cc);
					}
				}
				
				if (!remainingGroups.isEmpty()) {
					for (CurriculumCourseGroup g: remainingGroups) {
						hibSession.remove(g);
					}
				}
				
				if (c.getUniqueId() == null) {
					hibSession.persist(c);
				} else {
					hibSession.merge(c);
				}
				
				ChangeLog.addChange(hibSession,
						context,
						c,
						c.getAbbv(),
						Source.CURRICULUM_EDIT, 
						(curriculum.getId() == null ? Operation.CREATE : Operation.UPDATE),
						null,
						c.getDepartment());
				
				hibSession.flush();
				tx.commit(); tx = null;

				sLog.debug("Saved 1 curriculum (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
				return new SaveCurriculumResponse().forValue(c.getUniqueId());
			} finally {
				try {
					if (tx != null && tx.isActive()) {
						tx.rollback();
					}
				} catch (Exception e) {}
				hibSession.close();
			}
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
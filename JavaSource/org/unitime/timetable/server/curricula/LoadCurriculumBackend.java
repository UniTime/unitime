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
import java.util.Map;
import java.util.TreeSet;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.parameters.P;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.CurriculumInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicAreaInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CourseInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumCourseGroupInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumCourseInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.DepartmentInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.MajorInterface;
import org.unitime.timetable.gwt.shared.CurriculumServices.LoadCurriculumRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.LoadCurriculumResponse;
import org.unitime.timetable.model.ChangeLog;
import org.unitime.timetable.model.Curriculum;
import org.unitime.timetable.model.CurriculumClassification;
import org.unitime.timetable.model.CurriculumCourse;
import org.unitime.timetable.model.CurriculumCourseGroup;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.util.Constants;

@GwtRpcImplements(LoadCurriculumRequest.class)
public class LoadCurriculumBackend extends CurriculumBackend implements GwtRpcImplementation<LoadCurriculumRequest, LoadCurriculumResponse> {
	@Override
	@PreAuthorize("checkPermission(#request.curriculumId, 'Curriculum', 'CurriculumDetail')")
	public LoadCurriculumResponse execute(@P("request") LoadCurriculumRequest request, SessionContext context) {
		try {
			Long curriculumId = request.getCurriculumId();
			sLog.debug("loadCurriculum(curriculumId=" + curriculumId + ")");
			Long s0 = System.currentTimeMillis();

			Long sessionId = getAcademicSessionId(context);
			TreeSet<AcademicClassificationInterface> academicClassifications = loadAcademicClassifications(sessionId);
			Hashtable<Long, Integer> classifications = new Hashtable<Long, Integer>();
			int idx = 0;
			for (AcademicClassificationInterface clasf: academicClassifications) {
				classifications.put(clasf.getId(), idx++);
			}
			
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			boolean hasSnapshotData = hasSnapshotData(hibSession, sessionId);
			try {
				Curriculum c = CurriculumDAO.getInstance().get(curriculumId, hibSession);
				if (c == null) throw new CurriculaException(MESSAGES.errorCurriculumDoesNotExist(curriculumId == null ? "null" : curriculumId.toString()));
				Hashtable<String,HashMap<String, Float>> rules = getRules(hibSession, c.getAcademicArea().getUniqueId());
				Hashtable<String,HashMap<String, Float>> snapshotRules = null;
				if (hasSnapshotData) {
					snapshotRules = getSnapshotRules(hibSession, c.getAcademicArea().getUniqueId(), sessionId);
				}
				
				CurriculumInterface curriculumIfc = new CurriculumInterface();
				curriculumIfc.setId(c.getUniqueId());
				curriculumIfc.setAbbv(c.getAbbv());
				curriculumIfc.setName(c.getName());
				curriculumIfc.setEditable(context.hasPermission(c, Right.CurriculumEdit));
				curriculumIfc.setMultipleMajors(c.isMultipleMajors());
				curriculumIfc.setSessionHasSnapshotData(hasSnapshotData);
				DepartmentInterface deptIfc = new DepartmentInterface();
				deptIfc.setId(c.getDepartment().getUniqueId());
				deptIfc.setAbbv(c.getDepartment().getAbbreviation());
				deptIfc.setCode(c.getDepartment().getDeptCode());
				deptIfc.setName(c.getDepartment().getName());
				curriculumIfc.setDepartment(deptIfc);
				AcademicAreaInterface areaIfc = new AcademicAreaInterface();
				areaIfc.setId(c.getAcademicArea().getUniqueId());
				areaIfc.setAbbv(c.getAcademicArea().getAcademicAreaAbbreviation());
				areaIfc.setName(Constants.curriculaToInitialCase(c.getAcademicArea().getTitle()));
				curriculumIfc.setAcademicArea(areaIfc);
				for (Iterator<PosMajor> i = c.getMajors().iterator(); i.hasNext(); ) {
					PosMajor major = i.next();
					MajorInterface majorIfc = new MajorInterface();
					majorIfc.setId(major.getUniqueId());
					majorIfc.setCode(major.getCode());
					majorIfc.setName(Constants.curriculaToInitialCase(major.getName()));
					curriculumIfc.addMajor(majorIfc);
				}
				
				Hashtable<Long, Integer> clasf2enrl = loadClasf2enrl(hibSession, c);
				Hashtable<Long, Integer> clasf2req = loadClasf2req(hibSession, c);
				Hashtable<String, Hashtable<String, Integer>> clasfMajor2ll = loadClasfMajor2ll(hibSession, c);
				
				for (AcademicClassificationInterface clasf: academicClassifications) {
					CurriculumClassificationInterface clasfIfc = new CurriculumClassificationInterface();
					clasfIfc.setName(clasf.getCode());
					clasfIfc.setCurriculumId(c.getUniqueId());
					int lastLike = 0;
					float proj = 0;
					float snapshotProj = 0;
					Hashtable<String, Integer> major2ll = clasfMajor2ll.get(clasf.getCode());
					if (major2ll != null) {
						if (c.isMultipleMajors() && c.getMajors().size() > 1) {
							double rule = 1.0f;
							double snapshotRule = 1.0f;
							for (PosMajor m: c.getMajors()){
								rule *= getProjection(rules, m.getCode(), clasf.getCode());
								if (hasSnapshotData) {
									snapshotRule *= getSnapshotProjection(snapshotRules, m.getCode(), clasf.getCode());
								}
							}
							for (Integer ll: major2ll.values())
								lastLike += ll;
							proj = (float) (Math.pow(rule, 1.0 / c.getMajors().size()) * lastLike);
							if (hasSnapshotData) {
								snapshotProj = (float) (Math.pow(snapshotRule, 1.0 / c.getMajors().size()) * lastLike);
							}
						} else {
							for (Map.Entry<String,Integer> m2l: major2ll.entrySet()) {
								lastLike += m2l.getValue();
								proj += getProjection(rules, m2l.getKey(), clasf.getCode()) * m2l.getValue();
								if (hasSnapshotData) {
									snapshotProj += getSnapshotProjection(snapshotRules, m2l.getKey(), clasf.getCode()) * m2l.getValue();
								}	
							}
						}
					}
					clasfIfc.setLastLike(lastLike == 0 ? null : lastLike);
					clasfIfc.setProjection(Math.round(proj) == 0 ? null : Math.round(proj));
					
					clasfIfc.setSessionHasSnapshotData(hasSnapshotData);
					if (hasSnapshotData) {
						clasfIfc.setSnapshotProjection(Math.round(snapshotProj) == 0 ? null : Math.round(snapshotProj));
					} else {
						clasfIfc.setSnapshotProjection(null);
					}
					clasfIfc.setEnrollment(clasf2enrl.get(clasf.getId()));
					clasfIfc.setRequested(clasf2req.get(clasf.getId()));
					AcademicClassificationInterface acadClasfIfc = new AcademicClassificationInterface();
					acadClasfIfc.setId(clasf.getId());
					acadClasfIfc.setName(clasf.getName());
					acadClasfIfc.setCode(clasf.getCode());
					clasfIfc.setAcademicClassification(acadClasfIfc);
					curriculumIfc.addClassification(clasfIfc);
				}
				
				Hashtable<Long, CurriculumCourseGroupInterface> groups = new Hashtable<Long, CurriculumInterface.CurriculumCourseGroupInterface>();
				
				if (c.isMultipleMajors() && !c.getMajors().isEmpty()) {
					for (Curriculum x: (List<Curriculum>)hibSession.createQuery(
							"select distinct x from Curriculum x, Curriculum c inner join c.majors m where " +
							"c.uniqueId = :curriculumId and x.uniqueId != c.uniqueId and c.academicArea = x.academicArea and (x.majors is empty or m in elements(x.majors))",
							Curriculum.class)
							.setParameter("curriculumId", c.getUniqueId()).setCacheable(true).list()) {
						if (x.getMajors().size() > 1) continue;
						String template = x.getAcademicArea().getAcademicAreaAbbreviation();
						String groupPrefix = x.getAcademicArea().getAcademicAreaAbbreviation() + " ";
						for (PosMajor major: x.getMajors()) {
							groupPrefix = major.getCode() + " ";
							template = major.getCode();
						}
						for (CurriculumClassification clasf: x.getClassifications()) {
							CurriculumClassificationInterface clasfIfc = curriculumIfc.getClassification(clasf.getAcademicClassification().getUniqueId());
							clasfIfc.setExpected(0);
							if (hasSnapshotData) {
								clasfIfc.setSnapshotExpected(0);
							} else {
								clasfIfc.setSnapshotExpected(null);
							}
							idx = classifications.get(clasf.getAcademicClassification().getUniqueId());
							for (CurriculumCourse course: clasf.getCourses()) {
								CourseInterface courseIfc = curriculumIfc.getCourse(course.getCourse().getUniqueId());
								if (courseIfc == null) {
									courseIfc = new CourseInterface();
									courseIfc.setId(course.getCourse().getUniqueId());
									courseIfc.setCourseName(course.getCourse().getCourseName());
									curriculumIfc.addCourse(courseIfc);
								}
								CurriculumCourseInterface curCourseIfc = courseIfc.getCurriculumCourse(idx);
								if (curCourseIfc == null) {
									curCourseIfc = new CurriculumCourseInterface();
									curCourseIfc.setCourseOfferingId(course.getCourse().getUniqueId());
									curCourseIfc.setCourseName(course.getCourse().getCourseName());
									curCourseIfc.setDefaultShare(course.getPercShare());
									curCourseIfc.setSessionHasSnapshotData(hasSnapshotData);
									if (hasSnapshotData) {
										curCourseIfc.setDefaultSnapshotShare(course.getSnapshotPercShare());
									}
									courseIfc.setCurriculumCourse(idx, curCourseIfc);
									curCourseIfc.addTemplate(template);
								} else { 
									if (course.getPercShare() >= curCourseIfc.getDefaultShare()) {
										curCourseIfc.setDefaultShare(course.getPercShare());
										curCourseIfc.addTemplate(template);
									}
									if (hasSnapshotData && course.getSnapshotPercShare() != null && course.getSnapshotPercShare() >= curCourseIfc.getDefaultSnapshotShare()) {
										curCourseIfc.setDefaultSnapshotShare(course.getSnapshotPercShare());
										curCourseIfc.addTemplate(template);
									}
								}
								for (CurriculumCourseGroup group: course.getGroups()) {
									CurriculumCourseGroupInterface g = groups.get(group.getUniqueId());
									if (g == null) {
										g = new CurriculumCourseGroupInterface();
										g.setName(groupPrefix + group.getName());
										g.setType(group.getType());
										g.setEditable(false);
										g.setColor(group.getColor());
										groups.put(group.getUniqueId(), g);
									}
									courseIfc.addGroup(g);
								}
							}
						}
					}
				}
				
				for (CurriculumClassification clasf: c.getClassifications()) {
					CurriculumClassificationInterface clasfIfc = curriculumIfc.getClassification(clasf.getAcademicClassification().getUniqueId());
					clasfIfc.setId(clasf.getUniqueId());
					clasfIfc.setExpected(clasf.getNrStudents());
					if (hasSnapshotData) {
						clasfIfc.setSnapshotExpected(clasf.getSnapshotNrStudents());
					} else {
						clasfIfc.setSnapshotExpected(null);
					}
					idx = classifications.get(clasf.getAcademicClassification().getUniqueId());
					
					for (CurriculumCourse course: clasf.getCourses()) {
						CourseInterface courseIfc = curriculumIfc.getCourse(course.getCourse().getUniqueId());
						if (courseIfc == null) {
							courseIfc = new CourseInterface();
							courseIfc.setId(course.getCourse().getUniqueId());
							courseIfc.setCourseName(course.getCourse().getCourseName());
							curriculumIfc.addCourse(courseIfc);
						}
						CurriculumCourseInterface curCourseIfc = courseIfc.getCurriculumCourse(idx);
						if (curCourseIfc == null) {
							curCourseIfc = new CurriculumCourseInterface();
							curCourseIfc.setCourseOfferingId(course.getCourse().getUniqueId());
							curCourseIfc.setShare(course.getPercShare());
							if (hasSnapshotData) {
								curCourseIfc.setSnapshotShare(course.getSnapshotPercShare());
							}
							curCourseIfc.setCourseName(course.getCourse().getCourseName());
							courseIfc.setCurriculumCourse(idx, curCourseIfc);
						}
						curCourseIfc.setId(course.getUniqueId());
						curCourseIfc.setCurriculumClassificationId(clasf.getUniqueId());
						curCourseIfc.setShare(course.getPercShare());
						
						if (hasSnapshotData) {
							curCourseIfc.setSnapshotShare(course.getSnapshotPercShare());
						}
						for (CurriculumCourseGroup group: course.getGroups()) {
							CurriculumCourseGroupInterface g = groups.get(group.getUniqueId());
							if (g == null) {
								g = new CurriculumCourseGroupInterface();
								g.setName(group.getName());
								g.setType(group.getType());
								g.setEditable(true);
								g.setColor(group.getColor());
								g.setId(group.getUniqueId());
								groups.put(group.getUniqueId(), g);
							}
							courseIfc.addGroup(g);
						}
					}
				}
				
				if (curriculumIfc.hasClassifications() && curriculumIfc.hasCourses()) {
					Hashtable<Long, Hashtable<Long, Integer>> clasf2course2enrl = loadClasfCourse2enrl(hibSession, c);
					Hashtable<Long, Hashtable<Long, Integer>> clasf2course2req = loadClasfCourse2req(hibSession, c);
					Hashtable<String, Hashtable<String, Hashtable<Long, Integer>>> clasfMajor2course2ll = loadClasfMajorCourse2ll(hibSession, c);
					for (CurriculumClassificationInterface clasfIfc: curriculumIfc.getClassifications()) {
						idx = classifications.get(clasfIfc.getAcademicClassification().getId());
						Hashtable<Long, Integer> course2enrl = clasf2course2enrl.get(clasfIfc.getAcademicClassification().getId());
						Hashtable<Long, Integer> course2req = clasf2course2req.get(clasfIfc.getAcademicClassification().getId());
						Hashtable<String, Hashtable<Long, Integer>> major2course2ll = clasfMajor2course2ll.get(clasfIfc.getAcademicClassification().getCode());
						for (CourseInterface courseIfc: curriculumIfc.getCourses()) {
							CurriculumCourseInterface curCourseIfc = courseIfc.getCurriculumCourse(idx);
							if (curCourseIfc != null) {
								curCourseIfc.setEnrollment(course2enrl == null ? null : course2enrl.get(courseIfc.getId()));
								curCourseIfc.setRequested(course2req == null ? null : course2req.get(courseIfc.getId()));
								int courseLastLike = 0;
								float courseProj = 0;
								float courseSnapshotProj = 0;
								if (c.isMultipleMajors() && c.getMajors().size() > 2) {
									if (major2course2ll != null) {
										for (Hashtable<Long,Integer> m2l: major2course2ll.values()) {
											Integer ll = m2l.get(courseIfc.getId());
											if (ll != null)
												courseLastLike += ll;
										}
										double rule = 1.0;
										double snapshotRule = 1.0;
										for (PosMajor m: c.getMajors()) {
											rule *= getProjection(rules, m.getCode(), clasfIfc.getAcademicClassification().getCode());
											if (hasSnapshotData) {
												snapshotRule *= getSnapshotProjection(snapshotRules, m.getCode(), clasfIfc.getAcademicClassification().getCode());
											}
										}
										courseProj = (float)(Math.pow(rule, 1.0 / c.getMajors().size()) * courseLastLike);
										if (hasSnapshotData) {
											courseSnapshotProj = (float)(Math.pow(snapshotRule, 1.0 / c.getMajors().size()) * courseLastLike);
										}
									}
								} else {
									if (major2course2ll != null) {
										for (Map.Entry<String,Hashtable<Long,Integer>> m2l: major2course2ll.entrySet()) {
											Integer ll = m2l.getValue().get(courseIfc.getId());
											if (ll != null) {
												courseLastLike += ll;
												courseProj += ll * getProjection(rules, m2l.getKey(), clasfIfc.getAcademicClassification().getCode());
												if (hasSnapshotData) {
													courseSnapshotProj += ll * getSnapshotProjection(snapshotRules, m2l.getKey(), clasfIfc.getAcademicClassification().getCode());
												}
											}
										}
									}
								}
								curCourseIfc.setLastLike(courseLastLike == 0 ? null : courseLastLike);
								curCourseIfc.setProjection(Math.round(courseProj) == 0 ? null : Math.round(courseProj));
								
								curCourseIfc.setSessionHasSnapshotData(hasSnapshotData);
								if (hasSnapshotData) {
									curCourseIfc.setSnapshotProjection(Math.round(courseSnapshotProj) == 0 ? null : Math.round(courseSnapshotProj));
								} else {
									curCourseIfc.setSnapshotProjection(null);
								}
							}
						}
					}
				}
				
				ChangeLog ch = ChangeLog.findLastChange(c);
				if (ch != null) curriculumIfc.setLastChange(ch.getShortLabel());
				
				sLog.debug("Loaded 1 curriculum (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
				return new LoadCurriculumResponse().forValue(curriculumIfc);
			} finally {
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
	
	private Hashtable<Long, Hashtable<Long, Integer>> loadClasfCourse2enrl(org.hibernate.Session hibSession, Curriculum c) {
		List<Object[]> lines = null;
		String select = "a.academicClassification.uniqueId, c.uniqueId, sum(a.weight)";
		String from = "CourseOffering c, Student s inner join s.areaClasfMajors a inner join a.major m";
		String where = "c.uniqueId in (select e.courseOffering.uniqueId from StudentClassEnrollment e where e.student.uniqueId = s.uniqueId) and s.session.uniqueId = :sessionId and a.academicArea.uniqueId = :areaId";
		String group = "a.academicClassification.uniqueId, c.uniqueId";
		if (c.getMajors().isEmpty()) {
			// students with no major
			if (!c.isMultipleMajors())
				lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("areaId", c.getAcademicArea().getUniqueId())
					.setCacheable(true).list();
		} else if (!c.isMultipleMajors() || c.getMajors().size() == 1) {
			// students with one major
			List<Long> majorIds = new ArrayList<Long>();
			for (PosMajor major: c.getMajors())
				majorIds.add(major.getUniqueId());
			lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " and m.uniqueId in :majorIds group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("areaId", c.getAcademicArea().getUniqueId())
					.setParameterList("majorIds", majorIds)
					.setCacheable(true).list();
		} else {
			// students with multiple majors
			Map<String, Long> params = new HashMap<String, Long>();
			int idx = 0;
			for (PosMajor major: c.getMajors()) {
				if (idx == 0) {
					where += " and m.uniqueId = :m" + idx;
				} else {
					from += " inner join s.areaClasfMajors a" + idx;
					where += " and a" + idx + ".academicArea.uniqueId = :areaId and a" + idx + ".major.uniqueId = :m" + idx;
					
				}
				params.put("m" + idx, major.getUniqueId());
				idx ++;
			}
			org.hibernate.query.Query q = hibSession.createQuery("select " + select + " from " + from + " where " + where + " group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("areaId", c.getAcademicArea().getUniqueId());
			for (Map.Entry<String, Long> e: params.entrySet())
				q.setParameter(e.getKey(), e.getValue());
			lines = q.setCacheable(true).list();
		}
		Hashtable<Long, Hashtable<Long, Integer>> clasf2course2enrl = new Hashtable<Long, Hashtable<Long,Integer>>();
		if (lines != null)
			for (Object[] o : lines) {
				Long clasfId = (Long)o[0];
				if (clasfId == null) continue;
				Long courseId = (Long)o[1];
				int enrl = Math.round(((Number)o[2]).floatValue());
				Hashtable<Long, Integer> course2enrl = clasf2course2enrl.get(clasfId);
				if (course2enrl == null) {
					course2enrl = new Hashtable<Long, Integer>();
					clasf2course2enrl.put(clasfId, course2enrl);
				}
				course2enrl.put(courseId, enrl);
			}		
		return clasf2course2enrl;
	}
	
	private Hashtable<Long, Hashtable<Long, Integer>> loadClasfCourse2req(org.hibernate.Session hibSession, Curriculum c) {
		List<Object[]> lines = null;
		String select = "a.academicClassification.uniqueId, r.courseOffering.uniqueId, sum(a.weight)";
		String from = "CourseRequest r inner join r.courseDemand.student s inner join s.areaClasfMajors a inner join a.major m";
		String where = "s.session.uniqueId = :sessionId and a.academicArea.uniqueId = :areaId";
		String group = "a.academicClassification.uniqueId, r.courseOffering.uniqueId";
		if (c.getMajors().isEmpty()) {
			// students with no major
			if (!c.isMultipleMajors())
				lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("areaId", c.getAcademicArea().getUniqueId())
					.setCacheable(true).list();
		} else if (!c.isMultipleMajors() || c.getMajors().size() == 1) {
			// students with one major
			List<Long> majorIds = new ArrayList<Long>();
			for (PosMajor major: c.getMajors())
				majorIds.add(major.getUniqueId());
			lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " and m.uniqueId in :majorIds group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("areaId", c.getAcademicArea().getUniqueId())
					.setParameterList("majorIds", majorIds)
					.setCacheable(true).list();
		} else {
			// students with multiple majors
			Map<String, Long> params = new HashMap<String, Long>();
			int idx = 0;
			for (PosMajor major: c.getMajors()) {
				if (idx == 0) {
					where += " and m.uniqueId = :m" + idx;
				} else {
					from += " inner join s.areaClasfMajors a" + idx;
					where += " and a" + idx + ".academicArea.uniqueId = :areaId and a" + idx + ".major.uniqueId = :m" + idx;
				}
				params.put("m" + idx, major.getUniqueId());
				idx ++;
			}
			org.hibernate.query.Query q = hibSession.createQuery("select " + select + " from " + from + " where " + where + " group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("areaId", c.getAcademicArea().getUniqueId());
			for (Map.Entry<String, Long> e: params.entrySet())
				q.setParameter(e.getKey(), e.getValue());
			lines = q.setCacheable(true).list();
		}
		Hashtable<Long, Hashtable<Long, Integer>> clasf2course2enrl = new Hashtable<Long, Hashtable<Long,Integer>>();
		if (lines != null)
			for (Object[] o: lines) {
				Long clasfId = (Long)o[0];
				if (clasfId == null) continue;
				Long courseId = (Long)o[1];
				int enrl = Math.round(((Number)o[2]).floatValue());
				Hashtable<Long, Integer> course2enrl = clasf2course2enrl.get(clasfId);
				if (course2enrl == null) {
					course2enrl = new Hashtable<Long, Integer>();
					clasf2course2enrl.put(clasfId, course2enrl);
				}
				course2enrl.put(courseId, enrl);
			}
		return clasf2course2enrl;
	}
}
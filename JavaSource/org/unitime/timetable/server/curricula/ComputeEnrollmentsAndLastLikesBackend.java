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
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CourseInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumStudentsInterface;
import org.unitime.timetable.gwt.shared.CurriculumServices.ComputeEnrollmentsAndLastLikesRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.ComputeEnrollmentsAndLastLikesResponse;
import org.unitime.timetable.model.AcademicArea;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.dao.AcademicAreaDAO;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.model.dao.PosMajorDAO;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(ComputeEnrollmentsAndLastLikesRequest.class)
public class ComputeEnrollmentsAndLastLikesBackend extends CurriculumBackend implements GwtRpcImplementation<ComputeEnrollmentsAndLastLikesRequest, ComputeEnrollmentsAndLastLikesResponse> {
	@Override
	@PreAuthorize("checkPermission('CurriculumView')")
	public ComputeEnrollmentsAndLastLikesResponse execute(ComputeEnrollmentsAndLastLikesRequest request, SessionContext context) {
		try {
			Long acadAreaId = request.getAcadAreaId();
			List<Long> majors = request.getMajors();
			boolean multipleMajors = request.getMultipleMajors();
			sLog.debug("computeEnrollmentsAndLastLikes(acadAreaId=" + acadAreaId + ", majors=" + majors + ")");
			Long s0 = System.currentTimeMillis();
			if (acadAreaId == null) return new ComputeEnrollmentsAndLastLikesResponse().forValue(new HashMap<String, CurriculumStudentsInterface[]>());
			Hashtable<Long, Integer> classificationIndex = new Hashtable<Long, Integer>();
			int idx = 0;
			Long sessionId = getAcademicSessionId(context);
			boolean hasSnapshotData = hasSnapshotData(CurriculumDAO.getInstance().getSession(), sessionId);
			TreeSet<AcademicClassificationInterface> classifications = loadAcademicClassifications(sessionId);
			for (AcademicClassificationInterface clasf: classifications) {
				classificationIndex.put(clasf.getId(), idx++);
			}
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			HashMap<String, CurriculumStudentsInterface[]> results = new HashMap<String, CurriculumStudentsInterface[]>();
			try {
				Hashtable<String,HashMap<String, Float>> rules = getRules(hibSession, acadAreaId);
				Hashtable<String, HashMap<String, Float>> snapshotRules = getSnapshotRules(hibSession, acadAreaId, sessionId);

				AcademicArea acadArea = AcademicAreaDAO.getInstance().get(acadAreaId, hibSession);
				
				List<PosMajor> posMajors = new ArrayList<PosMajor>();
				for (Long majorId: majors) {
					posMajors.add(PosMajorDAO.getInstance().get(majorId,hibSession));
				}
				
				Hashtable<Long, Map<Long, Double>> clasf2enrl = loadClasf2enrl(hibSession, acadAreaId, majors, multipleMajors, sessionId);
				
				Hashtable<Long, Map<Long, Double>> clasf2req = loadClasf2req(hibSession, acadAreaId, majors, multipleMajors, sessionId);

				Hashtable<Long, Hashtable<CourseInterface, Map<Long, Double>>> clasf2course2enrl = loadClasfCourse2enrl(hibSession, acadAreaId, majors, multipleMajors, sessionId);
				
				Hashtable<Long, Hashtable<CourseInterface, Map<Long, Double>>> clasf2course2req = loadClasfCourse2req(hibSession, acadAreaId, majors, multipleMajors, sessionId);
				
				Hashtable<String, HashMap<String, Map<Long, Double>>> clasf2ll = loadClasfMajor2ll(hibSession, acadArea.getAcademicAreaAbbreviation(), posMajors, multipleMajors, sessionId);
				
				Hashtable<String, Hashtable<CourseInterface, HashMap<String, Map<Long, Double>>>> clasf2course2ll = loadClasfCourseMajor2ll(hibSession, acadArea.getAcademicAreaAbbreviation(), posMajors, multipleMajors, sessionId);
				
				for (AcademicClassificationInterface clasf: classifications) {
					
					CurriculumStudentsInterface[] x = results.get("");
					if (x == null) {
						x = new CurriculumStudentsInterface[classificationIndex.size()];
						results.put("", x);
					}
					
					int col = classificationIndex.get(clasf.getId());
					x[col] = new CurriculumStudentsInterface();
					x[col].setProjection(rules.get(clasf.getCode()));
					x[col].setEnrolledStudents(clasf2enrl.get(clasf.getId()));
					x[col].setLastLikeStudents(clasf2ll.get(clasf.getCode()));
					x[col].setRequestedStudents(clasf2req.get(clasf.getId()));
					x[col].setSnapshotProjection(snapshotRules.get(clasf.getCode()));
					x[col].setSessionHasSnapshotData(hasSnapshotData);
					
					Hashtable<CourseInterface, HashMap<String, Map<Long, Double>>> lastLike = clasf2course2ll.get(clasf.getCode());
					Hashtable<CourseInterface, Map<Long, Double>> enrollment = clasf2course2enrl.get(clasf.getId());
					Hashtable<CourseInterface, Map<Long, Double>> requested = clasf2course2req.get(clasf.getId());
					
					TreeSet<CourseInterface> courses = new TreeSet<CourseInterface>(new Comparator<CourseInterface>() {
						public int compare(CourseInterface c1, CourseInterface c2) {
							int cmp = c1.getCourseName().compareTo(c2.getCourseName());
							if (cmp != 0) return cmp;
							return c1.getId().compareTo(c2.getId());
						}
					});
					
					if (lastLike != null)
						courses.addAll(lastLike.keySet());
					
					if (enrollment != null)
						courses.addAll(enrollment.keySet());
					
					if (requested != null)
						courses.addAll(requested.keySet());
					
					for (CourseInterface co: courses) {
						CurriculumStudentsInterface[] c = results.get(co.getCourseName());
						if (c == null) {
							c = new CurriculumStudentsInterface[classificationIndex.size()];
							results.put(co.getCourseName(), c);
						}
						c[col] = new CurriculumStudentsInterface();
						c[col].setProjection(rules == null ? null : rules.get(clasf.getCode()));
						c[col].setEnrolledStudents(enrollment == null ? null : enrollment.get(co));
						c[col].setLastLikeStudents(lastLike == null ? null : lastLike.get(co));
						c[col].setRequestedStudents(requested == null ? null : requested.get(co));
						c[col].setSnapshotProjection(snapshotRules == null ? null : snapshotRules.get(clasf.getCode()));
						c[col].setSessionHasSnapshotData(hasSnapshotData);
					}
				}
			} finally {
				hibSession.close();
			}
			sLog.debug("Found " + results.size() + " courses with enrollments/last-like data (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return new ComputeEnrollmentsAndLastLikesResponse().forValue(results);
		} catch (PageAccessException e) {
			throw e;
		} catch (CurriculaException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new CurriculaException(e.getMessage());
		}
	}
	
	
	protected Hashtable<Long, Map<Long, Double>> loadClasf2enrl(org.hibernate.Session hibSession, Long acadAreaId, Collection<Long> majors, boolean multipleMajors, Long sessionId) {
		List<Object[]> lines = null;
		String select = "a.academicClassification.uniqueId, s.uniqueId, a.weight";
		String from = "Student s inner join s.areaClasfMajors a";
		String where = "s.classEnrollments is not empty and s.session.uniqueId = :sessionId and a.academicArea.uniqueId = :areaId";
		if (majors.isEmpty()) {
			// students with all majors
			if (!multipleMajors)
				lines = hibSession.createQuery("select " + select + " from " + from + " where " + where, Object[].class)
					.setParameter("sessionId", sessionId).setParameter("areaId", acadAreaId)
					.setCacheable(true).list();
		} else if (!multipleMajors || majors.size() == 1) {
			// students with one major
			lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " and a.major.uniqueId in :majorIds", Object[].class)
					.setParameter("sessionId", sessionId).setParameter("areaId", acadAreaId)
					.setParameterList("majorIds", majors)
					.setCacheable(true).list();
		} else {
			// students with multiple majors
			Map<String, Long> params = new HashMap<String, Long>();
			int idx = 0;
			for (Long major: majors) {
				if (idx == 0) {
					where += " and a.major.uniqueId = :m" + idx;
				} else {
					from += " inner join s.areaClasfMajors a" + idx;
					where += " and a" + idx + ".academicArea.uniqueId = :areaId and a" + idx + ".major.uniqueId = :m" + idx;
				}
				params.put("m" + idx, major);
				idx ++;
			}
			org.hibernate.query.Query q = hibSession.createQuery("select " + select + " from " + from + " where " + where, Object[].class)
					.setParameter("sessionId", sessionId).setParameter("areaId", acadAreaId);
			for (Map.Entry<String, Long> e: params.entrySet())
				q.setParameter(e.getKey(), e.getValue());
			lines = q.setCacheable(true).list();
		}
		Hashtable<Long, Map<Long, Double>> clasf2enrl = new Hashtable<Long, Map<Long, Double>>();
		if (lines != null)
			for (Object[] o : lines) {
				Long clasfId = (Long)o[0];
				Long studentId = (Long)o[1];
				Double weight = (Double)o[2];
				Map<Long, Double> students = clasf2enrl.get(clasfId);
				if (students == null) {
					students = new HashMap<Long, Double>();
					clasf2enrl.put(clasfId, students);
				}
				students.put(studentId, weight);
			}
		return clasf2enrl;
	}
	
	protected Hashtable<Long, Map<Long, Double>> loadClasf2req(org.hibernate.Session hibSession, Long acadAreaId, Collection<Long> majors, boolean multipleMajors, Long sessionId) {
		List<Object[]> lines = null;
		String select = "a.academicClassification.uniqueId, s.uniqueId, a.weight";
		String from = "Student s inner join s.areaClasfMajors a inner join a.major m";
		String where = "s.courseDemands is not empty and s.session.uniqueId = :sessionId and a.academicArea.uniqueId = :areaId";
		if (majors.isEmpty()) {
			// students with no major
			if (!multipleMajors)
				lines = hibSession.createQuery("select " + select + " from " + from + " where " + where, Object[].class)
					.setParameter("sessionId", sessionId).setParameter("areaId", acadAreaId)
					.setCacheable(true).list();
		} else if (!multipleMajors || majors.size() == 1) {
			// students with one major
			lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " and m.uniqueId in :majorIds", Object[].class)
					.setParameter("sessionId", sessionId).setParameter("areaId", acadAreaId)
					.setParameterList("majorIds", majors)
					.setCacheable(true).list();
		} else {
			// students with multiple majors
			Map<String, Long> params = new HashMap<String, Long>();
			int idx = 0;
			for (Long major: majors) {
				if (idx == 0) {
					where += " and m.uniqueId = :m" + idx;
				} else {
					from += " inner join s.areaClasfMajors a" + idx;
					where += " and a" + idx + ".academicArea.uniqueId = :areaId and a" + idx + ".major.uniqueId = :m" + idx;
				}
				params.put("m" + idx, major);
				idx ++;
			}
			org.hibernate.query.Query q = hibSession.createQuery("select " + select + " from " + from + " where " + where, Object[].class)
					.setParameter("sessionId", sessionId).setParameter("areaId", acadAreaId);
			for (Map.Entry<String, Long> e: params.entrySet())
				q.setParameter(e.getKey(), e.getValue());
			lines = q.setCacheable(true).list();
		}
		Hashtable<Long, Map<Long, Double>> clasf2enrl = new Hashtable<Long, Map<Long, Double>>();
		if (lines != null)
			for (Object[] o : lines) {
				Long clasfId = (Long)o[0];
				Long studentId = (Long)o[1];
				Double weight = (Double)o[2];
				Map<Long, Double> students = clasf2enrl.get(clasfId);
				if (students == null) {
					students = new HashMap<Long, Double>();
					clasf2enrl.put(clasfId, students);
				}
				students.put(studentId, weight);
			}
		return clasf2enrl;
	}
	
	protected Hashtable<Long, Hashtable<CourseInterface, Map<Long, Double>>> loadClasfCourse2enrl(org.hibernate.Session hibSession, Long acadAreaId, Collection<Long> majors, boolean multipleMajors, Long sessionId) {
		List<Object[]> lines = null;
		String select = "a.academicClassification.uniqueId, e.courseOffering.uniqueId, e.courseOffering.subjectArea.subjectAreaAbbreviation || ' ' || e.courseOffering.courseNbr, s.uniqueId, a.weight";
		String from = "StudentClassEnrollment e inner join e.student s inner join s.areaClasfMajors a inner join a.major m";
		String where = "s.session.uniqueId = :sessionId and a.academicArea.uniqueId = :areaId";
		if (majors.isEmpty()) {
			// students with no major
			if (!multipleMajors)
				lines = hibSession.createQuery("select " + select + " from " + from + " where " + where, Object[].class)
					.setParameter("sessionId", sessionId).setParameter("areaId", acadAreaId)
					.setCacheable(true).list();
		} else if (!multipleMajors || majors.size() == 1) {
			// students with one major
			lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " and m.uniqueId in :majorIds", Object[].class)
					.setParameter("sessionId", sessionId).setParameter("areaId", acadAreaId)
					.setParameterList("majorIds", majors)
					.setCacheable(true).list();
		} else {
			// students with multiple majors
			Map<String, Long> params = new HashMap<String, Long>();
			int idx = 0;
			for (Long major: majors) {
				if (idx == 0) {
					where += " and m.uniqueId = :m" + idx;
				} else {
					from += " inner join s.areaClasfMajors a" + idx;
					where += " and a" + idx + ".academicArea.uniqueId = :areaId and a" + idx + ".major.uniqueId = :m" + idx;
				}
				params.put("m" + idx, major);
				idx ++;
			}
			org.hibernate.query.Query q = hibSession.createQuery("select " + select + " from " + from + " where " + where, Object[].class)
					.setParameter("sessionId", sessionId).setParameter("areaId", acadAreaId);
			for (Map.Entry<String, Long> e: params.entrySet())
				q.setParameter(e.getKey(), e.getValue());
			lines = q.setCacheable(true).list();
		}
		Hashtable<Long, Hashtable<CourseInterface, Map<Long, Double>>> clasf2course2enrl = new Hashtable<Long, Hashtable<CourseInterface,Map<Long, Double>>>();
		if (lines != null)
			for (Object[] o : lines) {
				Long clasfId = (Long)o[0];
				Long courseId = (Long)o[1];
				String courseName = (String)o[2];
				Long studentId = (Long)o[3];
				Double weight = (Double)o[4];
				CourseInterface course = new CourseInterface();
				course.setId(courseId);
				course.setCourseName(courseName);
				Hashtable<CourseInterface, Map<Long, Double>> course2enrl = clasf2course2enrl.get(clasfId);
				if (course2enrl == null) {
					course2enrl = new Hashtable<CourseInterface, Map<Long, Double>>();
					clasf2course2enrl.put(clasfId, course2enrl);
				}
				Map<Long, Double> students = course2enrl.get(course);
				if (students == null) {
					students = new HashMap<Long, Double>();
					course2enrl.put(course, students);
				}
				students.put(studentId, weight);
			}
		
		return clasf2course2enrl;
	}
	
	protected Hashtable<Long, Hashtable<CourseInterface, Map<Long, Double>>> loadClasfCourse2req(org.hibernate.Session hibSession, Long acadAreaId, Collection<Long> majors, boolean multipleMajors, Long sessionId) {
		List<Object[]> lines = null;
		String select = "a.academicClassification.uniqueId, r.courseOffering.uniqueId, r.courseOffering.subjectArea.subjectAreaAbbreviation || ' ' || r.courseOffering.courseNbr, s.uniqueId, a.weight";
		String from = "CourseRequest r inner join r.courseDemand.student s inner join s.areaClasfMajors a inner join a.major m";
		String where = "s.session.uniqueId = :sessionId and a.academicArea.uniqueId = :areaId";
		if (majors.isEmpty()) {
			// students with no major
			if (!multipleMajors)
				lines = hibSession.createQuery("select " + select + " from " + from + " where " + where, Object[].class)
					.setParameter("sessionId", sessionId).setParameter("areaId", acadAreaId)
					.setCacheable(true).list();
		} else if (!multipleMajors || majors.size() == 1) {
			// students with one major
			lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " and m.uniqueId in :majorIds", Object[].class)
					.setParameter("sessionId", sessionId).setParameter("areaId", acadAreaId)
					.setParameterList("majorIds", majors)
					.setCacheable(true).list();
		} else {
			// students with multiple majors
			Map<String, Long> params = new HashMap<String, Long>();
			int idx = 0;
			for (Long major: majors) {
				if (idx == 0) {
					where += " and m.uniqueId = :m" + idx;
				} else {
					from += " inner join s.areaClasfMajors a" + idx;
					where += " and a.academicArea.uniqueId = :areaId and a" + idx + ".major.uniqueId = :m" + idx;
				}
				params.put("m" + idx, major);
				idx ++;
			}
			org.hibernate.query.Query q = hibSession.createQuery("select " + select + " from " + from + " where " + where, Object[].class)
					.setParameter("sessionId", sessionId).setParameter("areaId", acadAreaId);
			for (Map.Entry<String, Long> e: params.entrySet())
				q.setParameter(e.getKey(), e.getValue());
			lines = q.setCacheable(true).list();
		}
		Hashtable<Long, Hashtable<CourseInterface, Map<Long, Double>>> clasf2course2enrl = new Hashtable<Long, Hashtable<CourseInterface,Map<Long, Double>>>();
		if (lines != null)
			for (Object[] o : lines) {
				Long clasfId = (Long)o[0];
				Long courseId = (Long)o[1];
				String courseName = (String)o[2];
				Long studentId = (Long)o[3];
				Double weight = (Double)o[4];
				CourseInterface course = new CourseInterface();
				course.setId(courseId);
				course.setCourseName(courseName);
				Hashtable<CourseInterface, Map<Long, Double>> course2enrl = clasf2course2enrl.get(clasfId);
				if (course2enrl == null) {
					course2enrl = new Hashtable<CourseInterface, Map<Long, Double>>();
					clasf2course2enrl.put(clasfId, course2enrl);
				}
				Map<Long, Double> students = course2enrl.get(course);
				if (students == null) {
					students = new HashMap<Long, Double>();
					course2enrl.put(course, students);
				}
				students.put(studentId, weight);
			}
		
		return clasf2course2enrl;
	}
	
	protected Hashtable<String, HashMap<String, Map<Long, Double>>> loadClasfMajor2ll(org.hibernate.Session hibSession, String acadAreaAbbv, Collection<PosMajor> majors, boolean multipleMajors, Long sessionId) {
		List<Object[]> lines = null;
		String select = "f.code, m.code, s.uniqueId, a.weight";
		String from = "LastLikeCourseDemand x inner join x.student s inner join s.areaClasfMajors a inner join a.academicClassification f inner join a.major m";
		String where = "x.subjectArea.session.uniqueId = :sessionId and a.academicArea.academicAreaAbbreviation = :acadAbbv";
		if (majors.isEmpty()) {
			// students with all majors
			if (!multipleMajors) {
				select = "f.code, '', s.uniqueId, a.weight";
				lines = hibSession.createQuery("select " + select + " from " + from + " where " + where, Object[].class)
						.setParameter("sessionId", sessionId).setParameter("acadAbbv", acadAreaAbbv)
						.setCacheable(true).list();
			}
		} else if (!multipleMajors || majors.size() == 1) {
			List<String> codes = new ArrayList<String>();
			for (PosMajor major: majors)
				codes.add(major.getCode());
			// students with one major
			lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " and m.code in :majorCodes", Object[].class)
					.setParameter("sessionId", sessionId).setParameter("acadAbbv", acadAreaAbbv)
					.setParameterList("majorCodes", codes)
					.setCacheable(true).list();
		} else {
			// students with multiple majors
			select = "f.code, '', s.uniqueId, a.weight";
			Map<String, String> params = new HashMap<String, String>();
			int idx = 0;
			for (PosMajor major: majors) {
				if (idx == 0) {
					where += " and m.code = :m" + idx;
				} else {
					from += " inner join s.areaClasfMajors a" + idx;
					where += " and a" + idx + ".academicArea.academicAreaAbbreviation = :acadAbbv and a" + idx + ".major.code = :m" + idx;
				}
				params.put("m" + idx, major.getCode());
				idx ++;
			}
			org.hibernate.query.Query q = hibSession.createQuery("select " + select + " from " + from + " where " + where, Object[].class)
					.setParameter("sessionId", sessionId).setParameter("acadAbbv", acadAreaAbbv);
			for (Map.Entry<String, String> e: params.entrySet())
				q.setParameter(e.getKey(), e.getValue());
			lines = q.setCacheable(true).list();
		}
		Hashtable<String, HashMap<String, Map<Long, Double>>> clasf2ll = new Hashtable<String, HashMap<String, Map<Long, Double>>>();
		if (lines != null)
			for (Object[] o : lines) {
				String clasfCode = (String)o[0];
				String majorCode = (String)o[1];
				if (majorCode == null) majorCode = "";
				Long studentId = (Long)o[2];
				Double weight = (Double)o[3];
				HashMap<String, Map<Long, Double>> major2students = clasf2ll.get(clasfCode);
				if (major2students == null) {
					major2students = new HashMap<String, Map<Long, Double>>();
					clasf2ll.put(clasfCode, major2students);
				}
				Map<Long, Double> students = major2students.get(majorCode);
				if (students == null) {
					students = new HashMap<Long, Double>();
					major2students.put(majorCode, students);
				}
				students.put(studentId, weight);
			}
		
		return clasf2ll;
	}
	
	protected Hashtable<String, Hashtable<CourseInterface, HashMap<String, Map<Long, Double>>>> loadClasfCourseMajor2ll(org.hibernate.Session hibSession, String acadAreaAbbv, Collection<PosMajor> majors, boolean multipleMajors, Long sessionId) {
		String select = "f.code, co.uniqueId, co.subjectArea.subjectAreaAbbreviation || ' ' || co.courseNbr, m.code, s.uniqueId, a.weight";
		String[] checks = new String[] {
				"x.subjectArea.session.uniqueId = :sessionId and a.academicArea.academicAreaAbbreviation = :acadAbbv and co.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is not null and co.permId=x.coursePermId",
				"x.subjectArea.session.uniqueId = :sessionId and a.academicArea.academicAreaAbbreviation = :acadAbbv and co.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is null and co.courseNbr=x.courseNbr",
				"x.subjectArea.session.uniqueId = :sessionId and a.academicArea.academicAreaAbbreviation = :acadAbbv and co.demandOffering.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is not null and co.demandOffering.permId=x.coursePermId",
				"x.subjectArea.session.uniqueId = :sessionId and a.academicArea.academicAreaAbbreviation = :acadAbbv and co.demandOffering.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is null and co.demandOffering.courseNbr=x.courseNbr"
		};
		Hashtable<String, Hashtable<CourseInterface, HashMap<String, Map<Long, Double>>>> clasf2course2ll = new Hashtable<String, Hashtable<CourseInterface,HashMap<String,Map<Long, Double>>>>();
		for (String where: checks) {
			String from = "CourseOffering co, LastLikeCourseDemand x inner join x.student s inner join s.areaClasfMajors a inner join a.academicClassification f inner join a.major m";
			List<Object[]> lines = new ArrayList<Object[]>();
			if (majors.isEmpty()) {
				// students with no major
				if (!multipleMajors) {
					select = "f.code, co.uniqueId, co.subjectArea.subjectAreaAbbreviation || ' ' || co.courseNbr, '', s.uniqueId, a.weight";
					lines = hibSession.createQuery("select " + select + " from " + from + " where " + where, Object[].class)
							.setParameter("sessionId", sessionId).setParameter("acadAbbv", acadAreaAbbv)
							.setCacheable(true).list();
				}
			} else if (!multipleMajors || majors.size() == 1) {
				List<String> codes = new ArrayList<String>();
				for (PosMajor major: majors)
					codes.add(major.getCode());
				// students with one major
				lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " and m.code in :majorCodes", Object[].class)
						.setParameter("sessionId", sessionId).setParameter("acadAbbv", acadAreaAbbv)
						.setParameterList("majorCodes", codes)
						.setCacheable(true).list();
			} else {
				// students with multiple majors
				select = "f.code, co.uniqueId, co.subjectArea.subjectAreaAbbreviation || ' ' || co.courseNbr, '', s.uniqueId, a.weight";
				Map<String, String> params = new HashMap<String, String>();
				int idx = 0;
				for (PosMajor major: majors) {
					if (idx == 0) {
						where += " and m.code = :m" + idx;
					} else {
						from += " inner join s.areaClasfMajors a" + idx;
						where += " and a" + idx + ".academicArea.academicAreaAbbreviation = :acadAbbv and a" + idx + ".major.code = :m" + idx;
					}
					params.put("m" + idx, major.getCode());
					idx ++;
				}
				org.hibernate.query.Query q = hibSession.createQuery("select " + select + " from " + from + " where " + where, Object[].class)
						.setParameter("sessionId", sessionId).setParameter("acadAbbv", acadAreaAbbv);
				for (Map.Entry<String, String> e: params.entrySet())
					q.setParameter(e.getKey(), e.getValue());
				lines = q.setCacheable(true).list();
			}
			if (lines != null)
				for (Object[] o : lines) {
					String clasfCode = (String)o[0];
					Long courseId = (Long)o[1];
					String courseName = (String)o[2];
					String majorCode = (String)o[3];
					if (majorCode == null) majorCode = "";
					Long studentId = (Long)o[4];
					Double weight = (Double)o[5];
					CourseInterface course = new CourseInterface();
					course.setId(courseId);
					course.setCourseName(courseName);
					Hashtable<CourseInterface, HashMap<String,Map<Long, Double>>> course2ll = clasf2course2ll.get(clasfCode);
					if (course2ll == null) {
						course2ll = new Hashtable<CourseInterface, HashMap<String,Map<Long, Double>>>();
						clasf2course2ll.put(clasfCode, course2ll);
					}
					HashMap<String,Map<Long, Double>> major2students = course2ll.get(course);
					if (major2students == null) {
						major2students = new HashMap<String, Map<Long, Double>>();
						course2ll.put(course, major2students);
					}
					if (multipleMajors && majors.size() > 1) {
						for (PosMajor major: majors) {
							Map<Long, Double> students = major2students.get(major.getCode());
							if (students == null) {
								students = new HashMap<Long, Double>();
								major2students.put(major.getCode(), students);
							}
							students.put(studentId, weight);
						}
					} else {
						Map<Long, Double> students = major2students.get(majorCode);
						if (students == null) {
							students = new HashMap<Long, Double>();
							major2students.put(majorCode, students);
						}
						students.put(studentId, weight);
					}
				}			
		}
		
		return clasf2course2ll;
	}
}

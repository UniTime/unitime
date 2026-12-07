package org.unitime.timetable.server.curricula;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.unitime.localization.impl.Localization;
import org.unitime.timetable.gwt.resources.GwtMessages;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.CurriculumInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicAreaInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CourseInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumCourseInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.DepartmentInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.MajorInterface;
import org.unitime.timetable.model.AcademicArea;
import org.unitime.timetable.model.AcademicClassification;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.Curriculum;
import org.unitime.timetable.model.CurriculumClassification;
import org.unitime.timetable.model.CurriculumCourse;
import org.unitime.timetable.model.CurriculumProjectionRule;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.dao.AcademicAreaDAO;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.util.Constants;

public abstract class CurriculumBackend {
	protected static Log sLog = LogFactory.getLog(CurriculumBackend.class);
	protected static DecimalFormat sDF = new DecimalFormat("0.0");
	protected static final GwtMessages MESSAGES = Localization.create(GwtMessages.class);

	protected Long getAcademicSessionId(SessionContext context) {
		return context.getUser().getCurrentAcademicSessionId();
	}
	
	protected boolean hasSnapshotData(org.hibernate.Session hibSession, Long sessionId) {
		Long cnt = hibSession
				.createQuery(
						"select count(1) from InstructionalOffering io where io.snapshotLimitDate is not null and io.session.uniqueId = :sessId", Long.class)
				.setParameter("sessId", sessionId).setCacheable(true).uniqueResult();
		return (cnt.longValue() > 0);
	}
	
	protected TreeSet<AcademicClassificationInterface> loadAcademicClassifications(Long sessionId) {
		try {
			sLog.debug("loadAcademicClassifications()");
			Long s0 = System.currentTimeMillis();

			TreeSet<AcademicClassificationInterface> results = new TreeSet<AcademicClassificationInterface>();
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			try {
				for (AcademicClassification clasf: hibSession.createQuery(
						"select c from AcademicClassification c where c.session.uniqueId = :sessionId", AcademicClassification.class)
						.setParameter("sessionId", sessionId).setCacheable(true).list()) {
					AcademicClassificationInterface aci = new AcademicClassificationInterface();
					aci.setId(clasf.getUniqueId());
					aci.setName(clasf.getName());
					aci.setCode(clasf.getCode());
					results.add(aci);
				}
			} finally {
				hibSession.close();
			}
			sLog.debug("Loaded " + results.size() + " academic classifications (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return results;
		} catch (PageAccessException e) {
			throw e;
		} catch (CurriculaException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new CurriculaException(e.getMessage());
		}
	}
	
	public TreeSet<AcademicAreaInterface> loadAcademicAreas(Long sessionId) {
		try {
			sLog.debug("loadAcademicAreas()");
			Long s0 = System.currentTimeMillis();
			TreeSet<AcademicAreaInterface> results = new TreeSet<AcademicAreaInterface>();
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			try {
				List<AcademicArea> areas = hibSession.createQuery(
						"select a from AcademicArea a where a.session.uniqueId = :sessionId order by a.academicAreaAbbreviation, a.title",
						AcademicArea.class)
						.setParameter("sessionId", sessionId).setCacheable(true).list();
				for (AcademicArea a: areas) {
					AcademicAreaInterface ai = new AcademicAreaInterface();
					ai.setId(a.getUniqueId());
					ai.setAbbv(a.getAcademicAreaAbbreviation());
					ai.setName(Constants.curriculaToInitialCase(a.getTitle()));
					results.add(ai);
				}
			} finally {
				hibSession.close();
			}
			sLog.debug("Loaded " + results.size() + " academic areas (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return results;
		} catch (PageAccessException e) {
			throw e;
		} catch (CurriculaException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new CurriculaException(e.getMessage());
		}
	}
	
	protected Hashtable<String,HashMap<String, Float>> getRules(org.hibernate.Session hibSession, Long acadAreaId) {
		Hashtable<String,HashMap<String, Float>> clasf2major2proj = new Hashtable<String, HashMap<String,Float>>();
		for (CurriculumProjectionRule rule: hibSession.createQuery(
				"select r from CurriculumProjectionRule r where r.academicArea.uniqueId=:acadAreaId", CurriculumProjectionRule.class)
				.setParameter("acadAreaId", acadAreaId).setCacheable(true).list()) {
			String majorCode = (rule.getMajor() == null ? "" : rule.getMajor().getCode());
			String clasfCode = rule.getAcademicClassification().getCode();
			Float projection = rule.getProjection();
			HashMap<String, Float> major2proj = clasf2major2proj.get(clasfCode);
			if (major2proj == null) {
				major2proj = new HashMap<String, Float>();
				clasf2major2proj.put(clasfCode, major2proj);
			}
			major2proj.put(majorCode, projection);
		}
		return clasf2major2proj;
	}
	
	protected Hashtable<String, HashMap<String, Float>> getSnapshotRules(org.hibernate.Session hibSession, Long acadAreaId, Long sessionId) {
		Hashtable<String, HashMap<String, Float>> clasf2major2ssproj = new Hashtable<String, HashMap<String, Float>>();
		if (hasSnapshotData(hibSession, sessionId)) {
			for (CurriculumProjectionRule rule : hibSession
					.createQuery("select r from CurriculumProjectionRule r where r.academicArea.uniqueId=:acadAreaId", CurriculumProjectionRule.class)
					.setParameter("acadAreaId", acadAreaId).setCacheable(true).list()) {
				String majorCode = (rule.getMajor() == null ? "" : rule.getMajor().getCode());
				String clasfCode = rule.getAcademicClassification().getCode();
				Float snapshotProjection = rule.getSnapshotProjection();
				HashMap<String, Float> major2ssproj = clasf2major2ssproj.get(clasfCode);
				if (major2ssproj == null) {
					major2ssproj = new HashMap<String, Float>();
					clasf2major2ssproj.put(clasfCode, major2ssproj);
				}
				major2ssproj.put(majorCode, snapshotProjection);
			}
		}
		return clasf2major2ssproj;
	}
	
	protected Hashtable<Long, Integer> loadClasf2enrl(org.hibernate.Session hibSession, Curriculum c) {
		List<Object[]> lines = null;
		String select = "a.academicClassification.uniqueId, sum(a.weight)";
		String from = "Student s inner join s.areaClasfMajors a";
		String where = "s.classEnrollments is not empty and s.session.uniqueId = :sessionId and a.academicArea.uniqueId = :areaId";
		String group = "a.academicClassification.uniqueId";
		if (c.getMajors().isEmpty()) {
			// students with all majors
			if (!c.isMultipleMajors())
				lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("areaId", c.getAcademicArea().getUniqueId())
					.setCacheable(true).list();
		} else if (!c.isMultipleMajors() || c.getMajors().size() == 1) {
			// students with one major
			List<Long> majorIds = new ArrayList<Long>();
			for (PosMajor major: c.getMajors())
				majorIds.add(major.getUniqueId());
			lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " and a.major.uniqueId in :majorIds group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("areaId", c.getAcademicArea().getUniqueId())
					.setParameterList("majorIds", majorIds)
					.setCacheable(true).list();
		} else {
			// students with multiple majors
			Map<String, Long> params = new HashMap<String, Long>();
			int idx = 0;
			for (PosMajor major: c.getMajors()) {
				if (idx == 0) {
					where += " and a.major.uniqueId = :m" + idx;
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
		Hashtable<Long, Integer> clasf2enrl = new Hashtable<Long, Integer>();
		if (lines != null)
			for (Object[] o : lines) {
				Long clasfId = (Long)o[0];
				int enrl = Math.round(((Number)o[1]).floatValue());
				if (clasfId != null)
					clasf2enrl.put(clasfId, enrl);
			}
		return clasf2enrl;
	}
	
	protected Hashtable<Long, Integer> loadClasf2req(org.hibernate.Session hibSession, Curriculum c) {
		List<Object[]> lines = null;
		String select = "a.academicClassification.uniqueId, sum(a.weight)";
		String from = "Student s inner join s.areaClasfMajors a inner join a.major m";
		String where = "s.courseDemands is not empty and s.session.uniqueId = :sessionId and a.academicArea.uniqueId = :areaId";
		String group = "a.academicClassification.uniqueId";
		if (c.getMajors().isEmpty()) {
			// students with no major
			if (!c.isMultipleMajors())
				lines = hibSession.createQuery("select " + select + " from " + from + " where " + where  + " group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("areaId", c.getAcademicArea().getUniqueId())
					.setCacheable(true).list();
		} else if (!c.isMultipleMajors() || c.getMajors().size() == 1) {
			// students with one major
			List<Long> majorIds = new ArrayList<Long>();
			for (PosMajor major: c.getMajors())
				majorIds.add(major.getUniqueId());
			lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " and m.uniqueId in :majorIds  group by " + group, Object[].class)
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
		Hashtable<Long, Integer> clasf2enrl = new Hashtable<Long, Integer>();
		if (lines != null)
			for (Object[] o: lines) {
				Long clasfId = (Long)o[0];
				int enrl = Math.round(((Number)o[1]).floatValue());
				if (clasfId != null)
					clasf2enrl.put(clasfId, enrl);
			}
		return clasf2enrl;
	}
	
	protected Hashtable<String, Hashtable<String, Integer>> loadClasfMajor2ll(org.hibernate.Session hibSession, Curriculum c) {
		List<Object[]> lines = null;
		String select = "f.code, m.code, sum(a.weight)";
		String from = "Student s inner join s.areaClasfMajors a inner join a.academicClassification f inner join a.major m";
		String where = "s.uniqueId in (select x.student.uniqueId from LastLikeCourseDemand x where x.subjectArea.session.uniqueId = :sessionId) and a.academicArea.academicAreaAbbreviation = :acadAbbv";
		String group = "f.code, m.code";
		if (c.getMajors().isEmpty()) {
			// students with all majors
			if (!c.isMultipleMajors()) {
				select = "f.code, '', sum(a.weight)";
				group = "f.code";
				lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " group by " + group, Object[].class)
						.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("acadAbbv", c.getAcademicArea().getAcademicAreaAbbreviation())
						.setCacheable(true).list();
			}
		} else if (!c.isMultipleMajors() || c.getMajors().size() == 1) {
			// students with one major
			List<String> majorCodes = new ArrayList<String>();
			for (PosMajor major: c.getMajors())
				majorCodes.add(major.getCode());
			lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " and m.code in :majorCodes group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("acadAbbv", c.getAcademicArea().getAcademicAreaAbbreviation())
					.setParameterList("majorCodes", majorCodes)
					.setCacheable(true).list();
		} else {
			// students with multiple majors
			select = "f.code, '', sum(a.weight)";
			group = "f.code";
			Map<String, String> params = new HashMap<String, String>();
			int idx = 0;
			for (PosMajor major: c.getMajors()) {
				if (idx == 0) {
					where += " and m.code = :m" + idx;
				} else {
					from += " inner join s.areaClasfMajors a" + idx;
					where += " and a" + idx + ".academicArea.academicAreaAbbreviation = :acadAbbv and a" + idx + ".major.code = :m" + idx;
				}
				params.put("m" + idx, major.getCode());
				idx ++;
			}
			org.hibernate.query.Query q = hibSession.createQuery("select " + select + " from " + from + " where " + where + " group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("acadAbbv", c.getAcademicArea().getAcademicAreaAbbreviation());
			for (Map.Entry<String, String> e: params.entrySet())
				q.setParameter(e.getKey(), e.getValue());
			lines = q.setCacheable(true).list();
		}
		Hashtable<String, Hashtable<String, Integer>> clasfMajor2ll = new Hashtable<String, Hashtable<String,Integer>>();
		if (lines != null)
			for (Object[] o: lines) {
				String clasfCode = (String)o[0];
				if (clasfCode == null) continue;
				String majorCode = (String)o[1];
				if (majorCode == null) majorCode = "";
				int enrl = Math.round(((Number)o[2]).floatValue());
				Hashtable<String, Integer> major2ll = clasfMajor2ll.get(clasfCode);
				if (major2ll == null) {
					major2ll = new Hashtable<String, Integer>();
					clasfMajor2ll.put(clasfCode, major2ll);
				}
				major2ll.put(majorCode, enrl);
			}
		return clasfMajor2ll;
	}
	
	protected float getProjection(Hashtable<String,HashMap<String, Float>> clasf2major2proj, String majorCode, String clasfCode) {
		if (clasf2major2proj == null || clasf2major2proj.isEmpty()) return 1.0f;
		HashMap<String, Float> major2proj = clasf2major2proj.get(clasfCode);
		if (major2proj == null) return 1.0f;
		Float projection = major2proj.get(majorCode);
		if (projection == null)
			projection = major2proj.get("");
		return (projection == null ? 1.0f : projection);
	}

	protected float getSnapshotProjection(Hashtable<String, HashMap<String, Float>> clasf2major2ssproj, String majorCode,
			String clasfCode) {
		if (clasf2major2ssproj == null || clasf2major2ssproj.isEmpty())
			return 1.0f;
		HashMap<String, Float> major2ssproj = clasf2major2ssproj.get(clasfCode);
		if (major2ssproj == null)
			return 1.0f;
		Float snapshotProjection = major2ssproj.get(majorCode);
		if (snapshotProjection == null)
			snapshotProjection = major2ssproj.get("");
		return (snapshotProjection == null ? 1.0f : snapshotProjection);
	}
	
	protected CourseOffering getCourse(org.hibernate.Session hibSession, String courseName, Long sessionId) {
		for (CourseOffering co: hibSession.createQuery(
				"select c from CourseOffering c where " +
				"c.subjectArea.session.uniqueId = :sessionId and " +
				"lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr) = :course", CourseOffering.class)
				.setParameter("course", courseName.toLowerCase())
				.setParameter("sessionId", sessionId)
				.setCacheable(true).setMaxResults(1).list()) {
			return co;
		}
		return null;
	}

	protected TreeSet<CurriculumInterface> loadCurriculaForACourse(org.hibernate.Session hibSession, TreeSet<AcademicClassificationInterface> academicClassifications, TreeSet<AcademicAreaInterface> academicAreas, CourseOffering courseOffering) throws CurriculaException, PageAccessException {
		List<CurriculumInterface> results = new ArrayList<CurriculumInterface>();
		Long sessionId = courseOffering.getInstructionalOffering().getSessionId();
		
		Hashtable<Long, Integer> classifications = new Hashtable<Long, Integer>();
		int idx = 0;
		for (AcademicClassificationInterface clasf: academicClassifications) {
			classifications.put(clasf.getId(), idx++);
		}
		
		Map<Long, Map<Long, Map<Long, Map<Long, Double>>>> area2major2clasf2enrl = loadAreaMajorClasf2enrl(hibSession, courseOffering.getUniqueId());
		
		Map<String, Map<String, Map<String, Map<Long, Double>>>> area2major2clasf2ll = loadAreaMajorClasf2ll(hibSession, courseOffering.getUniqueId(), sessionId);
		
		Map<Long, Map<Long, Map<Long, Map<Long, Double>>>> area2major2clasf2req = loadAreaMajorClasf2req(hibSession, courseOffering.getUniqueId());
		
		Hashtable<Long, CurriculumInterface> curricula = new Hashtable<Long, CurriculumInterface>();
		Hashtable<Long, Hashtable<Long, Integer>> cur2clasf2enrl = new Hashtable<Long, Hashtable<Long, Integer>>();
		Hashtable<Long, Hashtable<String, Integer>> cur2clasf2ll = new Hashtable<Long, Hashtable<String, Integer>>();
		boolean hasSnapshotData = hasSnapshotData(CurriculumDAO.getInstance().getSession(), sessionId);

		for (CurriculumCourse course : hibSession.createQuery(
				"select c from CurriculumCourse c where c.course.uniqueId = :courseId", CurriculumCourse.class)
				.setParameter("courseId", courseOffering.getUniqueId()).setCacheable(true).list()) {
			CurriculumClassification clasf = course.getClassification();
			Curriculum curriculum = clasf.getCurriculum();
			
			List<Curriculum> children = null;
			if (curriculum.getMajors().isEmpty()) {
				children = hibSession.createQuery("select c from Curriculum c where c.academicArea.uniqueId = :areaId and c.multipleMajors = true and " +
						"(select count(x) from CurriculumCourse x where x.course.uniqueId = :courseId and x.classification.curriculum.uniqueId = c.uniqueId) = 0",
						Curriculum.class
						).setParameter("areaId", curriculum.getAcademicArea().getUniqueId()).setParameter("courseId", course.getCourse().getUniqueId()).setCacheable(true).list();
			} else if (curriculum.getMajors().size() == 1) {
				children = hibSession.createQuery("select c from Curriculum c inner join c.majors m where c.academicArea.uniqueId = :areaId and m.uniqueId = :majorId and c.multipleMajors = true and " +
						"(select count(x) from CurriculumCourse x where x.course.uniqueId = :courseId and x.classification.curriculum.uniqueId = c.uniqueId) = 0",
						Curriculum.class
						).setParameter("areaId", curriculum.getAcademicArea().getUniqueId()).setParameter("majorId", curriculum.getMajors().iterator().next().getUniqueId())
						.setParameter("courseId", course.getCourse().getUniqueId()).setCacheable(true).list();
			}
			if (children != null && !children.isEmpty()) {
				for (Curriculum child: children) {
					CurriculumClassification childClasf = null;
					for (CurriculumClassification x: child.getClassifications()) {
						if (x.getAcademicClassification().equals(clasf.getAcademicClassification()) && x.getNrStudents() > 0) {
							childClasf = x;
						}
					}
					if (childClasf == null) continue;
					
					// create curriculum interface
					CurriculumInterface curriculumIfc = curricula.get(child.getUniqueId());
					if (curriculumIfc == null) {
						curriculumIfc = new CurriculumInterface();
						curriculumIfc.setId(child.getUniqueId());
						curriculumIfc.setAbbv(child.getAbbv());
						curriculumIfc.setName(child.getName());
						curriculumIfc.setMultipleMajors(child.isMultipleMajors());
						curriculumIfc.setSessionHasSnapshotData(hasSnapshotData);
						AcademicAreaInterface areaIfc = new AcademicAreaInterface();
						areaIfc.setId(child.getAcademicArea().getUniqueId());
						areaIfc.setAbbv(child.getAcademicArea().getAcademicAreaAbbreviation());
						areaIfc.setName(Constants.curriculaToInitialCase(child.getAcademicArea().getTitle()));
						curriculumIfc.setAcademicArea(areaIfc);
						DepartmentInterface deptIfc = new DepartmentInterface();
						deptIfc.setId(child.getDepartment().getUniqueId());
						deptIfc.setAbbv(child.getDepartment().getAbbreviation());
						deptIfc.setCode(child.getDepartment().getDeptCode());
						deptIfc.setName(child.getDepartment().getName());
						curriculumIfc.setDepartment(deptIfc);
						for (Iterator<PosMajor> i = child.getMajors().iterator(); i.hasNext(); ) {
							PosMajor major = i.next();
							MajorInterface mi = new MajorInterface();
							mi.setId(major.getUniqueId());
							mi.setCode(major.getCode());
							mi.setName(Constants.curriculaToInitialCase(major.getName()));
							curriculumIfc.addMajor(mi);
						}
						curricula.put(child.getUniqueId(), curriculumIfc);
						results.add(curriculumIfc);

						cur2clasf2enrl.put(child.getUniqueId(), loadClasf2enrl(hibSession, child));
						
						cur2clasf2ll.put(child.getUniqueId(), loadClasf2ll(hibSession, child));
					}
					
					CurriculumClassificationInterface curClasfIfc = new CurriculumClassificationInterface();
					curClasfIfc.setId(childClasf.getUniqueId());
					curClasfIfc.setName(childClasf.getName());
					curClasfIfc.setCurriculumId(child.getUniqueId());
					curClasfIfc.setLastLike(cur2clasf2ll.get(child.getUniqueId()).get(childClasf.getAcademicClassification().getCode()));
					curClasfIfc.setExpected(childClasf.getNrStudents());
					curClasfIfc.setSessionHasSnapshotData(hasSnapshotData);
					if (hasSnapshotData) {
						curClasfIfc.setSnapshotExpected(childClasf.getSnapshotNrStudents());
					} else {
						curClasfIfc.setSnapshotExpected(null);
					}
					curClasfIfc.setEnrollment(cur2clasf2enrl.get(child.getUniqueId()).get(childClasf.getAcademicClassification().getUniqueId()));
					AcademicClassificationInterface acadClasfIfc = new AcademicClassificationInterface();
					acadClasfIfc.setId(childClasf.getAcademicClassification().getUniqueId());
					acadClasfIfc.setName(childClasf.getAcademicClassification().getName());
					acadClasfIfc.setCode(childClasf.getAcademicClassification().getCode());
					curClasfIfc.setAcademicClassification(acadClasfIfc);
					curriculumIfc.addClassification(curClasfIfc);
					
					CourseInterface courseIfc = null;
					if (curriculumIfc.hasCourses()) {
						courseIfc = curriculumIfc.getCourses().first();
					} else {
						courseIfc = new CourseInterface();
						courseIfc.setId(course.getCourse().getUniqueId());
						courseIfc.setCourseName(course.getCourse().getCourseName());
						curriculumIfc.addCourse(courseIfc);
					}
					
					CurriculumCourseInterface curCourseIfc = courseIfc.getCurriculumCourse(classifications.get(childClasf.getAcademicClassification().getUniqueId()));
					if (curCourseIfc == null) {
						curCourseIfc = new CurriculumCourseInterface();
						curCourseIfc.setCourseOfferingId(course.getCourse().getUniqueId());
						curCourseIfc.setCurriculumClassificationId(childClasf.getUniqueId());
						curCourseIfc.setDefaultShare(course.getPercShare());
						curCourseIfc.setCourseName(course.getCourse().getCourseName());
						curCourseIfc.setSessionHasSnapshotData(hasSnapshotData);
						if (hasSnapshotData) {
							curCourseIfc.setDefaultSnapshotShare(course.getSnapshotPercShare());
						}
					} else {
						if (curCourseIfc.getDefaultShare() < course.getPercShare()) {
							curCourseIfc.setDefaultShare(course.getPercShare());
						}
						if (hasSnapshotData && curCourseIfc.getDefaultSnapshotShare() < course.getSnapshotPercShare()) {
							curCourseIfc.setDefaultSnapshotShare(course.getSnapshotPercShare());
						}
					}

					courseIfc.setCurriculumCourse(classifications.get(childClasf.getAcademicClassification().getUniqueId()), curCourseIfc);
				}
			}			

			// create curriculum interface
			CurriculumInterface curriculumIfc = curricula.get(curriculum.getUniqueId());
			if (curriculumIfc == null) {
				curriculumIfc = new CurriculumInterface();
				curriculumIfc.setId(curriculum.getUniqueId());
				curriculumIfc.setAbbv(curriculum.getAbbv());
				curriculumIfc.setName(curriculum.getName());
				curriculumIfc.setMultipleMajors(curriculum.isMultipleMajors());
				curriculumIfc.setSessionHasSnapshotData(hasSnapshotData);
				AcademicAreaInterface areaIfc = new AcademicAreaInterface();
				areaIfc.setId(curriculum.getAcademicArea().getUniqueId());
				areaIfc.setAbbv(curriculum.getAcademicArea().getAcademicAreaAbbreviation());
				areaIfc.setName(Constants.curriculaToInitialCase(curriculum.getAcademicArea().getTitle()));
				curriculumIfc.setAcademicArea(areaIfc);
				DepartmentInterface deptIfc = new DepartmentInterface();
				deptIfc.setId(curriculum.getDepartment().getUniqueId());
				deptIfc.setAbbv(curriculum.getDepartment().getAbbreviation());
				deptIfc.setCode(curriculum.getDepartment().getDeptCode());
				deptIfc.setName(curriculum.getDepartment().getName());
				curriculumIfc.setDepartment(deptIfc);
				for (Iterator<PosMajor> i = curriculum.getMajors().iterator(); i.hasNext(); ) {
					PosMajor major = i.next();
					MajorInterface mi = new MajorInterface();
					mi.setId(major.getUniqueId());
					mi.setCode(major.getCode());
					mi.setName(Constants.curriculaToInitialCase(major.getName()));
					curriculumIfc.addMajor(mi);
				}
				curricula.put(curriculum.getUniqueId(), curriculumIfc);
				results.add(curriculumIfc);

				cur2clasf2enrl.put(curriculum.getUniqueId(), loadClasf2enrl(hibSession, curriculum));
				
				cur2clasf2ll.put(curriculum.getUniqueId(), loadClasf2ll(hibSession, curriculum));

			}
			
			CurriculumClassificationInterface curClasfIfc = new CurriculumClassificationInterface();
			curClasfIfc.setId(clasf.getUniqueId());
			curClasfIfc.setName(clasf.getName());
			curClasfIfc.setCurriculumId(curriculum.getUniqueId());
			curClasfIfc.setLastLike(cur2clasf2ll.get(curriculum.getUniqueId()).get(clasf.getAcademicClassification().getCode()));
			curClasfIfc.setExpected(clasf.getNrStudents());
			curClasfIfc.setSessionHasSnapshotData(hasSnapshotData);
			if (hasSnapshotData) {
				curClasfIfc.setSnapshotExpected(clasf.getSnapshotNrStudents());
			} else {
				curClasfIfc.setSnapshotExpected(null);
			}
			curClasfIfc.setEnrollment(cur2clasf2enrl.get(curriculum.getUniqueId()).get(clasf.getAcademicClassification().getUniqueId()));
			AcademicClassificationInterface acadClasfIfc = new AcademicClassificationInterface();
			acadClasfIfc.setId(clasf.getAcademicClassification().getUniqueId());
			acadClasfIfc.setName(clasf.getAcademicClassification().getName());
			acadClasfIfc.setCode(clasf.getAcademicClassification().getCode());
			curClasfIfc.setAcademicClassification(acadClasfIfc);
			curriculumIfc.addClassification(curClasfIfc);
			
			CourseInterface courseIfc = null;
			if (curriculumIfc.hasCourses()) {
				courseIfc = curriculumIfc.getCourses().first();
			} else {
				courseIfc = new CourseInterface();
				courseIfc.setId(course.getCourse().getUniqueId());
				courseIfc.setCourseName(course.getCourse().getCourseName());
				curriculumIfc.addCourse(courseIfc);
			}
			
			CurriculumCourseInterface curCourseIfc = new CurriculumCourseInterface();
			curCourseIfc.setId(course.getUniqueId());
			curCourseIfc.setCourseOfferingId(course.getCourse().getUniqueId());
			curCourseIfc.setCurriculumClassificationId(clasf.getUniqueId());
			curCourseIfc.setShare(course.getPercShare());
			curCourseIfc.setSessionHasSnapshotData(hasSnapshotData);
			if (hasSnapshotData) {
				curCourseIfc.setSnapshotShare(course.getSnapshotPercShare());
			}
			curCourseIfc.setCourseName(course.getCourse().getCourseName());
			
			courseIfc.setCurriculumCourse(classifications.get(clasf.getAcademicClassification().getUniqueId()), curCourseIfc);
		}
		Collections.sort(results, new Comparator<CurriculumInterface>() {
			@Override
			public int compare(CurriculumInterface c1, CurriculumInterface c2) {
				// multiple majors first
				if (c1.isMultipleMajors() != c2.isMultipleMajors())
					return c1.isMultipleMajors() ? -1 : 1;
				// more majors first
				if ((c1.hasMajors() ? c1.getMajors().size() : 0) != (c2.hasMajors() ? c2.getMajors().size() : 0))
					return (c1.hasMajors() ? c1.getMajors().size() : 0) > (c2.hasMajors() ? c2.getMajors().size() : 0) ? -1 : 1;
				return c1.compareTo(c2);
			}
		});
		
		for (CurriculumInterface curriculumIfc: results) {
			Hashtable<String,HashMap<String, Float>> rules = getRules(hibSession, curriculumIfc.getAcademicArea().getId());
			Hashtable<String, HashMap<String, Float>> snapshotRules = null;
			if (hasSnapshotData) {
				snapshotRules = getSnapshotRules(hibSession, curriculumIfc.getAcademicArea().getId(), sessionId);
			}
			for (AcademicClassificationInterface clasf : academicClassifications) {
				int enrl = 0;
				Map<Long, Map<Long, Map<Long, Double>>> major2clasf2enrl = area2major2clasf2enrl.get(curriculumIfc.getAcademicArea().getId());
				if (major2clasf2enrl != null) {
					if (!curriculumIfc.hasMajors()) {
						if (curriculumIfc.isMultipleMajors()) {
							Map<Long, Map<Long, Double>> clasf2enrl = major2clasf2enrl.get(-1l);
							Map<Long, Double> e = (clasf2enrl == null ? null : clasf2enrl.get(clasf.getId()));
							if (e != null) {
								enrl += CurriculumInterface.count(e);
								clasf2enrl.remove(clasf.getId());
							}
						} else {
							Map<Long, Double> s = new HashMap<Long, Double>();
							for (Map<Long, Map<Long, Double>> clasf2enrl: major2clasf2enrl.values()) {
								Map<Long, Double> e = (clasf2enrl == null ? null : clasf2enrl.get(clasf.getId()));
								if (e != null) {
									CurriculumInterface.addAll(s, e);
									clasf2enrl.remove(clasf.getId());
								}
							}
							enrl += CurriculumInterface.count(s);
						}
					} else {
						if (curriculumIfc.isMultipleMajors()) {
							Map<Long, Double> s = null;
							for (MajorInterface m: curriculumIfc.getMajors()) {
								Map<Long, Map<Long, Double>> clasf2enrl = major2clasf2enrl.get(m.getId());
								Map<Long, Double> e = (clasf2enrl == null ? null : clasf2enrl.get(clasf.getId()));
								if (e == null) {
									if (s == null)
										s = new HashMap<Long, Double>();
									else
										s.clear();
								} else {
									if (s == null)
										s = new HashMap<Long, Double>(e);
									else
										CurriculumInterface.retainAll(s, e);
								}
							}
							if (s != null && !s.isEmpty()) {
								enrl += CurriculumInterface.count(s);
								for (MajorInterface m: curriculumIfc.getMajors()) {
									Map<Long, Map<Long, Double>> clasf2enrl = major2clasf2enrl.get(m.getId());
									Map<Long, Double> e = (clasf2enrl == null ? null : clasf2enrl.get(clasf.getId()));
									if (e != null) {
										CurriculumInterface.removeAll(e, s);
										if (e.isEmpty())
											clasf2enrl.remove(clasf.getId());
									}
								}
							}
						} else {
							Map<Long, Double> s = new HashMap<Long, Double>();
							for (MajorInterface m: curriculumIfc.getMajors()) {
								Map<Long, Map<Long, Double>> clasf2enrl = major2clasf2enrl.get(m.getId());
								Map<Long, Double> e = (clasf2enrl == null ? null : clasf2enrl.get(clasf.getId()));
								if (e != null) {
									CurriculumInterface.addAll(s, e);
									clasf2enrl.remove(clasf.getId());
								}
							}
							enrl += CurriculumInterface.count(s);
						}
					}
				}
				
				int lastLike = 0;
				double proj = 0.0f;
				double snapshotProj = 0.0f;
				Map<String, Map<String, Map<Long, Double>>> major2clasf2ll = area2major2clasf2ll.get(curriculumIfc.getAcademicArea().getAbbv());
				if (major2clasf2ll != null) {
					if (!curriculumIfc.hasMajors()) {
						if (curriculumIfc.isMultipleMajors()) {
							Map<String, Map<Long, Double>> clasf2ll = major2clasf2ll.get("");
							Map<Long, Double> e = (clasf2ll == null ? null : clasf2ll.get(clasf.getCode()));
							if (e != null) {
								lastLike += CurriculumInterface.count(e);
								clasf2ll.remove(clasf.getCode());
							}
						} else {
							Map<Long, Double> s = new HashMap<Long, Double>();
							for (Map.Entry<String, Map<String, Map<Long, Double>>> entry : major2clasf2ll.entrySet()) {
								Map<String, Map<Long, Double>> clasf2ll = entry.getValue();
								Map<Long, Double> e = (clasf2ll == null ? null : clasf2ll.get(clasf.getCode()));
								if (e != null) {
									double add = CurriculumInterface.addAll(s, e);
									proj += getProjection(rules, entry.getKey(), clasf.getCode()) * add;
									if (hasSnapshotData) {
										snapshotProj += getSnapshotProjection(snapshotRules, entry.getKey(), clasf.getCode()) * add;
									}
									clasf2ll.remove(clasf.getCode());
								}
							}
							lastLike += CurriculumInterface.count(s);
						}
					} else {
						if (curriculumIfc.isMultipleMajors()) {
							Map<Long, Double> s = null;
							float p = 1.0f;
							float ssp = 1.0f;
							for (MajorInterface m : curriculumIfc.getMajors()) {
								Map<String, Map<Long, Double>> clasf2ll = major2clasf2ll.get(m.getCode());
								Map<Long, Double> e = (clasf2ll == null ? null : clasf2ll.get(clasf.getCode()));
								if (e == null) {
									if (s == null)
										s = new HashMap<Long, Double>();
									else
										s.clear();
								} else {
									if (s == null)
										s = new HashMap<Long, Double>(e);
									else
										CurriculumInterface.retainAll(s, e);
								}
								p *= getProjection(rules, m.getCode(), clasf.getCode());
								if (hasSnapshotData) {
									ssp *= getSnapshotProjection(snapshotRules, m.getCode(), clasf.getCode());
								}
							}
							if (s != null && !s.isEmpty()) {
								lastLike += CurriculumInterface.count(s);
								proj += Math.pow(p, 1.0 / curriculumIfc.getMajors().size()) * CurriculumInterface.count(s);
								if (hasSnapshotData) {
									snapshotProj += Math.pow(ssp, 1.0 / curriculumIfc.getMajors().size()) * CurriculumInterface.count(s);
								}
								for (MajorInterface m: curriculumIfc.getMajors()) {
									Map<String, Map<Long, Double>> clasf2ll = major2clasf2ll.get(m.getCode());
									Map<Long, Double> e = (clasf2ll == null ? null : clasf2ll.get(clasf.getCode()));
									if (e != null) {
										CurriculumInterface.removeAll(e, s);
										if (e.isEmpty())
											clasf2ll.remove(clasf.getCode());
									}
								}
							}
						} else {
							Map<Long, Double> s = new HashMap<Long, Double>();
							for (MajorInterface m: curriculumIfc.getMajors()) {
								Map<String, Map<Long, Double>> clasf2ll = major2clasf2ll.get(m.getCode());
								Map<Long, Double> e = (clasf2ll == null ? null : clasf2ll.get(clasf.getCode()));
								if (e != null) {
									double add = CurriculumInterface.addAll(s, e);
									proj += getProjection(rules, m.getCode(), clasf.getCode()) * add;
									if (hasSnapshotData) {
										snapshotProj += getSnapshotProjection(snapshotRules, m.getCode(), clasf.getCode()) * add;
									}
									clasf2ll.remove(clasf.getCode());
								}
							}
							lastLike += CurriculumInterface.count(s);
						}
					}
				}
				
				int req = 0;
				Map<Long, Map<Long, Map<Long, Double>>> major2clasf2req = area2major2clasf2req.get(curriculumIfc.getAcademicArea().getId());
				if (major2clasf2req != null) {
					if (!curriculumIfc.hasMajors()) {
						if (curriculumIfc.isMultipleMajors()) {
							Map<Long, Map<Long, Double>> clasf2req = major2clasf2req.get(-1l);
							Map<Long, Double> e = (clasf2req == null ? null : clasf2req.get(clasf.getId()));
							if (e != null) {
								req += CurriculumInterface.count(e);
								clasf2req.remove(-1l);
							}
						} else {
							Map<Long, Double> s = new HashMap<Long, Double>();
							for (Map<Long, Map<Long, Double>> clasf2req: major2clasf2req.values()) {
								Map<Long, Double> e = (clasf2req == null ? null : clasf2req.get(clasf.getId()));
								if (e != null) {
									CurriculumInterface.addAll(s, e);
									clasf2req.remove(clasf.getId());
								}
							}
							req += CurriculumInterface.count(s);
						}
					} else {
						if (curriculumIfc.isMultipleMajors()) {
							Map<Long, Double> s = null;
							for (MajorInterface m: curriculumIfc.getMajors()) {
								Map<Long, Map<Long, Double>> clasf2req = major2clasf2req.get(m.getId());
								Map<Long, Double> e = (clasf2req == null ? null : clasf2req.get(clasf.getId()));
								if (e == null) {
									if (s == null)
										s = new HashMap<Long, Double>();
									else
										s.clear();
								} else {
									if (s == null)
										s = new HashMap<Long, Double>(e);
									else
										CurriculumInterface.retainAll(s, e);
								}
							}
							if (s != null && !s.isEmpty()) {
								req += CurriculumInterface.count(s);
								for (MajorInterface m: curriculumIfc.getMajors()) {
									Map<Long, Map<Long, Double>> clasf2req = major2clasf2req.get(m.getId());
									Map<Long, Double> e = (clasf2req == null ? null : clasf2req.get(clasf.getId()));
									if (e != null) {
										CurriculumInterface.removeAll(e, s);
										if (e.isEmpty())
											clasf2req.remove(clasf.getId());
									}
								}
							}
						} else {
							Map<Long, Double> s = new HashMap<Long, Double>();
							for (MajorInterface m: curriculumIfc.getMajors()) {
								Map<Long, Map<Long, Double>> clasf2req = major2clasf2req.get(m.getId());
								Map<Long, Double> e = (clasf2req == null ? null : clasf2req.get(clasf.getId()));
								if (e != null) {
									CurriculumInterface.addAll(s, e);
									clasf2req.remove(clasf.getId());
								}
							}
							req += CurriculumInterface.count(s);
						}
					}
				}
				
				if (enrl > 0 || lastLike > 0 || Math.round(proj) > 0 || req > 0) {
					CourseInterface courseIfc = null;
					if (curriculumIfc.hasCourses()) {
						courseIfc = curriculumIfc.getCourses().first();
					} else {
						courseIfc = new CourseInterface();
						courseIfc.setId(courseOffering.getUniqueId());
						courseIfc.setCourseName(courseOffering.getCourseName());
						curriculumIfc.addCourse(courseIfc);
					}
					
					CurriculumCourseInterface curCourseIfc = courseIfc.getCurriculumCourse(classifications.get(clasf.getId()));
					if (curCourseIfc == null) {
						curCourseIfc = new CurriculumCourseInterface();
						curCourseIfc.setCourseOfferingId(courseOffering.getUniqueId());
						curCourseIfc.setShare(0.0f);
						curCourseIfc.setCourseName(courseOffering.getCourseName());
						courseIfc.setCurriculumCourse(classifications.get(clasf.getId()), curCourseIfc);
					}

					if (enrl > 0)
						curCourseIfc.setEnrollment(enrl);

					if (lastLike > 0)
						curCourseIfc.setLastLike(lastLike);
					
					if (Math.round(proj) > 0)
						curCourseIfc.setProjection((int)Math.round(proj));
					
					curCourseIfc.setSessionHasSnapshotData(hasSnapshotData);
					if (hasSnapshotData) {
						if (Math.round(snapshotProj) > 0)
							curCourseIfc.setSnapshotProjection((int)Math.round(snapshotProj));
					} else {
						curCourseIfc.setSnapshotProjection(null);
					}

					if (req > 0)
						curCourseIfc.setRequested(req);
				}
			}
		}
		
		HashSet<Long> areas = new HashSet<Long>();
		areas.addAll(area2major2clasf2enrl.keySet());
		areas.addAll(area2major2clasf2req.keySet());
		Hashtable<Long, String> areasId2Abbv = new Hashtable<Long, String>();
		for (AcademicAreaInterface area: academicAreas) {
			areasId2Abbv.put(area.getId(), area.getAbbv());
			if (area2major2clasf2ll.containsKey(area.getAbbv())) areas.add(area.getId());
		}
		for (Long areaId: areas) {
			Hashtable<String,HashMap<String, Float>> rules = getRules(hibSession, areaId);
			Hashtable<String, HashMap<String, Float>> snapshotRules = null;
			if (hasSnapshotData) {
				snapshotRules = getSnapshotRules(hibSession, areaId, sessionId);
			}
			boolean empty = true;
			CurriculumInterface otherCurriculumIfc = new CurriculumInterface();
			CourseInterface otherCourseIfc = new CourseInterface();
			otherCourseIfc.setId(courseOffering.getUniqueId());
			otherCourseIfc.setCourseName(courseOffering.getCourseName());
			otherCurriculumIfc.addCourse(otherCourseIfc);
			for (AcademicClassificationInterface clasf: academicClassifications) {
				int enrl = 0;
				Map<Long, Map<Long, Map<Long, Double>>> major2clasf2enrl = area2major2clasf2enrl.get(areaId);
				if (major2clasf2enrl != null) {
					Map<Long, Double> s = new HashMap<Long, Double>();
					for (Map<Long, Map<Long, Double>> clasf2enrl: major2clasf2enrl.values()) {
						Map<Long, Double> e = clasf2enrl.get(clasf.getId());
						if (e != null)
							CurriculumInterface.addAll(s, e);
					}
					enrl += CurriculumInterface.count(s);
				}
				
				int lastLike = 0;
				int proj = 0;
				int snapshotProj = 0;
				Map<String, Map<String, Map<Long, Double>>> major2clasf2ll = area2major2clasf2ll.get(areasId2Abbv.get(areaId));
				if (major2clasf2ll != null) {
					Map<Long, Double> s = new HashMap<Long, Double>();
					for (Map.Entry<String, Map<String, Map<Long, Double>>> entry: major2clasf2ll.entrySet()) {
						Map<String, Map<Long, Double>> clasf2ll = entry.getValue();
						Map<Long, Double> e = clasf2ll.get(clasf.getCode());
						if (e != null) {
							double add = CurriculumInterface.addAll(s, e);
							proj += Math.round(getProjection(rules, entry.getKey(), clasf.getCode()) * add);
							if (hasSnapshotData) {
								snapshotProj += Math.round(getSnapshotProjection(snapshotRules, entry.getKey(), clasf.getCode()) * add);
							}
						}
					}
					lastLike += CurriculumInterface.count(s);
				}
				
				int req = 0;
				Map<Long, Map<Long, Map<Long, Double>>> major2clasf2req = area2major2clasf2req.get(areaId);
				if (major2clasf2req != null) {
					Map<Long, Double> s = new HashMap<Long, Double>();
					for (Map<Long, Map<Long, Double>> clasf2req: major2clasf2req.values()) {
						Map<Long, Double> e = clasf2req.get(clasf.getId());
						if (e != null)
							CurriculumInterface.addAll(s, e);
					}
					req += CurriculumInterface.count(s);
				}
				
				if (enrl > 0 || lastLike > 0 || proj > 0 || req > 0 || snapshotProj > 0) {
					CurriculumCourseInterface otherCurCourseIfc = new CurriculumCourseInterface();
					otherCurCourseIfc.setCourseOfferingId(courseOffering.getUniqueId());
					otherCurCourseIfc.setCourseName(courseOffering.getCourseName());
					if (enrl > 0)
						otherCurCourseIfc.setEnrollment(enrl);
					if (lastLike > 0)
						otherCurCourseIfc.setLastLike(lastLike);
					if (proj > 0)
						otherCurCourseIfc.setProjection(proj);
					if (req > 0)
						otherCurCourseIfc.setRequested(req);
					otherCurCourseIfc.setSessionHasSnapshotData(hasSnapshotData);
					if (hasSnapshotData) {
						if (snapshotProj > 0) {
							otherCurCourseIfc.setSnapshotProjection(snapshotProj);
						}
					} else {
						otherCurCourseIfc.setSnapshotProjection(null);
					}
					otherCourseIfc.setCurriculumCourse(classifications.get(clasf.getId()), otherCurCourseIfc);
					empty = false;
				}
			}
			if (empty) continue;
			AcademicArea a = AcademicAreaDAO.getInstance().get(areaId, hibSession);
			AcademicAreaInterface areaIfc = new AcademicAreaInterface();
			areaIfc.setId(a.getUniqueId());
			areaIfc.setAbbv(a.getAcademicAreaAbbreviation());
			areaIfc.setName(Constants.curriculaToInitialCase(a.getTitle()));
			otherCurriculumIfc.setAcademicArea(areaIfc);
			otherCurriculumIfc.setAbbv(areaIfc.getAbbv());
			otherCurriculumIfc.setName(areaIfc.getName());
			results.add(otherCurriculumIfc);
		}
		
		return new TreeSet<CurriculumInterface>(results);
	}
	
	private Map<Long, Map<Long, Map<Long, Map<Long, Double>>>> loadAreaMajorClasf2enrl(org.hibernate.Session hibSession, Long courseOfferingId) {
		Map<Long, Map<Long, Map<Long, Map<Long, Double>>>> area2major2clasf2enrl = new HashMap<Long, Map<Long, Map<Long, Map<Long, Double>>>>();
		for (Object[] o : hibSession.createQuery(
				"select distinct a.academicArea.uniqueId, m.uniqueId, a.academicClassification.uniqueId, e.student.uniqueId, a.weight " +
				"from StudentClassEnrollment e inner join e.student.areaClasfMajors a left outer join a.major m where " +
				"e.courseOffering.uniqueId = :courseId", Object[].class)
				.setParameter("courseId", courseOfferingId)
				.setCacheable(true).list()) {
			Long areaId = (Long)o[0];
			Long majorId = (Long)o[1];
			if (majorId == null) majorId = -1l;
			Long clasfId = (Long)o[2];
			Long studentId = (Long)o[3];
			Double weight = (Double)o[4];
			Map<Long, Map<Long, Map<Long, Double>>> major2clasf2enrl = area2major2clasf2enrl.get(areaId);
			if (major2clasf2enrl == null) {
				major2clasf2enrl = new HashMap<Long, Map<Long,Map<Long, Double>>>();
				area2major2clasf2enrl.put(areaId, major2clasf2enrl);
			}
			Map<Long, Map<Long, Double>> clasf2enrl = major2clasf2enrl.get(majorId);
			if (clasf2enrl == null) {
				clasf2enrl = new HashMap<Long, Map<Long, Double>>();
				major2clasf2enrl.put(majorId, clasf2enrl);
			}
			Map<Long, Double> enrl = clasf2enrl.get(clasfId);
			if (enrl == null) {
				enrl = new HashMap<Long, Double>();
				clasf2enrl.put(clasfId, enrl);
			}
			enrl.put(studentId, weight);
		}
		return area2major2clasf2enrl;
	}
	
	protected Map<String, Map<String, Map<String, Map<Long, Double>>>> loadAreaMajorClasf2ll(org.hibernate.Session hibSession, Long courseOfferingId, Long sessionId) {
		Map<String, Map<String, Map<String, Map<Long, Double>>>> area2major2clasf2ll = new HashMap<String, Map<String, Map<String, Map<Long, Double>>>>();
		String[] checks = new String[] {
				"x.subjectArea.session.uniqueId = :sessionId and co.uniqueId = :courseId and co.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is not null and co.permId=x.coursePermId",
				"x.subjectArea.session.uniqueId = :sessionId and co.uniqueId = :courseId and co.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is null and co.courseNbr=x.courseNbr",
				"x.subjectArea.session.uniqueId = :sessionId and co.uniqueId = :courseId and co.demandOffering.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is not null and co.demandOffering.permId=x.coursePermId",
				"x.subjectArea.session.uniqueId = :sessionId and co.uniqueId = :courseId and co.demandOffering.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is null and co.demandOffering.courseNbr=x.courseNbr"
		};
		for (String where: checks) {
			for (Object[] o : hibSession.createQuery(
					"select distinct r.academicAreaAbbreviation, m.code, f.code, s.uniqueId, a.weight from " +
					"LastLikeCourseDemand x inner join x.student s inner join s.areaClasfMajors a left outer join a.major m " +
					"inner join a.academicClassification f inner join a.academicArea r, CourseOffering co where " + where, Object[].class)
					.setParameter("sessionId", sessionId)
					.setParameter("courseId", courseOfferingId)
					.setCacheable(true).list()) {
				String areaAbbv = (String)o[0];
				String majorCode = (String)o[1];
				if (majorCode == null) majorCode = "";
				String clasfCode = (String)o[2];
				Long studentId = (Long)o[3];
				Double weight = (Double)o[4];
				Map<String, Map<String, Map<Long, Double>>> major2clasf2ll = area2major2clasf2ll.get(areaAbbv);
				if (major2clasf2ll == null) {
					major2clasf2ll = new HashMap<String, Map<String, Map<Long, Double>>>();
					area2major2clasf2ll.put(areaAbbv, major2clasf2ll);
				}
				Map<String, Map<Long, Double>> clasf2ll = major2clasf2ll.get(majorCode);
				if (clasf2ll == null) {
					clasf2ll = new HashMap<String, Map<Long, Double>>();
					major2clasf2ll.put(majorCode, clasf2ll);
				}
				Map<Long, Double> ll = clasf2ll.get(clasfCode);
				if (ll == null) {
					ll = new HashMap<Long, Double>();
					clasf2ll.put(clasfCode, ll);
				}
				ll.put(studentId, weight);
			}
		}
		return area2major2clasf2ll;
	}
	
	private Map<Long, Map<Long, Map<Long, Map<Long, Double>>>> loadAreaMajorClasf2req(org.hibernate.Session hibSession, Long courseOfferingId) {
		Map<Long, Map<Long, Map<Long, Map<Long, Double>>>> area2major2clasf2enrl = new HashMap<Long, Map<Long, Map<Long, Map<Long, Double>>>>();
		for (Object[] o : hibSession.createQuery(
				"select distinct a.academicArea.uniqueId, m.uniqueId, a.academicClassification.uniqueId, s.uniqueId, a.weight " +
				"from CourseRequest r inner join r.courseDemand.student s inner join s.areaClasfMajors a inner join a.major m where " +
				"r.courseOffering.uniqueId = :courseId", Object[].class)
				.setParameter("courseId", courseOfferingId)
				.setCacheable(true).list()) {
			Long areaId = (Long)o[0];
			Long majorId = (Long)o[1];
			if (majorId == null) majorId = -1l;
			Long clasfId = (Long)o[2];
			Long studentId = (Long)o[3];
			Double weight = (Double)o[4];
			Map<Long, Map<Long, Map<Long, Double>>> major2clasf2enrl = area2major2clasf2enrl.get(areaId);
			if (major2clasf2enrl == null) {
				major2clasf2enrl = new HashMap<Long, Map<Long, Map<Long, Double>>>();
				area2major2clasf2enrl.put(areaId, major2clasf2enrl);
			}
			Map<Long, Map<Long, Double>> clasf2enrl = major2clasf2enrl.get(majorId);
			if (clasf2enrl == null) {
				clasf2enrl = new HashMap<Long, Map<Long, Double>>();
				major2clasf2enrl.put(majorId, clasf2enrl);
			}
			Map<Long, Double> enrl = clasf2enrl.get(clasfId);
			if (enrl == null) {
				enrl = new HashMap<Long, Double>();
				clasf2enrl.put(clasfId, enrl);
			}
			enrl.put(studentId, weight);
		}
		return area2major2clasf2enrl;
	}
	
	private Hashtable<String, Integer> loadClasf2ll(org.hibernate.Session hibSession, Curriculum c) {
		List<Object[]> lines = null;
		String select = "f.code, sum(a.weight)";
		String from = "Student s inner join s.areaClasfMajors a inner join a.academicClassification f";
		String where = "s.uniqueId in (select x.uniqueId from LastLikeCourseDemand x where x.subjectArea.session.uniqueId = :sessionId) and a.academicArea.academicAreaAbbreviation = :acadAbbv";
		String group = "f.code";
		if (c.getMajors().isEmpty()) {
			// students with all majors
			if (!c.isMultipleMajors())
				lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("acadAbbv", c.getAcademicArea().getAcademicAreaAbbreviation())
					.setCacheable(true).list();
		} else if (!c.isMultipleMajors() || c.getMajors().size() == 1) {
			// students with one major
			List<String> majorCodes = new ArrayList<String>();
			for (PosMajor major: c.getMajors())
				majorCodes.add(major.getCode());
			lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " and a.major.code in :majorCodes group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("acadAbbv", c.getAcademicArea().getAcademicAreaAbbreviation())
					.setParameterList("majorCodes", majorCodes)
					.setCacheable(true).list();
		} else {
			// students with multiple majors
			Map<String, String> params = new HashMap<String, String>();
			int idx = 0;
			for (PosMajor major: c.getMajors()) {
				if (idx == 0) {
					where += " and a.major.code = :m" + idx;
				} else {
					from += " inner join s.areaClasfMajors a" + idx;
					where += " and a" + idx + ".academicArea.academicAreaAbbreviation = :acadAbbv and a" + idx + ".major.code = :m" + idx;
				}
				params.put("m" + idx, major.getCode());
				idx ++;
			}
			org.hibernate.query.Query q = hibSession.createQuery("select " + select + " from " + from + " where " + where + " group by " + group, Object[].class)
					.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("acadAbbv", c.getAcademicArea().getAcademicAreaAbbreviation());
			for (Map.Entry<String, String> e: params.entrySet())
				q.setParameter(e.getKey(), e.getValue());
			lines = q.setCacheable(true).list();
		}
		Hashtable<String, Integer> clasf2ll = new Hashtable<String, Integer>();
		if (lines != null)
			for (Object[] o: lines) {
				String clasfCode = (String)o[0];
				int enrl = Math.round(((Number)o[1]).floatValue());
				if (clasfCode != null)
					clasf2ll.put(clasfCode, enrl);
			}
		return clasf2ll;
	}
	
	protected List<Curriculum> findAllCurricula(org.hibernate.Session hibSession, Long sessionId) {
		return hibSession.createQuery(
				"select distinct c from Curriculum c where c.department.session.uniqueId = :sessionId", Curriculum.class)
				.setParameter("sessionId", sessionId)
				.setCacheable(true).list();
	}
	
	protected Hashtable<String, Hashtable<String, Hashtable<Long, Integer>>> loadClasfMajorCourse2ll(org.hibernate.Session hibSession, Curriculum c) {
		String select = "f.code, m.code, co.uniqueId, sum(a.weight)";
		String[] checks = new String[] {
			"x.subjectArea.session.uniqueId = :sessionId and a.academicArea.academicAreaAbbreviation = :acadAbbv and co.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is not null and co.permId=x.coursePermId",
			"x.subjectArea.session.uniqueId = :sessionId and a.academicArea.academicAreaAbbreviation = :acadAbbv and co.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is null and co.courseNbr=x.courseNbr",
			"x.subjectArea.session.uniqueId = :sessionId and a.academicArea.academicAreaAbbreviation = :acadAbbv and co.demandOffering.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is not null and co.demandOffering.permId=x.coursePermId",
			"x.subjectArea.session.uniqueId = :sessionId and a.academicArea.academicAreaAbbreviation = :acadAbbv and co.demandOffering.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is null and co.demandOffering.courseNbr=x.courseNbr"
		};
		String group = "f.code, m.code, co.uniqueId";
		Hashtable<String, Hashtable<String, Hashtable<Long, Integer>>> clasfMajor2course2ll = new Hashtable<String, Hashtable<String, Hashtable<Long,Integer>>>();
		for (String where: checks) {
			String from = "CourseOffering co, LastLikeCourseDemand x inner join x.student s inner join s.areaClasfMajors a inner join a.academicClassification f inner join a.major m";
			List<Object[]> lines = null;
			if (c.getMajors().isEmpty()) {
				// students with no major
				if (!c.isMultipleMajors()) {
					select = "f.code, '', co.uniqueId, sum(a.weight)";
					group = "f.code, co.uniqueId";
					lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " group by " + group, Object[].class)
							.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("acadAbbv", c.getAcademicArea().getAcademicAreaAbbreviation())
							.setCacheable(true).list();
				}
			} else if (!c.isMultipleMajors() || c.getMajors().size() == 1) {
				// students with one major
				List<String> majorCodes = new ArrayList<String>();
				for (PosMajor major: c.getMajors())
					majorCodes.add(major.getCode());
				lines = hibSession.createQuery("select " + select + " from " + from + " where " + where + " and m.code in :majorCodes group by " + group, Object[].class)
						.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("acadAbbv", c.getAcademicArea().getAcademicAreaAbbreviation())
						.setParameterList("majorCodes", majorCodes)
						.setCacheable(true).list();
			} else {
				// students with multiple majors
				select = "f.code, '', co.uniqueId, sum(a.weight)";
				group = "f.code, co.uniqueId";
				Map<String, String> params = new HashMap<String, String>();
				int idx = 0;
				for (PosMajor major: c.getMajors()) {
					if (idx == 0) {
						where += " and m.code = :m" + idx;
					} else {
						from += " inner join s.areaClasfMajors a" + idx;
						where += " and a" + idx + ".academicArea.academicAreaAbbreviation = :acadAbbv and a" + idx + ".major.code = :m" + idx;
					}
					params.put("m" + idx, major.getCode());
					idx ++;
				}
				org.hibernate.query.Query q = hibSession.createQuery("select " + select + " from " + from + " where " + where + " group by " + group, Object[].class)
						.setParameter("sessionId", c.getAcademicArea().getSessionId()).setParameter("acadAbbv", c.getAcademicArea().getAcademicAreaAbbreviation());
				for (Map.Entry<String, String> e: params.entrySet())
					q.setParameter(e.getKey(), e.getValue());
				lines = q.setCacheable(true).list();
			}
			if (lines != null)
				for (Object[] o: lines) {
					String clasfCode = (String)o[0];
					if (clasfCode == null) continue;
					String majorCode = (String)o[1];
					if (majorCode == null) majorCode = "";
					Long courseId = (Long)o[2];
					int enrl = Math.round(((Number)o[3]).floatValue());
					Hashtable<String, Hashtable<Long, Integer>> major2course2ll = clasfMajor2course2ll.get(clasfCode);
					if (major2course2ll == null) {
						major2course2ll = new Hashtable<String, Hashtable<Long,Integer>>();
						clasfMajor2course2ll.put(clasfCode, major2course2ll);
					}
					Hashtable<Long, Integer> course2enrl = major2course2ll.get(majorCode);
					if (course2enrl == null) {
						course2enrl = new Hashtable<Long, Integer>();
						major2course2ll.put(majorCode, course2enrl);
					}
					course2enrl.put(courseId, enrl);
				}
		}
		return clasfMajor2course2ll;
	}
	
	protected TreeSet<CurriculumInterface> findCurriculaForACourse(String courseName, Long sessionId) {
		sLog.debug("getCurriculaForACourse(courseName='" + courseName + "')");
		Long s0 = System.currentTimeMillis();
		
		TreeSet<AcademicClassificationInterface> academicClassifications = loadAcademicClassifications(sessionId);
		TreeSet<AcademicAreaInterface> academicAreas = loadAcademicAreas(sessionId);

		TreeSet<CurriculumInterface> results = null;
		
		org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
		try {
			CourseOffering courseOffering = getCourse(hibSession, courseName, sessionId);
			if (courseOffering == null) throw new CurriculaException(MESSAGES.errorCourseDoesNotExist(courseName));
			
			results = loadCurriculaForACourse(hibSession, academicClassifications, academicAreas, courseOffering);
		} finally {
			hibSession.close();
		}	
		sLog.debug("Found " + (results == null ? 0 : results.size()) + " curricula (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
		return results;
	}
}

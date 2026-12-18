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
package org.unitime.timetable.onlinesectioning.server;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.cpsolver.coursett.constraint.GroupConstraint;
import org.cpsolver.coursett.constraint.IgnoreStudentConflictsConstraint;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.interfaces.ExternalClassNameHelperInterface.HasClassNamesCache;
import org.unitime.timetable.interfaces.ExternalClassNameHelperInterface.HasGradableSubpart;
import org.unitime.timetable.interfaces.ExternalClassNameHelperInterface.HasGradableSubpartCache;
import org.unitime.timetable.model.Class_;
import org.unitime.timetable.model.CourseDemand;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.DistributionPref;
import org.unitime.timetable.model.InstructionalOffering;
import org.unitime.timetable.model.PreferenceLevel;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.dao.CourseOfferingDAO;
import org.unitime.timetable.onlinesectioning.AcademicSessionInfo;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServerContext;
import org.unitime.timetable.onlinesectioning.match.CourseMatcher;
import org.unitime.timetable.onlinesectioning.match.StudentMatcher;
import org.unitime.timetable.onlinesectioning.model.XCourse;
import org.unitime.timetable.onlinesectioning.model.XCourseId;
import org.unitime.timetable.onlinesectioning.model.XCourseRequest;
import org.unitime.timetable.onlinesectioning.model.XDistribution;
import org.unitime.timetable.onlinesectioning.model.XDistributionType;
import org.unitime.timetable.onlinesectioning.model.XEnrollment;
import org.unitime.timetable.onlinesectioning.model.XExpectations;
import org.unitime.timetable.onlinesectioning.model.XOffering;
import org.unitime.timetable.onlinesectioning.model.XStudent;
import org.unitime.timetable.onlinesectioning.updates.ReloadAllData;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

/**
 * @author Tomas Muller
 */
public class DatabaseServer extends AbstractLockingServer {

	public DatabaseServer(OnlineSectioningServerContext context) throws SectioningException {
		super(context);
	}
	
	public DatabaseServer(AcademicSessionInfo session, boolean allowAsyncCalls) {
		super(session, allowAsyncCalls);
	}
	
	@Override
	protected void loadOnMaster(OnlineSectioningServerContext context) throws SectioningException {
		setReady(true);
	}

	@Override
	public Collection<XCourseId> findCourses(String query, Integer limit, CourseMatcher matcher) {
		return findCourses(query, limit, matcher, null); 
	}
	
	@Override
	public Collection<XCourseId> findCourses(String query, Integer limit, CourseMatcher matcher, Comparator<XCourseId> cmp) {
		if (matcher != null) matcher.setServer(this);
		ArrayList<XCourseId> ret = new ArrayList<XCourseId>();
		for (CourseOffering c: getCurrentHelper().getHibSession().createQuery(
				"select c from CourseOffering c where " +
				"c.subjectArea.session.uniqueId = :sessionId and c.instructionalOffering.notOffered = false and (" +
				"(lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr) like :q || '%' or " +
				"(lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr) like '% - ' || :q || '%' or " +
				"lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr || ' - ' || c.title) like :q || '%') or " +
				"lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr || ' - ' || c.title) like '% - ' || :q || '%') " +
				(query.length() > 2 ? "or lower(c.title) like '%' || :q || '%'" : "") + ") " +
				"order by case " +
				"when lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr) like :q || '%' then 0 else 1 end," + // matches on course name first
				"c.subjectArea.subjectAreaAbbreviation, c.courseNbr", CourseOffering.class)
				.setParameter("q", query.toLowerCase())
				.setParameter("sessionId", getAcademicSession().getUniqueId())
				.setCacheable(true).list()) {
			XCourse course = new XCourse(c);
			if (matcher == null || matcher.match(course))
				ret.add(course);
			if (limit != null && limit > 0 && ret.size() >= limit) break;
		}
		if (cmp != null)
			Collections.sort(ret, cmp);
		return ret;
	}

	@Override
	public Collection<XCourseId> findCourses(CourseMatcher matcher) {
		if (matcher != null) matcher.setServer(this);
		Collection<XCourseId> ret = new ArrayList<XCourseId>();
		for (CourseOffering c: getCurrentHelper().getHibSession().createQuery(
				"select c from CourseOffering c where " +
				"c.subjectArea.session.uniqueId = :sessionId and c.instructionalOffering.notOffered = false " +
				"order by c.subjectArea.subjectAreaAbbreviation, c.courseNbr", CourseOffering.class)
				.setParameter("sessionId", getAcademicSession().getUniqueId())
				.setCacheable(true).list()) {
			XCourse course = new XCourse(c);
			if (matcher == null || matcher.match(course))
				ret.add(course);
		}
		return ret;
	}

	@Override
	public Collection<XStudent> findStudents(StudentMatcher matcher) {
		if (matcher != null) matcher.setServer(this);
		Collection<XStudent> ret = new ArrayList<XStudent>();
		for (Student s: getCurrentHelper().getHibSession().createQuery(
				"select distinct s from Student s " +
						"left join fetch s.courseDemands as cd " +
	                    "left join fetch cd.courseRequests as cr " +
	                    "left join fetch cr.classWaitLists as cwl " + 
	                    "left join fetch s.classEnrollments as e " +
	                    "left join fetch s.areaClasfMajors as acm " +
	                    "left join fetch s.waitlists as w " +
	                    "left join fetch s.groups as g " +
	                    "left join fetch s.notes as n " +
				"where s.session.uniqueId = :sessionId", Student.class)
				.setParameter("sessionId", getAcademicSession().getUniqueId())
				.setCacheable(true).list()) {
			XStudent student = new XStudent(s, getCurrentHelper(), getAcademicSession().getFreeTimePattern(), getAcademicSession().getDatePatternFirstDate());
			if (matcher == null || matcher.match(student))
				ret.add(student);
		}
		return ret;
	}

	@Override
	public XCourse getCourse(Long courseId) {
		CourseOffering c = CourseOfferingDAO.getInstance().get(courseId, getCurrentHelper().getHibSession());
		return c == null || c.getInstructionalOffering().isNotOffered() ? null : new XCourse(c);
	}

	@Override
	public XCourseId getCourse(String course) {
		CourseOffering c = SectioningBackend.lookupCourse(getCurrentHelper().getHibSession(), getAcademicSession().getUniqueId(), null, course, null);
		return c == null ? null : new XCourseId(c);
	}

	@Override
	public XStudent getStudent(Long studentId) {
		Student s = getCurrentHelper().getHibSession().createQuery(
				"select s from Student s " +
				"left join fetch s.courseDemands as cd " +
                "left join fetch cd.courseRequests as cr " +
                "left join fetch cd.freeTime as ft " +
                "left join fetch cr.courseOffering as co " +
                "left join fetch cr.courseRequestOptions as cro " +
                "left join fetch cr.classWaitLists as cwl " + 
                "left join fetch s.classEnrollments as e " +
				"where s.uniqueId = :studentId", Student.class)
				.setParameter("studentId", studentId).setCacheable(true).uniqueResult();
		return s == null ? null : new XStudent(s, getCurrentHelper(), getAcademicSession().getFreeTimePattern(), getAcademicSession().getDatePatternFirstDate());
	}

	@Override
	public XOffering getOffering(Long offeringId) {
		Collection<XDistribution> distributions = new ArrayList<XDistribution>();
		List<DistributionPref> distPrefs = getCurrentHelper().getHibSession().createQuery(
    		"select distinct p from DistributionPref p inner join p.distributionObjects o, Department d, " +
    		"Class_ c inner join c.schedulingSubpart.instrOfferingConfig.instructionalOffering io " +
    		"where p.distributionType.reference in (:ref1, :ref2) and d.session.uniqueId = :sessionId " +
    		"and io.uniqueId = :offeringId and (o.prefGroup = c or o.prefGroup = c.schedulingSubpart) " +
    		"and p.owner = d and p.prefLevel.prefProlog = :pref", DistributionPref.class)
    		.setParameter("ref1", GroupConstraint.ConstraintType.LINKED_SECTIONS.reference())
    		.setParameter("ref2", IgnoreStudentConflictsConstraint.REFERENCE)
    		.setParameter("pref", PreferenceLevel.sRequired)
    		.setParameter("sessionId", getAcademicSession().getUniqueId())
    		.setParameter("offeringId", offeringId)
    		.setCacheable(true)
    		.list();
        if (!distPrefs.isEmpty()) {
        	for (DistributionPref pref: distPrefs) {
        		int variant = 0;
        		for (Collection<Class_> sections: ReloadAllData.getSections(pref)) {
        			XDistributionType type = XDistributionType.IngoreConflicts;
        			if (GroupConstraint.ConstraintType.LINKED_SECTIONS.reference().equals(pref.getDistributionType().getReference()))
        				type = XDistributionType.LinkedSections;
        			distributions.add(new XDistribution(type, pref.getUniqueId(), variant++, sections));
        		}
        	}
        }
		InstructionalOffering o = getCurrentHelper().getHibSession().createQuery(
				"select io from InstructionalOffering io " +
				"left join fetch io.courseOfferings co " +
				"left join fetch io.instrOfferingConfigs cf " +
				"left join fetch cf.schedulingSubparts ss " +
				"left join fetch ss.classes c " +
				"left join fetch c.assignments a " +
				"left join fetch a.rooms r " +
				"left join fetch c.classInstructors i " +
				"left join fetch io.reservations x " +
				"left join fetch co.creditConfigs cc " +
				"left join fetch ss.creditConfigs sc " +
				"where io.uniqueId = :offeringId", InstructionalOffering.class)
				.setParameter("offeringId", offeringId).setCacheable(true).uniqueResult();
		if (o == null || !o.isAllowStudentScheduling()) return null;
		if (ApplicationProperty.OnlineSchedulingGradableIType.isTrue() && Class_.getExternalClassNameHelper() != null) {
			if (Class_.getExternalClassNameHelper() instanceof HasGradableSubpartCache) {
				List<Long> offeringIds = new ArrayList<Long>(1); offeringIds.add(offeringId);
				getCurrentHelper().setGradableSubpartsProvider(((HasGradableSubpartCache)Class_.getExternalClassNameHelper()).getGradableSubparts(offeringIds, getCurrentHelper().getHibSession()));
			} else if (Class_.getExternalClassNameHelper() instanceof HasGradableSubpart) {
				getCurrentHelper().setGradableSubpartsProvider((HasGradableSubpart)Class_.getExternalClassNameHelper());
			}
		}
		if (Class_.getExternalClassNameHelper() != null) {
			if (Class_.getExternalClassNameHelper() instanceof HasClassNamesCache) {
				List<Long> offeringIds = new ArrayList<Long>(1); offeringIds.add(offeringId);
				getCurrentHelper().setExternalClassNameHelper(((HasClassNamesCache)Class_.getExternalClassNameHelper()).getClassNamesCache(offeringIds, getCurrentHelper().getHibSession()));
			} else
				getCurrentHelper().setExternalClassNameHelper(Class_.getExternalClassNameHelper());
		}
		
		return new XOffering(o, distributions, getCurrentHelper());
	}

	@Override
	public Collection<XCourseRequest> getRequests(Long offeringId) {
		Collection<XCourseRequest> ret = new ArrayList<XCourseRequest>();
		for (CourseDemand d: getCurrentHelper().getHibSession().createQuery(
				"select distinct cd from CourseRequest r inner join r.courseDemand cd " +
				"left join fetch cd.courseRequests as cr " +
				"left join fetch cr.classWaitLists as cwl " +
				"left join fetch cd.student as s " +
				"left join fetch s.classEnrollments as e " +
				"where r.courseOffering.instructionalOffering.uniqueId = :offeringId", CourseDemand.class)
				.setParameter("offeringId", offeringId).setCacheable(true).list()) {
			ret.add(new XCourseRequest(d, getCurrentHelper()));
		}
		return ret;
	}

	@Override
	public XExpectations getExpectations(Long offeringId) {
		Map<Long, Double> expectations = new HashMap<Long, Double>();
		for (Object[] info: getCurrentHelper().getHibSession().createQuery(
    			"select i.clazz.uniqueId, i.nbrExpectedStudents from SectioningInfo i where i.clazz.schedulingSubpart.instrOfferingConfig.instructionalOffering.uniqueId = :offeringId",
    			Object[].class).
    			setParameter("offeringId", offeringId).
    			setCacheable(true).list()) {
			expectations.put((Long)info[0], (Double)info[1]);
		}
		return new XExpectations(offeringId, expectations);
	}

	@Override
	public void update(XExpectations expectations) {
	}

	@Override
	public void remove(XStudent student) {
	}

	@Override
	public void update(XStudent student, boolean updateRequests) {
	}

	@Override
	public void remove(XOffering offering) {
	}

	@Override
	public void update(XOffering offering) {
	}

	@Override
	public void clearAll() {
	}

	@Override
	public void clearAllStudents() {
	}

	@Override
	public XCourseRequest assign(XCourseRequest request, XEnrollment enrollment) {
		request.setEnrollment(enrollment);
		return request;
	}

	@Override
	public XCourseRequest waitlist(XCourseRequest request, boolean waitlist) {
		request.setWaitlist(waitlist);
		return request;
	}

	@Override
	public Collection<Long> getInstructedOfferings(String instructorExternalId) {
		return getCurrentHelper().getHibSession().createQuery(
				"select distinct ci.classInstructing.schedulingSubpart.instrOfferingConfig.instructionalOffering.uniqueId " +
				"from ClassInstructor ci " +
				"where ci.instructor.externalUniqueId = :instructorExternalId and ci.instructor.department.session.uniqueId = :sessionId", Long.class)
				.setParameter("sessionId", getAcademicSession().getUniqueId())
				.setParameter("instructorExternalId", instructorExternalId)
				.setCacheable(true).list();
	}
	
	@Override
	public Set<Long> getRequestedCourseIds(Long studentId) {
		return new HashSet<Long>(getCurrentHelper().getHibSession().createQuery(
				"select cr.courseOffering.uniqueId from CourseRequest cr where cr.courseDemand.student.uniqueId = :studentId", Long.class
				).setParameter("studentId", studentId).setCacheable(true).list());
	}

	@Override
	public XStudent getStudentForExternalId(String externalUniqueId) {
		if (externalUniqueId == null || externalUniqueId.isEmpty()) return null;
		Student s = getCurrentHelper().getHibSession().createQuery(
				"select s from Student s " +
				"left join fetch s.courseDemands as cd " +
                "left join fetch cd.courseRequests as cr " +
                "left join fetch cd.freeTime as ft " +
                "left join fetch cr.courseOffering as co " +
                "left join fetch cr.courseRequestOptions as cro " +
                "left join fetch cr.classWaitLists as cwl " + 
                "left join fetch s.classEnrollments as e " +
				"where s.externalUniqueId = :studentId and s.session.uniqueId = :sessionId", Student.class)
				.setParameter("sessionId", getAcademicSession().getUniqueId())
				.setParameter("studentId", externalUniqueId).setCacheable(true).uniqueResult();
		return s == null ? null : new XStudent(s, getCurrentHelper(), getAcademicSession().getFreeTimePattern(), getAcademicSession().getDatePatternFirstDate());
	}
}

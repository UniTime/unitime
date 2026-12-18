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
package org.unitime.timetable.onlinesectioning.updates;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.unitime.localization.impl.Localization;
import org.unitime.timetable.gwt.resources.StudentSectioningMessages;
import org.unitime.timetable.gwt.server.DayCode;
import org.unitime.timetable.gwt.shared.CourseRequestInterface;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.RequestedCourse;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.RequestedCourseStatus;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.WaitListMode;
import org.unitime.timetable.model.AdvisorCourseRequest;
import org.unitime.timetable.model.ClassWaitList;
import org.unitime.timetable.model.CourseDemand;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.CourseRequest;
import org.unitime.timetable.model.FreeTime;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentClassEnrollment;
import org.unitime.timetable.model.StudentSectioningStatus.NotificationType;
import org.unitime.timetable.model.WaitList;
import org.unitime.timetable.model.CourseRequest.CourseRequestOverrideIntent;
import org.unitime.timetable.model.CourseRequest.CourseRequestOverrideStatus;
import org.unitime.timetable.model.dao.CourseOfferingDAO;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningAction;
import org.unitime.timetable.onlinesectioning.OnlineSectioningLog;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.OnlineSectioningHelper;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer.Lock;
import org.unitime.timetable.onlinesectioning.custom.CustomCourseRequestsValidationHolder;
import org.unitime.timetable.onlinesectioning.custom.CustomCriticalCoursesHolder;
import org.unitime.timetable.onlinesectioning.custom.CriticalCoursesProvider.CriticalCourses;
import org.unitime.timetable.onlinesectioning.model.XCourseId;
import org.unitime.timetable.onlinesectioning.model.XRequest;
import org.unitime.timetable.onlinesectioning.model.XStudent;
import org.unitime.timetable.onlinesectioning.model.XStudentId;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

/**
 * @author Tomas Muller
 */
public class SaveStudentRequests implements OnlineSectioningAction<CourseRequestInterface>{
	private static final long serialVersionUID = 1L;
	private static StudentSectioningMessages MSG = Localization.create(StudentSectioningMessages.class);
	private Long iStudentId;
	private CourseRequestInterface iRequest;
	private boolean iKeepEnrollments;
	private boolean iCustomValidation = false;
	
	public SaveStudentRequests forStudent(Long studentId) {
		iStudentId = studentId;
		return this;
	}
	
	public SaveStudentRequests withRequest(CourseRequestInterface request, boolean keepEnrollments) {
		iRequest = request;
		iKeepEnrollments = keepEnrollments;
		return this;
	}
	
	public SaveStudentRequests withCustomValidation(boolean validation) {
		iCustomValidation = validation; return this;
	}
	
	public SaveStudentRequests withRequest(CourseRequestInterface request) {
		return withRequest(request, true);
	}

	public Long getStudentId() { return iStudentId; }
	public CourseRequestInterface getRequest() { return iRequest; }
	public boolean getKeepEnrollments() { return iKeepEnrollments; }

	@Override
	public CourseRequestInterface execute(OnlineSectioningServer server, OnlineSectioningHelper helper) {
		Lock lock = server.lockStudent(getStudentId(), null, name());
		try {
			helper.beginTransaction();
			try {
				Student student = StudentDAO.getInstance().get(getStudentId(), helper.getHibSession());
				if (student == null) throw new SectioningException(MSG.exceptionBadStudentId());
				
				CriticalCourses critical = null;
				try {
					if (CustomCriticalCoursesHolder.hasProvider())
						critical = CustomCriticalCoursesHolder.getProvider().getCriticalCourses(server, helper, new XStudentId(student, helper));
				} catch (Exception e) {
					helper.warn("Failed to lookup critical courses: " + e.getMessage(), e);
				}
				
				OnlineSectioningLog.Action.Builder action = helper.getAction();
				
				if (getRequest().getStudentId() != null)
					action.setStudent(
							OnlineSectioningLog.Entity.newBuilder()
							.setUniqueId(getStudentId()));
				
				if (iCustomValidation && CustomCourseRequestsValidationHolder.hasProvider()) {
					getRequest().setStudentId(getStudentId());
					CustomCourseRequestsValidationHolder.getProvider().submit(server, helper, getRequest());
				}
				
				// Save requests
				saveRequest(server, helper, student, getRequest(), getKeepEnrollments(), critical);
				
				// Reload student
				XStudent oldStudent = server.getStudent(getStudentId());
				XStudent newStudent = null;
				try {
					newStudent = ReloadAllData.loadStudentNoCheck(student, server, helper);
					server.update(newStudent, true);
					action.getStudentBuilder()
						.setUniqueId(newStudent.getStudentId())
						.setExternalId(newStudent.getExternalId())
						.setName(newStudent.getName());
					
					for (XRequest r: newStudent.getRequests())
						action.addRequest(OnlineSectioningHelper.toProto(r));
						
				} catch (Exception e) {
					if (e instanceof RuntimeException)
						throw (RuntimeException)e;
					throw new SectioningException(MSG.exceptionUnknown(e.getMessage()), e);
				}
				server.execute(server.createAction(NotifyStudentAction.class)
						.forStudent(newStudent)
						.fromAction(name())
						.withType(helper.isAdmin() ? NotificationType.AdminChangeRequest : NotificationType.StudentChangeRequest)
						.oldStudent(oldStudent), helper.getUser());
				
				helper.commitTransaction();
				
				return getRequest();
			} catch (Exception e) {
				helper.error("Failed to save course requests: " + e.getMessage(), e);
				helper.rollbackTransaction();
				if (e instanceof SectioningException)
					throw (SectioningException)e;
				throw new SectioningException(MSG.exceptionUnknown(e.getMessage()), e);
			}
		} finally {
			lock.release();
		}
	}

	@Override
	public String name() {
		return "save-request";
	}
	
	public static CourseOffering getCourse(org.hibernate.Session hibSession, Long sessionId, Long studentId, RequestedCourse rc) {
		if (rc.hasCourseId())
			return CourseOfferingDAO.getInstance().get(rc.getCourseId(), hibSession);
		if (rc.hasCourseName())
			return SectioningBackend.lookupCourse(hibSession, sessionId, studentId, rc.getCourseName(), null);
		return null;
	}
	
	private static CourseOffering getCourse(org.hibernate.Session hibSession, long courseId) {
		return CourseOfferingDAO.getInstance().get(courseId, hibSession);
	}
	
	protected static int isCritical(boolean alternative, List<CourseOffering> courses, CriticalCourses critical) {
		if (critical == null || alternative) return 0;
		for (CourseOffering co: courses)
			return critical.isCritical(co);
		return 0;
	}
	
	public static Map<Long, CourseRequest>  saveRequest(OnlineSectioningServer server, OnlineSectioningHelper helper, Student student, CourseRequestInterface request, boolean keepEnrollments, CriticalCourses critical) throws SectioningException {
		Set<CourseDemand> remaining = new TreeSet<CourseDemand>(student.getCourseDemands());
		int priority = 0;
		Date ts = new Date();
		Map<Long, CourseRequest> course2request = new HashMap<Long, CourseRequest>();
		for (CourseRequestInterface.Request r: request.getCourses()) {
			if (r.hasRequestedCourse()) {
				List<CourseOffering> courses = new ArrayList<CourseOffering>();
				Map<Long, RequestedCourse> rcs = new HashMap<Long, RequestedCourse>();
				for (RequestedCourse rc: r.getRequestedCourse()) {
					if (rc.isFreeTime()) {
						for (CourseRequestInterface.FreeTime ft: rc.getFreeTime()) {
							CourseDemand cd = null;
							for (Iterator<CourseDemand> i = remaining.iterator(); i.hasNext(); ) {
								CourseDemand adept = i.next();
								if (adept.getFreeTime() == null) continue;
								cd = adept; i.remove(); break;
							}
							if (cd == null) {
								cd = new CourseDemand();
								cd.setTimestamp(ts);
								cd.setChangedBy(helper.getUser() == null ? null : helper.getUser().getExternalId());
								student.getCourseDemands().add(cd);
								cd.setStudent(student);
							}
							cd.setAlternative(false);
							cd.setPriority(priority);
							cd.setWaitlist(false);
							cd.setNoSub(false);
							cd.setCritical(0);
							FreeTime free = cd.getFreeTime();
							if (free == null) {
								free = new FreeTime();
								cd.setFreeTime(free);
							}
							free.setCategory(0);
							free.setDayCode(DayCode.toInt(DayCode.toDayCodes(ft.getDays())));
							free.setStartSlot(ft.getStart());
							free.setLength(ft.getLength());
							free.setSession(student.getSession());
							free.setName(ft.toString());
							if (free.getUniqueId() == null)
								helper.getHibSession().persist(free);
							else
								helper.getHibSession().merge(free);
							if (cd.getUniqueId() == null)
								helper.getHibSession().persist(cd);
							else
								helper.getHibSession().merge(cd);
						}
						priority++;
					} else if (rc.isCourse()) {
						CourseOffering co = null;
						if (rc.hasCourseId()) {
							co = getCourse(helper.getHibSession(), rc.getCourseId());
						} else {
							XCourseId c = (server == null ? null : server.getCourse(rc.getCourseName()));
							co = (c == null ? getCourse(helper.getHibSession(), request.getAcademicSessionId(), student.getUniqueId(), rc) : getCourse(helper.getHibSession(), c.getCourseId()));
						}
						if (co != null) {
							rcs.put(co.getUniqueId(), rc);
							courses.add(co);
						}
					}
					if (rc.getStatus() == RequestedCourseStatus.NEW_REQUEST || rc.getStatus() == null)
						rc.setStatus(RequestedCourseStatus.SAVED);
				}
				if (courses.isEmpty()) continue;
				
				CourseDemand cd = null;
				adepts: for (Iterator<CourseDemand> i = remaining.iterator(); i.hasNext(); ) {
					CourseDemand adept = i.next();
					if (adept.getFreeTime() != null) continue;
					for (CourseRequest cr: adept.getCourseRequests())
						if (cr.getCourseOffering().getUniqueId().equals(courses.get(0).getUniqueId())) {
							cd = adept; i.remove();  break adepts;
						}
				}
				if (cd == null) {
					cd = new CourseDemand();
					cd.setTimestamp(ts);
					cd.setChangedBy(helper.getUser() == null ? null : helper.getUser().getExternalId());
					cd.setCourseRequests(new HashSet<CourseRequest>());
					cd.setStudent(student);
					student.getCourseDemands().add(cd);
				}
				cd.setAlternative(false);
				cd.setPriority(priority);
				if (r.isWaitList() && !Boolean.TRUE.equals(cd.getWaitlist()))
					cd.setWaitlistedTimeStamp(ts);
				if (r.isWaitList()) {
					cd.setWaitListSwapWithCourseOffering(r.getWaitListSwapWithCourseOfferingId() == null ? null : CourseOfferingDAO.getInstance().get(r.getWaitListSwapWithCourseOfferingId(), helper.getHibSession()));
				} else {
					cd.setWaitListSwapWithCourseOffering(null);
				}
				cd.setWaitlist(r.isWaitList());
				cd.setNoSub(r.isNoSub());
				cd.setCritical(isCritical(false, courses, critical));
				Iterator<CourseRequest> requests = new TreeSet<CourseRequest>(cd.getCourseRequests()).iterator();
				int order = 0;
				for (CourseOffering co: courses) {
					CourseRequest cr = null;
					if (requests.hasNext()) {
						cr = requests.next();
					} else {
						cr = new CourseRequest();
						cd.getCourseRequests().add(cr);
						cr.setCourseDemand(cd);
					}
					RequestedCourse rc = rcs.get(co.getUniqueId());
					cr.updateCourseRequestOption(OnlineSectioningLog.CourseRequestOption.OptionType.ORIGINAL_ENROLLMENT, null);
					cr.setAllowOverlap(false);
					cr.setCredit(0);
					cr.setOrder(order++);
					cr.setCourseOffering(co);
					cr.updatePreferences(rc, helper.getHibSession());
					cr.setOverrideExternalId(rc == null ? null : rc.getOverrideExternalId());
					cr.setOverrideTimeStamp(rc == null ? null : rc.getOverrideTimeStamp());
					cr.setCourseRequestOverrideStatus(rc == null ? null :
						RequestedCourseStatus.OVERRIDE_APPROVED == rc.getStatus() ? CourseRequestOverrideStatus.APPROVED :
						RequestedCourseStatus.OVERRIDE_PENDING == rc.getStatus() ? CourseRequestOverrideStatus.PENDING :
						RequestedCourseStatus.OVERRIDE_CANCELLED == rc.getStatus() ? CourseRequestOverrideStatus.CANCELLED :
						RequestedCourseStatus.OVERRIDE_REJECTED == rc.getStatus() ? CourseRequestOverrideStatus.REJECTED :
						RequestedCourseStatus.OVERRIDE_NOT_NEEDED == rc.getStatus() ? CourseRequestOverrideStatus.NOT_NEEDED : null);
					cr.setCourseRequestOverrideIntent(rc == null ? null : CourseRequestOverrideIntent.REGISTER);
					if (rc.getStatus() == null || rc.getStatus() == RequestedCourseStatus.NEW_REQUEST)
						rc.setStatus(RequestedCourseStatus.SAVED);
					course2request.put(co.getUniqueId(), cr);
				}
				while (requests.hasNext()) {
					CourseRequest cr = requests.next();
					cd.getCourseRequests().remove(cr);
					helper.getHibSession().remove(cr);
				}
				if (cd.getUniqueId() == null)
					helper.getHibSession().persist(cd);
				else
					helper.getHibSession().merge(cd);
				priority++;
			}
		}
		
		for (CourseRequestInterface.Request r: request.getAlternatives()) {
			if (r.hasRequestedCourse()) {
				List<CourseOffering> courses = new ArrayList<CourseOffering>();
				Map<Long, RequestedCourse> rcs = new HashMap<Long, RequestedCourse>();
				for (RequestedCourse rc: r.getRequestedCourse()) {
					if (rc.isFreeTime()) {
						for (CourseRequestInterface.FreeTime ft: rc.getFreeTime()) {
							CourseDemand cd = null;
							for (Iterator<CourseDemand> i = remaining.iterator(); i.hasNext(); ) {
								CourseDemand adept = i.next();
								if (adept.getFreeTime() == null) continue;
								cd = adept; i.remove(); break;
							}
							if (cd == null) {
								cd = new CourseDemand();
								cd.setTimestamp(ts);
								cd.setChangedBy(helper.getUser() == null ? null : helper.getUser().getExternalId());
								student.getCourseDemands().add(cd);
								cd.setStudent(student);
							}
							cd.setAlternative(true);
							cd.setPriority(priority);
							cd.setWaitlist(false);
							cd.setNoSub(false);
							cd.setCritical(0);
							FreeTime free = cd.getFreeTime();
							if (free == null) {
								free = new FreeTime();
								cd.setFreeTime(free);
							}
							free.setCategory(0);
							free.setDayCode(DayCode.toInt(DayCode.toDayCodes(ft.getDays())));
							free.setStartSlot(ft.getStart());
							free.setLength(ft.getLength());
							free.setSession(student.getSession());
							free.setName(ft.toString());
							if (free.getUniqueId() == null)
								helper.getHibSession().persist(free);
							else
								helper.getHibSession().merge(free);
							if (cd.getUniqueId() == null)
								helper.getHibSession().persist(cd);
							else
								helper.getHibSession().merge(cd);
						}
						priority ++;
					} else if (rc.isCourse()) {
						CourseOffering co = null;
						if (rc.hasCourseId()) {
							co = getCourse(helper.getHibSession(), rc.getCourseId());
						} else {
							XCourseId c = (server == null ? null : server.getCourse(rc.getCourseName()));
							co = (c == null ? getCourse(helper.getHibSession(), request.getAcademicSessionId(), student.getUniqueId(), rc) : getCourse(helper.getHibSession(), c.getCourseId()));
						}
						if (co != null) {
							rcs.put(co.getUniqueId(), rc);
							courses.add(co);
						}
					}
					if (rc.getStatus() == RequestedCourseStatus.NEW_REQUEST || rc.getStatus() == null)
						rc.setStatus(RequestedCourseStatus.SAVED);					
				}
				if (courses.isEmpty()) continue;
				
				CourseDemand cd = null;
				adepts: for (Iterator<CourseDemand> i = remaining.iterator(); i.hasNext(); ) {
					CourseDemand adept = i.next();
					if (adept.getFreeTime() != null) continue;
					for (CourseRequest cr: adept.getCourseRequests())
						if (cr.getCourseOffering().getUniqueId().equals(courses.get(0).getUniqueId())) {
							cd = adept; i.remove();  break adepts;
						}
				}
				if (cd == null) {
					cd = new CourseDemand();
					cd.setTimestamp(ts);
					cd.setChangedBy(helper.getUser() == null ? null : helper.getUser().getExternalId());
					cd.setCourseRequests(new HashSet<CourseRequest>());
					cd.setStudent(student);
					student.getCourseDemands().add(cd);
				}
				cd.setAlternative(true);
				cd.setPriority(priority);
				if (r.isWaitList() && !Boolean.TRUE.equals(cd.getWaitlist()))
					cd.setWaitlistedTimeStamp(ts);
				if (r.isWaitList()) {
					cd.setWaitListSwapWithCourseOffering(r.getWaitListSwapWithCourseOfferingId() == null ? null : CourseOfferingDAO.getInstance().get(r.getWaitListSwapWithCourseOfferingId(), helper.getHibSession()));
				} else {
					cd.setWaitListSwapWithCourseOffering(null);
				}
				cd.setWaitlist(r.isWaitList());
				cd.setNoSub(r.isNoSub());
				cd.setCritical(isCritical(true, courses, critical));
				Iterator<CourseRequest> requests = new TreeSet<CourseRequest>(cd.getCourseRequests()).iterator();
				int order = 0;
				for (CourseOffering co: courses) {
					CourseRequest cr = null;
					if (requests.hasNext()) {
						cr = requests.next();
					} else {
						cr = new CourseRequest();
						cd.getCourseRequests().add(cr);
						cr.setCourseDemand(cd);
					}
					RequestedCourse rc = rcs.get(co.getUniqueId());
					cr.updateCourseRequestOption(OnlineSectioningLog.CourseRequestOption.OptionType.ORIGINAL_ENROLLMENT, null);
					cr.setAllowOverlap(false);
					cr.setCredit(0);
					cr.setOrder(order++);
					cr.setCourseOffering(co);
					cr.updatePreferences(rc, helper.getHibSession());
					cr.setOverrideExternalId(rc == null ? null : rc.getOverrideExternalId());
					cr.setOverrideTimeStamp(rc == null ? null : rc.getOverrideTimeStamp());
					cr.setCourseRequestOverrideStatus(rc == null ? null :
						RequestedCourseStatus.OVERRIDE_APPROVED == rc.getStatus() ? CourseRequestOverrideStatus.APPROVED :
						RequestedCourseStatus.OVERRIDE_PENDING == rc.getStatus() ? CourseRequestOverrideStatus.PENDING :
						RequestedCourseStatus.OVERRIDE_CANCELLED == rc.getStatus() ? CourseRequestOverrideStatus.CANCELLED :
						RequestedCourseStatus.OVERRIDE_REJECTED == rc.getStatus() ? CourseRequestOverrideStatus.REJECTED :
						RequestedCourseStatus.OVERRIDE_NOT_NEEDED == rc.getStatus() ? CourseRequestOverrideStatus.NOT_NEEDED : null);
					cr.setCourseRequestOverrideIntent(rc == null ? null : CourseRequestOverrideIntent.REGISTER);
					if (rc.getStatus() == null || rc.getStatus() == RequestedCourseStatus.NEW_REQUEST)
						rc.setStatus(RequestedCourseStatus.SAVED);
					course2request.put(co.getUniqueId(), cr);
				}
				while (requests.hasNext()) {
					CourseRequest cr = requests.next();
					cd.getCourseRequests().remove(cr);
					helper.getHibSession().remove(cr);
				}
				if (cd.getUniqueId() == null)
					helper.getHibSession().persist(cd);
				else
					helper.getHibSession().merge(cd);
				priority++;
			}
		}
		
		for (Iterator<StudentClassEnrollment> i = student.getClassEnrollments().iterator(); i.hasNext(); ) {
			StudentClassEnrollment enrl = i.next();
			if (keepEnrollments) {
				CourseRequest cr = course2request.get(enrl.getCourseOffering().getUniqueId());
				if (cr == null) {
					enrl.getClazz().getStudentEnrollments().remove(enrl);
					helper.getHibSession().remove(enrl);
					i.remove();
				} else {
					enrl.setCourseRequest(cr);
					helper.getHibSession().merge(enrl);
				}
			} else {
				enrl.getClazz().getStudentEnrollments().remove(enrl);
				helper.getHibSession().remove(enrl);
				i.remove();
			}
		}
		
		if (!keepEnrollments) {
			for (CourseDemand cd: student.getCourseDemands())
				if (cd.getCourseRequests() != null)
					for (CourseRequest cr: cd.getCourseRequests())
						if (cr.getClassWaitLists() != null)
							for (Iterator<ClassWaitList> i = cr.getClassWaitLists().iterator(); i.hasNext(); ) {
								helper.getHibSession().remove(i.next());
								i.remove();
							}
		}
		
		for (CourseDemand cd: remaining) {
			if (cd.getFreeTime() != null)
				helper.getHibSession().remove(cd.getFreeTime());
			for (CourseRequest cr: cd.getCourseRequests())
				helper.getHibSession().remove(cr);
			student.getCourseDemands().remove(cd);
			helper.getHibSession().remove(cd);
		}
		
		
		if (student.getAdvisorCourseRequests() != null)
			for (AdvisorCourseRequest acr: student.getAdvisorCourseRequests()) {
				int crit = acr.isCritical(critical);
				if (acr.getCritical() == null || acr.getCritical().intValue() != crit) {
					acr.setCritical(crit); helper.getHibSession().merge(acr);
				}
			}
		
		student.setMaxCredit(request.getMaxCredit());
		student.setOverrideExternalId(request.getMaxCreditOverrideExternalId());
		student.setOverrideTimeStamp(request.getMaxCreditOverrideTimeStamp());
		student.setMaxCreditOverrideStatus(
			RequestedCourseStatus.OVERRIDE_APPROVED == request.getMaxCreditOverrideStatus() ? CourseRequestOverrideStatus.APPROVED :
			RequestedCourseStatus.OVERRIDE_PENDING == request.getMaxCreditOverrideStatus() ? CourseRequestOverrideStatus.PENDING :
			RequestedCourseStatus.OVERRIDE_CANCELLED == request.getMaxCreditOverrideStatus() ? CourseRequestOverrideStatus.CANCELLED :
			RequestedCourseStatus.OVERRIDE_REJECTED == request.getMaxCreditOverrideStatus() ? CourseRequestOverrideStatus.REJECTED : null);
		student.setOverrideMaxCredit(request.getMaxCreditOverride());
		student.setMaxCreditOverrideIntent(request.getMaxCreditOverrideExternalId() == null ? null : CourseRequestOverrideIntent.REGISTER);
		
		helper.getHibSession().merge(student);
		helper.getHibSession().flush();
		
		if (request.getWaitListMode() == WaitListMode.WaitList) {
			student.resetWaitLists(
					WaitList.WaitListType.COURSE_REQUESTS,
					StudentClassEnrollment.SystemChange.IMPORT.toString(),
					ts,
					helper.getHibSession());
		}
		return course2request;
	}
	
}
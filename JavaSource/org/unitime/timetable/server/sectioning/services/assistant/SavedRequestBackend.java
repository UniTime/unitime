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
package org.unitime.timetable.server.sectioning.services.assistant;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.security.access.AccessDeniedException;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.server.DayCode;
import org.unitime.timetable.gwt.shared.CourseRequestInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.RequestedCourse;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.RequestedCourseStatus;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.WaitListMode;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck.EligibilityFlag;
import org.unitime.timetable.gwt.shared.SectioningServices.SavedRequestRequest;
import org.unitime.timetable.model.CourseCreditUnitConfig;
import org.unitime.timetable.model.CourseDemand;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.CourseRequest;
import org.unitime.timetable.model.IndividualReservation;
import org.unitime.timetable.model.LearningCommunityReservation;
import org.unitime.timetable.model.Reservation;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentClassEnrollment;
import org.unitime.timetable.model.StudentClassPref;
import org.unitime.timetable.model.StudentGroupReservation;
import org.unitime.timetable.model.StudentInstrMthPref;
import org.unitime.timetable.model.StudentSectioningPref;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningHelper;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.advisors.AdvisorGetCourseRequests;
import org.unitime.timetable.onlinesectioning.basic.GetRequest;
import org.unitime.timetable.onlinesectioning.custom.CustomCourseRequestsHolder;
import org.unitime.timetable.onlinesectioning.custom.CustomCourseRequestsValidationHolder;
import org.unitime.timetable.onlinesectioning.model.XStudentId;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;

@GwtRpcImplements(SavedRequestRequest.class)
public class SavedRequestBackend extends AssistantBackend implements GwtRpcImplementation<SavedRequestRequest, CourseRequestInterface> {
	@Override
	public CourseRequestInterface execute(SavedRequestRequest request, SessionContext context) {
		return savedRequest(request.getCx());
	}
	
	protected CourseRequestInterface savedRequest(StudentSectioningContext cx) throws SectioningException, PageAccessException {
		checkContext(cx);
		if (cx.getStudentId() == null) throw new SectioningException(MSG.exceptionNoStudent());
		if (!cx.isOnline()) {
			OnlineSectioningServer server = getStudentSolver();
			if (server == null) 
				throw new SectioningException(MSG.exceptionNoSolver());
			return server.execute(server.createAction(GetRequest.class).forStudent(cx.getStudentId(), cx.isSectioning()).withWaitListMode(WaitListMode.NoSubs), currentUser(cx));
		}
		OnlineSectioningServer server = getServerInstance(cx.getSessionId() == null ? canEnroll(cx) : cx.getSessionId(), false);
		EligibilityCheck last = getLastEligibilityCheck(cx);
		boolean includeAdvisorRequests = (cx.isSectioning() && ApplicationProperty.AdvisorCourseRequestsPrepopulateSchedulingAssistant.isTrue()) ||
					(!cx.isSectioning() && last != null && last.hasFlag(EligibilityFlag.CAN_REGISTER) && ApplicationProperty.AdvisorCourseRequestsPrepopulateCourseRequests.isTrue());
		if (server != null) {
			return server.execute(server.createAction(GetRequest.class).forStudent(cx.getStudentId(), cx.isSectioning())
					.withCustomValidation(!cx.isSectioning())
					.withWaitListValidation(cx.isSectioning())
					.withCourseMatcher(getCourseMatcher(cx, server))
					.withAdvisorRequests(includeAdvisorRequests), currentUser(cx));
		} else {
			org.hibernate.Session hibSession = StudentDAO.getInstance().getSession();
			try {
				Student student = StudentDAO.getInstance().get(cx.getStudentId(), hibSession);
				if (student == null) throw new SectioningException(MSG.exceptionBadStudentId());
				CourseRequestInterface request = getRequest(student);
				
				if (request.isEmpty() && CustomCourseRequestsHolder.hasProvider()) {
					OnlineSectioningHelper helper = new OnlineSectioningHelper(hibSession, currentUser(cx));
					CourseRequestInterface r = CustomCourseRequestsHolder.getProvider().getCourseRequests(getServerInstance(cx.getSessionId(), true), helper,
							new XStudentId(student, helper), getCourseMatcher(cx, server));
					if (r != null && !r.isEmpty()) return r;
				}
				
				if (includeAdvisorRequests && student.getLastChangedByStudent() == null) {
					if (request.applyAdvisorRequests(AdvisorGetCourseRequests.getRequest(student, hibSession)))
						request.setPopupMessage(ApplicationProperty.PopupMessageCourseRequestsPrepopulatedWithAdvisorRecommendations.value());
				}
				
				return request;
			} catch (AccessDeniedException e) {
				throw e;
			} catch (PageAccessException e) {
				throw e;
			} catch (SectioningException e) {
				throw e;
			} catch (Exception e) {
				sLog.error(e.getMessage(), e);
				throw new SectioningException(MSG.exceptionUnknown(e.getMessage()), e);
			} finally {
				hibSession.close();
			}
		}		
	}
	
	protected CourseRequestInterface getRequest(Student student) {
		CourseRequestInterface request = new CourseRequestInterface();
		request.setAcademicSessionId(student.getSession().getUniqueId());
		request.setStudentId(student.getUniqueId());
		request.setSaved(true);
		request.setMaxCredit(student.getMaxCredit());
		request.setWaitListMode(student.getWaitListMode());
		if (student.getOverrideMaxCredit() != null && student.getOverrideMaxCredit() > 0) {
			request.setMaxCreditOverride(student.getOverrideMaxCredit());
			request.setMaxCreditOverrideExternalId(student.getOverrideExternalId());
			request.setMaxCreditOverrideTimeStamp(student.getOverrideTimeStamp());
			Integer status = student.getOverrideStatus();
			if (status == null)
				request.setMaxCreditOverrideStatus(RequestedCourseStatus.OVERRIDE_PENDING);
			else if (status == org.unitime.timetable.model.CourseRequest.CourseRequestOverrideStatus.APPROVED.ordinal())
				request.setMaxCreditOverrideStatus(RequestedCourseStatus.OVERRIDE_APPROVED);
			else if (status == org.unitime.timetable.model.CourseRequest.CourseRequestOverrideStatus.REJECTED.ordinal())
				request.setMaxCreditOverrideStatus(RequestedCourseStatus.OVERRIDE_REJECTED);
			else if (status == org.unitime.timetable.model.CourseRequest.CourseRequestOverrideStatus.CANCELLED.ordinal())
				request.setMaxCreditOverrideStatus(RequestedCourseStatus.OVERRIDE_CANCELLED);
			else if (status == org.unitime.timetable.model.CourseRequest.CourseRequestOverrideStatus.NOT_CHECKED.ordinal())
				request.setMaxCreditOverrideStatus(RequestedCourseStatus.OVERRIDE_NEEDED);
			else if (status == org.unitime.timetable.model.CourseRequest.CourseRequestOverrideStatus.NOT_NEEDED.ordinal())
				request.setMaxCreditOverrideStatus(RequestedCourseStatus.OVERRIDE_NOT_NEEDED);
			else
				request.setMaxCreditOverrideStatus(RequestedCourseStatus.OVERRIDE_PENDING);
		}
		boolean setReadOnlyWhenReserved = ApplicationProperty.OnlineSchedulingMakeReservedRequestReadOnly.isTrue();
		if (getSessionContext().hasPermissionAnySession(student.getSession().getUniqueId(), Right.StudentSchedulingAdmin) || getSessionContext().hasPermissionAnySession(student.getSession().getUniqueId(), Right.StudentSchedulingAdvisor)) {
			setReadOnlyWhenReserved = ApplicationProperty.OnlineSchedulingMakeReservedRequestReadOnlyIfAdmin.isTrue();
		}
		boolean reservedNoPriority = ApplicationProperty.OnlineSchedulingReservedRequestNoPriorityChanges.isTrue();
		boolean reservedNoAlternatives = ApplicationProperty.OnlineSchedulingReservedRequestNoAlternativeChanges.isTrue();
		boolean enrolledNoPriority = ApplicationProperty.OnlineSchedulingAssignedRequestNoPriorityChanges.isTrue();
		boolean enrolledNoAlternatives = ApplicationProperty.OnlineSchedulingAssignedRequestNoAlternativeChanges.isTrue();
		Set<Long> courseIds = new HashSet<Long>();
		if (!student.getCourseDemands().isEmpty()) {
			TreeSet<CourseDemand> demands = new TreeSet<CourseDemand>(new Comparator<CourseDemand>() {
				public int compare(CourseDemand d1, CourseDemand d2) {
					if (d1.isAlternative() && !d2.isAlternative()) return 1;
					if (!d1.isAlternative() && d2.isAlternative()) return -1;
					int cmp = d1.getPriority().compareTo(d2.getPriority());
					if (cmp != 0) return cmp;
					return d1.getUniqueId().compareTo(d2.getUniqueId());
				}
			});
			demands.addAll(student.getCourseDemands());
			CourseRequestInterface.Request lastRequest = null;
			int lastRequestPriority = -1;
			for (CourseDemand cd: demands) {
				CourseRequestInterface.Request r = null;
				if (cd.getFreeTime() != null) {
					CourseRequestInterface.FreeTime ft = new CourseRequestInterface.FreeTime();
					ft.setStart(cd.getFreeTime().getStartSlot());
					ft.setLength(cd.getFreeTime().getLength());
					for (DayCode day : DayCode.toDayCodes(cd.getFreeTime().getDayCode()))
						ft.addDay(day.getIndex());
					if (lastRequest != null && lastRequestPriority == cd.getPriority() && lastRequest.hasRequestedCourse() && lastRequest.getRequestedCourse(0).isFreeTime()) {
						lastRequest.getRequestedCourse(0).addFreeTime(ft);
					} else {
						r = new CourseRequestInterface.Request();
						RequestedCourse rc = new RequestedCourse();
						rc.addFreeTime(ft);
						r.addRequestedCourse(rc);
						if (cd.isAlternative())
							request.getAlternatives().add(r);
						else
							request.getCourses().add(r);
						lastRequest = r;
						lastRequestPriority = cd.getPriority();
						rc.setStatus(RequestedCourseStatus.SAVED);
					}
				} else if (!cd.getCourseRequests().isEmpty()) {
					r = new CourseRequestInterface.Request();
					for (CourseRequest course: new TreeSet<CourseRequest>(cd.getCourseRequests())) {
						courseIds.add(course.getCourseOffering().getUniqueId());
						RequestedCourse rc = new RequestedCourse();
						rc.setCourseId(course.getCourseOffering().getUniqueId());
						rc.setCourseName(course.getCourseOffering().getSubjectAreaAbbv() + " " + course.getCourseOffering().getCourseNbr() + (!CONSTANTS.showCourseTitle() ? "" : " - " + course.getCourseOffering().getTitle()));
						rc.setCourseTitle(course.getCourseOffering().getTitle());
						CourseCreditUnitConfig credit = course.getCourseOffering().getCredit(); 
						if (credit != null) rc.setCredit(credit.getMinCredit(), credit.getMaxCredit());
						boolean hasEnrollments = !course.getClassEnrollments().isEmpty(); 
						rc.setReadOnly(hasEnrollments);
						rc.setCanDelete(!hasEnrollments);
						rc.setCanWaitList(course.getCourseOffering().getInstructionalOffering().effectiveWaitList());
						rc.setParentCourseId(course.getCourseOffering().getParentOffering() == null ? null : course.getCourseOffering().getParentOffering().getUniqueId());
						if (hasEnrollments)
							rc.setStatus(RequestedCourseStatus.ENROLLED);
						else if (course.getOverrideStatus() != null)
							rc.setStatus(
									course.isRequestApproved() ? RequestedCourseStatus.OVERRIDE_APPROVED :
									course.isRequestRejected() ? RequestedCourseStatus.OVERRIDE_REJECTED :
									course.isRequestCancelled() ? RequestedCourseStatus.OVERRIDE_CANCELLED :
									course.isRequestNeeded() ? RequestedCourseStatus.OVERRIDE_NEEDED :
									course.isRequestNotNeeded() ? RequestedCourseStatus.OVERRIDE_NOT_NEEDED :
									RequestedCourseStatus.OVERRIDE_PENDING);
						else
							rc.setStatus(RequestedCourseStatus.SAVED);
						if (hasEnrollments) {
							if (enrolledNoAlternatives) rc.setCanChangeAlternatives(false);
							if (enrolledNoPriority) rc.setCanChangePriority(false);
						}
						if (setReadOnlyWhenReserved) {
							for (Reservation reservation: course.getCourseOffering().getInstructionalOffering().getReservations()) {
								if (reservation instanceof IndividualReservation || reservation instanceof StudentGroupReservation || reservation instanceof LearningCommunityReservation) {
									if (reservation.isMustBeUsed() && !reservation.isExpired() && reservation.isApplicable(student, course)) {
										rc.setReadOnly(true);
										rc.setCanDelete(false);
										if (reservedNoAlternatives) rc.setCanChangeAlternatives(false);
										if (reservedNoPriority) rc.setCanChangePriority(false);
										break;
									}
								}
							}
						}
						rc.setOverrideExternalId(course.getOverrideExternalId());
						rc.setOverrideTimeStamp(course.getOverrideTimeStamp());
						if (course.getPreferences() != null)
							for (StudentSectioningPref ssp: course.getPreferences()) {
								if (ssp instanceof StudentClassPref) {
									StudentClassPref scp = (StudentClassPref)ssp;
									rc.setSelectedClass(scp.getClazz().getUniqueId(), scp.getClazz().getClassPrefLabel(course.getCourseOffering()), scp.isRequired(), true);
								} else if (ssp instanceof StudentInstrMthPref) {
									StudentInstrMthPref imp = (StudentInstrMthPref)ssp;
									rc.setSelectedIntructionalMethod(imp.getInstructionalMethod().getUniqueId(), imp.getInstructionalMethod().getLabel(), imp.isRequired(), true);
								}
							}
						r.addRequestedCourse(rc);
					}
					if (r.hasRequestedCourse()) {
						if (cd.isAlternative())
							request.getAlternatives().add(r);
						else
							request.getCourses().add(r);
					}
					r.setWaitList(cd.effectiveWaitList());
					r.setNoSub(cd.effectiveNoSub());
					if (cd.getCriticalOverride() != null)
						r.setCritical(cd.getCriticalOverride());
					else
						r.setCritical(cd.getCritical());
					r.setTimeStamp(cd.getTimestamp());
					if (r.isWaitList())
						r.setWaitListedTimeStamp(cd.getWaitlistedTimeStamp());
					r.setWaitListSwapWithCourseOfferingId(cd.getWaitListSwapWithCourseOffering() == null ? null : cd.getWaitListSwapWithCourseOffering().getUniqueId());
					lastRequest = r;
					lastRequestPriority = cd.getPriority();
				}
			}
		}
		if (!student.getClassEnrollments().isEmpty()) {
			TreeSet<CourseOffering> courses = new TreeSet<CourseOffering>();
			for (Iterator<StudentClassEnrollment> i = student.getClassEnrollments().iterator(); i.hasNext(); ) {
				StudentClassEnrollment enrl = i.next();
				if (courseIds.contains(enrl.getCourseOffering().getUniqueId())) continue;
				courses.add(enrl.getCourseOffering());
			}
			for (CourseOffering c: courses) {
				CourseRequestInterface.Request r = new CourseRequestInterface.Request();
				RequestedCourse rc = new RequestedCourse();
				rc.setCourseId(c.getUniqueId());
				rc.setCourseName(c.getSubjectAreaAbbv() + " " + c.getCourseNbr() + (!CONSTANTS.showCourseTitle() ? "" : " - " + c.getTitle()));
				rc.setCourseTitle(c.getTitle());
				rc.setCanWaitList(c.getInstructionalOffering().effectiveWaitList());
				rc.setParentCourseId(c.getParentOffering() == null ? null : c.getParentOffering().getUniqueId());
				CourseCreditUnitConfig credit = c.getCredit(); 
				if (credit != null) rc.setCredit(credit.getMinCredit(), credit.getMaxCredit());
				r.addRequestedCourse(rc);
				request.getCourses().add(r);
				rc.setReadOnly(true); rc.setCanDelete(false); rc.setStatus(RequestedCourseStatus.ENROLLED);
			}
		}
		
		if (CustomCourseRequestsValidationHolder.hasProvider()) {
			OnlineSectioningServer server = getServerInstance(student.getSession().getUniqueId(), true);
			if (server != null) {
				try {
					return server.execute(server.createAction(CustomCourseRequestsValidationHolder.Check.class).withRequest(request), currentUser());
				} catch (SectioningException e) {
					sLog.warn("Failed to validate course requests: " + e.getMessage(), e);
				}
			}
		}
		return request;
	}
}
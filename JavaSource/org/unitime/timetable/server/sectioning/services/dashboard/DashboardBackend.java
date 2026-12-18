package org.unitime.timetable.server.sectioning.services.dashboard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.security.access.AccessDeniedException;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.server.DayCode;
import org.unitime.timetable.gwt.shared.CourseRequestInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.RequestedCourse;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.RequestedCourseStatus;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentStatusInfo;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentStatusInfos;
import org.unitime.timetable.model.Class_;
import org.unitime.timetable.model.CourseCreditUnitConfig;
import org.unitime.timetable.model.CourseDemand;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.CourseRequest;
import org.unitime.timetable.model.CourseType;
import org.unitime.timetable.model.Department;
import org.unitime.timetable.model.IndividualReservation;
import org.unitime.timetable.model.InstructionalOffering;
import org.unitime.timetable.model.LearningCommunityReservation;
import org.unitime.timetable.model.Reservation;
import org.unitime.timetable.model.Session;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentClassEnrollment;
import org.unitime.timetable.model.StudentClassPref;
import org.unitime.timetable.model.StudentGroupReservation;
import org.unitime.timetable.model.StudentInstrMthPref;
import org.unitime.timetable.model.StudentSectioningPref;
import org.unitime.timetable.model.StudentSectioningStatus;
import org.unitime.timetable.model.SubjectArea;
import org.unitime.timetable.model.StudentSectioningStatus.NotificationType;
import org.unitime.timetable.model.StudentSectioningStatus.Option;
import org.unitime.timetable.model.dao.Class_DAO;
import org.unitime.timetable.model.dao.CourseOfferingDAO;
import org.unitime.timetable.model.dao.CourseTypeDAO;
import org.unitime.timetable.model.dao.InstructionalOfferingDAO;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.custom.CustomCourseRequestsValidationHolder;
import org.unitime.timetable.onlinesectioning.custom.CustomSpecialRegistrationHolder;
import org.unitime.timetable.onlinesectioning.custom.CustomStudentEnrollmentHolder;
import org.unitime.timetable.security.UserContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;
import org.unitime.timetable.util.Constants;
import org.unitime.timetable.util.Formats;

public abstract class DashboardBackend extends SectioningBackend {
	
	protected Long getStatusPageSessionId() throws SectioningException, PageAccessException {
		UserContext user = getSessionContext().getUser();
		if (user == null)
			throw new PageAccessException(getSessionContext().isHttpSessionNew() ? MSG.exceptionHttpSessionExpired() : MSG.exceptionLoginRequired());
		if (user.getCurrentAcademicSessionId() == null) {
			Long sessionId = getLastSessionId();
			if (sessionId != null) return sessionId;
		} else {
			return user.getCurrentAcademicSessionId();
		}
		throw new SectioningException(MSG.exceptionNoAcademicSession());
	}
	
	protected StudentStatusInfos lookupStudentSectioningStates() throws SectioningException, PageAccessException {
		List<CourseType> courseTypes = CourseTypeDAO.getInstance().getSession().createQuery(
				"select distinct t from CourseOffering c inner join c.courseType t where c.instructionalOffering.session.uniqueId = :sessionId order by t.reference", CourseType.class
				).setParameter("sessionId", getStatusPageSessionId()).setCacheable(true).list();
		StudentStatusInfos ret = new StudentStatusInfos();
		if (!getSessionContext().hasPermission(getStatusPageSessionId(), Right.StudentSchedulingChangeStudentStatus))
			return ret;
		boolean advisor = getSessionContext().hasPermissionAnySession(getStatusPageSessionId(), Right.StudentSchedulingAdvisor);
		boolean admin = getSessionContext().hasPermissionAnySession(getStatusPageSessionId(), Right.StudentSchedulingAdmin);
		boolean email = true;
		boolean waitlist = CustomStudentEnrollmentHolder.isAllowWaitListing();
		boolean specreg = CustomSpecialRegistrationHolder.hasProvider();
		boolean reqval = CustomCourseRequestsValidationHolder.hasProvider();
		boolean canSetDefault = admin;
		Session session = SessionDAO.getInstance().get(getStatusPageSessionId());
		if (!admin && advisor) {
			// advisor can set default status if it has the advisor can set flag
			if (session.getDefaultSectioningStatus() != null && 
					session.getDefaultSectioningStatus().hasOption(StudentSectioningStatus.Option.advcanset))
				canSetDefault = true;
		}
		List<StudentSectioningStatus> statuses = StudentSectioningStatus.findAll(getStatusPageSessionId());
		if (advisor && !admin) {
			ret.setRestrictedStatusChange(ApplicationProperty.AdvisorCourseRequestsRestrictedStatusChange.isTrue());
			ret.setSameTypeCheck(ApplicationProperty.AdvisorCourseRequestsOnlySameTypeStatusChange.isTrue());
		}
		if (canSetDefault) {
			StudentStatusInfo info = null;
			if (session.getDefaultSectioningStatus() != null) {
				StudentSectioningStatus s = session.getDefaultSectioningStatus();
				info = toStudentStatusInfo(s, courseTypes, admin, advisor);
				info.setUniqueId(null);
				info.setReference("");
				info.setLabel(MSG.studentStatusSessionDefault(session.getDefaultSectioningStatus().getLabel()));
				info.setEmail(email && s.hasOption(StudentSectioningStatus.Option.email));
				info.setWaitList(waitlist && s.hasOption(StudentSectioningStatus.Option.waitlist));
				info.setSpecialRegistration(specreg && s.hasOption(StudentSectioningStatus.Option.specreg));
				info.setRequestValiadtion(reqval && s.hasOption(StudentSectioningStatus.Option.reqval));
				info.setReSchedule(waitlist && s.hasOption(StudentSectioningStatus.Option.reschedule));
				if (advisor && !admin && (ret.isRestrictedStatusChange() || ret.isSameTypeCheck())) {
					for (StudentSectioningStatus prev: statuses) {
						if (ret.isRestrictedStatusChange() && !prev.hasOption(StudentSectioningStatus.Option.advcanset))
							continue;
						if (ret.isSameTypeCheck()) {
							if (prev.hasOption(StudentSectioningStatus.Option.enabled) && !s.hasOption(StudentSectioningStatus.Option.enabled))
								continue;
							if (prev.hasOption(StudentSectioningStatus.Option.regenabled) && !s.hasOption(StudentSectioningStatus.Option.regenabled))
								continue;
						}
						info.addCanSetFromStatus(prev.getReference());
						if (canSetDefault && prev.equals(session.getDefaultSectioningStatus()))
							info.addCanSetFromStatus("");
					}
				}
			} else {
				info = new StudentStatusInfo();
				info.setReference("");
				info.setLabel(MSG.studentStatusSystemDefault());
				info.setAllEnabled();
				info.setEmail(email);
				info.setWaitList(waitlist);
				info.setSpecialRegistration(specreg);
				info.setRequestValiadtion(reqval);
				info.setReSchedule(waitlist);
			}
			ret.add(info);
		}
		Set<StudentSectioningStatus> skipStatuses = null;
		if (advisor) {
			skipStatuses  = new HashSet<StudentSectioningStatus>();
			for (StudentSectioningStatus s: statuses) {
				if (s.isPast()) continue;
				if (advisor && !admin && !s.hasOption(StudentSectioningStatus.Option.advcanset)) continue;
				// if priority selection status and available -> remove all the fallback statuses 
				if (s.hasOption(StudentSectioningStatus.Option.priority)) {
					StudentSectioningStatus fallbback = s.getFallBackStatus();
					while (fallbback != null && skipStatuses.add(fallbback))
						fallbback = fallbback.getFallBackStatus();
				}
			}
		}
		for (StudentSectioningStatus s: statuses) {
			if (s.isPast()) continue;
			if (advisor && !admin && !s.hasOption(StudentSectioningStatus.Option.advcanset)) continue;
			if (skipStatuses != null && skipStatuses.contains(s)) continue;
			StudentStatusInfo info = toStudentStatusInfo(s, courseTypes, admin, advisor);
			info.setEmail(email && s.hasOption(StudentSectioningStatus.Option.email));
			info.setWaitList(waitlist && s.hasOption(StudentSectioningStatus.Option.waitlist));
			info.setSpecialRegistration(specreg && s.hasOption(StudentSectioningStatus.Option.specreg));
			info.setRequestValiadtion(reqval && s.hasOption(StudentSectioningStatus.Option.reqval));
			if (advisor && !admin && (ret.isRestrictedStatusChange() || ret.isSameTypeCheck())) {
				for (StudentSectioningStatus prev: statuses) {
					if (ret.isRestrictedStatusChange() && !prev.hasOption(StudentSectioningStatus.Option.advcanset))
						continue;
					if (ret.isSameTypeCheck()) {
						if (prev.hasOption(StudentSectioningStatus.Option.enabled) && !s.hasOption(StudentSectioningStatus.Option.enabled))
							continue;
						if (prev.hasOption(StudentSectioningStatus.Option.regenabled) && !s.hasOption(StudentSectioningStatus.Option.regenabled))
							continue;
					}
					info.addCanSetFromStatus(prev.getReference());
					if (canSetDefault && prev.equals(session.getDefaultSectioningStatus()))
						info.addCanSetFromStatus("");
				}
			}
			ret.add(info);
		}
		return ret;
	}

	protected List<Long> canApprove(Long classOrOfferingId) throws SectioningException, PageAccessException {
		try {
			UserContext user = getSessionContext().getUser();
			if (user == null) throw new PageAccessException(
					getSessionContext().isHttpSessionNew() ? MSG.exceptionHttpSessionExpired() : MSG.exceptionLoginRequired());
			
			org.hibernate.Session hibSession = SessionDAO.getInstance().getSession();
			
			InstructionalOffering offering = (classOrOfferingId >= 0 ? InstructionalOfferingDAO.getInstance().get(classOrOfferingId, hibSession) : null);
			if (offering == null) {
				Class_ clazz = (classOrOfferingId < 0 ? Class_DAO.getInstance().get(-classOrOfferingId, hibSession) : null);
				if (clazz == null)
					throw new SectioningException(MSG.exceptionBadClassOrOffering());
				offering = clazz.getSchedulingSubpart().getInstrOfferingConfig().getInstructionalOffering();
			}
			
			OnlineSectioningServer server = getServerInstance(offering.getControllingCourseOffering().getSubjectArea().getSessionId(), false);
			
			if (server == null) return null; //?? !server.getAcademicSession().isSectioningEnabled()
			
			List<Long> coursesToApprove = new ArrayList<Long>();
			for (CourseOffering course: offering.getCourseOfferings()) {
				if (getSessionContext().hasPermissionAnyAuthority(course, Right.ConsentApproval))
					coursesToApprove.add(course.getUniqueId());
			}
			return coursesToApprove;
		} catch (AccessDeniedException e) {
			throw e;
		} catch (PageAccessException e) {
			throw e;
		} catch (SectioningException e) {
			throw e;
		} catch  (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new SectioningException(MSG.exceptionUnknown(e.getMessage()), e);
		}
	}
	
	protected HashSet<Long> getCoordinatingCourses(Long sessionId) throws SectioningException, PageAccessException {
		UserContext user = getSessionContext().getUser();
		if (user == null)
			throw new PageAccessException(getSessionContext().isHttpSessionNew() ? MSG.exceptionHttpSessionExpired() : MSG.exceptionLoginRequired());

		if (getSessionContext().hasPermission(Right.HasRole)) return null; // only applies to users without a role
		
		HashSet<Long> courseIds = new HashSet<Long>(CourseOfferingDAO.getInstance().getSession().createQuery(
				"select distinct c.uniqueId from CourseOffering c inner join c.instructionalOffering.offeringCoordinators oc where " +
				"c.subjectArea.session.uniqueId = :sessionId and c.subjectArea.department.allowStudentScheduling = true and oc.instructor.externalUniqueId = :extId", Long.class)
				.setParameter("sessionId", sessionId).setParameter("extId", user.getExternalUserId()).setCacheable(true).list());
		
		return courseIds;
	}
	
	protected Set<String> getSubjectAreas() throws SectioningException, PageAccessException {
		UserContext user = getSessionContext().getUser();
		if (user == null)
			throw new PageAccessException(getSessionContext().isHttpSessionNew() ? MSG.exceptionHttpSessionExpired() : MSG.exceptionLoginRequired());

		if (!getSessionContext().hasPermission(Right.HasRole) || getSessionContext().hasPermission(Right.DepartmentIndependent)) return null; // only applies to users with a role that is department dependent
		
		// scheduling advisors and admins can see all courses of a student regardless of whether they have the Department Independent permission or not
		if (getSessionContext().hasPermission(Right.StudentSchedulingAdmin) || getSessionContext().hasPermission(Right.StudentSchedulingAdvisor)) return null; 
		
		HashSet<String> subjects = new HashSet<String>();
		for (SubjectArea subject: SubjectArea.getUserSubjectAreas(user)) {
			subjects.add(subject.getSubjectAreaAbbreviation());
		}
		return subjects;
	}
	
	protected HashSet<Long> getApprovableCourses(Long sessionId) throws SectioningException, PageAccessException {
		UserContext user = getSessionContext().getUser();
		if (user == null)
			throw new PageAccessException(getSessionContext().isHttpSessionNew() ? MSG.exceptionHttpSessionExpired() : MSG.exceptionLoginRequired());

		HashSet<Long> courseIds = new HashSet<Long>(CourseOfferingDAO.getInstance().getSession().createQuery(
				"select distinct c.uniqueId from CourseOffering c inner join c.instructionalOffering.offeringCoordinators oc where " +
				"c.subjectArea.session.uniqueId = :sessionId and c.subjectArea.department.allowStudentScheduling = true and c.consentType.reference = :reference and " +
				"oc.instructor.externalUniqueId = :extId", Long.class
				).setParameter("sessionId", sessionId).setParameter("reference", "IN").setParameter("extId", user.getExternalUserId()).setCacheable(true).list());
		
		if (!user.getCurrentAuthority().hasRight(Right.HasRole)) return courseIds;
		
		if (user.getCurrentAuthority().hasRight(Right.SessionIndependent))
			return new HashSet<Long>(CourseOfferingDAO.getInstance().getSession().createQuery(
					"select c.uniqueId from CourseOffering c where c.subjectArea.session.uniqueId = :sessionId and c.subjectArea.department.allowStudentScheduling = true and c.consentType is not null", Long.class
					).setParameter("sessionId", sessionId).setCacheable(true).list());
		
		for (Department d: Department.getUserDepartments(user)) {
			courseIds.addAll(CourseOfferingDAO.getInstance().getSession().createQuery(
					"select distinct c.uniqueId from CourseOffering c where " +
					"c.subjectArea.department.uniqueId = :departmentId and c.subjectArea.department.allowStudentScheduling = true and c.consentType is not null", Long.class
					).setParameter("departmentId", d.getUniqueId()).setCacheable(true).list());
		}
		
		return courseIds;
	}
	
	protected HashSet<Long> getMyStudents(Long sessionId) throws SectioningException, PageAccessException {
		UserContext user = getSessionContext().getUser();
		if (user == null || user.getCurrentAuthority() == null)
			throw new PageAccessException(getSessionContext().isHttpSessionNew() ? MSG.exceptionHttpSessionExpired() : MSG.exceptionLoginRequired());

		return new HashSet<Long>(CourseOfferingDAO.getInstance().getSession().createQuery(
				"select s.uniqueId from Advisor a inner join a.students s where " +
				"a.externalUniqueId = :user and a.role.reference = :role and a.session.uniqueId = :sessionId", Long.class
				).setParameter("sessionId", sessionId).setParameter("user", user.getExternalUserId()).setParameter("role", user.getCurrentAuthority().getRole()).setCacheable(true).list());
	}
	
	
	protected StudentStatusInfo toStudentStatusInfo(StudentSectioningStatus status, List<CourseType> types, boolean admin, boolean advisor) {
		StudentStatusInfo info = new StudentStatusInfo();
		info.setUniqueId(status.getUniqueId());
		info.setReference(status.getReference());
		info.setLabel(status.getLabel());
		info.setCanAccessAssistantPage(status.hasOption(StudentSectioningStatus.Option.enabled));
		info.setCanAccessRequestsPage(status.hasOption(StudentSectioningStatus.Option.regenabled));
		info.setCanStudentEnroll(status.hasOption(StudentSectioningStatus.Option.enrollment));
		info.setCanStudentRegister(status.hasOption(StudentSectioningStatus.Option.registration));
		info.setCanAdvisorEnroll(status.hasOption(StudentSectioningStatus.Option.advisor));
		info.setCanAdvisorRegister(status.hasOption(StudentSectioningStatus.Option.regadvisor));
		info.setCanAdminEnroll(status.hasOption(StudentSectioningStatus.Option.admin));
		info.setCanAdminRegister(status.hasOption(StudentSectioningStatus.Option.regadmin));
		info.setWaitList(status.hasOption(StudentSectioningStatus.Option.waitlist));
		info.setNoSubs(status.hasOption(StudentSectioningStatus.Option.nosubs));
		info.setCanRequire(status.hasOption(StudentSectioningStatus.Option.canreq));
		info.setEmail(status.hasOption(StudentSectioningStatus.Option.email));
		info.setNoSchedule(status.hasOption(StudentSectioningStatus.Option.noschedule));
		info.setReSchedule(status.hasOption(StudentSectioningStatus.Option.reschedule));
		info.setCanAdvisorSet(status.hasOption(StudentSectioningStatus.Option.advcanset));
		info.setMessage(status.getMessage());
		if (status.getFallBackStatus() != null)
			info.setFallback(status.getFallBackStatus().getLabel());
		if (!status.hasOption(Option.notype)) { // all but
			Set<String> prohibited = new TreeSet<String>();
			for (CourseType type: types)
				if (status.getTypes() == null || !status.getTypes().contains(type))
					prohibited.add(type.getReference());
			if (!prohibited.isEmpty()) {
				String refs = "";
				for (String ref: prohibited)
					refs += (refs.isEmpty() ? "" : ", ") + ref; 
				info.setCourseTypes(MSG.courseTypesAllBut(refs));
			}
		} else {
			Set<String> allowed = new TreeSet<String>();
			for (CourseType type: status.getTypes())
				allowed.add(type.getReference());
			if (allowed.isEmpty()) {
				info.setCourseTypes(MSG.courseTypesNoneAllowed());
			} else {
				String refs = "";
				for (String ref: allowed)
					refs += (refs.isEmpty() ? "" : ", ") + ref;
				info.setCourseTypes(MSG.courseTypesAllowed(refs));
			}
		}
		if (status.getEffectiveStartDate() != null || status.getEffectiveStartPeriod() != null) {
			if (status.getEffectiveStartDate() == null)
				info.setEffectiveStart(Constants.slot2str(status.getEffectiveStartPeriod()));
			else if (status.getEffectiveStartPeriod() == null)
				info.setEffectiveStart(Formats.getDateFormat(Formats.Pattern.DATE_EVENT).format(status.getEffectiveStartDate()));
			else
				info.setEffectiveStart(Formats.getDateFormat(Formats.Pattern.DATE_EVENT).format(status.getEffectiveStartDate()) + " " + Constants.slot2str(status.getEffectiveStartPeriod()));
		}
		if (status.getEffectiveStopDate() != null || status.getEffectiveStopPeriod() != null) {
			if (status.getEffectiveStopDate() == null)
				info.setEffectiveStop(Constants.slot2str(status.getEffectiveStopPeriod()));
			else if (status.getEffectiveStopPeriod() == null)
				info.setEffectiveStop(Formats.getDateFormat(Formats.Pattern.DATE_EVENT).format(status.getEffectiveStopDate()));
			else
				info.setEffectiveStop(Formats.getDateFormat(Formats.Pattern.DATE_EVENT).format(status.getEffectiveStopDate()) + " " + Constants.slot2str(status.getEffectiveStopPeriod()));
		}
		String notifications = "";
		for (NotificationType notification: NotificationType.values()) {
			if (status.hasNotification(notification))
				notifications += (notifications.isEmpty() ? "" : ", ") + notification.label();
		}
		info.setNotifications(notifications);
		if (getSessionContext().hasPermission(Right.SchedulingAssistant)) {
			info.setCanUseAssistant(
					StudentSectioningStatus.hasEffectiveOption(status, null, StudentSectioningStatus.Option.enabled)
					|| (admin && StudentSectioningStatus.hasEffectiveOption(status, null, StudentSectioningStatus.Option.admin))
					|| (advisor && StudentSectioningStatus.hasEffectiveOption(status, null, StudentSectioningStatus.Option.advisor)));
		}
		if (getSessionContext().hasPermission(Right.CourseRequests)) {
			info.setCanRegister(
					StudentSectioningStatus.hasEffectiveOption(status, null, StudentSectioningStatus.Option.regenabled)
					|| (admin && StudentSectioningStatus.hasEffectiveOption(status, null, StudentSectioningStatus.Option.regadmin))
					|| (advisor && StudentSectioningStatus.hasEffectiveOption(status, null, StudentSectioningStatus.Option.regadvisor)));
		}
		return info;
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

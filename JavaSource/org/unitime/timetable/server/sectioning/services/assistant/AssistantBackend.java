package org.unitime.timetable.server.sectioning.services.assistant;

import org.springframework.security.access.AccessDeniedException;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.defaults.SessionAttribute;
import org.unitime.timetable.gwt.shared.CourseRequestInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.WaitListMode;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck.EligibilityFlag;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentSectioningStatus;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.basic.CheckEligibility;
import org.unitime.timetable.onlinesectioning.basic.CourseRequestEligibility;
import org.unitime.timetable.onlinesectioning.basic.GetRequest;
import org.unitime.timetable.onlinesectioning.custom.CustomDegreePlansHolder;
import org.unitime.timetable.security.UserContext;
import org.unitime.timetable.security.context.AnonymousUserContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;
import org.unitime.timetable.solver.studentsct.StudentSolverProxy;

public abstract class AssistantBackend extends SectioningBackend {
	protected EligibilityCheck getLastEligibilityCheck(StudentSectioningContext cx) throws SectioningException, PageAccessException {
		EligibilityCheck last = (EligibilityCheck)getSessionContext().getAttribute(SessionAttribute.OnlineSchedulingEligibility);
		if (last == null) return checkEligibility(cx);
		if (cx.getSessionId() != null && !cx.getSessionId().equals(last.getSessionId())) return checkEligibility(cx);
		if (cx.getStudentId() != null && !cx.getStudentId().equals(last.getStudentId())) return checkEligibility(cx);;
		return last;
	}
	
	protected Long canEnroll(StudentSectioningContext cx) throws SectioningException, PageAccessException {
		try {
			checkContext(cx);
			if (!cx.isOnline()) {
				OnlineSectioningServer server = getStudentSolver();
				if (server == null) 
					throw new SectioningException(MSG.exceptionNoSolver());
				
				CourseRequestInterface request = server.execute(server.createAction(GetRequest.class).forStudent(cx.getStudentId()).withWaitListMode(WaitListMode.NoSubs), currentUser(cx));
				if (request == null)
					throw new SectioningException(MSG.exceptionBadStudentId());

				return server.getAcademicSession().getUniqueId();
			}
			
			boolean recheckCustomEligibility = ApplicationProperty.OnlineSchedulingCustomEligibilityRecheck.isTrue();
			if (!recheckCustomEligibility) {
				EligibilityCheck last = getLastEligibilityCheck(cx);
				if (last != null && (last.hasFlag(EligibilityFlag.RECHECK_BEFORE_ENROLLMENT) || !last.hasFlag(EligibilityFlag.CAN_ENROLL)))
					recheckCustomEligibility = true;
			}
			
			EligibilityCheck check = checkEligibility(cx, recheckCustomEligibility);
			if (check == null || !check.hasFlag(EligibilityFlag.CAN_ENROLL) || check.hasFlag(EligibilityFlag.RECHECK_BEFORE_ENROLLMENT)) {
				if (check.hasFlag(EligibilityFlag.PIN_REQUIRED))
					throw new SectioningException(check.getMessage() == null ? MSG.exceptionAuthenticationPinNotProvided() : check.getMessage()).withEligibilityCheck(check);
				else
					throw new PageAccessException(check.getMessage() == null ? MSG.exceptionInsufficientPrivileges() : check.getMessage());
			}
			
			if (cx.getStudentId() == null || cx.getStudentId().equals(getStudentId(check.getSessionId())))
				return check.getSessionId();
			
			if (getSessionContext().hasPermissionAnySession(check.getSessionId(), Right.StudentSchedulingAdvisor))
				return check.getSessionId();
			
			OnlineSectioningServer server = getServerInstance(check.getSessionId(), false);
			if (server == null)
				throw new SectioningException(MSG.exceptionNoServerForSession());
			
			if (getStudentId(check.getSessionId()) == null)
				throw new PageAccessException(MSG.exceptionEnrollNotStudent(server.getAcademicSession().toString()));
			
			throw new PageAccessException(MSG.exceptionInsufficientPrivileges());
		} catch (AccessDeniedException e) {
			throw e;
		} catch (PageAccessException e) {
			throw e;
		} catch (SectioningException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new SectioningException(MSG.exceptionUnknown(e.getMessage()), e);
		}
	}
	
	protected EligibilityCheck checkEligibility(StudentSectioningContext cx) throws SectioningException, PageAccessException {
		return checkEligibility(cx, true);
	}
	
	protected EligibilityCheck checkEligibility(StudentSectioningContext cx, boolean includeCustomCheck) throws SectioningException, PageAccessException {
		try {
			checkContext(cx);
			if (includeCustomCheck) getSessionContext().removeAttribute(SessionAttribute.OnlineSchedulingEligibility);
			
			if (!cx.isOnline()) {
				StudentSolverProxy server = getStudentSolver();
				if (server == null) 
					return new EligibilityCheck(MSG.exceptionNoSolver());
				
				EligibilityCheck check = new EligibilityCheck();
				check.setSessionId(server.getAcademicSession().getUniqueId());
				check.setStudentId(cx.getStudentId());
				check.setFlag(EligibilityFlag.CAN_USE_ASSISTANT, true);
				check.setFlag(EligibilityFlag.CAN_ENROLL, !server.isPublished());
				check.setFlag(EligibilityFlag.CAN_WAITLIST, false);
				check.setFlag(EligibilityFlag.CAN_NO_SUBS, true);
				check.setFlag(EligibilityFlag.CAN_RESET, ApplicationProperty.SolverDashboardAllowScheduleReset.isTrue());
				check.setFlag(EligibilityFlag.CONFIRM_DROP, ApplicationProperty.OnlineSchedulingConfirmCourseDrop.isTrue());
				check.setFlag(EligibilityFlag.QUICK_ADD_DROP, ApplicationProperty.OnlineSchedulingQuickAddDrop.isTrue());
				check.setFlag(EligibilityFlag.ALTERNATIVES_DROP, ApplicationProperty.OnlineSchedulingAlternativesDrop.isTrue());
				check.setFlag(EligibilityFlag.GWT_CONFIRMATIONS, ApplicationProperty.OnlineSchedulingGWTConfirmations.isTrue());
				check.setFlag(EligibilityFlag.DEGREE_PLANS, ApplicationProperty.DegreePlanForStudents.isTrue() && CustomDegreePlansHolder.hasProvider());
				check.setFlag(EligibilityFlag.NO_REQUEST_ARROWS, ApplicationProperty.OnlineSchedulingNoRequestArrows.isTrue());
				check.setFlag(EligibilityFlag.CONFIRM_LONG_TRAVEL, ApplicationProperty.OnlineSchedulingConfirmLongTravel.isTrue());
				check.setFlag(EligibilityFlag.CAN_REQUIRE, true);
				check.setFlag(EligibilityFlag.SHOW_SCHEDULING_PREFS, false);
				return check;
			}
			
			if (cx.getSessionId() == null) return new EligibilityCheck(MSG.exceptionNoAcademicSession());
			
			UserContext user = getSessionContext().getUser();
			if (user == null)
				return new EligibilityCheck(getSessionContext().isHttpSessionNew() ? MSG.exceptionHttpSessionExpired() : MSG.exceptionLoginRequired());

			EligibilityCheck check = new EligibilityCheck();
			check.setFlag(EligibilityFlag.IS_ADMIN, getSessionContext().hasPermissionAnySession(cx.getSessionId(), Right.StudentSchedulingAdmin));
			check.setFlag(EligibilityFlag.IS_ADVISOR, getSessionContext().hasPermissionAnySession(cx.getSessionId(), Right.StudentSchedulingAdvisor));
			check.setFlag(EligibilityFlag.IS_GUEST, user instanceof AnonymousUserContext);
			check.setFlag(EligibilityFlag.CAN_RESET, ApplicationProperty.OnlineSchedulingAllowScheduleReset.isTrue());
			if (!check.hasFlag(EligibilityFlag.CAN_RESET) && (check.hasFlag(EligibilityFlag.IS_ADMIN) || check.hasFlag(EligibilityFlag.IS_ADVISOR)))
				check.setFlag(EligibilityFlag.CAN_RESET, ApplicationProperty.OnlineSchedulingAllowScheduleResetIfAdmin.isTrue());
			check.setFlag(EligibilityFlag.CONFIRM_DROP, ApplicationProperty.OnlineSchedulingConfirmCourseDrop.isTrue());
			check.setFlag(EligibilityFlag.QUICK_ADD_DROP, ApplicationProperty.OnlineSchedulingQuickAddDrop.isTrue());
			check.setFlag(EligibilityFlag.ALTERNATIVES_DROP, ApplicationProperty.OnlineSchedulingAlternativesDrop.isTrue());
			check.setFlag(EligibilityFlag.GWT_CONFIRMATIONS, ApplicationProperty.OnlineSchedulingGWTConfirmations.isTrue());
			check.setFlag(EligibilityFlag.DEGREE_PLANS, ApplicationProperty.DegreePlanForStudents.isTrue() && CustomDegreePlansHolder.hasProvider());
			check.setFlag(EligibilityFlag.NO_REQUEST_ARROWS, ApplicationProperty.OnlineSchedulingNoRequestArrows.isTrue());
			check.setFlag(EligibilityFlag.SHOW_SCHEDULING_PREFS, ApplicationProperty.OnlineSchedulingStudentPreferencesEnabled.isTrue() && cx.getStudentId() != null);
			check.setFlag(EligibilityFlag.CONFIRM_LONG_TRAVEL, ApplicationProperty.OnlineSchedulingConfirmLongTravel.isTrue());
			check.setSessionId(cx.getSessionId());
			check.setStudentId(cx.getStudentId());
			
			if (!cx.isSectioning()) {
				OnlineSectioningServer server = getServerInstance(cx.getSessionId(), true);
				if (server == null) {
					Student student = (cx.getStudentId() == null ? null : StudentDAO.getInstance().get(cx.getStudentId()));
					if (student == null) {
						if (!check.hasFlag(EligibilityFlag.IS_ADMIN) && !check.hasFlag(EligibilityFlag.IS_ADVISOR))
							check.setMessage(MSG.exceptionEnrollNotStudent(SessionDAO.getInstance().get(cx.getSessionId()).getLabel()));
						return check;
					}
					StudentSectioningStatus status = student.getEffectiveStatus();
					if (status == null) {
						check.setFlag(EligibilityFlag.CAN_USE_ASSISTANT, true);
						check.setFlag(EligibilityFlag.CAN_WAITLIST, true);
					} else {
						check.setFlag(EligibilityFlag.CAN_USE_ASSISTANT,
								status.hasOption(StudentSectioningStatus.Option.regenabled) || 
								(check.hasFlag(EligibilityFlag.IS_ADMIN) && status.hasOption(StudentSectioningStatus.Option.regadmin)) ||
								(check.hasFlag(EligibilityFlag.IS_ADVISOR) && status.hasOption(StudentSectioningStatus.Option.regadvisor)));
						check.setFlag(EligibilityFlag.CAN_WAITLIST, status.hasOption(StudentSectioningStatus.Option.waitlist));
						check.setFlag(EligibilityFlag.CAN_NO_SUBS, status.hasOption(StudentSectioningStatus.Option.nosubs));
						check.setMessage(status.getMessage());
					}
					check.setFlag(EligibilityFlag.CAN_REGISTER, getSessionContext().hasPermissionAnyAuthority(student, Right.StudentSchedulingCanRegister));
					check.setFlag(EligibilityFlag.CAN_REQUIRE, getSessionContext().hasPermissionAnyAuthority(student, Right.StudentSchedulingCanRequirePreferences));
					check.setAdvisorWaitListedCourseIds(student.getAdvisorWaitListedCourseIds(null));
				} else {
					check = server.execute(server.createAction(CourseRequestEligibility.class).forStudent(cx.getStudentId()).withCheck(check).includeCustomCheck(includeCustomCheck)
							.withPermission(
									getSessionContext().hasPermissionAnyAuthority(cx.getStudentId(), "Student", Right.StudentSchedulingCanRegister),
									getSessionContext().hasPermissionAnyAuthority(cx.getStudentId(), "Student", Right.StudentSchedulingCanRequirePreferences)), currentUser(cx));
				}
				if (includeCustomCheck) getSessionContext().setAttribute(SessionAttribute.OnlineSchedulingEligibility, check);
				return check;
			}
			
			OnlineSectioningServer server = getServerInstance(cx.getSessionId(), false);
			if (server == null)
				return new EligibilityCheck(MSG.exceptionNoServerForSession());
			
			EligibilityCheck ret = server.execute(server.createAction(CheckEligibility.class).forStudent(cx.getStudentId()).withCheck(check).includeCustomCheck(includeCustomCheck)
					.withPermission(getSessionContext().hasPermissionAnyAuthority(cx.getStudentId(), "Student", Right.StudentSchedulingCanEnroll),
							getSessionContext().hasPermissionAnyAuthority(cx.getStudentId(), "Student", Right.StudentSchedulingCanRequirePreferences)), currentUser(cx));
			if (includeCustomCheck) getSessionContext().setAttribute(SessionAttribute.OnlineSchedulingEligibility, ret);
			
			return ret;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			return new EligibilityCheck(MSG.exceptionUnknown(e.getMessage() != null && !e.getMessage().isEmpty() ? e.getMessage() : e.getCause() != null ? e.getCause().getClass().getSimpleName() : e.getClass().getSimpleName()));
		}
	}	
}

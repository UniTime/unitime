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
package org.unitime.timetable.server.sectioning.services;

import java.util.Date;
import java.util.HashSet;
import java.util.Set;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.unitime.localization.impl.Localization;
import org.unitime.localization.messages.SecurityMessages;
import org.unitime.timetable.ApplicationProperties;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.defaults.SessionAttribute;
import org.unitime.timetable.gwt.resources.StudentSectioningConstants;
import org.unitime.timetable.gwt.resources.StudentSectioningMessages;
import org.unitime.timetable.gwt.server.UniTimePrincipal;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.model.AdvisorCourseRequest;
import org.unitime.timetable.model.CourseDemand;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.CourseRequest;
import org.unitime.timetable.model.CourseType;
import org.unitime.timetable.model.DatePattern;
import org.unitime.timetable.model.Roles;
import org.unitime.timetable.model.Session;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentSectioningStatus;
import org.unitime.timetable.model.StudentSectioningStatus.Option;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.AcademicSessionInfo;
import org.unitime.timetable.onlinesectioning.OnlineSectioningLog;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.custom.CourseDetailsProvider;
import org.unitime.timetable.onlinesectioning.custom.CourseMatcherProvider;
import org.unitime.timetable.onlinesectioning.custom.Customization;
import org.unitime.timetable.onlinesectioning.custom.ExternalTermProvider;
import org.unitime.timetable.onlinesectioning.model.XCourse;
import org.unitime.timetable.onlinesectioning.server.DatabaseServer;
import org.unitime.timetable.security.Qualifiable;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.UserAuthority;
import org.unitime.timetable.security.UserContext;
import org.unitime.timetable.security.UserContext.Chameleon;
import org.unitime.timetable.security.authority.OtherAuthority;
import org.unitime.timetable.security.qualifiers.SimpleQualifier;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.solver.service.ProxyHolder;
import org.unitime.timetable.solver.service.SolverServerService;
import org.unitime.timetable.solver.service.SolverService;
import org.unitime.timetable.solver.studentsct.StudentSolverProxy;
import org.unitime.timetable.util.Formats;

public abstract class SectioningBackend {
	protected static Log sLog = LogFactory.getLog(SectioningBackend.class);
	protected static StudentSectioningMessages MSG = Localization.create(StudentSectioningMessages.class);
	protected static StudentSectioningConstants CONSTANTS = Localization.create(StudentSectioningConstants.class);
	protected static SecurityMessages SEC_MSG = Localization.create(SecurityMessages.class);
	
	protected CourseDetailsProvider getCourseDetailsProvider() {
		return Customization.CourseDetailsProvider.getProvider();
	}

	protected CourseMatcherProvider getCourseMatcherProvider() {
		return Customization.CourseMatcherProvider.getProvider();
	}
	
	protected ExternalTermProvider getExternalTermProvider() {
		return Customization.ExternalTermProvider.getProvider();
	}
	
	protected @Autowired AuthenticationManager authenticationManager;
	protected AuthenticationManager getAuthenticationManager() { return authenticationManager; }
	protected @Autowired SessionContext sessionContext;
	protected SessionContext getSessionContext() { return sessionContext; }
	protected @Autowired SolverService<StudentSolverProxy> studentSectioningSolverService;
	protected StudentSolverProxy getStudentSolver() { return studentSectioningSolverService.getSolver(); }
	protected @Autowired SolverServerService solverServerService;
	protected OnlineSectioningServer getServerInstance(Long academicSessionId, boolean canReturnDummy) {
		if (academicSessionId == null) return null;
		ApplicationProperties.setSessionId(academicSessionId);
		OnlineSectioningServer server =  solverServerService.getOnlineStudentSchedulingContainer().getSolver(academicSessionId.toString());
		if (server != null || !canReturnDummy) return server;
		
		SessionAttribute attribute = SessionAttribute.OnlineSchedulingDummyServer;
		ProxyHolder<Long, OnlineSectioningServer> h = (ProxyHolder<Long, OnlineSectioningServer>)sessionContext.getAttribute(attribute);
		if (h != null && h.isValid(academicSessionId))
			return h.getProxy();
		
		Session session = SessionDAO.getInstance().get(academicSessionId);
		if (session == null)
			throw new SectioningException(MSG.exceptionBadSession()); 
		server = new DatabaseServer(new AcademicSessionInfo(session), false);
		sessionContext.setAttribute(attribute, new ProxyHolder<Long, OnlineSectioningServer>(academicSessionId, server));
		
		return server;
	}

	protected void checkContext(StudentSectioningContext cx) {
		if (cx.getSessionId() == null && cx.getStudentId() != null) {
			// guess session from student
			Student student = StudentDAO.getInstance().get(cx.getStudentId());
			if (student != null) {
				cx.setSessionId(student.getSession().getUniqueId());
				sLog.info("ContextCheck: session " + student.getSession().getLabel() + " guessed from student id " + student.getExternalUniqueId());
			}
		}
		if (cx.getSessionId() == null) {
			// use last used session otherwise
			cx.setSessionId(getLastSessionId());
			sLog.info("ContextCheck: no session id, using last/current session instead (" + cx.getSessionId() + ")");
		} else {
			setLastSessionId(cx.getSessionId());
		}
		if (cx.getStudentId() == null && cx.getSessionId() != null) {
			cx.setStudentId(getStudentId(cx.getSessionId()));
			sLog.debug("ContextCheck: student id " + cx.getStudentId() + " guessed from session id " + cx.getSessionId());
		}
		if (cx.getStudentId() == null)
			sLog.debug("ContextCheck: no student id (assuming guess access)");
		if (cx.hasSectioning()) {
			if (cx.isSectioning()) {
				if (cx.hasOnline()) {
					if (cx.isOnline())
						getSessionContext().checkPermissionAnyAuthority(cx.getSessionId(), Right.SchedulingAssistant);
					else
						getSessionContext().checkPermissionAnyAuthority(cx.getSessionId(), Right.StudentSectioningSolverDashboard);
				}
			} else if (!cx.isSectioning())
				getSessionContext().checkPermissionAnyAuthority(cx.getSessionId(), Right.CourseRequests);
		}
		if (cx.getStudentId() != null && !cx.getStudentId().equals(getStudentId(cx.getSessionId()))) {
			boolean check = getSessionContext().hasPermissionAnySession(cx.getSessionId(), Right.StudentSchedulingAdvisor);
			if (check)
				sLog.debug("ContextCheck: different student id, permission check: " + check);
			else {
				sLog.info("ContextCheck: different student id, permission check: " + check);
				cx.setStudentId(getStudentId(cx.getSessionId()));
			}
		}
	}
	
	protected Long getLastSessionId() {
		Long lastSessionId = (Long)getSessionContext().getAttribute(SessionAttribute.OnlineSchedulingLastSession);
		if (lastSessionId == null) {
			UserContext user = getSessionContext().getUser();
			if (user != null) {
				Long sessionId = user.getCurrentAcademicSessionId();
				if (sessionId != null)
					lastSessionId = sessionId;
			}
		}
		return lastSessionId;
	}

	protected void setLastSessionId(Long sessionId) {
		getSessionContext().setAttribute(SessionAttribute.OnlineSchedulingLastSession, sessionId);
	}
	
	protected Long getStudentId(Long sessionId) {
		if (sessionId == null) return null;
		UniTimePrincipal principal = (UniTimePrincipal)getSessionContext().getAttribute(SessionAttribute.OnlineSchedulingUser);
		if (principal != null)
			return principal.getStudentId(sessionId);
		UserContext user = getSessionContext().getUser();
		if (user == null) return null;
		for (UserAuthority a: user.getAuthorities(Roles.ROLE_STUDENT, new SimpleQualifier("Session", sessionId)))
			return a.getUniqueId();
		return null;
	}
	
	protected boolean matchPrimaryCampus(Session session, String primaryCampus) {
		if (primaryCampus == null) return false;
		String preferredCampus = ApplicationProperty.StudentSchedulingPreferredCampus.value(session);
		if (preferredCampus != null && !preferredCampus.isEmpty())
			return primaryCampus.matches(preferredCampus);
		return primaryCampus.equals(session.getAcademicInitiative());
	}	

	protected CourseMatcher getCourseMatcher(StudentSectioningContext cx, OnlineSectioningServer server) {
		boolean noCourseType = true, allCourseTypes = false;
		Set<String> allowedCourseTypes = new HashSet<String>();
		Set<Long> courseIds = null;
		if (getSessionContext().hasPermissionOtherAuthority(cx.getSessionId(), Right.StudentSchedulingCanLookupAllCourses, getStudentAuthority(cx.getSessionId()))) {
			allCourseTypes = true;
			if (cx.getStudentId() != null) {
				if (server != null && !(server instanceof DatabaseServer)) {
					courseIds = server.getRequestedCourseIds(cx.getStudentId());
				} else {
					Student student = StudentDAO.getInstance().get(cx.getStudentId());
					if (student != null) {
						courseIds = new HashSet<Long>();
						for (CourseDemand cd: student.getCourseDemands()) {
							for (CourseRequest cr: cd.getCourseRequests()) {
								courseIds.add(cr.getCourseOffering().getUniqueId());
							}
						}
						for (AdvisorCourseRequest acr: student.getAdvisorCourseRequests()) {
							if (acr.getCourseOffering() != null) courseIds.add(acr.getCourseOffering().getUniqueId());
						}
					}
				}
			}
		} else {
			org.hibernate.Session hibSession = SessionDAO.getInstance().createNewSession();
			try {
				Student student = (cx.getStudentId() == null ? null : StudentDAO.getInstance().get(cx.getStudentId(), hibSession));
				StudentSectioningStatus status = (student == null ? null : student.getEffectiveStatus());
				if (status != null) {
					for (CourseType type: status.getTypes())
						allowedCourseTypes.add(type.getReference());
					noCourseType = !status.hasOption(Option.notype);
				}
				if (student != null) {
					if (server != null && !(server instanceof DatabaseServer)) {
						courseIds = server.getRequestedCourseIds(cx.getStudentId());
					} else {
						courseIds = new HashSet<Long>();
						for (CourseDemand cd: student.getCourseDemands()) {
							for (CourseRequest cr: cd.getCourseRequests()) {
								courseIds.add(cr.getCourseOffering().getUniqueId());
							}
						}
						for (AdvisorCourseRequest acr: student.getAdvisorCourseRequests()) {
							if (acr.getCourseOffering() != null) courseIds.add(acr.getCourseOffering().getUniqueId());
						}
					}
				}
			} finally {
				hibSession.close();
			}
		}
		CourseMatcher matcher = new CourseMatcher(allCourseTypes, noCourseType, allowedCourseTypes, courseIds);
		
		if (cx.getStudentId() != null) {
			CourseMatcherProvider provider = getCourseMatcherProvider();
			if (provider != null) matcher.setParentCourseMatcher(provider.getCourseMatcher(server, getSessionContext(), cx.getStudentId()));
		}
		
		return matcher;
	}
	
	protected OtherAuthority getStudentAuthority(Long sessionId) {
		return new StudentAuthority(getSessionContext(), new SimpleQualifier("Session", sessionId));
	}
	
	protected OtherAuthority getStudentAuthority(Qualifiable session) {
		return new StudentAuthority(getSessionContext(), session);
	}
	
	protected OnlineSectioningLog.Entity currentUser() {
		return currentUser(null);
	}
	
	protected OnlineSectioningLog.Entity currentUser(StudentSectioningContext cx) {
		UserContext user = getSessionContext().getUser();
		UniTimePrincipal principal = (UniTimePrincipal)getSessionContext().getAttribute(SessionAttribute.OnlineSchedulingUser);
		if (user != null) {
			OnlineSectioningLog.Entity.Builder entity = OnlineSectioningLog.Entity.newBuilder()
					.setExternalId(user.getTrueExternalUserId())
					.setName(user.getTrueName() == null ? user.getUsername() : user.getTrueName())
					.setType(user instanceof Chameleon || principal != null ?
							OnlineSectioningLog.Entity.EntityType.MANAGER : OnlineSectioningLog.Entity.EntityType.STUDENT);
			if (cx != null && cx.hasPin())
				entity.addParameterBuilder().setKey("pin").setValue(cx.getPin());
			if (principal != null && principal.getStudentExternalId() != null) entity.addParameterBuilder().setKey("student").setValue(principal.getStudentExternalId());
			if (cx != null && cx.getAcademicSessionId() != null) {
				entity.addParameterBuilder().setKey("admin").setValue(
						getSessionContext().hasPermissionAnySession(cx.getAcademicSessionId(), Right.StudentSchedulingAdmin) ? "true" : "false");
				entity.addParameterBuilder().setKey("advisor").setValue(
						getSessionContext().hasPermissionAnySession(cx.getAcademicSessionId(), Right.StudentSchedulingAdvisor) ? "true" : "false");
			} else {
				entity.addParameterBuilder().setKey("admin").setValue(
						getSessionContext().hasPermission(Right.StudentSchedulingAdmin) ? "true" : "false");
				entity.addParameterBuilder().setKey("advisor").setValue(
						getSessionContext().hasPermission(Right.StudentSchedulingAdvisor) ? "true" : "false");
			}
			return entity.build();
		} else if (principal != null) {
			OnlineSectioningLog.Entity.Builder entity = OnlineSectioningLog.Entity.newBuilder()
					.setExternalId(principal.getExternalId())
					.setName(principal.getName())
					.setType(OnlineSectioningLog.Entity.EntityType.MANAGER);
			if (cx != null && cx.hasPin())
				entity.addParameterBuilder().setKey("pin").setValue(cx.getPin());
			if (cx != null && cx.getAcademicSessionId() != null) {
				entity.addParameterBuilder().setKey("admin").setValue(
						getSessionContext().hasPermissionAnySession(cx.getAcademicSessionId(), Right.StudentSchedulingAdmin) ? "true" : "false");
				entity.addParameterBuilder().setKey("advisor").setValue(
						getSessionContext().hasPermissionAnySession(cx.getAcademicSessionId(), Right.StudentSchedulingAdvisor) ? "true" : "false");
			} else {
				entity.addParameterBuilder().setKey("admin").setValue(
						getSessionContext().hasPermission(Right.StudentSchedulingAdmin) ? "true" : "false");
				entity.addParameterBuilder().setKey("advisor").setValue(
						getSessionContext().hasPermission(Right.StudentSchedulingAdvisor) ? "true" : "false");
			}
			return entity.build();
		} else {
			return null;
		}
		
	}
	
	public static CourseOffering lookupCourse(org.hibernate.Session hibSession, Long sessionId, Long studentId, String courseName, CourseMatcher courseMatcher) {
		boolean excludeNotOffered = ApplicationProperty.CourseRequestsShowNotOffered.isFalse();
		if (studentId != null) {
			for (CourseOffering co: hibSession.createQuery(
					"select cr.courseOffering from CourseRequest cr where " +
					"cr.courseDemand.student.uniqueId = :studentId and " +
					(excludeNotOffered ? "cr.courseOffering.instructionalOffering.notOffered = false and " : "") +
					"(lower(cr.courseOffering.subjectArea.subjectAreaAbbreviation || ' ' || cr.courseOffering.courseNbr) = :course or " +
					"lower(cr.courseOffering.subjectArea.subjectAreaAbbreviation || ' ' || cr.courseOffering.courseNbr || ' - ' || cr.courseOffering.title) = :course)",
					CourseOffering.class)
					.setParameter("course", courseName.toLowerCase())
					.setParameter("studentId", studentId)
					.setCacheable(true).setMaxResults(1).list()) {
				return co;
			}
		}
		for (CourseOffering co: hibSession.createQuery(
				"select c from CourseOffering c where " +
				(excludeNotOffered ? "c.instructionalOffering.notOffered = false and " : "") + 
				"c.subjectArea.session.uniqueId = :sessionId and c.subjectArea.department.allowStudentScheduling = true and " +
				"(lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr) = :course or lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr || ' - ' || c.title) = :course)",
				CourseOffering.class)
				.setParameter("course", courseName.toLowerCase())
				.setParameter("sessionId", sessionId)
				.setCacheable(true).setMaxResults(1).list()) {
			if (courseMatcher != null && !courseMatcher.match(new XCourse(co))) continue;
			return co;
		}
		return null;
	}
	
	protected String datePatternName(DatePattern pattern, String datePatternFormat) {
    	if ("never".equals(datePatternFormat)) return pattern.getName();
    	if ("extended".equals(datePatternFormat) && !pattern.isExtended()) return pattern.getName();
    	if ("alternate".equals(datePatternFormat) && pattern.isAlternate()) return pattern.getName();
		Formats.Format<Date> dpf = Formats.getDateFormat(Formats.Pattern.DATE_PATTERN);
		Date first = pattern.getStartDate();
		Date last = pattern.getEndDate();
		return dpf.format(first) + (first.equals(last) ? "" : " - " + dpf.format(last));
	}
}

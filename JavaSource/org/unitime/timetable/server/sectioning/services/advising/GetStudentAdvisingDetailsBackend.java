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
package org.unitime.timetable.server.sectioning.services.advising;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.hibernate.CacheMode;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CourseRequestInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.AdvisingStudentDetails;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentStatusInfo;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.WaitListMode;
import org.unitime.timetable.gwt.shared.SectioningServices.GetStudentAdvisingDetailsRequest;
import org.unitime.timetable.model.Advisor;
import org.unitime.timetable.model.CourseDemand;
import org.unitime.timetable.model.CourseType;
import org.unitime.timetable.model.Session;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentSectioningStatus;
import org.unitime.timetable.model.TimetableManager;
import org.unitime.timetable.model.StudentSectioningStatus.Option;
import org.unitime.timetable.model.dao.CourseTypeDAO;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.advisors.AdvisorGetCourseRequests;
import org.unitime.timetable.onlinesectioning.basic.GetRequest;
import org.unitime.timetable.onlinesectioning.custom.CustomDegreePlansHolder;
import org.unitime.timetable.onlinesectioning.custom.CustomStudentEnrollmentHolder;
import org.unitime.timetable.onlinesectioning.custom.Customization;
import org.unitime.timetable.onlinesectioning.custom.StudentEmailProvider;
import org.unitime.timetable.onlinesectioning.server.DatabaseServer;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.dashboard.DashboardBackend;
import org.unitime.timetable.util.NameFormat;

@GwtRpcImplements(GetStudentAdvisingDetailsRequest.class)
public class GetStudentAdvisingDetailsBackend extends DashboardBackend implements GwtRpcImplementation<GetStudentAdvisingDetailsRequest, AdvisingStudentDetails> {
	@Override
	public AdvisingStudentDetails execute(GetStudentAdvisingDetailsRequest request, SessionContext context) {
		return getStudentAdvisingDetails(request.getSessionId(), request.getStudentExternalId());
	}
	
	protected AdvisingStudentDetails getStudentAdvisingDetails(Long sessionId, String studentExternalId) throws SectioningException, PageAccessException {
		SessionDAO.getInstance().getSession().setCacheMode(CacheMode.REFRESH);

		if (sessionId == null)
			sessionId = getLastSessionId();
		getSessionContext().checkPermissionAnySession(sessionId, Right.AdvisorCourseRequests);
		
		Student student = Student.findByExternalId(sessionId, studentExternalId);
		if (student == null)  throw new SectioningException(MSG.exceptionNoStudent());
		
		AdvisingStudentDetails ret = new AdvisingStudentDetails();
		ret.setSessionId(sessionId);
		ret.setStudentId(student.getUniqueId());
		ret.setStudentName(student.getName(NameFormat.LAST_FIRST_MIDDLE.reference()));
		ret.setStudentExternalId(student.getExternalUniqueId());
		ret.setStudentEmail(student.getEmail());
		ret.setSessionName(student.getSession().getLabel());
		
		TimetableManager manager = TimetableManager.findByExternalId(getSessionContext().getUser().getExternalUserId());
		Advisor advisor = Advisor.findByExternalId(getSessionContext().getUser().getExternalUserId(), sessionId);
		if (manager != null && manager.getEmailAddress() != null && !manager.getEmailAddress().isEmpty()) {
			ret.setAdvisorEmail(manager.getEmailAddress());
		} else if (advisor != null && advisor.getEmail() != null && !advisor.getEmail().isEmpty()) {
			ret.setAdvisorEmail(advisor.getEmail());
		} else {
			String email = null;
			for (Advisor a: student.getAdvisors()) {
				if (a.getEmail() != null) {
					email = (email == null ? "" : email + "\n") + a.getEmail();
					if (getSessionContext().getUser().getExternalUserId().equals(a.getExternalUniqueId())) {
						email = a.getEmail();
						break;
					}
				}
			}
			ret.setAdvisorEmail(email);
		}
		
		ret.setCanUpdate(false);
		ret.setDegreePlan(ApplicationProperty.DegreePlanForAdvisors.isTrue() && CustomDegreePlansHolder.hasProvider() && getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdvisor));
		if (Customization.StudentEmailProvider.hasProvider()) {
			StudentEmailProvider email = Customization.StudentEmailProvider.getProvider();
			ret.setEmailOptionalToggleCaption(email.getToggleCaptionIfOptional());
			ret.setEmailOptionalToggleDefault(email.isOptionCheckedByDefault());
		}
		try {
			String advWlMode = ApplicationProperty.AdvisorRecommendationsWaitListMode.value(student.getSession());
			if ("Student".equalsIgnoreCase(advWlMode))
				ret.setWaitListMode(student.getWaitListMode());
			else
				ret.setWaitListMode(WaitListMode.valueOf(advWlMode));
		} catch (Exception e) {}
		 
		if (getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdmin)) {
			ret.setCanUpdate(true);
		} else if (getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingAdvisor)) {
			if (getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyAllStudents))
				ret.setCanUpdate(true);
			else if (getSessionContext().hasPermission(Right.StudentSchedulingAdvisorCanModifyMyStudents) && advisor != null && advisor.getStudents().contains(student))
				ret.setCanUpdate(true);
		}
		if (!student.getSession().getStatusType().canPreRegisterStudents() && !student.getSession().getStatusType().canOnlineSectionStudents()) {
			ret.setCanUpdate(false);
			ret.setDegreePlan(false);
		}
		ret.setCanEmail(getSessionContext().hasPermissionAnySession(student.getSession(), Right.StudentSchedulingEmailStudent));
		ret.setCanRequire(getSessionContext().hasPermissionAnySession(student, Right.StudentSchedulingCanRequirePreferences));
		ret.setClassScheduleNotAvailable(!student.getSession().canNoRoleReportClass());
		
		List<CourseType> courseTypes = CourseTypeDAO.getInstance().getSession().createQuery(
				"select distinct t from CourseOffering c inner join c.courseType t where c.instructionalOffering.session.uniqueId = :sessionId order by t.reference", CourseType.class
				).setParameter("sessionId", getStatusPageSessionId()).setCacheable(true).list();
		boolean adv = getSessionContext().hasPermissionAnySession(getStatusPageSessionId(), Right.StudentSchedulingAdvisor);
		boolean admin = getSessionContext().hasPermissionAnySession(getStatusPageSessionId(), Right.StudentSchedulingAdmin);
		
		if (student.getSectioningStatus() != null) {
			ret.setStatus(toStudentStatusInfo(student.getSectioningStatus(), courseTypes, admin, adv));
		} else if (student.getSession().getDefaultSectioningStatus() != null) {
			StudentStatusInfo info = toStudentStatusInfo(student.getSession().getDefaultSectioningStatus(), courseTypes, admin, adv);
			info.setUniqueId(null);
			info.setReference("");
			info.setLabel(MSG.studentStatusSessionDefault(student.getSession().getDefaultSectioningStatus().getLabel()));
			info.setEffectiveStart(null); info.setEffectiveStop(null);
			ret.setStatus(info);
		} else {
			StudentStatusInfo info = new StudentStatusInfo();
			info.setReference("");
			info.setLabel(MSG.studentStatusSystemDefault());
			info.setAllEnabled();
			ret.setStatus(info);
		}

		if (ret.isCanUpdate() && getSessionContext().hasPermissionAnySession(sessionId, Right.StudentSchedulingChangeStudentStatus)) {
			boolean canChange = true;
			boolean hasAssistant = false, hasReq = false;
			Set<StudentSectioningStatus> skipStatuses = null;
			if (admin) {
				Session session = student.getSession();
				StudentStatusInfo info = null;
				if (session.getDefaultSectioningStatus() != null) {
					info = toStudentStatusInfo(session.getDefaultSectioningStatus(), courseTypes, admin, adv);
					info.setUniqueId(null);
					info.setReference("");
					info.setLabel(MSG.studentStatusSessionDefault(session.getDefaultSectioningStatus().getLabel()));
					info.setEffectiveStart(null); info.setEffectiveStop(null);
				} else {
					info = new StudentStatusInfo();
					info.setReference("");
					info.setLabel(MSG.studentStatusSystemDefault());
					info.setAllEnabled();
				}
				ret.addStatus(info);
			} else {
				if (ApplicationProperty.AdvisorCourseRequestsRestrictedStatusChange.isTrue()) {
					StudentSectioningStatus status = (student.getSectioningStatus() == null ? student.getSession().getDefaultSectioningStatus() : student.getSectioningStatus());
					canChange = (status != null && status.hasOption(StudentSectioningStatus.Option.advcanset));
				}
				if (ApplicationProperty.AdvisorCourseRequestsOnlySameTypeStatusChange.isTrue()) {
					StudentSectioningStatus effective = student.getEffectiveStatus();
					hasAssistant = (effective != null && effective.hasOption(StudentSectioningStatus.Option.enabled));
					hasReq = (effective != null && effective.hasOption(StudentSectioningStatus.Option.regenabled));
				}
				if (canChange) {
					skipStatuses  = new HashSet<StudentSectioningStatus>();
					for (StudentSectioningStatus s: StudentSectioningStatus.findAll(sessionId)) {
						if (s.isPast()) continue;
						if (hasAssistant && !s.hasOption(StudentSectioningStatus.Option.enabled)) continue;
						if (hasReq && !s.hasOption(StudentSectioningStatus.Option.regenabled)) continue;
						if (!s.hasOption(StudentSectioningStatus.Option.advcanset)) continue;
						// if priority selection status and available -> remove all the fallback statuses 
						if (s.hasOption(StudentSectioningStatus.Option.priority)) {
							StudentSectioningStatus fallbback = s.getFallBackStatus();
							while (fallbback != null && skipStatuses.add(fallbback))
								fallbback = fallbback.getFallBackStatus();
						}
					}
				}
			}
			if (canChange) {
				for (StudentSectioningStatus s: StudentSectioningStatus.findAll(sessionId)) {
					if (!admin && hasAssistant && !s.hasOption(StudentSectioningStatus.Option.enabled)) continue;
					if (!admin && hasReq && !s.hasOption(StudentSectioningStatus.Option.regenabled)) continue;
					if (!admin && !s.hasOption(StudentSectioningStatus.Option.advcanset)) continue;
					if (!admin && s.equals(student.getSession().getDefaultSectioningStatus())) {
						StudentStatusInfo info = toStudentStatusInfo(s, courseTypes, admin, adv);
						info.setUniqueId(null);
						info.setReference("");
						info.setLabel(MSG.studentStatusSessionDefault(s.getLabel()));
						info.setEffectiveStart(null); info.setEffectiveStop(null);
						ret.addStatus(info);
					}
					if (skipStatuses != null && skipStatuses.contains(s)) continue;
					if (s.isPast()) continue;
					ret.addStatus(toStudentStatusInfo(s, courseTypes, admin, adv));
				}
			}
		}
		
		OnlineSectioningServer server = getServerInstance(sessionId, true);
		if (server != null) {
			ret.setRequest(server.execute(server.createAction(AdvisorGetCourseRequests.class)
					.forStudent(student.getUniqueId()).checkDemands(true).checkHolds(ret.isCanUpdate()), currentUser()));
		}
		
		if (server != null && !(server instanceof DatabaseServer)) {
			ret.setStudentRequest(server.execute(server.createAction(GetRequest.class).forStudent(student.getUniqueId(), false)
					.withCustomValidation(true).withWaitListValidation(true).withCustomRequest(false).withAdvisorRequests(false).withWaitListMode(student.getWaitListMode()), currentUser()));
		} else if (ret.isCanUpdate()) {
			ret.setStudentRequest(getRequest(student));
		}
		
		for (Student otherStudent: CourseTypeDAO.getInstance().getSession().createQuery(
				"select s from Student s where " +
				"s.externalUniqueId = :studentId and " +
				"s.session.academicYear = :year and s.session.academicTerm = :term and s.session.academicInitiative != :campus and " +
				"s.advisorCourseRequests is not empty",
				Student.class
				).setParameter("studentId", student.getExternalUniqueId())
				.setParameter("year", student.getSession().getAcademicYear())
				.setParameter("term", student.getSession().getAcademicTerm())
				.setParameter("campus", student.getSession().getAcademicInitiative()).list()) {
			OnlineSectioningServer otherServer = getServerInstance(otherStudent.getSession().getUniqueId(), true);
			if (otherServer != null) {
				CourseRequestInterface recommendations = otherServer.execute(
						otherServer.createAction(AdvisorGetCourseRequests.class)
						.forStudent(otherStudent.getUniqueId()).checkDemands(false).checkHolds(false),
						currentUser());
				if (recommendations != null && !recommendations.isEmpty())
					ret.addOtherSessionRecommendations(otherStudent.getSession().getAcademicInitiative(), recommendations);
			}
		}
				
						
		if (ret.hasStudentRequest()) {
			StudentSectioningStatus status = student.getEffectiveStatus();
			if (CustomStudentEnrollmentHolder.isAllowWaitListing() && (status == null || status.hasOption(Option.waitlist))) {
				ret.getStudentRequest().setWaitListMode(WaitListMode.WaitList);
			} else if (status != null && status.hasOption(Option.nosubs)) {
				ret.getStudentRequest().setWaitListMode(WaitListMode.NoSubs);
			} else {
				ret.getStudentRequest().setWaitListMode(WaitListMode.None);
			}
			if (ret.getRequest() != null) {
				if (ret.getWaitListMode() == WaitListMode.WaitList && server != null && server.getConfig().getPropertyBoolean("Load.UseAdvisorWaitLists", false))
					ret.setAdvisorWaitListedCourseIds(ret.getRequest().getWaitListedCourseIds());
				if (ret.getWaitListMode() == WaitListMode.NoSubs && server != null && server.getConfig().getPropertyBoolean("Load.UseAdvisorNoSubs", false))
					ret.setAdvisorWaitListedCourseIds(ret.getRequest().getNoSubCourseIds());
			}
		}
		
		// has pin but was not advised yet >> set the pin released default to true
		if (ret.getRequest() != null && ret.getRequest().hasPin() && student.getAdvisorCourseRequests().isEmpty())
			ret.getRequest().setPinReleased(true);
		
		// put default note when no note is provided
		if (student.getAdvisorCourseRequests().isEmpty()) {
			String defaultNote = ApplicationProperty.AdvisorCourseRequestsDefaultNote.valueOfSession(sessionId);
			if (defaultNote != null && !defaultNote.isEmpty())
				ret.getRequest().setCreditNote(defaultNote);
		}
		
		ret.setCriticalCheck(CourseDemand.Critical.fromText(ApplicationProperty.AdvisorCourseRequestsAllowCritical.valueOfSession(sessionId)).ordinal());
		
		return ret;
	}
}
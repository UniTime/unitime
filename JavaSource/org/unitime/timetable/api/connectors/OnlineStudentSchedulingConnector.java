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
package org.unitime.timetable.api.connectors;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;
import org.unitime.timetable.api.ApiConnector;
import org.unitime.timetable.api.ApiHelper;
import org.unitime.timetable.defaults.SessionAttribute;
import org.unitime.timetable.gwt.command.client.GwtRpcRequest;
import org.unitime.timetable.gwt.command.client.GwtRpcResponse;
import org.unitime.timetable.gwt.command.client.GwtRpcResponseList;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.server.UniTimePrincipal;
import org.unitime.timetable.gwt.shared.AcademicSessionProvider;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface;
import org.unitime.timetable.gwt.shared.CourseRequestInterface;
import org.unitime.timetable.gwt.shared.DegreePlanInterface;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.SectioningProperties;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentStatusInfo;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentStatusInfos;
import org.unitime.timetable.gwt.shared.SectioningServices.ApproveEnrollmentsRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ApproveEnrollmentsResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.CanApproveRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.CanApproveResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.CanEnrollRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.CanEnrollResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.ChangeLogRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ChangeLogResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.ChangeStatusRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ChangeStatusResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.CheckCoursesRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.CheckEligibilityRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ComputeSuggestionsRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ComputeSuggestionsResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.EnrollRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.FindEnrollmentInfosRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.FindEnrollmentInfosResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.FindEnrollmentsRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.FindEnrollmentsResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.FindStudentInfosRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.FindStudentInfosResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.GetEnrollmentRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.GetPropertiesRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ListAcademicSessionsRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ListClassesRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ListClassesResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.ListCourseOfferingsRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ListCourseOfferingsResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.ListDegreePlansRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ListDegreePlansResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.ListEnrollmentsRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ListEnrollmentsResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.LookupStudentSectioningStatesRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.MassCancelRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.MassCancelResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.RejectEnrollmentsRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.RejectEnrollmentsResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.RequestStudentUpdateRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.RequestStudentUpdateResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.RetrieveCourseDetailsRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.RetrieveCourseDetailsResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.RetrieveCourseOfferingIdRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.RetrieveCourseOfferingIdResponse;
import org.unitime.timetable.gwt.shared.SectioningServices.SaveRequestRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.SavedRequestRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.SavedResultRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.SectionRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.SendEmailRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.SendEmailResponse;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.CheckCoursesResponse;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.security.UserAuthority;
import org.unitime.timetable.security.UserContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.util.NameFormat;

/**
 * @author Tomas Muller
 */
@Service("/api/sectioning")
public class OnlineStudentSchedulingConnector extends ApiConnector {
	
	protected @Autowired ApplicationContext applicationContext;
	
	protected void execute(ApiHelper helper, Flag type) throws IOException {
		String operation = helper.getParameter("operation");
		if (operation == null)
			throw new IllegalArgumentException("Parameter 'operation' was not provided.");
		
		Operation op = null;
		try {
			op = Operation.valueOf(operation);
		} catch (Exception e) {
			 new IllegalArgumentException("Operation '" + operation + "' is not a valid " + type.name() + " operation.");
		}
		if (op == null || !op.hasFlag(type))
			 new IllegalArgumentException("Operation '" + operation + "' is not a valid " + type.name() + " operation.");
		
		if (op.hasFlag(Flag.NO_SESSION)) {
			helper.getSessionContext().checkPermissionAnyAuthority(Right.ApiOnlineStudentScheduliung);
			op.execute(applicationContext, helper, type, null);
			return;
		}
		
		StudentSectioningContext cx = new StudentSectioningContext();

		Long sessionId = helper.getAcademicSessionId();
		if (sessionId == null && helper.getSessionContext().getUser() != null)
			sessionId = helper.getSessionContext().getUser().getCurrentAcademicSessionId();
		if (sessionId == null)
			throw new IllegalArgumentException("Academic session not provided, please set the term parameter.");
		
		helper.getSessionContext().checkPermissionAnyAuthority(sessionId, "Session", Right.ApiOnlineStudentScheduliung);
		
		for (UserAuthority authority: helper.getSessionContext().getUser().getAuthorities())
			if (authority.getAcademicSession() != null && sessionId.equals(authority.getAcademicSession().getQualifierId()) && authority.hasRight(Right.ApiOnlineStudentScheduliung)) {
				helper.getSessionContext().getUser().setCurrentAuthority(authority);
				if (helper.getSessionContext().hasPermission(Right.StudentSchedulingAdvisor))
					break;
			}
		
		helper.getSessionContext().setAttribute(SessionAttribute.OnlineSchedulingLastSession, sessionId);
		cx.setSessionId(cx.getSessionId());
		
		String studentId = helper.getParameter("studentId");
		UniTimePrincipal principal = null;
		if (studentId != null && helper.getSessionContext().hasPermission(Right.StudentSchedulingAdvisor)) {
			org.hibernate.Session hibSession = StudentDAO.getInstance().createNewSession();
			try {
				List<Student> student = hibSession.createQuery("select m from Student m where m.externalUniqueId = :uid", Student.class)
						.setParameter("uid", studentId).setCacheable(true).list();
				if (!student.isEmpty()) {
					UserContext user = helper.getSessionContext().getUser();
					principal = new UniTimePrincipal(user.getExternalUserId(), studentId, user.getName());
					for (Student s: student) {
						principal.addStudentId(s.getSession().getUniqueId(), s.getUniqueId());
						principal.setName(NameFormat.defaultFormat().format(s));
					}
					helper.getSessionContext().setAttribute(SessionAttribute.OnlineSchedulingUser, principal);
				} else {
					UserContext user = helper.getSessionContext().getUser();
					principal = new UniTimePrincipal(user.getExternalUserId(), studentId, user.getName());
					helper.getSessionContext().setAttribute(SessionAttribute.OnlineSchedulingUser, principal);
				}
			} finally {
				hibSession.close();
			}
		}
		
		String pin = helper.getParameter("pin");
		if (pin != null) cx.setPin(pin);
		cx.setOnline(helper.getOptinalParameterBoolean("online", true));
		cx.setSectioning(helper.getOptinalParameterBoolean("sectioning", false));
		cx.setStudentId(principal == null ? null : principal.getStudentId(cx.getSessionId()));
		
		op.execute(applicationContext, helper, type, cx);
	}

	@Override
	public void doGet(ApiHelper helper) throws IOException {
		execute(helper, Flag.GET);
	}
	
	@Override
	public void doPost(ApiHelper helper) throws IOException {
		execute(helper, Flag.POST);
	}
	
	public static enum Flag {
		GET,
		POST,
		NO_SESSION,
		;
		
		public int toInt() { return 1 << ordinal(); }
		public boolean has(int flags) { return (flags & toInt()) == toInt(); }
	}
	
	public static interface OpExecution<R> {
		public R execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException;
	}
	
	protected static CourseRequestInterface getRequest(StudentSectioningContext cx, ApiHelper helper) throws IOException {
		CourseRequestInterface request = helper.getRequest(CourseRequestInterface.class);
		checkRequest(request, cx);
		return request;
	}
	
	protected static void checkRequest(CourseRequestInterface request, StudentSectioningContext cx) throws IOException {
		request.setAcademicSessionId(cx.getSessionId());
		if (request.getStudentId() == null && cx.getStudentId() != null)
			request.setStudentId(cx.getStudentId());
		if (!request.hasOnline()) request.setOnline(cx.isOnline());
		if (!request.hasSectioning()) request.setSectioning(cx.isSectioning());
		if (!request.hasPin()) request.setPin(cx.getPin());
	}
	
	public static enum Operation {
		listCourseOfferings(new OpExecution<Collection<ClassAssignmentInterface.CourseAssignment>>() {
			@Override
			public Collection<ClassAssignmentInterface.CourseAssignment> execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				ListCourseOfferingsRequest req = new ListCourseOfferingsRequest(cx, null, helper.getOptinalParameter("query", ""), helper.getOptinalParameterInteger("limit", null));
				ListCourseOfferingsResponse resp = run(req, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET),
		listAcademicSessions(new OpExecution<Collection<AcademicSessionProvider.AcademicSessionInfo>>() {
			@Override
			public Collection<AcademicSessionProvider.AcademicSessionInfo> execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				ListAcademicSessionsRequest req = new ListAcademicSessionsRequest(helper.getOptinalParameterBoolean("sectioning", true));
				GwtRpcResponseList<AcademicSessionProvider.AcademicSessionInfo> resp = run(req, applicationContext, helper);
				return resp;
			}
		}, Flag.GET, Flag.NO_SESSION),
		retrieveCourseDetails(new OpExecution<String>() {
			@Override
			public String execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				RetrieveCourseDetailsRequest req = new RetrieveCourseDetailsRequest(cx, helper.getRequiredParameter("course"));
				RetrieveCourseDetailsResponse resp = run(req, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET),
		listClasses(new OpExecution<Collection<ClassAssignmentInterface.ClassAssignment>>() {
			@Override
			public Collection<ClassAssignmentInterface.ClassAssignment> execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				ListClassesRequest req = new ListClassesRequest(cx, helper.getRequiredParameter("course"));
				ListClassesResponse resp = run(req, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET),
		retrieveCourseOfferingId(new OpExecution<Long>() {
			@Override
			@SuppressWarnings("deprecation")
			public Long execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				RetrieveCourseOfferingIdRequest req = new RetrieveCourseOfferingIdRequest(cx.getSessionId(), helper.getRequiredParameter("course"));
				RetrieveCourseOfferingIdResponse resp = run(req, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET),
		checkCourses(new OpExecution<CheckCoursesResponse>() {
			@Override
			public CheckCoursesResponse execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				CheckCoursesRequest req = new CheckCoursesRequest(getRequest(cx, helper));
				CheckCoursesResponse resp = run(req, applicationContext, helper);
				return resp;
			}
		}, Flag.POST),
		section(new OpExecution<ClassAssignmentInterface>() {
			@Override
			public ClassAssignmentInterface execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				SectionRequest request = helper.getRequest(SectionRequest.class);
				if (request.getRequest() != null) checkRequest(request.getRequest(), cx);
				ClassAssignmentInterface resp = run(request, applicationContext, helper);
				return resp;
			}
		}, Flag.POST),
		computeSuggestions(new OpExecution<Collection<ClassAssignmentInterface>>() {
			@Override
			public Collection<ClassAssignmentInterface> execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				ComputeSuggestionsRequest request = helper.getRequest(ComputeSuggestionsRequest.class);
				if (request.getRequest() != null) checkRequest(request.getRequest(), cx);
				request.setSelectedAssignment(helper.getOptinalParameterInteger("selectedAssignment", request.getSelectedAssignment()));
				request.setFilter(helper.getOptinalParameter("filter", request.getFilter()));
				ComputeSuggestionsResponse resp = run(request, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.POST),
		checkEligibility(new OpExecution<OnlineSectioningInterface.EligibilityCheck>() {
			@Override
			public OnlineSectioningInterface.EligibilityCheck execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				CheckEligibilityRequest req = new CheckEligibilityRequest(cx);
				EligibilityCheck resp = run(req, applicationContext, helper);
				return resp;
			}
		}, Flag.GET),
		saveRequest(new OpExecution<CourseRequestInterface>() {
			@Override
			public CourseRequestInterface execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				SaveRequestRequest req = new SaveRequestRequest(getRequest(cx, helper));
				CourseRequestInterface resp = run(req, applicationContext, helper);
				return resp;
			}
		}, Flag.POST),
		enroll(new OpExecution<ClassAssignmentInterface>() {
			@Override
			public ClassAssignmentInterface execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				SectionRequest request = helper.getRequest(SectionRequest.class);
				if (request.getRequest() != null)
					checkRequest(request.getRequest(), cx);
				EnrollRequest req = new EnrollRequest(request.getRequest(), request.getCurrentAssignment());
				ClassAssignmentInterface resp = run(req, applicationContext, helper);
				return resp;
			}
		}, Flag.POST),
		getProperties(new OpExecution<OnlineSectioningInterface.SectioningProperties>() {
			@Override
			public OnlineSectioningInterface.SectioningProperties execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				GetPropertiesRequest req = new GetPropertiesRequest(cx.getSessionId());
				SectioningProperties resp = run(req, applicationContext, helper);
				return resp;
			}
		}, Flag.GET),
		listEnrollments(new OpExecution<List<ClassAssignmentInterface.Enrollment>>() {
			@Override
			public List<ClassAssignmentInterface.Enrollment> execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				ListEnrollmentsRequest req = new ListEnrollmentsRequest(helper.getRequiredParameterLong("offeringId"));
				ListEnrollmentsResponse resp = run(req, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET),
		getEnrollment(new OpExecution<ClassAssignmentInterface>() {
			@Override
			public ClassAssignmentInterface execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				GetEnrollmentRequest req = new GetEnrollmentRequest(helper.getOptinalParameterBoolean("online", true), cx.getStudentId());
				ClassAssignmentInterface resp = run(req, applicationContext, helper);
				return resp;
			}
		}, Flag.GET),
		canApprove(new OpExecution<List<Long>>() {
			@Override
			public List<Long> execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				CanApproveRequest req = new CanApproveRequest(helper.getRequiredParameterLong("classOrOfferingId"));
				CanApproveResponse resp = run(req, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET),
		approveEnrollments(new OpExecution<String>() {
			@Override
			public String execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				ApproveEnrollmentsRequest request = null;
				if (Flag.POST == type)
					request = helper.getRequest(ApproveEnrollmentsRequest.class);
				if (request == null)
					request = new ApproveEnrollmentsRequest();
				if (request.getStudentIds() == null) {
					request.setStudentIds(new ArrayList<Long>());
				}
				request.setClassOrOfferingId(helper.getOptinalParameterLong("classOrOfferingId", request.getClassOrOfferingId()));
				if (request.getStudentIds().isEmpty() && cx.getStudentId() != null)
					request.getStudentIds().add(cx.getStudentId());
				ApproveEnrollmentsResponse resp = run(request, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET, Flag.POST),
		rejectEnrollments(new OpExecution<Boolean>() {
			@Override
			public Boolean execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				RejectEnrollmentsRequest request = null;
				if (Flag.POST == type)
					request = helper.getRequest(RejectEnrollmentsRequest.class);
				if (request == null)
					request = new RejectEnrollmentsRequest();
				if (request.getStudentIds() == null) {
					request.setStudentIds(new ArrayList<Long>());
				}
				request.setClassOrOfferingId(helper.getOptinalParameterLong("classOrOfferingId", request.getClassOrOfferingId()));
				if (request.getStudentIds().isEmpty() && cx.getStudentId() != null)
					request.getStudentIds().add(cx.getStudentId());
				RejectEnrollmentsResponse resp = run(request, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET, Flag.POST),
		findEnrollmentInfos(new OpExecution<List<ClassAssignmentInterface.EnrollmentInfo>>() {
			@Override
			public List<ClassAssignmentInterface.EnrollmentInfo> execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				FindEnrollmentInfosRequest request = null;
				if (type == Flag.POST)
					request = helper.getRequest(FindEnrollmentInfosRequest.class);
				if (request == null)
					request = new FindEnrollmentInfosRequest();
				request.setOnline(helper.getOptinalParameterBoolean("online", request.getOnline()));
				request.setQuery(helper.getOptinalParameter("query", (request.getQuery() == null ? "" : request.getQuery())));
				request.setCourseId(helper.getOptinalParameterLong("courseId", request.getCourseId()));
				FindEnrollmentInfosResponse resp = run(request, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET, Flag.POST),
		findStudentInfos(new OpExecution<List<ClassAssignmentInterface.StudentInfo>>() {
			@Override
			public List<ClassAssignmentInterface.StudentInfo> execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				FindStudentInfosRequest request = null;
				if (type == Flag.POST)
					request = helper.getRequest(FindStudentInfosRequest.class);
				if (request == null)
					request = new FindStudentInfosRequest();
				request.setOnline(helper.getOptinalParameterBoolean("online", request.getOnline()));
				request.setQuery(helper.getOptinalParameter("query", (request.getQuery() == null ? "" : request.getQuery())));
				FindStudentInfosResponse resp = run(request, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET, Flag.POST),
		findEnrollments(new OpExecution<List<ClassAssignmentInterface.Enrollment>>() {
			@Override
			public List<ClassAssignmentInterface.Enrollment> execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				FindEnrollmentsRequest request = null;
				if (type == Flag.POST)
					request = helper.getRequest(FindEnrollmentsRequest.class);
				if (request == null)
					request = new FindEnrollmentsRequest();
				request.setOnline(helper.getOptinalParameterBoolean("online", request.getOnline()));
				request.setQuery(helper.getOptinalParameter("query", (request.getQuery() == null ? "" : request.getQuery())));
				request.setCourseId(helper.getOptinalParameterLong("courseId", request.getCourseId()));
				request.setClassId(helper.getOptinalParameterLong("classId", request.getClassId()));
				FindEnrollmentsResponse resp = run(request, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET, Flag.POST),
		canEnroll(new OpExecution<Long>() {
			@Override
			@SuppressWarnings("deprecation")
			public Long execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				CanEnrollRequest req = new CanEnrollRequest(cx);
				CanEnrollResponse resp = run(req, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET),
		savedRequest(new OpExecution<CourseRequestInterface>() {
			@Override
			public CourseRequestInterface execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				SavedRequestRequest req = new SavedRequestRequest(cx);
				CourseRequestInterface resp = run(req, applicationContext, helper);
				return resp;
			}
		}, Flag.GET),
		savedResult(new OpExecution<ClassAssignmentInterface>() {
			@Override
			public ClassAssignmentInterface execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				SavedResultRequest req = new SavedResultRequest(cx);
				ClassAssignmentInterface resp = run(req, applicationContext, helper);
				return resp;
			}
		}, Flag.GET),
		lookupStudentSectioningStates(new OpExecution<List<StudentStatusInfo>>() {
			@Override
			public List<StudentStatusInfo> execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				LookupStudentSectioningStatesRequest req = new LookupStudentSectioningStatesRequest();
				StudentStatusInfos resp = run(req, applicationContext, helper);
				return resp;
			}
		}, Flag.GET),
		sendEmail(new OpExecution<Boolean>() {
			@Override
			public Boolean execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				SendEmailRequest req = new SendEmailRequest(cx.getSessionId(), cx.getStudentId(), helper.getOptinalParameter("subject", null), helper.getOptinalParameter("message", null), helper.getOptinalParameter("cc", null),
						helper.getOptinalParameterBoolean("courseRequests", null),
						helper.getOptinalParameterBoolean("classSchedule", null),
						helper.getOptinalParameterBoolean("advisorRequests", false),
						helper.getOptinalParameterBoolean("customEmail", null),
						helper.getOptinalParameter("sourceAction", "api")
						);
				SendEmailResponse resp = run(req, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET, Flag.POST),
		changeStatus(new OpExecution<Set<Long>>() {
			@Override
			public Set<Long> execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				ChangeStatusRequest request = helper.getRequest(ChangeStatusRequest.class);
				if (request == null)
					request = new ChangeStatusRequest();
				if (request.getStudentIds() == null) {
					request.setStudentIds(new ArrayList<Long>());
				}
				if (request.getStudentIds().isEmpty() && cx.getStudentId() != null)
					request.getStudentIds().add(cx.getStudentId());
				request.setNote(helper.getOptinalParameter("note", request.getNote()));
				request.setStatus(helper.getOptinalParameter("status", request.getStatus()));
				ChangeStatusResponse resp = run(request, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET, Flag.POST),
		changeLog(new OpExecution<List<ClassAssignmentInterface.SectioningAction>>() {
			@Override
			public List<ClassAssignmentInterface.SectioningAction> execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				Long sid = cx.getStudentId();
				ChangeLogRequest req = new ChangeLogRequest(helper.getOptinalParameter("query", (sid == null ? "" : "id:" + sid)));
				ChangeLogResponse resp = run(req, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET),
		massCancel(new OpExecution<Boolean>() {
			@Override
			public Boolean execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				MassCancelRequest request = null;
				if (type == Flag.POST)
					request = helper.getRequest(MassCancelRequest.class);
				if (request == null)
					request = new MassCancelRequest();
				if (request.getStudentIds() == null) {
					request.setStudentIds(new ArrayList<Long>());
				}
				if (request.getStudentIds().isEmpty() && cx.getStudentId() != null)
					request.getStudentIds().add(cx.getStudentId());
				request.setStatus(helper.getOptinalParameter("status", request.getStatus()));
				request.setSubject(helper.getOptinalParameter("subject", request.getSubject()));
				request.setMessage(helper.getOptinalParameter("message", request.getMessage()));
				request.setCc(helper.getOptinalParameter("cc", request.getCc()));
				MassCancelResponse resp = run(request, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET, Flag.POST),
		requestStudentUpdate(new OpExecution<Boolean>() {
			@Override
			public Boolean execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				RequestStudentUpdateRequest request = null;
				if (type == Flag.POST)
					request = helper.getRequest(RequestStudentUpdateRequest.class);
				if (request == null)
					request = new RequestStudentUpdateRequest();
				if (request.getStudentIds() == null) {
					request.setStudentIds(new ArrayList<Long>());
				}
				if (request.getStudentIds().isEmpty() && cx.getStudentId() != null)
					request.getStudentIds().add(cx.getStudentId());
				RequestStudentUpdateResponse resp = run(request, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET, Flag.POST),
		listDegreePlans(new OpExecution<List<DegreePlanInterface>>() {
			@Override
			public List<DegreePlanInterface> execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
				ListDegreePlansRequest req = new ListDegreePlansRequest(cx);
				ListDegreePlansResponse resp = run(req, applicationContext, helper);
				return resp.getValue();
			}
		}, Flag.GET),
		;
		
		int iFlags = 0;
		OpExecution iExecution = null;
		
		Operation(OpExecution execution, Flag... flags) {
			iExecution = execution;
			for (Flag f: flags) {
				iFlags |= f.toInt();
			}
		}
		
		public boolean hasFlag(Flag f) {
			return f.has(iFlags);
		}
		
		static <T extends GwtRpcRequest<R>, R extends GwtRpcResponse> R run(T request, ApplicationContext applicationContext, ApiHelper helper) {
			GwtRpcImplementation<T, R> service = (GwtRpcImplementation<T, R>)applicationContext.getBean(request.getClass().getName());
			return service.execute(request, helper.getSessionContext());
		}
		
		public void execute(ApplicationContext applicationContext, ApiHelper helper, Flag type, StudentSectioningContext cx) throws IOException {
			helper.setResponse(iExecution.execute(applicationContext, helper, type, cx));
		}
	}

	@Override
	protected String getName() {
		return "sectioning";
	}
}

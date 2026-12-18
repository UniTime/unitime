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
package org.unitime.timetable.gwt.shared;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.unitime.timetable.gwt.client.sectioning.SectioningStatusFilterBox.SectioningStatusFilterRpcRequest;
import org.unitime.timetable.gwt.command.client.GwtRpcRequest;
import org.unitime.timetable.gwt.command.client.GwtRpcResp;
import org.unitime.timetable.gwt.command.client.GwtRpcResponseList;
import org.unitime.timetable.gwt.shared.AcademicSessionProvider.AcademicSessionInfo;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.CheckCoursesResponse;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.Filter;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.AdvisingStudentDetails;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.AdvisorCourseRequestSubmission;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.AdvisorNote;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.EligibilityCheck;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.SectioningProperties;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentInfo;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentStatusInfo;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentStatusInfos;
import org.unitime.timetable.gwt.shared.SpecialRegistrationInterface.VariableTitleCourseInfo;

public class SectioningServices {
	public static class ListCourseOfferingsRequest implements GwtRpcRequest<ListCourseOfferingsResponse> {
		StudentSectioningContext iCx;
		Filter iFilter;
		String iQuery;
		Integer iLimit;
		public ListCourseOfferingsRequest() {}
		public ListCourseOfferingsRequest(StudentSectioningContext cx, Filter filter, String query, Integer limit) {
			iCx = cx;
			iFilter = filter;
			iQuery = query;
			iLimit = limit;
		}
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
		public Filter getFilter() { return iFilter; }
		public void setFilter(Filter filter) { iFilter = filter; }
		public String getQuery() { return iQuery; }
		public void setQuery(String query) { iQuery = query; }
		public Integer getLimit() { return iLimit; }
		public void setLimit(Integer limit) { iLimit = limit; }
	}

	public static class ListCourseOfferingsResponse extends GwtRpcResp<Collection<ClassAssignmentInterface.CourseAssignment>> {}

	public static class ListAcademicSessionsRequest implements GwtRpcRequest<GwtRpcResponseList<AcademicSessionProvider.AcademicSessionInfo>> {
		boolean iSectioning;
		public ListAcademicSessionsRequest() {}
		public ListAcademicSessionsRequest(boolean sectioning) { iSectioning = sectioning; }
		public boolean getSectioning() { return iSectioning; }
		public void setSectioning(boolean sectioning) { iSectioning = sectioning; }
	}

	public static class RetrieveCourseDetailsRequest implements GwtRpcRequest<RetrieveCourseDetailsResponse> {
		StudentSectioningContext iCx;
		String iCourse;
		public RetrieveCourseDetailsRequest() {}
		public RetrieveCourseDetailsRequest(StudentSectioningContext cx, String course) { iCx = cx; iCourse = course; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
		public String getCourse() { return iCourse; }
		public void setCourse(String course) { iCourse = course; }
	}

	public static class RetrieveCourseDetailsResponse extends GwtRpcResp<String> {}

	public static class ListClassesRequest implements GwtRpcRequest<ListClassesResponse> {
		StudentSectioningContext iCx;
		String iCourse;
		public ListClassesRequest() {}
		public ListClassesRequest(StudentSectioningContext cx, String course) { iCx = cx; iCourse = course; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
		public String getCourse() { return iCourse; }
		public void setCourse(String course) { iCourse = course; }
	}

	public static class ListClassesResponse extends GwtRpcResp<Collection<ClassAssignmentInterface.ClassAssignment>> {}

	@Deprecated
	public static class RetrieveCourseOfferingIdRequest implements GwtRpcRequest<RetrieveCourseOfferingIdResponse> {
		Long iSessionId;
		String iCourse;
		public RetrieveCourseOfferingIdRequest() {}
		public RetrieveCourseOfferingIdRequest(Long sessionId, String course) { iSessionId = sessionId; iCourse = course; }
		public Long getSessionId() { return iSessionId; }
		public void setSessionId(Long sessionId) { iSessionId = sessionId; }
		public String getCourse() { return iCourse; }
		public void setCourse(String course) { iCourse = course; }
	}

	public static class RetrieveCourseOfferingIdResponse extends GwtRpcResp<Long> {}

	public static class CheckCoursesRequest implements GwtRpcRequest<CheckCoursesResponse> {
		CourseRequestInterface iRequest;
		public CheckCoursesRequest() {}
		public CheckCoursesRequest(CourseRequestInterface request) { iRequest = request; }
		public CourseRequestInterface getRequest() { return iRequest; }
		public void setRequest(CourseRequestInterface request) { iRequest = request; }
	}

	public static class ComputeSuggestionsRequest implements GwtRpcRequest<ComputeSuggestionsResponse> {
		CourseRequestInterface iRequest;
		Collection<ClassAssignmentInterface.ClassAssignment> iCurrentAssignment;
		int iSelectedAssignment;
		String iFilter;
		public ComputeSuggestionsRequest() {}
		public ComputeSuggestionsRequest(CourseRequestInterface request, Collection<ClassAssignmentInterface.ClassAssignment> currentAssignment, int selectedAssignment, String filter) {
			iRequest = request;
			iCurrentAssignment = currentAssignment;
			iSelectedAssignment = selectedAssignment;
			iFilter = filter;
		}
		public CourseRequestInterface getRequest() { return iRequest; }
		public void setRequest(CourseRequestInterface request) { iRequest = request; }
		public Collection<ClassAssignmentInterface.ClassAssignment> getCurrentAssignment() { return iCurrentAssignment; }
		public void setCurrentAssignment(Collection<ClassAssignmentInterface.ClassAssignment> currentAssignment) { iCurrentAssignment = currentAssignment; }
		public int getSelectedAssignment() { return iSelectedAssignment; }
		public void setSelectedAssignment(int selectedAssignment) { iSelectedAssignment = selectedAssignment; }
		public String getFilter() { return iFilter; }
		public void setFilter(String filter) { iFilter = filter; }
	}

	public static class ComputeSuggestionsResponse extends GwtRpcResp<Collection<ClassAssignmentInterface>> {}

	public static class LogInRequest implements GwtRpcRequest<LogInResponse> {
		String iUserName;
		String iPassword;
		String iPin;
		public LogInRequest() {}
		public LogInRequest(String userName, String password, String pin) { iUserName = userName; iPassword = password; iPin = pin; }
		public String getUserName() { return iUserName; }
		public void setUserName(String userName) { iUserName = userName; }
		public String getPassword() { return iPassword; }
		public void setPassword(String password) { iPassword = password; }
		public String getPin() { return iPin; }
		public void setPin(String pin) { iPin = pin; }
	}

	public static class LogInResponse extends GwtRpcResp<String> {}

	public static class LogOutRequest implements GwtRpcRequest<LogOutResponse> {
		public LogOutRequest() {}
	}

	public static class LogOutResponse extends GwtRpcResp<Boolean> {}

	public static class WhoAmIRequest implements GwtRpcRequest<WhoAmIResponse> {
		public WhoAmIRequest() {}
	}

	public static class WhoAmIResponse extends GwtRpcResp<String> {}

	public static class CheckEligibilityRequest implements GwtRpcRequest<EligibilityCheck> {
		StudentSectioningContext iCx;
		public CheckEligibilityRequest() {}
		public CheckEligibilityRequest(StudentSectioningContext cx) { iCx = cx; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
	}

	public static class LastAcademicSessionRequest implements GwtRpcRequest<AcademicSessionInfo> {
		boolean iSectioning;
		public LastAcademicSessionRequest() {}
		public LastAcademicSessionRequest(boolean sectioning) { iSectioning = sectioning; }
		public boolean getSectioning() { return iSectioning; }
		public void setSectioning(boolean sectioning) { iSectioning = sectioning; }
	}

	public static class SaveRequestRequest implements GwtRpcRequest<CourseRequestInterface> {
		CourseRequestInterface iRequest;
		public SaveRequestRequest() {}
		public SaveRequestRequest(CourseRequestInterface request) { iRequest = request; }
		public CourseRequestInterface getRequest() { return iRequest; }
		public void setRequest(CourseRequestInterface request) { iRequest = request; }
	}

	public static class EnrollRequest implements GwtRpcRequest<ClassAssignmentInterface> {
		CourseRequestInterface iRequest;
		List<ClassAssignmentInterface.ClassAssignment> iCurrentAssignment;
		public EnrollRequest() {}
		public EnrollRequest(CourseRequestInterface request, List<ClassAssignmentInterface.ClassAssignment> currentAssignment) { iRequest = request; iCurrentAssignment = currentAssignment; }
		public CourseRequestInterface getRequest() { return iRequest; }
		public void setRequest(CourseRequestInterface request) { iRequest = request; }
		public List<ClassAssignmentInterface.ClassAssignment> getCurrentAssignment() { return iCurrentAssignment; }
		public void setCurrentAssignment(List<ClassAssignmentInterface.ClassAssignment> currentAssignment) { iCurrentAssignment = currentAssignment; }
	}

	public static class GetPropertiesRequest implements GwtRpcRequest<SectioningProperties> {
		Long iSessionId;
		public GetPropertiesRequest() {}
		public GetPropertiesRequest(Long sessionId) { iSessionId = sessionId; }
		public Long getSessionId() { return iSessionId; }
		public void setSessionId(Long sessionId) { iSessionId = sessionId; }
	}

	public static class ListEnrollmentsRequest implements GwtRpcRequest<ListEnrollmentsResponse> {
		Long iOfferingId;
		public ListEnrollmentsRequest() {}
		public ListEnrollmentsRequest(Long offeringId) { iOfferingId = offeringId; }
		public Long getOfferingId() { return iOfferingId; }
		public void setOfferingId(Long offeringId) { iOfferingId = offeringId; }
	}

	public static class ListEnrollmentsResponse extends GwtRpcResp<List<ClassAssignmentInterface.Enrollment>> {}

	public static class GetEnrollmentRequest implements GwtRpcRequest<ClassAssignmentInterface> {
		boolean iOnline;
		Long iStudentId;
		public GetEnrollmentRequest() {}
		public GetEnrollmentRequest(boolean online, Long studentId) { iOnline = online; iStudentId = studentId; }
		public boolean getOnline() { return iOnline; }
		public void setOnline(boolean online) { iOnline = online; }
		public Long getStudentId() { return iStudentId; }
		public void setStudentId(Long studentId) { iStudentId = studentId; }
	}

	public static class CanApproveRequest implements GwtRpcRequest<CanApproveResponse> {
		Long iClassOrOfferingId;
		public CanApproveRequest() {}
		public CanApproveRequest(Long classOrOfferingId) { iClassOrOfferingId = classOrOfferingId; }
		public Long getClassOrOfferingId() { return iClassOrOfferingId; }
		public void setClassOrOfferingId(Long classOrOfferingId) { iClassOrOfferingId = classOrOfferingId; }
	}

	public static class CanApproveResponse extends GwtRpcResp<List<Long>> {}

	public static class ApproveEnrollmentsRequest implements GwtRpcRequest<ApproveEnrollmentsResponse> {
		Long iClassOrOfferingId;
		List<Long> iStudentIds;
		public ApproveEnrollmentsRequest() {}
		public ApproveEnrollmentsRequest(Long classOrOfferingId, List<Long> studentIds) { iClassOrOfferingId = classOrOfferingId; iStudentIds = studentIds; }
		public Long getClassOrOfferingId() { return iClassOrOfferingId; }
		public void setClassOrOfferingId(Long classOrOfferingId) { iClassOrOfferingId = classOrOfferingId; }
		public List<Long> getStudentIds() { return iStudentIds; }
		public void setStudentIds(List<Long> studentIds) { iStudentIds = studentIds; }
	}

	public static class ApproveEnrollmentsResponse extends GwtRpcResp<String> {}

	public static class RejectEnrollmentsRequest implements GwtRpcRequest<RejectEnrollmentsResponse> {
		Long iClassOrOfferingId;
		List<Long> iStudentIds;
		public RejectEnrollmentsRequest() {}
		public RejectEnrollmentsRequest(Long classOrOfferingId, List<Long> studentIds) { iClassOrOfferingId = classOrOfferingId; iStudentIds = studentIds; }
		public Long getClassOrOfferingId() { return iClassOrOfferingId; }
		public void setClassOrOfferingId(Long classOrOfferingId) { iClassOrOfferingId = classOrOfferingId; }
		public List<Long> getStudentIds() { return iStudentIds; }
		public void setStudentIds(List<Long> studentIds) { iStudentIds = studentIds; }
	}

	public static class RejectEnrollmentsResponse extends GwtRpcResp<Boolean> {}

	public static class FindEnrollmentInfosRequest implements GwtRpcRequest<FindEnrollmentInfosResponse> {
		boolean iOnline = true;
		String iQuery;
		SectioningStatusFilterRpcRequest iFilter;
		Long iCourseId;
		public FindEnrollmentInfosRequest() {}
		public FindEnrollmentInfosRequest(boolean online, String query, SectioningStatusFilterRpcRequest filter, Long courseId) {
			iOnline = online;
			iQuery = query;
			iFilter = filter;
			iCourseId = courseId;
		}
		public boolean getOnline() { return iOnline; }
		public void setOnline(boolean online) { iOnline = online; }
		public String getQuery() { return iQuery; }
		public void setQuery(String query) { iQuery = query; }
		public SectioningStatusFilterRpcRequest getFilter() { return iFilter; }
		public void setFilter(SectioningStatusFilterRpcRequest filter) { iFilter = filter; }
		public Long getCourseId() { return iCourseId; }
		public void setCourseId(Long courseId) { iCourseId = courseId; }
	}

	public static class FindEnrollmentInfosResponse extends GwtRpcResp<List<ClassAssignmentInterface.EnrollmentInfo>> {}

	public static class FindStudentInfosRequest implements GwtRpcRequest<FindStudentInfosResponse> {
		boolean iOnline;
		String iQuery;
		SectioningStatusFilterRpcRequest iFilter;
		public FindStudentInfosRequest() {}
		public FindStudentInfosRequest(boolean online, String query, SectioningStatusFilterRpcRequest filter) { iOnline = online; iQuery = query; iFilter = filter; }
		public boolean getOnline() { return iOnline; }
		public void setOnline(boolean online) { iOnline = online; }
		public String getQuery() { return iQuery; }
		public void setQuery(String query) { iQuery = query; }
		public SectioningStatusFilterRpcRequest getFilter() { return iFilter; }
		public void setFilter(SectioningStatusFilterRpcRequest filter) { iFilter = filter; }
	}

	public static class FindStudentInfosResponse extends GwtRpcResp<List<ClassAssignmentInterface.StudentInfo>> {}

	public static class FindEnrollmentsRequest implements GwtRpcRequest<FindEnrollmentsResponse> {
		boolean iOnline;
		String iQuery;
		SectioningStatusFilterRpcRequest iFilter;
		Long iCourseId;
		Long iClassId;
		public FindEnrollmentsRequest() {}
		public FindEnrollmentsRequest(boolean online, String query, SectioningStatusFilterRpcRequest filter, Long courseId, Long classId) {
			iOnline = online;
			iQuery = query;
			iFilter = filter;
			iCourseId = courseId;
			iClassId = classId;
		}
		public boolean getOnline() { return iOnline; }
		public void setOnline(boolean online) { iOnline = online; }
		public String getQuery() { return iQuery; }
		public void setQuery(String query) { iQuery = query; }
		public SectioningStatusFilterRpcRequest getFilter() { return iFilter; }
		public void setFilter(SectioningStatusFilterRpcRequest filter) { iFilter = filter; }
		public Long getCourseId() { return iCourseId; }
		public void setCourseId(Long courseId) { iCourseId = courseId; }
		public Long getClassId() { return iClassId; }
		public void setClassId(Long classId) { iClassId = classId; }
	}

	public static class FindEnrollmentsResponse extends GwtRpcResp<List<ClassAssignmentInterface.Enrollment>> {}

	@Deprecated
	public static class CanEnrollRequest implements GwtRpcRequest<CanEnrollResponse> {
		StudentSectioningContext iCx;
		public CanEnrollRequest() {}
		public CanEnrollRequest(StudentSectioningContext cx) { iCx = cx; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
	}

	public static class CanEnrollResponse extends GwtRpcResp<Long> {}

	public static class SavedRequestRequest implements GwtRpcRequest<CourseRequestInterface> {
		StudentSectioningContext iCx;
		public SavedRequestRequest() {}
		public SavedRequestRequest(StudentSectioningContext cx) { iCx = cx; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
	}

	public static class SavedResultRequest implements GwtRpcRequest<ClassAssignmentInterface> {
		StudentSectioningContext iCx;
		public SavedResultRequest() {}
		public SavedResultRequest(StudentSectioningContext cx) { iCx = cx; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
	}

	@Deprecated
	public static class SelectSessionRequest implements GwtRpcRequest<SelectSessionResponse> {
		Long iSessionId;
		public SelectSessionRequest() {}
		public SelectSessionRequest(Long sessionId) { iSessionId = sessionId; }
		public Long getSessionId() { return iSessionId; }
		public void setSessionId(Long sessionId) { iSessionId = sessionId; }
	}

	public static class SelectSessionResponse extends GwtRpcResp<Boolean> {}

	public static class LookupStudentSectioningStatesRequest implements GwtRpcRequest<StudentStatusInfos> {
		public LookupStudentSectioningStatesRequest() {}
	}

	public static class LookupApplicableStudentSectioningStatesRequest implements GwtRpcRequest<GwtRpcResponseList<StudentStatusInfo>> {
		Set<Long> iStudentIds;
		public LookupApplicableStudentSectioningStatesRequest() {}
		public LookupApplicableStudentSectioningStatesRequest(Set<Long> studentIds) { iStudentIds = studentIds; }
		public Set<Long> getStudentIds() { return iStudentIds; }
		public void setStudentIds(Set<Long> studentIds) { iStudentIds = studentIds; }
	}

	public static class SendEmailRequest implements GwtRpcRequest<SendEmailResponse> {
		Long iSessionId;
		Long iStudentId;
		String iSubject;
		String iMessage;
		String iCc;
		Boolean iCourseRequests;
		Boolean iClassSchedule;
		Boolean iAdvisorRequests;
		Boolean iOptional;
		String iSourceOperation;
		public SendEmailRequest() {}
		public SendEmailRequest(Long sessionId, Long studentId, String subject, String message, String cc, Boolean courseRequests,
				Boolean classSchedule, Boolean advisorRequests, Boolean optional, String sourceOperation) {
			iSessionId = sessionId;
			iStudentId = studentId;
			iSubject = subject;
			iMessage = message;
			iCc = cc;
			iCourseRequests = courseRequests;
			iClassSchedule = classSchedule;
			iAdvisorRequests = advisorRequests;
			iOptional = optional;
			iSourceOperation = sourceOperation;
		}
		public Long getSessionId() { return iSessionId; }
		public void setSessionId(Long sessionId) { iSessionId = sessionId; }
		public Long getStudentId() { return iStudentId; }
		public void setStudentId(Long studentId) { iStudentId = studentId; }
		public String getSubject() { return iSubject; }
		public void setSubject(String subject) { iSubject = subject; }
		public String getMessage() { return iMessage; }
		public void setMessage(String message) { iMessage = message; }
		public String getCc() { return iCc; }
		public void setCc(String cc) { iCc = cc; }
		public Boolean getCourseRequests() { return iCourseRequests; }
		public void setCourseRequests(Boolean courseRequests) { iCourseRequests = courseRequests; }
		public Boolean getClassSchedule () { return iClassSchedule ; }
		public void setClassSchedule (Boolean classSchedule ) { iClassSchedule  = classSchedule; }
		public Boolean getAdvisorRequests() { return iAdvisorRequests; }
		public void setAdvisorRequests(Boolean advisorRequests) { iAdvisorRequests = advisorRequests; }
		public Boolean getOptional() { return iOptional; }
		public void setOptional(Boolean optional) { iOptional = optional; }
		public String getSourceOperation() { return iSourceOperation; }
		public void setSourceOperation(String sourceOperation) { iSourceOperation = sourceOperation; }
	}

	public static class SendEmailResponse extends GwtRpcResp<Boolean> {}

	public static class ChangeStatusRequest implements GwtRpcRequest<ChangeStatusResponse> {
		List<Long> iStudentIds;
		String iNote;
		String iStatus;
		public ChangeStatusRequest() {}
		public ChangeStatusRequest(List<Long> studentIds, String note, String status) { iStudentIds = studentIds; iNote = note; iStatus = status; }
		public List<Long> getStudentIds() { return iStudentIds; }
		public void setStudentIds(List<Long> studentIds) { iStudentIds = studentIds; }
		public String getNote() { return iNote; }
		public void setNote(String note) { iNote = note; }
		public String getStatus() { return iStatus; }
		public void setStatus(String status) { iStatus = status; }
	}

	public static class ChangeStatusResponse extends GwtRpcResp<Set<Long>> {}

	public static class ChangeStudentGroupRequest implements GwtRpcRequest<ChangeStudentGroupResponse> {
		List<Long> iStudentIds;
		Long iGroupId;
		boolean iRemove;
		public ChangeStudentGroupRequest() {}
		public ChangeStudentGroupRequest(List<Long> studentIds, Long groupId, boolean remove) { iStudentIds = studentIds; iGroupId = groupId; iRemove = remove; }
		public List<Long> getStudentIds() { return iStudentIds; }
		public void setStudentIds(List<Long> studentIds) { iStudentIds = studentIds; }
		public Long getGroupId() { return iGroupId; }
		public void setGroupId(Long groupId) { iGroupId = groupId; }
		public boolean getRemove() { return iRemove; }
		public void setRemove(boolean remove) { iRemove = remove; }
	}

	public static class ChangeStudentGroupResponse extends GwtRpcResp<Boolean> {}

	public static class ChangeLogRequest implements GwtRpcRequest<ChangeLogResponse> {
		String iQuery;
		public ChangeLogRequest() {}
		public ChangeLogRequest(String query) { iQuery = query; }
		public String getQuery() { return iQuery; }
		public void setQuery(String query) { iQuery = query; }
	}

	public static class ChangeLogResponse extends GwtRpcResp<List<ClassAssignmentInterface.SectioningAction>> {}

	public static class MassCancelRequest implements GwtRpcRequest<MassCancelResponse> {
		List<Long> iStudentIds;
		String iStatus;
		String iSubject;
		String iMessage;
		String iCc;
		public MassCancelRequest() {}
		public MassCancelRequest(List<Long> studentIds, String status, String subject, String message, String cc) {
			iStudentIds = studentIds;
			iStatus = status;
			iSubject = subject;
			iMessage = message;
			iCc = cc;
		}
		public List<Long> getStudentIds() { return iStudentIds; }
		public void setStudentIds(List<Long> studentIds) { iStudentIds = studentIds; }
		public String getStatus() { return iStatus; }
		public void setStatus(String status) { iStatus = status; }
		public String getSubject() { return iSubject; }
		public void setSubject(String subject) { iSubject = subject; }
		public String getMessage() { return iMessage; }
		public void setMessage(String message) { iMessage = message; }
		public String getCc() { return iCc; }
		public void setCc(String cc) { iCc = cc; }
	}

	public static class MassCancelResponse extends GwtRpcResp<Boolean> {}

	public static class RequestStudentUpdateRequest implements GwtRpcRequest<RequestStudentUpdateResponse> {
		List<Long> iStudentIds;
		public RequestStudentUpdateRequest() {}
		public RequestStudentUpdateRequest(List<Long> studentIds) { iStudentIds = studentIds; }
		public List<Long> getStudentIds() { return iStudentIds; }
		public void setStudentIds(List<Long> studentIds) { iStudentIds = studentIds; }
	}

	public static class RequestStudentUpdateResponse extends GwtRpcResp<Boolean> {}

	public static class ReloadStudentRequest implements GwtRpcRequest<ReloadStudentResponse> {
		List<Long> iStudentIds;
		public ReloadStudentRequest() {}
		public ReloadStudentRequest(List<Long> studentIds) { iStudentIds = studentIds; }
		public List<Long> getStudentIds() { return iStudentIds; }
		public void setStudentIds(List<Long> studentIds) { iStudentIds = studentIds; }
	}

	public static class ReloadStudentResponse extends GwtRpcResp<Boolean> {}

	public static class ListDegreePlansRequest implements GwtRpcRequest<ListDegreePlansResponse> {
		StudentSectioningContext iCx;
		public ListDegreePlansRequest() {}
		public ListDegreePlansRequest(StudentSectioningContext cx) { iCx = cx; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
	}

	public static class ListDegreePlansResponse extends GwtRpcResp<List<DegreePlanInterface>> {}

	public static class LookupStudentRequest implements GwtRpcRequest<ClassAssignmentInterface.Student> {
		boolean iOnline;
		Long iStudentId;
		String iStudentExternalId;
		public LookupStudentRequest() {}
		public LookupStudentRequest(boolean online, Long studentId) { iOnline = online; iStudentId = studentId; }
		public LookupStudentRequest(boolean online, String studentExternalId) { iOnline = online; iStudentExternalId = studentExternalId; }
		public boolean getOnline() { return iOnline; }
		public void setOnline(boolean online) { iOnline = online; }
		public String getStudentExternalId() { return iStudentExternalId; }
		public void setStudentExternalId(String studentExternalId) { iStudentExternalId = studentExternalId; }
		public Long getStudentId() { return iStudentId; }
		public void setStudentId(Long studentId) { iStudentId = studentId; }
	}

	public static class CheckStudentOverridesRequest implements GwtRpcRequest<CheckStudentOverridesResponse> {
		List<Long> iStudentIds;
		public CheckStudentOverridesRequest() {}
		public CheckStudentOverridesRequest(List<Long> studentIds) { iStudentIds = studentIds; }
		public List<Long> getStudentIds() { return iStudentIds; }
		public void setStudentIds(List<Long> studentIds) { iStudentIds = studentIds; }
	}

	public static class CheckStudentOverridesResponse extends GwtRpcResp<Boolean> {}

	public static class ValidateStudentOverridesRequest implements GwtRpcRequest<ValidateStudentOverridesResponse> {
		List<Long> iStudentIds;
		public ValidateStudentOverridesRequest() {}
		public ValidateStudentOverridesRequest(List<Long> studentIds) { iStudentIds = studentIds; }
		public List<Long> getStudentIds() { return iStudentIds; }
		public void setStudentIds(List<Long> studentIds) { iStudentIds = studentIds; }
	}

	public static class ValidateStudentOverridesResponse extends GwtRpcResp<Boolean> {}

	public static class RecheckCriticalCoursesRequest implements GwtRpcRequest<RecheckCriticalCoursesResponse> {
		List<Long> iStudentIds;
		public RecheckCriticalCoursesRequest() {}
		public RecheckCriticalCoursesRequest(List<Long> studentIds) { iStudentIds = studentIds; }
		public List<Long> getStudentIds() { return iStudentIds; }
		public void setStudentIds(List<Long> studentIds) { iStudentIds = studentIds; }
	}

	public static class RecheckCriticalCoursesResponse extends GwtRpcResp<Boolean> {}

	public static class SectionRequest implements GwtRpcRequest<ClassAssignmentInterface> {
		CourseRequestInterface iRequest;
		List<ClassAssignmentInterface.ClassAssignment> iCurrentAssignment;
		List<ClassAssignmentInterface.ClassAssignment> iSpecialRegistration;
		public SectionRequest() {}
		public SectionRequest(CourseRequestInterface request, List<ClassAssignmentInterface.ClassAssignment> currentAssignment, List<ClassAssignmentInterface.ClassAssignment> specialRegistration) { iRequest = request; iCurrentAssignment = currentAssignment; iSpecialRegistration = specialRegistration; }
		public SectionRequest(CourseRequestInterface request, List<ClassAssignmentInterface.ClassAssignment> currentAssignment) { iRequest = request; iCurrentAssignment = currentAssignment; }
		public CourseRequestInterface getRequest() { return iRequest; }
		public void setRequest(CourseRequestInterface request) { iRequest = request; }
		public List<ClassAssignmentInterface.ClassAssignment> getCurrentAssignment() { return iCurrentAssignment; }
		public void setCurrentAssignment(List<ClassAssignmentInterface.ClassAssignment> currentAssignment) { iCurrentAssignment = currentAssignment; }
		public List<ClassAssignmentInterface.ClassAssignment> getSpecialRegistration() { return iSpecialRegistration; }
		public void setSpecialRegistration(List<ClassAssignmentInterface.ClassAssignment> specialRegistration) { iSpecialRegistration = specialRegistration; }
	}

	public static class ChangeCriticalOverrideRequest implements GwtRpcRequest<ChangeCriticalOverrideResponse> {
		Long iStudentId;
		Long iCourseId;
		Integer iCritical;
		public ChangeCriticalOverrideRequest() {}
		public ChangeCriticalOverrideRequest(Long studentId, Long courseId, Integer critical) { iStudentId = studentId; iCourseId = courseId; iCritical = critical; }
		public Long getStudentId() { return iStudentId; }
		public void setStudentId(Long studentId) { iStudentId = studentId; }
		public Long getCourseId() { return iCourseId; }
		public void setCourseId(Long courseId) { iCourseId = courseId; }
		public Integer getCritical() { return iCritical; }
		public void setCritical(Integer critical) { iCritical = critical; }
	}

	public static class ChangeCriticalOverrideResponse extends GwtRpcResp<Integer> {}

	@Deprecated
	public static class WaitListCheckValidationRequest implements GwtRpcRequest<CheckCoursesResponse> {
		CourseRequestInterface iRequest;
		public WaitListCheckValidationRequest() {}
		public WaitListCheckValidationRequest(CourseRequestInterface request) { iRequest = request; }
		public CourseRequestInterface getRequest() { return iRequest; }
		public void setRequest(CourseRequestInterface request) { iRequest = request; }
	}

	public static class WaitListSubmitOverridesRequest implements GwtRpcRequest<CourseRequestInterface> {
		CourseRequestInterface iRequest;
		Float iNeededCredit;
		public WaitListSubmitOverridesRequest() {}
		public WaitListSubmitOverridesRequest(CourseRequestInterface request, Float neededCredit) { iRequest = request; iNeededCredit = neededCredit; }
		public CourseRequestInterface getRequest() { return iRequest; }
		public void setRequest(CourseRequestInterface request) { iRequest = request; }
		public Float getNeededCredit() { return iNeededCredit; }
		public void setNeededCredit(Float neededCredit) { iNeededCredit = neededCredit; }
	}
		
	public static class GetStudentSessionsRequest implements GwtRpcRequest<GwtRpcResponseList<AcademicSessionInfo>> {
		String iStudentExternalId;
		public GetStudentSessionsRequest() {}
		public GetStudentSessionsRequest(String studentExternalId) { iStudentExternalId = studentExternalId; }
		public String getStudentExternalId() { return iStudentExternalId; }
		public void setStudentExternalId(String studentExternalId) { iStudentExternalId = studentExternalId; }
	}

	public static class GetStudentAdvisingDetailsRequest implements GwtRpcRequest<AdvisingStudentDetails> {
		Long iSessionId;
		String iStudentExternalId;
		public GetStudentAdvisingDetailsRequest() {}
		public GetStudentAdvisingDetailsRequest(Long sessionId, String studentExternalId) { iSessionId = sessionId; iStudentExternalId = studentExternalId; }
		public Long getSessionId() { return iSessionId; }
		public void setSessionId(Long sessionId) { iSessionId = sessionId; }
		public String getStudentExternalId() { return iStudentExternalId; }
		public void setStudentExternalId(String studentExternalId) { iStudentExternalId = studentExternalId; }
	}

	public static class GetStudentInfoRequest implements GwtRpcRequest<StudentInfo> {
		Long iStudentId;
		public GetStudentInfoRequest() {}
		public GetStudentInfoRequest(Long studentId) { iStudentId = studentId; }
		public Long getStudentId() { return iStudentId; }
		public void setStudentId(Long studentId) { iStudentId = studentId; }
	}

	public static class CheckAdvisingDetailsRequest implements GwtRpcRequest<CheckCoursesResponse> {
		AdvisingStudentDetails iDetails;
		public CheckAdvisingDetailsRequest() {}
		public CheckAdvisingDetailsRequest(AdvisingStudentDetails details) { iDetails = details; }
		public AdvisingStudentDetails getDetails() { return iDetails; }
		public void setDetails(AdvisingStudentDetails details) { iDetails = details; }
	}

	public static class SubmitAdvisingDetailsRequest implements GwtRpcRequest<AdvisorCourseRequestSubmission> {
		AdvisingStudentDetails iDetails;
		boolean iEmailStudent;
		public SubmitAdvisingDetailsRequest() {}
		public SubmitAdvisingDetailsRequest(AdvisingStudentDetails details, boolean emailStudent) { iDetails = details; iEmailStudent = emailStudent; }
		public AdvisingStudentDetails getDetails() { return iDetails; }
		public void setDetails(AdvisingStudentDetails details) { iDetails = details; }
		public boolean getEmailStudent() { return iEmailStudent; }
		public void setEmailStudent(boolean emailStudent) { iEmailStudent = emailStudent; }
	}

	public static class GetAdvisorRequestsRequest implements GwtRpcRequest<CourseRequestInterface> {
		StudentSectioningContext iCx;
		public GetAdvisorRequestsRequest() {}
		public GetAdvisorRequestsRequest(StudentSectioningContext cx) { iCx = cx; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
	}

	public static class GetReservationsRequest implements GwtRpcRequest<ReservationServices.GetReservationsResponse> {
		boolean iOnline;
		Long iOfferingId;
		public GetReservationsRequest() {}
		public GetReservationsRequest(boolean online, Long offeringId) { iOnline = online; iOfferingId = offeringId; }
		public boolean getOnline() { return iOnline; }
		public void setOnline(boolean online) { iOnline = online; }
		public Long getOfferingId() { return iOfferingId; }
		public void setOfferingId(Long offeringId) { iOfferingId = offeringId; }
	}

	public static class LastAdvisorNotesRequest implements GwtRpcRequest<LastAdvisorNotesResponse> {
		StudentSectioningContext iCx;
		public LastAdvisorNotesRequest() {}
		public LastAdvisorNotesRequest(StudentSectioningContext cx) { iCx = cx; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
	}

	public static class LastAdvisorNotesResponse extends GwtRpcResp<List<AdvisorNote>> {}

	public static class GetChangeLogTextsRequest implements GwtRpcRequest<GetChangeLogTextsResponse> {
		Collection<Long> iLogIds;
		public GetChangeLogTextsRequest() {}
		public GetChangeLogTextsRequest(Collection<Long> logIds) { iLogIds = logIds; }
		public Collection<Long> getLogIds() { return iLogIds; }
		public void setLogIds(Collection<Long> logIds) { iLogIds = logIds; }
	}

	public static class GetChangeLogTextsResponse extends GwtRpcResp<Map<Long, String>> {}

	public static class GetChangeLogMessageRequest implements GwtRpcRequest<GetChangeLogMessageResponse> {
		Long iLogId;
		public GetChangeLogMessageRequest() {}
		public GetChangeLogMessageRequest(Long logId) { iLogId = logId; }
		public Long getLogId() { return iLogId; }
		public void setLogId(Long logId) { iLogId = logId; }
	}

	public static class GetChangeLogMessageResponse extends GwtRpcResp<String> {}

	public static class ListVariableTitleCoursesRequest implements GwtRpcRequest<ListVariableTitleCoursesResponse> {
		StudentSectioningContext iCx;
		String iQuery;
		int iLimit;
		public ListVariableTitleCoursesRequest() {}
		public ListVariableTitleCoursesRequest(StudentSectioningContext cx, String query, int limit) { iCx = cx; iQuery = query; iLimit = limit; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
		public String getQuery() { return iQuery; }
		public void setQuery(String query) { iQuery = query; }
		public int getLimit() { return iLimit; }
		public void setLimit(int limit) { iLimit = limit; }
	}

	public static class ListVariableTitleCoursesResponse extends GwtRpcResp<Collection<VariableTitleCourseInfo>> {}

	public static class GetVariableTitleCourseRequest implements GwtRpcRequest<VariableTitleCourseInfo> {
		StudentSectioningContext iCx;
		String iCourse;
		public GetVariableTitleCourseRequest() {}
		public GetVariableTitleCourseRequest(StudentSectioningContext cx, String course) { iCx = cx; iCourse = course; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
		public String getCourse() { return iCourse; }
		public void setCourse(String course) { iCourse = course; }
	}

	public static class GetCoursesFromRequestRequest implements GwtRpcRequest<GetCoursesFromRequestResponse> {
		StudentSectioningContext iCx;
		CourseRequestInterface.Request iQuery;
		public GetCoursesFromRequestRequest() {}
		public GetCoursesFromRequestRequest(StudentSectioningContext cx, CourseRequestInterface.Request query) { iCx = cx; iQuery = query; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
		public CourseRequestInterface.Request getQuery() { return iQuery; }
		public void setQuery(CourseRequestInterface.Request query) { iQuery = query; }
	}

	public static class GetCoursesFromRequestResponse extends GwtRpcResp<Collection<ClassAssignmentInterface.CourseAssignment>> {}

		
	public static class GetStudentSchedulingPreferencesRequest implements GwtRpcRequest<StudentSchedulingPreferencesInterface> {
		StudentSectioningContext iCx;
		public GetStudentSchedulingPreferencesRequest() {}
		public GetStudentSchedulingPreferencesRequest(StudentSectioningContext cx) { iCx = cx; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
	}

	public static class SetStudentSchedulingPreferencesRequest implements GwtRpcRequest<SetStudentSchedulingPreferencesResponse> {
		StudentSectioningContext iCx;
		StudentSchedulingPreferencesInterface iPreferences;
		public SetStudentSchedulingPreferencesRequest() {}
		public SetStudentSchedulingPreferencesRequest(StudentSectioningContext cx, StudentSchedulingPreferencesInterface preferences) { iCx = cx; iPreferences = preferences; }
		public StudentSectioningContext getCx() { return iCx; }
		public void setCx(StudentSectioningContext cx) { iCx = cx; }
		public StudentSchedulingPreferencesInterface getPreferences() { return iPreferences; }
		public void setPreferences(StudentSchedulingPreferencesInterface preferences) { iPreferences = preferences; }
	}

	public static class SetStudentSchedulingPreferencesResponse extends GwtRpcResp<Boolean> {}

		
	public static class ReleasePinsRequest implements GwtRpcRequest<ReleasePinsResponse> {
		List<Long> iStudentIds;
		boolean iRelease;
		public ReleasePinsRequest() {}
		public ReleasePinsRequest(List<Long> studentIds, boolean release) { iStudentIds = studentIds; iRelease = release; }
		public List<Long> getStudentIds() { return iStudentIds; }
		public void setStudentIds(List<Long> studentIds) { iStudentIds = studentIds; }
		public boolean getRelease() { return iRelease; }
		public void setRelease(boolean release) { iRelease = release; }
	}

	public static class ReleasePinsResponse extends GwtRpcResp<Map<Long, String>> {}
}

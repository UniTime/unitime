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
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.unitime.timetable.gwt.command.client.GwtRpcRequest;
import org.unitime.timetable.gwt.command.client.GwtRpcResponse;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicAreaInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.MajorInterface;

public class CurriculumServices {
	public static class FindCurriculaRequest implements GwtRpcRequest<FindCurriculaResponse> {
		CurriculumInterface.CurriculumFilterRpcRequest iFilter;
		public FindCurriculaRequest() {}
		public FindCurriculaRequest(CurriculumInterface.CurriculumFilterRpcRequest filter) { iFilter = filter; }
		public CurriculumInterface.CurriculumFilterRpcRequest getFilter() { return iFilter; }
		public void setFilter(CurriculumInterface.CurriculumFilterRpcRequest filter) { iFilter = filter; }
	}

	public static class FindCurriculaResponse implements GwtRpcResponse {
		TreeSet<CurriculumInterface> iValue;
		public FindCurriculaResponse() {}
		public FindCurriculaResponse(TreeSet<CurriculumInterface> value) { iValue = value; }
		public TreeSet<CurriculumInterface> getValue() { return iValue; }
		public void setValue(TreeSet<CurriculumInterface> value) { iValue = value; }
	}


	public static class LoadClassificationsRequest implements GwtRpcRequest<LoadClassificationsResponse> {
		List<Long> iCurriculumIds;
		public LoadClassificationsRequest() {}
		public LoadClassificationsRequest(List<Long> curriculumIds) { iCurriculumIds = curriculumIds; }
		public List<Long> getCurriculumIds() { return iCurriculumIds; }
		public void setCurriculumIds(List<Long> curriculumIds) { iCurriculumIds = curriculumIds; }
	}

	public static class LoadClassificationsResponse implements GwtRpcResponse {
		List<CurriculumInterface.CurriculumClassificationInterface> iValue;
		public LoadClassificationsResponse() {}
		public LoadClassificationsResponse(List<CurriculumInterface.CurriculumClassificationInterface> value) { iValue = value; }
		public List<CurriculumInterface.CurriculumClassificationInterface> getValue() { return iValue; }
		public void setValue(List<CurriculumInterface.CurriculumClassificationInterface> value) { iValue = value; }
	}


	public static class ComputeEnrollmentsAndLastLikesRequest implements GwtRpcRequest<ComputeEnrollmentsAndLastLikesResponse> {
		Long iAcadAreaId;
		List<Long> iMajors;
		boolean iMultipleMajors;
		public ComputeEnrollmentsAndLastLikesRequest() {}
		public ComputeEnrollmentsAndLastLikesRequest(Long acadAreaId, List<Long> majors, boolean multipleMajors) { iAcadAreaId = acadAreaId; iMajors = majors; iMultipleMajors = multipleMajors; }
		public Long getAcadAreaId() { return iAcadAreaId; }
		public void setAcadAreaId(Long acadAreaId) { iAcadAreaId = acadAreaId; }
		public List<Long> getMajors() { return iMajors; }
		public void setMajors(List<Long> majors) { iMajors = majors; }
		public boolean getMultipleMajors() { return iMultipleMajors; }
		public void setMultipleMajors(boolean multipleMajors) { iMultipleMajors = multipleMajors; }
	}

	public static class ComputeEnrollmentsAndLastLikesResponse implements GwtRpcResponse {
		HashMap<String, CurriculumInterface.CurriculumStudentsInterface[]> iValue;
		public ComputeEnrollmentsAndLastLikesResponse() {}
		public ComputeEnrollmentsAndLastLikesResponse(HashMap<String, CurriculumInterface.CurriculumStudentsInterface[]> value) { iValue = value; }
		public HashMap<String, CurriculumInterface.CurriculumStudentsInterface[]> getValue() { return iValue; }
		public void setValue(HashMap<String, CurriculumInterface.CurriculumStudentsInterface[]> value) { iValue = value; }
	}

	public static class LoadAcademicAreasRequest implements GwtRpcRequest<LoadAcademicAreasResponse> {
		public LoadAcademicAreasRequest() {}
	}

	public static class LoadAcademicAreasResponse implements GwtRpcResponse {
		TreeSet<CurriculumInterface.AcademicAreaInterface> iValue;
		public LoadAcademicAreasResponse() {}
		public LoadAcademicAreasResponse(TreeSet<CurriculumInterface.AcademicAreaInterface> value) { iValue = value; }
		public TreeSet<CurriculumInterface.AcademicAreaInterface> getValue() { return iValue; }
		public void setValue(TreeSet<CurriculumInterface.AcademicAreaInterface> value) { iValue = value; }
	}

	public static class LoadAcademicClassificationsRequest implements GwtRpcRequest<LoadAcademicClassificationsResponse> {
		public LoadAcademicClassificationsRequest() {}
	}

	public static class LoadAcademicClassificationsResponse implements GwtRpcResponse {
		TreeSet<CurriculumInterface.AcademicClassificationInterface> iValue;
		public LoadAcademicClassificationsResponse() {}
		public LoadAcademicClassificationsResponse(TreeSet<CurriculumInterface.AcademicClassificationInterface> value) { iValue = value; }
		public TreeSet<CurriculumInterface.AcademicClassificationInterface> getValue() { return iValue; }
		public void setValue(TreeSet<CurriculumInterface.AcademicClassificationInterface> value) { iValue = value; }
	}

	public static class LoadDepartmentsRequest implements GwtRpcRequest<LoadDepartmentsResponse> {
		public LoadDepartmentsRequest() {}
	}

	public static class LoadDepartmentsResponse implements GwtRpcResponse {
		TreeSet<CurriculumInterface.DepartmentInterface> iValue;
		public LoadDepartmentsResponse() {}
		public LoadDepartmentsResponse(TreeSet<CurriculumInterface.DepartmentInterface> value) { iValue = value; }
		public TreeSet<CurriculumInterface.DepartmentInterface> getValue() { return iValue; }
		public void setValue(TreeSet<CurriculumInterface.DepartmentInterface> value) { iValue = value; }
	}

	public static class LoadMajorsRequest implements GwtRpcRequest<LoadMajorsResponse> {
		Long iCurriculumId;
		Long iAcademicAreaId;
		boolean iMultipleMajors;
		public LoadMajorsRequest() {}
		public LoadMajorsRequest(Long curriculumId, Long academicAreaId, boolean multipleMajors) { iCurriculumId = curriculumId; iAcademicAreaId = academicAreaId; iMultipleMajors = multipleMajors; }
		public Long getCurriculumId() { return iCurriculumId; }
		public void setCurriculumId(Long curriculumId) { iCurriculumId = curriculumId; }
		public Long getAcademicAreaId() { return iAcademicAreaId; }
		public void setAcademicAreaId(Long academicAreaId) { iAcademicAreaId = academicAreaId; }
		public boolean getMultipleMajors() { return iMultipleMajors; }
		public void setMultipleMajors(boolean multipleMajors) { iMultipleMajors = multipleMajors; }
	}

	public static class LoadMajorsResponse implements GwtRpcResponse {
		TreeSet<CurriculumInterface.MajorInterface> iValue;
		public LoadMajorsResponse() {}
		public LoadMajorsResponse(TreeSet<CurriculumInterface.MajorInterface> value) { iValue = value; }
		public TreeSet<CurriculumInterface.MajorInterface> getValue() { return iValue; }
		public void setValue(TreeSet<CurriculumInterface.MajorInterface> value) { iValue = value; }
	}

	public static class LastCurriculaFilterRequest implements GwtRpcRequest<LastCurriculaFilterResponse> {
		public LastCurriculaFilterRequest() {}
	}

	public static class LastCurriculaFilterResponse implements GwtRpcResponse {
		String iValue;
		public LastCurriculaFilterResponse() {}
		public LastCurriculaFilterResponse(String value) { iValue = value; }
		public String getValue() { return iValue; }
		public void setValue(String value) { iValue = value; }
	}

	public static class LoadCurriculumRequest implements GwtRpcRequest<LoadCurriculumResponse> {
		Long iCurriculumId;
		public LoadCurriculumRequest() {}
		public LoadCurriculumRequest(Long curriculumId) { iCurriculumId = curriculumId; }
		public Long getCurriculumId() { return iCurriculumId; }
		public void setCurriculumId(Long curriculumId) { iCurriculumId = curriculumId; }
	}

	public static class LoadCurriculumResponse implements GwtRpcResponse {
		CurriculumInterface iValue;
		public LoadCurriculumResponse() {}
		public LoadCurriculumResponse(CurriculumInterface value) { iValue = value; }
		public CurriculumInterface getValue() { return iValue; }
		public void setValue(CurriculumInterface value) { iValue = value; }
	}


	public static class SaveCurriculumRequest implements GwtRpcRequest<SaveCurriculumResponse> {
		CurriculumInterface iCurriculum;
		public SaveCurriculumRequest() {}
		public SaveCurriculumRequest(CurriculumInterface curriculum) { iCurriculum = curriculum; }
		public CurriculumInterface getCurriculum() { return iCurriculum; }
		public void setCurriculum(CurriculumInterface curriculum) { iCurriculum = curriculum; }
	}

	public static class SaveCurriculumResponse implements GwtRpcResponse {
		Long iValue;
		public SaveCurriculumResponse() {}
		public SaveCurriculumResponse(Long value) { iValue = value; }
		public Long getValue() { return iValue; }
		public void setValue(Long value) { iValue = value; }
	}


	public static class DeleteCurriculumRequest implements GwtRpcRequest<DeleteCurriculumResponse> {
		Long iCurriculumId;
		public DeleteCurriculumRequest() {}
		public DeleteCurriculumRequest(Long curriculumId) { iCurriculumId = curriculumId; }
		public Long getCurriculumId() { return iCurriculumId; }
		public void setCurriculumId(Long curriculumId) { iCurriculumId = curriculumId; }
	}

	public static class DeleteCurriculumResponse implements GwtRpcResponse {
		Boolean iValue;
		public DeleteCurriculumResponse() {}
		public DeleteCurriculumResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}


	public static class DeleteCurriculaRequest implements GwtRpcRequest<DeleteCurriculaResponse> {
		Set<Long> iCurriculumIds;
		public DeleteCurriculaRequest() {}
		public DeleteCurriculaRequest(Set<Long> curriculumIds) { iCurriculumIds = curriculumIds; }
		public Set<Long> getCurriculumIds() { return iCurriculumIds; }
		public void setCurriculumIds(Set<Long> curriculumIds) { iCurriculumIds = curriculumIds; }
	}

	public static class DeleteCurriculaResponse implements GwtRpcResponse {
		Boolean iValue;
		public DeleteCurriculaResponse() {}
		public DeleteCurriculaResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}


	public static class MergeCurriculaRequest implements GwtRpcRequest<MergeCurriculaResponse> {
		Set<Long> iCurriculumIds;
		public MergeCurriculaRequest() {}
		public MergeCurriculaRequest(Set<Long> curriculumIds) { iCurriculumIds = curriculumIds; }
		public Set<Long> getCurriculumIds() { return iCurriculumIds; }
		public void setCurriculumIds(Set<Long> curriculumIds) { iCurriculumIds = curriculumIds; }
	}

	public static class MergeCurriculaResponse implements GwtRpcResponse {
		Boolean iValue;
		public MergeCurriculaResponse() {}
		public MergeCurriculaResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}


	public static class FindCurriculaForACourseRequest implements GwtRpcRequest<FindCurriculaForACourseResponse> {
		String iCourseName;
		public FindCurriculaForACourseRequest() {}
		public FindCurriculaForACourseRequest(String courseName) { iCourseName = courseName; }
		public String getCourseName() { return iCourseName; }
		public void setCourseName(String courseName) { iCourseName = courseName; }
	}

	public static class FindCurriculaForACourseResponse implements GwtRpcResponse {
		TreeSet<CurriculumInterface> iValue;
		public FindCurriculaForACourseResponse() {}
		public FindCurriculaForACourseResponse(TreeSet<CurriculumInterface> value) { iValue = value; }
		public TreeSet<CurriculumInterface> getValue() { return iValue; }
		public void setValue(TreeSet<CurriculumInterface> value) { iValue = value; }
	}


	public static class FindCurriculaForAnInstructionalOfferingRequest implements GwtRpcRequest<FindCurriculaForACourseResponse> {
		Long iOfferingId;
		public FindCurriculaForAnInstructionalOfferingRequest() {}
		public FindCurriculaForAnInstructionalOfferingRequest(Long offeringId) { iOfferingId = offeringId; }
		public Long getOfferingId() { return iOfferingId; }
		public void setOfferingId(Long offeringId) { iOfferingId = offeringId; }
	}

	public static class SaveClassificationsRequest implements GwtRpcRequest<SaveClassificationsResponse> {
		List<CurriculumInterface> iCurricula;
		public SaveClassificationsRequest() {}
		public SaveClassificationsRequest(List<CurriculumInterface> curricula) { iCurricula = curricula; }
		public List<CurriculumInterface> getCurricula() { return iCurricula; }
		public void setCurricula(List<CurriculumInterface> curricula) { iCurricula = curricula; }
	}

	public static class SaveClassificationsResponse implements GwtRpcResponse {
		Boolean iValue;
		public SaveClassificationsResponse() {}
		public SaveClassificationsResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}
		
	public static class ListCourseOfferingsRequest implements GwtRpcRequest<ListCourseOfferingsResponse> {
		String iQuery;
		Integer iLimit;
		boolean iIncludeNotOffered;
		boolean iCheckDepartment;
		public ListCourseOfferingsRequest() {}
		public ListCourseOfferingsRequest(String query, Integer limit, boolean includeNotOffered, boolean checkDepartment) {
			iQuery = query; iLimit = limit; iIncludeNotOffered = includeNotOffered; iCheckDepartment = checkDepartment;
		}
		public String getQuery() { return iQuery; }
		public void setQuery(String query) { iQuery = query; }
		public Integer getLimit() { return iLimit; }
		public void setLimit(Integer limit) { iLimit = limit; }
		public boolean getIncludeNotOffered() { return iIncludeNotOffered; }
		public void setIncludeNotOffered(boolean includeNotOffered) { iIncludeNotOffered = includeNotOffered; }
		public boolean getCheckDepartment() { return iCheckDepartment; }
		public void setCheckDepartment(String query, Integer limit, boolean includeNotOffered, boolean checkDepartment) { iCheckDepartment = checkDepartment; }
	}

	public static class ListCourseOfferingsResponse implements GwtRpcResponse {
		Collection<ClassAssignmentInterface.CourseAssignment> iValue;
		public ListCourseOfferingsResponse() {}
		public ListCourseOfferingsResponse(Collection<ClassAssignmentInterface.CourseAssignment> value) { iValue = value; }
		public Collection<ClassAssignmentInterface.CourseAssignment> getValue() { return iValue; }
		public void setValue(Collection<ClassAssignmentInterface.CourseAssignment> value) { iValue = value; }
	}

	public static class RetrieveCourseDetailsRequest implements GwtRpcRequest<RetrieveCourseDetailsResponse> {
		String iCourse;
		public RetrieveCourseDetailsRequest() {}
		public RetrieveCourseDetailsRequest(String course) { iCourse = course; }
		public String getCourse() { return iCourse; }
		public void setCourse(String course) { iCourse = course; }
	}

	public static class RetrieveCourseDetailsResponse implements GwtRpcResponse {
		String iValue;
		public RetrieveCourseDetailsResponse() {}
		public RetrieveCourseDetailsResponse(String value) { iValue = value; }
		public String getValue() { return iValue; }
		public void setValue(String value) { iValue = value; }
	}


	public static class ListClassesRequest implements GwtRpcRequest<ListClassesResponse> {
		String iCourse;
		public ListClassesRequest() {}
		public ListClassesRequest(String course) { iCourse = course; }
		public String getCourse() { return iCourse; }
		public void setCourse(String course) { iCourse = course; }
	}

	public static class ListClassesResponse implements GwtRpcResponse {
		Collection<ClassAssignmentInterface.ClassAssignment> iValue;
		public ListClassesResponse() {}
		public ListClassesResponse(Collection<ClassAssignmentInterface.ClassAssignment> value) { iValue = value; }
		public Collection<ClassAssignmentInterface.ClassAssignment> getValue() { return iValue; }
		public void setValue(Collection<ClassAssignmentInterface.ClassAssignment> value) { iValue = value; }
	}


	public static class GetCourseWidthRequest implements GwtRpcRequest<GetCourseWidthResponse> {
		public GetCourseWidthRequest() {}
	}

	public static class GetCourseWidthResponse implements GwtRpcResponse {
		String iValue;
		public GetCourseWidthResponse() {}
		public GetCourseWidthResponse(String value) { iValue = value; }
		public String getValue() { return iValue; }
		public void setValue(String value) { iValue = value; }
	}

	public static class CanAddCurriculumRequest implements GwtRpcRequest<CanAddCurriculumResponse> {
		public CanAddCurriculumRequest() {}
	}

	public static class CanAddCurriculumResponse implements GwtRpcResponse {
		Boolean iValue;
		public CanAddCurriculumResponse() {}
		public CanAddCurriculumResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}

	public static class IsAdminRequest implements GwtRpcRequest<IsAdminResponse> {
		public IsAdminRequest() {}
	}

	public static class IsAdminResponse implements GwtRpcResponse {
		Boolean iValue;
		public IsAdminResponse() {}
		public IsAdminResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}

	public static class MakeupCurriculaFromLastLikeDemandsRequest implements GwtRpcRequest<MakeupCurriculaFromLastLikeDemandsResponse> {
		boolean iLastLike;
		public MakeupCurriculaFromLastLikeDemandsRequest() {}
		public MakeupCurriculaFromLastLikeDemandsRequest(boolean lastLike) { iLastLike = lastLike; }
		public boolean getLastLike() { return iLastLike; }
		public void setLastLike(boolean lastLike) { iLastLike = lastLike; }
	}

	public static class MakeupCurriculaFromLastLikeDemandsResponse implements GwtRpcResponse {
		Boolean iValue;
		public MakeupCurriculaFromLastLikeDemandsResponse() {}
		public MakeupCurriculaFromLastLikeDemandsResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}


	public static class UpdateCurriculaByProjectionsRequest implements GwtRpcRequest<UpdateCurriculaByProjectionsResponse> {
		Set<Long> iCurriculumIds;
		boolean iUpdateCurriculumCourses;
		public UpdateCurriculaByProjectionsRequest() {}
		public UpdateCurriculaByProjectionsRequest(Set<Long> curriculumIds, boolean updateCurriculumCourses) { iCurriculumIds = curriculumIds; iUpdateCurriculumCourses = updateCurriculumCourses; }
		public Set<Long> getCurriculumIds() { return iCurriculumIds; }
		public void setCurriculumIds(Set<Long> curriculumIds) { iCurriculumIds = curriculumIds; }
		public boolean getUpdateCurriculumCourses() { return iUpdateCurriculumCourses; }
		public void setUpdateCurriculumCourses(boolean updateCurriculumCourses) { iUpdateCurriculumCourses = updateCurriculumCourses; }
	}

	public static class UpdateCurriculaByProjectionsResponse implements GwtRpcResponse {
		Boolean iValue;
		public UpdateCurriculaByProjectionsResponse() {}
		public UpdateCurriculaByProjectionsResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}

	public static class PopulateCourseProjectedDemandsRequest implements GwtRpcRequest<PopulateCourseProjectedDemandsResponse> {
		boolean iIncludeOtherStudents;
		Long iOfferingId = null;
		public PopulateCourseProjectedDemandsRequest() {}
		public PopulateCourseProjectedDemandsRequest(boolean includeOtherStudents) { iIncludeOtherStudents = includeOtherStudents; }
		public PopulateCourseProjectedDemandsRequest(boolean includeOtherStudents, Long offeringId) { iIncludeOtherStudents = includeOtherStudents; iOfferingId = offeringId; }
		public boolean getIncludeOtherStudents() { return iIncludeOtherStudents; }
		public void setIncludeOtherStudents(boolean includeOtherStudents) { iIncludeOtherStudents = includeOtherStudents; }
		public Long getOfferingId() { return iOfferingId; }
		public void setOfferingId(Long offeringId) { iOfferingId = offeringId; }
	}

	public static class PopulateCourseProjectedDemandsResponse implements GwtRpcResponse {
		Boolean iValue;
		public PopulateCourseProjectedDemandsResponse() {}
		public PopulateCourseProjectedDemandsResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}

		
	public static class LoadProjectionRulesRequest implements GwtRpcRequest<LoadProjectionRulesResponse> {
		public LoadProjectionRulesRequest() {}
	}

	public static class LoadProjectionRulesResponse implements GwtRpcResponse {
		HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> iValue;
		public LoadProjectionRulesResponse() {}
		public LoadProjectionRulesResponse(HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> value) { iValue = value; }
		public HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> getValue() { return iValue; }
		public void setValue(HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> value) { iValue = value; }
	}

	public static class SaveProjectionRulesRequest implements GwtRpcRequest<SaveProjectionRulesResponse> {
		HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> iRules;
		public SaveProjectionRulesRequest() {}
		public SaveProjectionRulesRequest(HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> rules) { iRules = rules; }
		public HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> getRules() { return iRules; }
		public void setRules(HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> rules) { iRules = rules; }
	}

	public static class SaveProjectionRulesResponse implements GwtRpcResponse {
		Boolean iValue;
		public SaveProjectionRulesResponse() {}
		public SaveProjectionRulesResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}

	public static class CanEditProjectionRulesRequest implements GwtRpcRequest<CanEditProjectionRulesResponse> {
		public CanEditProjectionRulesRequest() {}
	}

	public static class CanEditProjectionRulesResponse implements GwtRpcResponse {
		Boolean iValue;
		public CanEditProjectionRulesResponse() {}
		public CanEditProjectionRulesResponse(Boolean value) { iValue = value; }
		public Boolean getValue() { return iValue; }
		public void setValue(Boolean value) { iValue = value; }
	}

	public static class LoadTemplateRequest implements GwtRpcRequest<LoadTemplateResponse> {
		Long iAcadAreaId;
		List<Long> iMajors;
		public LoadTemplateRequest() {}
		public LoadTemplateRequest(Long acadAreaId, List<Long> majors) { iAcadAreaId = acadAreaId; iMajors = majors; }
		public Long getAcadAreaId() { return iAcadAreaId; }
		public void setAcadAreaId(Long acadAreaId) { iAcadAreaId = acadAreaId; }
		public List<Long> getMajors() { return iMajors; }
		public void setMajors(List<Long> majors) { iMajors = majors; }
	}

	public static class LoadTemplateResponse implements GwtRpcResponse {
		CurriculumInterface iValue;
		public LoadTemplateResponse() {}
		public LoadTemplateResponse(CurriculumInterface value) { iValue = value; }
		public CurriculumInterface getValue() { return iValue; }
		public void setValue(CurriculumInterface value) { iValue = value; }
	}
}

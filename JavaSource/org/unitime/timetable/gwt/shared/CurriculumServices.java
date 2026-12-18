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
import org.unitime.timetable.gwt.command.client.GwtRpcResp;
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

	public static class FindCurriculaResponse extends GwtRpcResp<TreeSet<CurriculumInterface>> {}


	public static class LoadClassificationsRequest implements GwtRpcRequest<LoadClassificationsResponse> {
		List<Long> iCurriculumIds;
		public LoadClassificationsRequest() {}
		public LoadClassificationsRequest(List<Long> curriculumIds) { iCurriculumIds = curriculumIds; }
		public List<Long> getCurriculumIds() { return iCurriculumIds; }
		public void setCurriculumIds(List<Long> curriculumIds) { iCurriculumIds = curriculumIds; }
	}

	public static class LoadClassificationsResponse extends GwtRpcResp<List<CurriculumInterface.CurriculumClassificationInterface>> {}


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

	public static class ComputeEnrollmentsAndLastLikesResponse extends GwtRpcResp<HashMap<String, CurriculumInterface.CurriculumStudentsInterface[]>> {}

	public static class LoadAcademicAreasRequest implements GwtRpcRequest<LoadAcademicAreasResponse> {
		public LoadAcademicAreasRequest() {}
	}

	public static class LoadAcademicAreasResponse extends GwtRpcResp<TreeSet<CurriculumInterface.AcademicAreaInterface>> {}

	public static class LoadAcademicClassificationsRequest implements GwtRpcRequest<LoadAcademicClassificationsResponse> {
		public LoadAcademicClassificationsRequest() {}
	}

	public static class LoadAcademicClassificationsResponse extends GwtRpcResp<TreeSet<CurriculumInterface.AcademicClassificationInterface>> {}

	public static class LoadDepartmentsRequest implements GwtRpcRequest<LoadDepartmentsResponse> {
		public LoadDepartmentsRequest() {}
	}

	public static class LoadDepartmentsResponse extends GwtRpcResp<TreeSet<CurriculumInterface.DepartmentInterface>> {}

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

	public static class LoadMajorsResponse extends GwtRpcResp<TreeSet<CurriculumInterface.MajorInterface>> {}

	public static class LastCurriculaFilterRequest implements GwtRpcRequest<LastCurriculaFilterResponse> {
		public LastCurriculaFilterRequest() {}
	}

	public static class LastCurriculaFilterResponse extends GwtRpcResp<String> {}

	public static class LoadCurriculumRequest implements GwtRpcRequest<LoadCurriculumResponse> {
		Long iCurriculumId;
		public LoadCurriculumRequest() {}
		public LoadCurriculumRequest(Long curriculumId) { iCurriculumId = curriculumId; }
		public Long getCurriculumId() { return iCurriculumId; }
		public void setCurriculumId(Long curriculumId) { iCurriculumId = curriculumId; }
	}

	public static class LoadCurriculumResponse extends GwtRpcResp<CurriculumInterface> {}


	public static class SaveCurriculumRequest implements GwtRpcRequest<SaveCurriculumResponse> {
		CurriculumInterface iCurriculum;
		public SaveCurriculumRequest() {}
		public SaveCurriculumRequest(CurriculumInterface curriculum) { iCurriculum = curriculum; }
		public CurriculumInterface getCurriculum() { return iCurriculum; }
		public void setCurriculum(CurriculumInterface curriculum) { iCurriculum = curriculum; }
	}

	public static class SaveCurriculumResponse extends GwtRpcResp<Long> {}


	public static class DeleteCurriculumRequest implements GwtRpcRequest<DeleteCurriculumResponse> {
		Long iCurriculumId;
		public DeleteCurriculumRequest() {}
		public DeleteCurriculumRequest(Long curriculumId) { iCurriculumId = curriculumId; }
		public Long getCurriculumId() { return iCurriculumId; }
		public void setCurriculumId(Long curriculumId) { iCurriculumId = curriculumId; }
	}

	public static class DeleteCurriculumResponse extends GwtRpcResp<Boolean> {}


	public static class DeleteCurriculaRequest implements GwtRpcRequest<DeleteCurriculaResponse> {
		Set<Long> iCurriculumIds;
		public DeleteCurriculaRequest() {}
		public DeleteCurriculaRequest(Set<Long> curriculumIds) { iCurriculumIds = curriculumIds; }
		public Set<Long> getCurriculumIds() { return iCurriculumIds; }
		public void setCurriculumIds(Set<Long> curriculumIds) { iCurriculumIds = curriculumIds; }
	}

	public static class DeleteCurriculaResponse extends GwtRpcResp<Boolean> {}


	public static class MergeCurriculaRequest implements GwtRpcRequest<MergeCurriculaResponse> {
		Set<Long> iCurriculumIds;
		public MergeCurriculaRequest() {}
		public MergeCurriculaRequest(Set<Long> curriculumIds) { iCurriculumIds = curriculumIds; }
		public Set<Long> getCurriculumIds() { return iCurriculumIds; }
		public void setCurriculumIds(Set<Long> curriculumIds) { iCurriculumIds = curriculumIds; }
	}

	public static class MergeCurriculaResponse extends GwtRpcResp<Boolean> {}


	public static class FindCurriculaForACourseRequest implements GwtRpcRequest<FindCurriculaForACourseResponse> {
		String iCourseName;
		public FindCurriculaForACourseRequest() {}
		public FindCurriculaForACourseRequest(String courseName) { iCourseName = courseName; }
		public String getCourseName() { return iCourseName; }
		public void setCourseName(String courseName) { iCourseName = courseName; }
	}

	public static class FindCurriculaForACourseResponse extends GwtRpcResp<TreeSet<CurriculumInterface>> {}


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

	public static class SaveClassificationsResponse extends GwtRpcResp<Boolean> {}
		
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

	public static class ListCourseOfferingsResponse extends GwtRpcResp<Collection<ClassAssignmentInterface.CourseAssignment>> {}

	public static class RetrieveCourseDetailsRequest implements GwtRpcRequest<RetrieveCourseDetailsResponse> {
		String iCourse;
		public RetrieveCourseDetailsRequest() {}
		public RetrieveCourseDetailsRequest(String course) { iCourse = course; }
		public String getCourse() { return iCourse; }
		public void setCourse(String course) { iCourse = course; }
	}

	public static class RetrieveCourseDetailsResponse extends GwtRpcResp<String> {}


	public static class ListClassesRequest implements GwtRpcRequest<ListClassesResponse> {
		String iCourse;
		public ListClassesRequest() {}
		public ListClassesRequest(String course) { iCourse = course; }
		public String getCourse() { return iCourse; }
		public void setCourse(String course) { iCourse = course; }
	}

	public static class ListClassesResponse extends GwtRpcResp<Collection<ClassAssignmentInterface.ClassAssignment>> {}


	public static class GetCourseWidthRequest implements GwtRpcRequest<GetCourseWidthResponse> {
		public GetCourseWidthRequest() {}
	}

	public static class GetCourseWidthResponse extends GwtRpcResp<String> {}

	public static class CanAddCurriculumRequest implements GwtRpcRequest<CanAddCurriculumResponse> {
		public CanAddCurriculumRequest() {}
	}

	public static class CanAddCurriculumResponse extends GwtRpcResp<Boolean> {}

	public static class IsAdminRequest implements GwtRpcRequest<IsAdminResponse> {
		public IsAdminRequest() {}
	}

	public static class IsAdminResponse extends GwtRpcResp<Boolean> {}

	public static class MakeupCurriculaFromLastLikeDemandsRequest implements GwtRpcRequest<MakeupCurriculaFromLastLikeDemandsResponse> {
		boolean iLastLike;
		public MakeupCurriculaFromLastLikeDemandsRequest() {}
		public MakeupCurriculaFromLastLikeDemandsRequest(boolean lastLike) { iLastLike = lastLike; }
		public boolean getLastLike() { return iLastLike; }
		public void setLastLike(boolean lastLike) { iLastLike = lastLike; }
	}

	public static class MakeupCurriculaFromLastLikeDemandsResponse extends GwtRpcResp<Boolean> {}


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

	public static class UpdateCurriculaByProjectionsResponse extends GwtRpcResp<Boolean> {}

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

	public static class PopulateCourseProjectedDemandsResponse extends GwtRpcResp<Boolean> {}

		
	public static class LoadProjectionRulesRequest implements GwtRpcRequest<LoadProjectionRulesResponse> {
		public LoadProjectionRulesRequest() {}
	}

	public static class LoadProjectionRulesResponse extends GwtRpcResp<HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>>> {}

	public static class SaveProjectionRulesRequest implements GwtRpcRequest<SaveProjectionRulesResponse> {
		HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> iRules;
		public SaveProjectionRulesRequest() {}
		public SaveProjectionRulesRequest(HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> rules) { iRules = rules; }
		public HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> getRules() { return iRules; }
		public void setRules(HashMap<AcademicAreaInterface, HashMap<MajorInterface, HashMap<AcademicClassificationInterface, Number[]>>> rules) { iRules = rules; }
	}

	public static class SaveProjectionRulesResponse extends GwtRpcResp<Boolean> {}

	public static class CanEditProjectionRulesRequest implements GwtRpcRequest<CanEditProjectionRulesResponse> {
		public CanEditProjectionRulesRequest() {}
	}

	public static class CanEditProjectionRulesResponse extends GwtRpcResp<Boolean> {}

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

	public static class LoadTemplateResponse extends GwtRpcResp<CurriculumInterface> {}
}

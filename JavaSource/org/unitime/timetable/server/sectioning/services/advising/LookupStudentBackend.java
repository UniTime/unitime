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

import java.util.TreeSet;

import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.WaitListMode;
import org.unitime.timetable.gwt.shared.SectioningServices.LookupStudentRequest;
import org.unitime.timetable.model.Advisor;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentAccomodation;
import org.unitime.timetable.model.StudentAreaClassificationMajor;
import org.unitime.timetable.model.StudentAreaClassificationMinor;
import org.unitime.timetable.model.StudentGroup;
import org.unitime.timetable.model.StudentSectioningStatus;
import org.unitime.timetable.model.StudentSectioningStatus.Option;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.custom.CustomStudentEnrollmentHolder;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;
import org.unitime.timetable.util.NameFormat;

@GwtRpcImplements(LookupStudentRequest.class)
public class LookupStudentBackend extends SectioningBackend implements GwtRpcImplementation<LookupStudentRequest, ClassAssignmentInterface.Student> {
	@Override
	public ClassAssignmentInterface.Student execute(LookupStudentRequest request, SessionContext context) {
		if (request.getStudentId() != null)
			return lookupStudent(request.getOnline(), request.getStudentId());
		else
			return lookupStudent(request.getOnline(), request.getStudentExternalId());
	}
	
	protected ClassAssignmentInterface.Student lookupStudent(boolean online, String studentId) throws SectioningException, PageAccessException {
		if (getSessionContext().getUser() == null || getSessionContext().getUser().getCurrentAcademicSessionId() == null) return null;
		Student student = Student.findByExternalId(getSessionContext().getUser().getCurrentAcademicSessionId(), studentId);
		if (student == null) return null;
		getSessionContext().checkPermission(student, Right.StudentEnrollments);
		ClassAssignmentInterface.Student st = new ClassAssignmentInterface.Student();
		st.setId(student.getUniqueId());
		st.setSessionId(getSessionContext().getUser().getCurrentAcademicSessionId());
		st.setExternalId(student.getExternalUniqueId());
		st.setCanShowExternalId(getSessionContext().hasPermission(Right.EnrollmentsShowExternalId));
		st.setCanRegister(getSessionContext().hasPermission(Right.CourseRequests) && getSessionContext().hasPermission(student, Right.StudentSchedulingCanRegister));
		st.setCanUseAssistant(online
				? getSessionContext().hasPermission(Right.SchedulingAssistant) && getSessionContext().hasPermission(student, Right.StudentSchedulingCanEnroll)
				: getStudentSolver() != null);
		st.setName(student.getName(ApplicationProperty.OnlineSchedulingStudentNameFormat.value()));
		StudentSectioningStatus status = student.getEffectiveStatus();
		if (CustomStudentEnrollmentHolder.isAllowWaitListing() && (status == null || status.hasOption(Option.waitlist))) {
			st.setWaitListMode(WaitListMode.WaitList);
		} else if (status != null && status.hasOption(Option.nosubs)) {
			st.setWaitListMode(WaitListMode.NoSubs);
		} else {
			st.setWaitListMode(WaitListMode.None);
		}
		for (StudentAreaClassificationMajor acm: new TreeSet<StudentAreaClassificationMajor>(student.getAreaClasfMajors())) {
			st.addArea(acm.getAcademicArea().getAcademicAreaAbbreviation(), acm.getAcademicArea().getTitle());
			st.addClassification(acm.getAcademicClassification().getCode(), acm.getAcademicClassification().getName());
			st.addMajor(acm.getMajor().getCode(), acm.getMajor().getName());
			st.addConcentration(acm.getConcentration() == null ? null : acm.getConcentration().getCode(), acm.getConcentration() == null ? null : acm.getConcentration().getName());
			st.addDegree(acm.getDegree() == null ? null : acm.getDegree().getReference(), acm.getDegree() == null ? null : acm.getDegree().getLabel());
			st.addProgram(acm.getProgram() == null ? null : acm.getProgram().getReference(), acm.getProgram() == null ? null : acm.getProgram().getLabel());
			st.addCampus(acm.getCampus() == null ? null : acm.getCampus().getReference(), acm.getCampus() == null ? null : acm.getCampus().getLabel());
		}
		st.setDefaultCampus(student.getSession().getAcademicInitiative());
		for (StudentAreaClassificationMinor acm: new TreeSet<StudentAreaClassificationMinor>(student.getAreaClasfMinors())) {
			st.addMinor(acm.getMinor().getCode(), acm.getMinor().getName());
		}
		for (StudentGroup g: student.getGroups()) {
			if (g.getType() == null)
				st.addGroup(g.getGroupAbbreviation(), g.getGroupName());
			else
				st.addGroup(g.getType().getReference(), g.getGroupAbbreviation(), g.getGroupName());
		}
		for (StudentAccomodation a: student.getAccomodations()) {
			st.addAccommodation(a.getAbbreviation(), a.getName());
		}
		for (Advisor a: student.getAdvisors()) {
			if (a.getLastName() != null)
				st.addAdvisor(NameFormat.fromReference(ApplicationProperty.OnlineSchedulingInstructorNameFormat.value()).format(a));
		}
		return st;
	}
	
	protected ClassAssignmentInterface.Student lookupStudent(boolean online, Long studentId) throws SectioningException, PageAccessException {
		if (getSessionContext().getUser() == null || getSessionContext().getUser().getCurrentAcademicSessionId() == null) return null;
		Student student = StudentDAO.getInstance().get(studentId);
		if (student == null) return null;
		getSessionContext().checkPermission(student, Right.StudentEnrollments);
		ClassAssignmentInterface.Student st = new ClassAssignmentInterface.Student();
		st.setId(student.getUniqueId());
		st.setSessionId(getSessionContext().getUser().getCurrentAcademicSessionId());
		st.setExternalId(student.getExternalUniqueId());
		st.setCanShowExternalId(getSessionContext().hasPermission(Right.EnrollmentsShowExternalId));
		st.setCanRegister(getSessionContext().hasPermission(Right.CourseRequests) && getSessionContext().hasPermission(student, Right.StudentSchedulingCanRegister));
		st.setCanUseAssistant(online
				? getSessionContext().hasPermission(Right.SchedulingAssistant) && getSessionContext().hasPermission(student, Right.StudentSchedulingCanEnroll)
				: getStudentSolver() != null);
		st.setName(student.getName(ApplicationProperty.OnlineSchedulingStudentNameFormat.value()));
		StudentSectioningStatus status = student.getEffectiveStatus();
		if (CustomStudentEnrollmentHolder.isAllowWaitListing() && (status == null || status.hasOption(Option.waitlist))) {
			st.setWaitListMode(WaitListMode.WaitList);
		} else if (status != null && status.hasOption(Option.nosubs)) {
			st.setWaitListMode(WaitListMode.NoSubs);
		} else {
			st.setWaitListMode(WaitListMode.None);
		}
		for (StudentAreaClassificationMajor acm: new TreeSet<StudentAreaClassificationMajor>(student.getAreaClasfMajors())) {
			st.addArea(acm.getAcademicArea().getAcademicAreaAbbreviation(), acm.getAcademicArea().getTitle());
			st.addClassification(acm.getAcademicClassification().getCode(), acm.getAcademicClassification().getName());
			st.addMajor(acm.getMajor().getCode(), acm.getMajor().getName());
			st.addConcentration(acm.getConcentration() == null ? null : acm.getConcentration().getCode(), acm.getConcentration() == null ? null : acm.getConcentration().getName());
			st.addDegree(acm.getDegree() == null ? null : acm.getDegree().getReference(), acm.getDegree() == null ? null : acm.getDegree().getLabel());
			st.addProgram(acm.getProgram() == null ? null : acm.getProgram().getReference(), acm.getProgram() == null ? null : acm.getProgram().getLabel());
			st.addCampus(acm.getCampus() == null ? null : acm.getCampus().getReference(), acm.getCampus() == null ? null : acm.getCampus().getLabel());
		}
		st.setDefaultCampus(student.getSession().getAcademicInitiative());
		for (StudentAreaClassificationMinor acm: new TreeSet<StudentAreaClassificationMinor>(student.getAreaClasfMinors())) {
			st.addMinor(acm.getMinor().getCode(), acm.getMinor().getName());
		}
		for (StudentGroup g: student.getGroups()) {
			if (g.getType() == null)
				st.addGroup(g.getGroupAbbreviation(), g.getGroupName());
			else
				st.addGroup(g.getType().getReference(), g.getGroupAbbreviation(), g.getGroupName());
		}
		for (StudentAccomodation a: student.getAccomodations()) {
			st.addAccommodation(a.getAbbreviation(), a.getName());
		}
		for (Advisor a: student.getAdvisors()) {
			if (a.getLastName() != null)
				st.addAdvisor(NameFormat.fromReference(ApplicationProperty.OnlineSchedulingInstructorNameFormat.value()).format(a));
		}
		st.setCanSelect(
				getSessionContext().hasPermission(student.getSession(), Right.AdvisorCourseRequests) ||
				getSessionContext().hasPermission(student.getSession(), Right.StudentSchedulingEmailStudent));
		return st;
	}
}
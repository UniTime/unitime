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
package org.unitime.timetable.server.curricula;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.TreeSet;

import org.springframework.security.access.prepost.PreAuthorize;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.CurriculumInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicAreaInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.AcademicClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CourseInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumClassificationInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumCourseGroupInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CurriculumCourseInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.MajorInterface;
import org.unitime.timetable.gwt.shared.CurriculumServices.LoadTemplateRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.LoadTemplateResponse;
import org.unitime.timetable.model.AcademicArea;
import org.unitime.timetable.model.Curriculum;
import org.unitime.timetable.model.CurriculumClassification;
import org.unitime.timetable.model.CurriculumCourse;
import org.unitime.timetable.model.CurriculumCourseGroup;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.dao.AcademicAreaDAO;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.model.dao.PosMajorDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.util.Constants;

@GwtRpcImplements(LoadTemplateRequest.class)
public class LoadTemplateBackend extends CurriculumBackend implements GwtRpcImplementation<LoadTemplateRequest, LoadTemplateResponse> {
	@Override
	@PreAuthorize("checkPermission('CurriculumView')")
	public LoadTemplateResponse execute(LoadTemplateRequest request, SessionContext context) {
		try {
			Long acadAreaId = request.getAcadAreaId();
			List<Long> majors = request.getMajors();
			sLog.debug("loadTemplate(acadAreaId=" + acadAreaId + ", majors= " + majors + ")");
			Long s0 = System.currentTimeMillis();

			Long sessionId = getAcademicSessionId(context);
			TreeSet<AcademicClassificationInterface> academicClassifications = loadAcademicClassifications(sessionId);
			Hashtable<Long, Integer> classifications = new Hashtable<Long, Integer>();
			int idx = 0;
			for (AcademicClassificationInterface clasf: academicClassifications) {
				classifications.put(clasf.getId(), idx++);
			}
			
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			boolean hasSnapshotData = hasSnapshotData(hibSession, sessionId);
			try {
				AcademicArea acadArea = AcademicAreaDAO.getInstance().get(acadAreaId, hibSession);
				
				List<PosMajor> posMajors = new ArrayList<PosMajor>();
				for (Long majorId: majors) {
					posMajors.add(PosMajorDAO.getInstance().get(majorId,hibSession));
				}
				
				CurriculumInterface curriculumIfc = new CurriculumInterface();
				AcademicAreaInterface areaIfc = new AcademicAreaInterface();
				areaIfc.setId(acadArea.getUniqueId());
				areaIfc.setAbbv(acadArea.getAcademicAreaAbbreviation());
				areaIfc.setName(Constants.curriculaToInitialCase(acadArea.getTitle()));
				curriculumIfc.setAcademicArea(areaIfc);
				curriculumIfc.setEditable(true);
				for (Long majorId: majors) {
					PosMajor major = PosMajorDAO.getInstance().get(majorId, hibSession);
					MajorInterface majorIfc = new MajorInterface();
					majorIfc.setId(major.getUniqueId());
					majorIfc.setCode(major.getCode());
					majorIfc.setName(Constants.curriculaToInitialCase(major.getName()));
					curriculumIfc.addMajor(majorIfc);
				}
				
				for (AcademicClassificationInterface clasf: academicClassifications) {
					CurriculumClassificationInterface clasfIfc = new CurriculumClassificationInterface();
					clasfIfc.setName(clasf.getCode());
					clasfIfc.setSessionHasSnapshotData(hasSnapshotData);
					AcademicClassificationInterface acadClasfIfc = new AcademicClassificationInterface();
					acadClasfIfc.setId(clasf.getId());
					acadClasfIfc.setName(clasf.getName());
					acadClasfIfc.setCode(clasf.getCode());
					clasfIfc.setAcademicClassification(acadClasfIfc);
					curriculumIfc.addClassification(clasfIfc);
				}

				Hashtable<Long, CurriculumCourseGroupInterface> groups = new Hashtable<Long, CurriculumInterface.CurriculumCourseGroupInterface>();
				
				List<Curriculum> curricula = new ArrayList<Curriculum>();
				curricula.addAll(hibSession.createQuery(
						"select distinct x from Curriculum x where x.academicArea.uniqueId = :acadAreaId and x.majors is empty", Curriculum.class)
						.setParameter("acadAreaId", acadAreaId).setCacheable(true).list());
				if (!majors.isEmpty())
					curricula.addAll(hibSession.createQuery(
							"select distinct x from Curriculum x inner join x.majors m where " +
							"x.academicArea.uniqueId = :acadAreaId and m.uniqueId in :majorIds", Curriculum.class)
							.setParameter("acadAreaId", acadAreaId).setParameterList("majorIds", majors).setCacheable(true).list());
				
				for (Curriculum x: curricula) {
					if (x.getMajors().size() > 1) continue;
					String template = x.getAcademicArea().getAcademicAreaAbbreviation();
					String groupPrefix = x.getAcademicArea().getAcademicAreaAbbreviation() + " ";
					for (PosMajor major: x.getMajors()) {
						groupPrefix = major.getCode() + " ";
						template = major.getCode();
					}
					for (CurriculumClassification clasf: x.getClassifications()) {
						CurriculumClassificationInterface clasfIfc = curriculumIfc.getClassification(clasf.getAcademicClassification().getUniqueId());
						clasfIfc.setExpected(0);
						if (hasSnapshotData) {
							clasfIfc.setSnapshotExpected(0);
						} else {
							clasfIfc.setSnapshotExpected(null);
						}
						idx = classifications.get(clasf.getAcademicClassification().getUniqueId());
						for (CurriculumCourse course: clasf.getCourses()) {
							CourseInterface courseIfc = curriculumIfc.getCourse(course.getCourse().getUniqueId());
							if (courseIfc == null) {
								courseIfc = new CourseInterface();
								courseIfc.setId(course.getCourse().getUniqueId());
								courseIfc.setCourseName(course.getCourse().getCourseName());
								curriculumIfc.addCourse(courseIfc);
							}
							CurriculumCourseInterface curCourseIfc = courseIfc.getCurriculumCourse(idx);
							if (curCourseIfc == null) {
								curCourseIfc = new CurriculumCourseInterface();
								curCourseIfc.setCourseOfferingId(course.getCourse().getUniqueId());
								curCourseIfc.setCourseName(course.getCourse().getCourseName());
								curCourseIfc.setDefaultShare(course.getPercShare());
								curCourseIfc.setSessionHasSnapshotData(hasSnapshotData);
								if (hasSnapshotData){
									curCourseIfc.setDefaultSnapshotShare(course.getSnapshotPercShare());
								}
								courseIfc.setCurriculumCourse(idx, curCourseIfc);
								curCourseIfc.addTemplate(template);
							} else {
								if (course.getPercShare() >= curCourseIfc.getDefaultShare()) {
									curCourseIfc.setDefaultShare(course.getPercShare());
									curCourseIfc.addTemplate(template);
								}
								if (hasSnapshotData && course.getSnapshotPercShare() != null && course.getSnapshotPercShare() >= curCourseIfc.getDefaultSnapshotShare()) {
									curCourseIfc.setDefaultSnapshotShare(course.getSnapshotPercShare());
									curCourseIfc.addTemplate(template);
								}
							}
							for (CurriculumCourseGroup group: course.getGroups()) {
								CurriculumCourseGroupInterface g = groups.get(group.getUniqueId());
								if (g == null) {
									g = new CurriculumCourseGroupInterface();
									g.setName(groupPrefix + group.getName());
									g.setType(group.getType());
									g.setColor(group.getColor());
									g.setEditable(false);
									groups.put(group.getUniqueId(), g);
								}
								courseIfc.addGroup(g);
							}
						}
					}
				}
				
				sLog.debug("Computed 1 template (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
				return new LoadTemplateResponse().forValue(curriculumIfc);
			} finally {
				hibSession.close();
			}
		} catch (PageAccessException e) {
			throw e;
		} catch (CurriculaException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new CurriculaException(e.getMessage());
		}
	}
}
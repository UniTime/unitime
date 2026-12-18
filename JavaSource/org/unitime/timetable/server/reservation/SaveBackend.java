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
package org.unitime.timetable.server.reservation;

import java.util.HashSet;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.parameters.P;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.ReservationException;
import org.unitime.timetable.gwt.shared.ReservationInterface;
import org.unitime.timetable.gwt.shared.ReservationServices.SaveRequest;
import org.unitime.timetable.gwt.shared.ReservationServices.SaveResponse;
import org.unitime.timetable.interfaces.ExternalCourseOfferingReservationEditAction;
import org.unitime.timetable.model.AcademicArea;
import org.unitime.timetable.model.AcademicClassification;
import org.unitime.timetable.model.ChangeLog;
import org.unitime.timetable.model.Class_;
import org.unitime.timetable.model.CourseReservation;
import org.unitime.timetable.model.CurriculumOverrideReservation;
import org.unitime.timetable.model.CurriculumReservation;
import org.unitime.timetable.model.GroupOverrideReservation;
import org.unitime.timetable.model.IndividualOverrideReservation;
import org.unitime.timetable.model.IndividualReservation;
import org.unitime.timetable.model.InstrOfferingConfig;
import org.unitime.timetable.model.InstructionalOffering;
import org.unitime.timetable.model.LearningCommunityReservation;
import org.unitime.timetable.model.OverrideReservation;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.PosMajorConcentration;
import org.unitime.timetable.model.PosMinor;
import org.unitime.timetable.model.Reservation;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentGroupReservation;
import org.unitime.timetable.model.StudentSectioningQueue;
import org.unitime.timetable.model.UniversalOverrideReservation;
import org.unitime.timetable.model.dao.AcademicAreaDAO;
import org.unitime.timetable.model.dao.AcademicClassificationDAO;
import org.unitime.timetable.model.dao.Class_DAO;
import org.unitime.timetable.model.dao.CourseOfferingDAO;
import org.unitime.timetable.model.dao.InstrOfferingConfigDAO;
import org.unitime.timetable.model.dao.InstructionalOfferingDAO;
import org.unitime.timetable.model.dao.PosMajorConcentrationDAO;
import org.unitime.timetable.model.dao.PosMajorDAO;
import org.unitime.timetable.model.dao.PosMinorDAO;
import org.unitime.timetable.model.dao.ReservationDAO;
import org.unitime.timetable.model.dao.StudentGroupDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.UserContext;

@GwtRpcImplements(SaveRequest.class)
public class SaveBackend extends ReservationBackend implements GwtRpcImplementation<SaveRequest, SaveResponse> {
	@Override
	@PreAuthorize("(#request.reservation.id != null and checkPermission(#request.reservation.id, 'Reservation', 'ReservationEdit')) or (#request.reservation.id == null and checkPermission(#request.reservation.offering.id, 'InstructionalOffering', 'ReservationOffering') and checkPermission('ReservationAdd'))")
	public SaveResponse execute(@P("request") SaveRequest request, SessionContext context) {
		try {
			ReservationInterface reservation = request.getReservation();
			org.hibernate.Session hibSession = ReservationDAO.getInstance().getSession();
			UserContext user = context.getUser();
			try {
				InstructionalOffering offering = InstructionalOfferingDAO.getInstance().get(reservation.getOffering().getId(), hibSession);
				if (offering == null)
					throw new ReservationException(MESSAGES.errorOfferingDoesNotExist(reservation.getOffering().getName()));
				Reservation r = null;
				if (reservation.getId() != null) {
					r = ReservationDAO.getInstance().get(reservation.getId(), hibSession);
				}
				if (r == null) {
					if (reservation instanceof ReservationInterface.OverrideReservation) {
						r = new OverrideReservation();
						((OverrideReservation)r).setOverrideType(((ReservationInterface.OverrideReservation)reservation).getType());
					} else if (reservation instanceof ReservationInterface.IndividualReservation) {
						r = new IndividualReservation();
						if (reservation.isOverride())
							r = new IndividualOverrideReservation();
					} else if (reservation instanceof ReservationInterface.GroupReservation) {
						r = new StudentGroupReservation();
						if (reservation.isOverride())
							r = new GroupOverrideReservation();
					} else if (reservation instanceof ReservationInterface.CurriculumReservation) {
						r = new CurriculumReservation();
						if (reservation.isOverride())
							r = new CurriculumOverrideReservation();
					} else if (reservation instanceof ReservationInterface.CourseReservation)
						r = new CourseReservation();
					else if (reservation instanceof ReservationInterface.LCReservation)
						r = new LearningCommunityReservation();
					else if (reservation instanceof ReservationInterface.UniversalReservation)
						r = new UniversalOverrideReservation();
					else
						throw new ReservationException(MESSAGES.errorUnknownReservationType(reservation.getClass().getName()));
					r.setInstructionalOffering(offering);
				} else if (!offering.equals(r.getInstructionalOffering())) {
					throw new ReservationException("Offering cannot be changed for an existing reservation");
				}
				r.setLimit(r instanceof IndividualReservation ? null : reservation.getLimit());
				r.setStartDate(reservation.getStartDate());
				r.setExpirationDate(reservation.getExpirationDate());
				r.setInclusive(reservation.isInclusive());
				if (r instanceof IndividualOverrideReservation) {
					((IndividualOverrideReservation)r).setAllowOverlap(reservation.isAllowOverlaps());
					((IndividualOverrideReservation)r).setAlwaysExpired(reservation.isAlwaysExpired());
					((IndividualOverrideReservation)r).setCanAssignOverLimit(reservation.isOverLimit());
					((IndividualOverrideReservation)r).setMustBeUsed(reservation.isMustBeUsed());
				} else if (r instanceof GroupOverrideReservation) {
					((GroupOverrideReservation)r).setAllowOverlap(reservation.isAllowOverlaps());
					((GroupOverrideReservation)r).setAlwaysExpired(reservation.isAlwaysExpired());
					((GroupOverrideReservation)r).setCanAssignOverLimit(reservation.isOverLimit());
					((GroupOverrideReservation)r).setMustBeUsed(reservation.isMustBeUsed());
				} else if (r instanceof CurriculumOverrideReservation) {
					((CurriculumOverrideReservation)r).setAllowOverlap(reservation.isAllowOverlaps());
					((CurriculumOverrideReservation)r).setAlwaysExpired(reservation.isAlwaysExpired());
					((CurriculumOverrideReservation)r).setCanAssignOverLimit(reservation.isOverLimit());
					((CurriculumOverrideReservation)r).setMustBeUsed(reservation.isMustBeUsed());
				} else if (r instanceof UniversalOverrideReservation) {
					((UniversalOverrideReservation)r).setAllowOverlap(reservation.isAllowOverlaps());
					((UniversalOverrideReservation)r).setAlwaysExpired(reservation.isAlwaysExpired());
					((UniversalOverrideReservation)r).setCanAssignOverLimit(reservation.isOverLimit());
					((UniversalOverrideReservation)r).setMustBeUsed(reservation.isMustBeUsed());
				}
				offering.getReservations().add(r);
				if (r.getClasses() == null)
					r.setClasses(new HashSet<Class_>());
				else
					r.getClasses().clear();
				for (ReservationInterface.Clazz clazz: reservation.getClasses())
					r.getClasses().add(Class_DAO.getInstance().get(clazz.getId(), hibSession));
				if (r.getConfigurations() == null)
					r.setConfigurations(new HashSet<InstrOfferingConfig>());
				else
					r.getConfigurations().clear();
				for (ReservationInterface.Config config: reservation.getConfigs())
					r.getConfigurations().add(InstrOfferingConfigDAO.getInstance().get(config.getId(), hibSession));
				if (r instanceof IndividualReservation) {
					IndividualReservation ir = (IndividualReservation)r;
					if (ir.getStudents() == null)
						ir.setStudents(new HashSet<Student>());
					else
						ir.getStudents().clear();
					for (ReservationInterface.IdName student: ((ReservationInterface.IndividualReservation) reservation).getStudents()) {
						Student s = Student.findByExternalId(offering.getSessionId(), student.getAbbv());
						if (s != null)
							ir.getStudents().add(s);
					}
				} else if (r instanceof CourseReservation) {
					((CourseReservation)r).setCourse(CourseOfferingDAO.getInstance().get(((ReservationInterface.CourseReservation) reservation).getCourse().getId(), hibSession));
				} else if (r instanceof LearningCommunityReservation) {
					LearningCommunityReservation lcr = (LearningCommunityReservation)r;
					lcr.setGroup(StudentGroupDAO.getInstance().get(((ReservationInterface.LCReservation) reservation).getGroup().getId(), hibSession));
					lcr.setCourse(CourseOfferingDAO.getInstance().get(((ReservationInterface.LCReservation) reservation).getCourse().getId(), hibSession));
				} else if (r instanceof StudentGroupReservation) {
					((StudentGroupReservation)r).setGroup(StudentGroupDAO.getInstance().get(((ReservationInterface.GroupReservation) reservation).getGroup().getId(), hibSession));
				} else if (r instanceof CurriculumReservation) {
					ReservationInterface.Areas curriculum = ((ReservationInterface.CurriculumReservation)reservation).getCurriculum();
					CurriculumReservation cr = (CurriculumReservation)r;
					if (cr.getAreas() == null)
						cr.setAreas(new HashSet<AcademicArea>());
					else
						cr.getAreas().clear();
					for (ReservationInterface.IdName aa: curriculum.getAreas()) {
						cr.getAreas().add(AcademicAreaDAO.getInstance().get(aa.getId(), hibSession));
					}
					if (cr.getMajors() == null)
						cr.setMajors(new HashSet<PosMajor>());
					else
						cr.getMajors().clear();
					for (ReservationInterface.IdName mj: curriculum.getMajors()) {
						cr.getMajors().add(PosMajorDAO.getInstance().get(mj.getId(), hibSession));
					}
					if (cr.getClassifications() == null)
						cr.setClassifications(new HashSet<AcademicClassification>());
					else
						cr.getClassifications().clear();
					for (ReservationInterface.IdName clasf: curriculum.getClassifications()) {
						cr.getClassifications().add(AcademicClassificationDAO.getInstance().get(clasf.getId(), hibSession));
					}
					if (cr.getMinors() == null)
						cr.setMinors(new HashSet<PosMinor>());
					else
						cr.getMinors().clear();
					for (ReservationInterface.IdName mn: curriculum.getMinors()) {
						cr.getMinors().add(PosMinorDAO.getInstance().get(mn.getId(), hibSession));
					}
					if (cr.getConcentrations() == null)
						cr.setConcentrations(new HashSet<PosMajorConcentration>());
					else
						cr.getConcentrations().clear();
					for (ReservationInterface.IdName cc: curriculum.getConcentrations()) {
						cr.getConcentrations().add(PosMajorConcentrationDAO.getInstance().get(cc.getId(), hibSession));
					}
				} else if (r instanceof UniversalOverrideReservation) {
					UniversalOverrideReservation ur = (UniversalOverrideReservation)r;
					ur.setFilter(((ReservationInterface.UniversalReservation)reservation).getFilter());
				}
				if (r.getUniqueId() == null)
					hibSession.persist(r);
				else
					hibSession.merge(r);
				hibSession.merge(r.getInstructionalOffering());
				if (permissionOfferingLockNeeded.check(user, offering))
					StudentSectioningQueue.offeringChanged(hibSession, user, offering.getSession().getUniqueId(), offering.getUniqueId());
				hibSession.flush();
				
				String className = ApplicationProperty.ExternalActionCourseOfferingReservationEdit.value();
		    	if (className != null && !className.trim().isEmpty()){
		    		ExternalCourseOfferingReservationEditAction editAction = (ExternalCourseOfferingReservationEditAction) Class.forName(className).getDeclaredConstructor().newInstance();
		    		editAction.performExternalCourseOfferingReservationEditAction(r.getInstructionalOffering(), hibSession);
		    	}
		    	
		        ChangeLog.addChange(
		        		hibSession,
		                context,
		                r.getInstructionalOffering(),
		                ChangeLog.Source.RESERVATION,
		                reservation.getId() == null ? ChangeLog.Operation.CREATE : ChangeLog.Operation.UPDATE,
		                r.getInstructionalOffering().getControllingCourseOffering().getSubjectArea(),
		                r.getInstructionalOffering().getDepartment());
		        hibSession.flush();
		        
				return new SaveResponse().forValue(r.getUniqueId());
			} finally {
				hibSession.close();
			}
		} catch (PageAccessException e) {
			throw e;
		} catch (ReservationException e) {
			throw e;
		} catch (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new ReservationException(e.getMessage());
		}
	}
}
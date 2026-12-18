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
package org.unitime.timetable.server.sectioning.services.finder;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import org.cpsolver.coursett.model.Placement;
import org.springframework.security.access.AccessDeniedException;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.server.DayCode;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.SectioningServices.ListClassesRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ListClassesResponse;
import org.unitime.timetable.model.Assignment;
import org.unitime.timetable.model.ClassInstructor;
import org.unitime.timetable.model.Class_;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.DatePattern;
import org.unitime.timetable.model.InstrOfferingConfig;
import org.unitime.timetable.model.Location;
import org.unitime.timetable.model.PreferenceLevel;
import org.unitime.timetable.model.Reservation;
import org.unitime.timetable.model.RoomPref;
import org.unitime.timetable.model.SchedulingSubpart;
import org.unitime.timetable.model.Session;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentGroup;
import org.unitime.timetable.model.StudentGroupReservation;
import org.unitime.timetable.model.StudentGroupType;
import org.unitime.timetable.model.StudentSchedulingRule;
import org.unitime.timetable.model.comparators.ClassComparator;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.basic.ListClasses;
import org.unitime.timetable.onlinesectioning.model.XTime;
import org.unitime.timetable.onlinesectioning.server.DatabaseServer;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;
import org.unitime.timetable.util.NameFormat;

@GwtRpcImplements(ListClassesRequest.class)
public class ListClassesBackend extends SectioningBackend implements GwtRpcImplementation<ListClassesRequest, ListClassesResponse> {
	@Override
	public ListClassesResponse execute(ListClassesRequest request, SessionContext context) {
		return new ListClassesResponse().forValue(listClasses(request.getCx(), request.getCourse()));
	}
	
	@SuppressWarnings("unchecked")
	protected Collection<ClassAssignmentInterface.ClassAssignment> listClasses(StudentSectioningContext cx, String course) throws SectioningException, PageAccessException {
		checkContext(cx);
		if (cx.getSessionId() == null) throw new SectioningException(MSG.exceptionNoAcademicSession());
		if (!cx.isOnline()) {
			OnlineSectioningServer server = getStudentSolver();
			if (server == null) 
				throw new SectioningException(MSG.exceptionNoSolver());
			else
				return server.execute(server.createAction(ListClasses.class).forCourseAndStudent(course, cx.getStudentId()), currentUser(cx));
		}
		OnlineSectioningServer server = getServerInstance(cx.getSessionId(), false);
		Set<Long> allowedClasses = null;
		if (server == null || server instanceof DatabaseServer) {
			if (!sessionContext.hasPermission(Right.HasRole)) {
				Session session = SessionDAO.getInstance().get(cx.getSessionId());
				if (session != null && !session.canNoRoleReportClass())
					throw new SectioningException(MSG.exceptionClassScheduleNotAvaiable());
			}
			ArrayList<ClassAssignmentInterface.ClassAssignment> results = new ArrayList<ClassAssignmentInterface.ClassAssignment>();
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			CourseOffering courseOffering = null;
			for (CourseOffering c: hibSession.createQuery(
					"select c from CourseOffering c where " +
					"c.subjectArea.session.uniqueId = :sessionId and c.subjectArea.department.allowStudentScheduling = true and " +
					"(lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr) = :course or lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr || ' - ' || c.title) = :course)",
					CourseOffering.class)
					.setParameter("course", course.toLowerCase())
					.setParameter("sessionId", cx.getSessionId())
					.setCacheable(true).setMaxResults(1).list()) {
				courseOffering = c; break;
			}
			StudentSchedulingRule rule = (cx.getStudentId() == null ? null : StudentSchedulingRule.getRuleFilter(cx.getStudentId(), server, sessionContext));
			if (courseOffering == null) throw new SectioningException(MSG.exceptionCourseDoesNotExist(course));
			List<Class_> classes = new ArrayList<Class_>();
			for (Iterator<InstrOfferingConfig> i = courseOffering.getInstructionalOffering().getInstrOfferingConfigs().iterator(); i.hasNext(); ) {
				InstrOfferingConfig config = i.next();
				boolean imAvailable = true;
				if (rule != null) {
					if (rule.isDisjunctive()) {
						if (rule.hasCourseName() && rule.matchesCourseName(courseOffering.getCourseName())) {
						} else if (rule.hasCourseType() && rule.matchesCourseType(courseOffering.getCourseType())) {
						} else if (rule.hasInstructionalMethod() && rule.matchesInstructionalMethod(config.getEffectiveInstructionalMethod())) {
						} else { imAvailable = false; }
					} else {
						if (!rule.matchesInstructionalMethod(config.getEffectiveInstructionalMethod())) { imAvailable = false; }
					}
				}
				if (imAvailable)
					for (Iterator<SchedulingSubpart> j = config.getSchedulingSubparts().iterator(); j.hasNext(); ) {
						SchedulingSubpart subpart = j.next();
						classes.addAll(subpart.getClasses());
					}
			}
			Collections.sort(classes, new ClassComparator(ClassComparator.COMPARE_BY_HIERARCHY));
			NameFormat nameFormat = NameFormat.fromReference(ApplicationProperty.OnlineSchedulingInstructorNameFormat.value());
			String datePatternFormat = ApplicationProperty.DatePatternFormatUseDates.valueOfSession(cx.getSessionId());
			for (Class_ clazz: classes) {
				if (!clazz.isEnabledForStudentScheduling()) {
					if (cx.getStudentId() != null && allowedClasses == null) {
						allowedClasses = new HashSet<Long>();
						for (Reservation reservation: courseOffering.getInstructionalOffering().getReservations()) {
							if (reservation instanceof StudentGroupReservation) {
								StudentGroupType type = ((StudentGroupReservation)reservation).getGroup().getType();
								if (type != null && type.getAllowDisabledSection() == StudentGroupType.AllowDisabledSection.WithGroupReservation) {
									boolean hasStudent = false;
									for (Student student: ((StudentGroupReservation)reservation).getGroup().getStudents()) {
										if (student.getUniqueId().equals(cx.getStudentId())) {
											hasStudent = true; break;
										}
									}
									if (hasStudent) {
										for (Class_ c: classes)
											if (!c.isEnabledForStudentScheduling() && reservation.isMatching(c))
												allowedClasses.add(c.getUniqueId());
									}
								}
							}
						}
						Student student = StudentDAO.getInstance().get(cx.getStudentId(), hibSession);
						if (student != null) {
							for (StudentGroup group: student.getGroups()) {
								StudentGroupType type = group.getType();
								if (type != null && type.getAllowDisabledSection() == StudentGroupType.AllowDisabledSection.AlwaysAllowed) {
									for (Class_ c: classes)
										if (!c.isEnabledForStudentScheduling())
											allowedClasses.add(c.getUniqueId());
									break;
								}
							}
						}
					}
					if (allowedClasses == null || !allowedClasses.contains(clazz.getUniqueId())) continue;
				}
				ClassAssignmentInterface.ClassAssignment a = new ClassAssignmentInterface.ClassAssignment();
				a.setClassId(clazz.getUniqueId());
				a.setSubpart(clazz.getSchedulingSubpart().getItypeDesc().trim());
				if (clazz.getSchedulingSubpart().getInstrOfferingConfig().getInstructionalMethod() != null)
					a.setSubpart(clazz.getSchedulingSubpart().getItypeDesc().trim() + " (" + clazz.getSchedulingSubpart().getInstrOfferingConfig().getInstructionalMethod().getLabel() + ")");
				a.setSection(clazz.getClassSuffix(courseOffering));
				if (a.getSection() == null)
	    			a.setSection(clazz.getSectionNumberString(hibSession));
				a.setExternalId(clazz.getExternalId(courseOffering));
				if (a.getExternalId() == null)
					a.setExternalId(clazz.getSchedulingSubpart().getItypeDesc().trim() + " " + clazz.getSectionNumberString());
				a.setClassNumber(clazz.getSectionNumberString(hibSession));
				a.addNote(clazz.getSchedulePrintNote());
				a.setDisclaimer(clazz.getSchedulingSubpart().getInstrOfferingConfig().getSchedulingDisclaimer());
				a.addNote(clazz.getSchedulingSubpart().getInstrOfferingConfig().getSchedulingDisclaimer());

				Assignment ass = clazz.getCommittedAssignment();
				Placement p = (ass == null ? null : ass.getPlacement());
				
                int minLimit = clazz.getExpectedCapacity();
            	int maxLimit = clazz.getMaxExpectedCapacity();
            	int limit = maxLimit;
            	if (minLimit < maxLimit && p != null) {
            		// int roomLimit = Math.round((clazz.getRoomRatio() == null ? 1.0f : clazz.getRoomRatio()) * p.getRoomSize());
            		int roomLimit = (int) Math.floor(p.getRoomSize() / (clazz.getRoomRatio() == null ? 1.0f : clazz.getRoomRatio()));
            		limit = Math.min(Math.max(minLimit, roomLimit), maxLimit);
            	}
                if (clazz.getSchedulingSubpart().getInstrOfferingConfig().isUnlimitedEnrollment() || limit >= 9999) limit = -1;
                a.setCancelled(clazz.isCancelled());
				a.setLimit(new int[] {clazz.getEnrollment() == 0 ? -1 : clazz.getEnrollment(), limit});
				
				if (p != null && p.getTimeLocation() != null) {
					for (DayCode d: DayCode.toDayCodes(p.getTimeLocation().getDayCode()))
						a.addDay(d.getIndex());
					a.setStart(p.getTimeLocation().getStartSlot());
					a.setLength(p.getTimeLocation().getLength());
					a.setBreakTime(p.getTimeLocation().getBreakTime());
					a.setDatePattern(XTime.datePatternName(ass, datePatternFormat));
				}
				if (ass != null) {
					for (Location loc: ass.getRooms())
						a.addRoom(loc.getUniqueId(), loc.getLabelWithDisplayName());
				} else {
		        	for (Iterator<?> i = clazz.effectivePreferences(RoomPref.class).iterator(); i.hasNext(); ) {
		        		RoomPref rp = (RoomPref)i.next();
		        		if (PreferenceLevel.sRequired.equals(rp.getPrefLevel().getPrefProlog())) {
		        			a.addRoom(rp.getRoom().getUniqueId(), rp.getRoom().getLabel());
		        		}
		        	}
					DatePattern pattern = clazz.effectiveDatePattern();
					if (pattern != null)
						a.setDatePattern(datePatternName(pattern, datePatternFormat));
				}
				/*
				if (p != null && p.getRoomLocations() != null) {
					for (RoomLocation rm: p.getRoomLocations()) {
						a.addRoom(rm.getId(), rm.getName());
					}
				}
				if (p != null && p.getRoomLocation() != null) {
					a.addRoom(p.getRoomLocation().getId(), p.getRoomLocation().getName());
				}
				*/
				if (!clazz.getClassInstructors().isEmpty()) {
					for (Iterator<ClassInstructor> i = clazz.getClassInstructors().iterator(); i.hasNext(); ) {
						ClassInstructor instr = i.next();
						a.addInstructor(nameFormat.format(instr.getInstructor()));
						a.addInstructoEmail(instr.getInstructor().getEmail());
					}
				}
				if (clazz.getParentClass() != null)
					a.setParentSection(clazz.getParentClass().getClassSuffix(courseOffering));
				a.setSubpartId(clazz.getSchedulingSubpart().getUniqueId());
				if (a.getParentSection() == null)
					a.setParentSection(courseOffering.getConsentType() == null ? null : courseOffering.getConsentType().getLabel());
				results.add(a);
			}
			return results;
		} else {
			try {
				return server.execute(server.createAction(ListClasses.class).forCourseAndStudent(course, cx.getStudentId()), currentUser(cx));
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
	}
}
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
package org.unitime.timetable.server.sectioning.services.dashboard;

import java.util.Comparator;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Set;
import java.util.TreeSet;

import org.cpsolver.coursett.model.Placement;
import org.springframework.security.access.AccessDeniedException;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.server.DayCode;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.ClassAssignment;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.CourseAssignment;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.WaitListMode;
import org.unitime.timetable.gwt.shared.SectioningServices.GetEnrollmentRequest;
import org.unitime.timetable.interfaces.ExternalClassNameHelperInterface.HasGradableSubpart;
import org.unitime.timetable.model.Advisor;
import org.unitime.timetable.model.ClassInstructor;
import org.unitime.timetable.model.Class_;
import org.unitime.timetable.model.CourseCreditUnitConfig;
import org.unitime.timetable.model.CourseDemand;
import org.unitime.timetable.model.CourseRequest;
import org.unitime.timetable.model.DatePattern;
import org.unitime.timetable.model.FixedCreditUnitConfig;
import org.unitime.timetable.model.Location;
import org.unitime.timetable.model.PreferenceLevel;
import org.unitime.timetable.model.RoomPref;
import org.unitime.timetable.model.SchedulingSubpart;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentClassEnrollment;
import org.unitime.timetable.model.StudentNote;
import org.unitime.timetable.model.StudentSectioningStatus;
import org.unitime.timetable.model.TimetableManager;
import org.unitime.timetable.model.StudentSectioningStatus.Option;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningHelper;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.advisors.AdvisorGetCourseRequests;
import org.unitime.timetable.onlinesectioning.basic.GetAssignment;
import org.unitime.timetable.onlinesectioning.custom.CustomClassAttendanceProvider;
import org.unitime.timetable.onlinesectioning.custom.Customization;
import org.unitime.timetable.onlinesectioning.custom.SpecialRegistrationDashboardUrlProvider;
import org.unitime.timetable.onlinesectioning.custom.SpecialRegistrationProvider;
import org.unitime.timetable.onlinesectioning.custom.StudentHoldsCheckProvider;
import org.unitime.timetable.onlinesectioning.custom.CustomClassAttendanceProvider.StudentClassAttendance;
import org.unitime.timetable.onlinesectioning.model.XStudent;
import org.unitime.timetable.onlinesectioning.model.XStudentId;
import org.unitime.timetable.onlinesectioning.model.XTime;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.util.NameFormat;

@GwtRpcImplements(GetEnrollmentRequest.class)
public class GetEnrollmentBackend extends DashboardBackend implements GwtRpcImplementation<GetEnrollmentRequest, ClassAssignmentInterface> {
	@Override
	public ClassAssignmentInterface execute(GetEnrollmentRequest request, SessionContext context) {
		return getEnrollment(request.getOnline(), request.getStudentId());
	}
	
	protected ClassAssignmentInterface getEnrollment(boolean online, Long studentId) throws SectioningException, PageAccessException {
		try {
			if (online) {
				getSessionContext().checkPermission(studentId, "Student", Right.StudentEnrollments);
				org.hibernate.Session hibSession = SessionDAO.getInstance().getSession();
				try {
					Student student = StudentDAO.getInstance().get(studentId, hibSession);
					if (student == null) 
						throw new SectioningException(MSG.exceptionBadStudentId());
					StudentSectioningStatus status = student.getEffectiveStatus();
					WaitListMode wlMode = student.getWaitListMode();
					OnlineSectioningServer server = getServerInstance(student.getSession().getUniqueId(), false);
					if (server == null) {
						Comparator<StudentClassEnrollment> cmp = new Comparator<StudentClassEnrollment>() {
							public boolean isParent(SchedulingSubpart s1, SchedulingSubpart s2) {
								SchedulingSubpart p1 = s1.getParentSubpart();
								if (p1==null) return false;
								if (p1.equals(s2)) return true;
								return isParent(p1, s2);
							}

							@Override
							public int compare(StudentClassEnrollment a, StudentClassEnrollment b) {
								SchedulingSubpart s1 = a.getClazz().getSchedulingSubpart();
								SchedulingSubpart s2 = b.getClazz().getSchedulingSubpart();
								if (isParent(s1, s2)) return 1;
								if (isParent(s2, s1)) return -1;
								int cmp = s1.getItype().compareTo(s2.getItype());
								if (cmp != 0) return cmp;
								return Double.compare(s1.getUniqueId(), s2.getUniqueId());
							}
						};
						NameFormat nameFormat = NameFormat.fromReference(ApplicationProperty.OnlineSchedulingInstructorNameFormat.value());
						String datePatternFormat = ApplicationProperty.DatePatternFormatUseDates.value(student.getSession());
						ClassAssignmentInterface ret = new ClassAssignmentInterface();
						Hashtable<Long, CourseAssignment> courses = new Hashtable<Long, ClassAssignmentInterface.CourseAssignment>();
						CourseCreditUnitConfig credit = null;
						HasGradableSubpart gs = null;
						if (ApplicationProperty.OnlineSchedulingGradableIType.isTrue() && Class_.getExternalClassNameHelper() != null && Class_.getExternalClassNameHelper() instanceof HasGradableSubpart)
							gs = (HasGradableSubpart) Class_.getExternalClassNameHelper();
						Set<StudentClassEnrollment> enrollments = new TreeSet<StudentClassEnrollment>(cmp);
						enrollments.addAll(hibSession.createQuery(
								"from StudentClassEnrollment e where e.student.uniqueId = :studentId order by e.courseOffering.subjectAreaAbbv, e.courseOffering.courseNbr", StudentClassEnrollment.class
								).setParameter("studentId", studentId).list());
						CustomClassAttendanceProvider provider = Customization.CustomClassAttendanceProvider.getProvider();
						StudentClassAttendance attendance = (provider == null ? null : provider.getCustomClassAttendanceForStudent(student, null, getSessionContext()));
						for (StudentClassEnrollment enrollment: enrollments) {
							CourseAssignment course = courses.get(enrollment.getCourseOffering().getUniqueId());
							if (course == null) {
								course = new CourseAssignment();
								courses.put(enrollment.getCourseOffering().getUniqueId(), course);
								ret.add(course);
								course.setAssigned(true);
								course.setCourseId(enrollment.getCourseOffering().getUniqueId());
								course.setCourseNbr(enrollment.getCourseOffering().getCourseNbr());
								course.setSubject(enrollment.getCourseOffering().getSubjectAreaAbbv());
								course.setTitle(enrollment.getCourseOffering().getTitle());
								course.setHasCrossList(enrollment.getCourseOffering().getInstructionalOffering().hasCrossList());
								course.setCanWaitList(enrollment.getCourseOffering().getInstructionalOffering().effectiveWaitList());
								course.setParentCourseId(enrollment.getCourseOffering().getParentOffering() == null ? null : enrollment.getCourseOffering().getParentOffering().getUniqueId());
								credit = enrollment.getCourseOffering().getCredit();
								if (enrollment.getCourseRequest() != null) {
									course.setRequestedDate(enrollment.getCourseRequest().getCourseDemand().getTimestamp());
								}
							}
							ClassAssignment clazz = course.addClassAssignment();
							clazz.setClassId(enrollment.getClazz().getUniqueId());
							clazz.setCourseId(enrollment.getCourseOffering().getUniqueId());
							clazz.setCourseAssigned(true);
							clazz.setCourseNbr(enrollment.getCourseOffering().getCourseNbr());
							clazz.setTitle(enrollment.getCourseOffering().getTitle());
							clazz.setSubject(enrollment.getCourseOffering().getSubjectAreaAbbv());
							clazz.setSection(enrollment.getClazz().getClassSuffix(enrollment.getCourseOffering()));
							if (clazz.getSection() == null)
								clazz.setSection(enrollment.getClazz().getSectionNumberString(hibSession));
							clazz.setExternalId(enrollment.getClazz().getExternalId(enrollment.getCourseOffering()));
							clazz.setClassNumber(enrollment.getClazz().getSectionNumberString(hibSession));
							clazz.setSubpart(enrollment.getClazz().getSchedulingSubpart().getItypeDesc().trim());
							if (enrollment.getClazz().getParentClass() != null) {
								clazz.setParentSection(enrollment.getClazz().getParentClass().getClassSuffix(enrollment.getCourseOffering()));
								if (clazz.getParentSection() == null)
									clazz.setParentSection(enrollment.getClazz().getParentClass().getSectionNumberString(hibSession));
							}
							if (enrollment.getCourseOffering().getScheduleBookNote() != null && course.getClassAssignments().size() == 1)
								clazz.addNote(enrollment.getCourseOffering().getScheduleBookNote());
							if (enrollment.getClazz().getSchedulePrintNote() != null)
								clazz.addNote(enrollment.getClazz().getSchedulePrintNote());
							if (attendance != null)
								clazz.addNote(attendance.getClassNote(clazz.getExternalId()));
							if (course.getClassAssignments().size() == 1) {
								clazz.setDisclaimer(enrollment.getClazz().getSchedulingSubpart().getInstrOfferingConfig().getSchedulingDisclaimer());
								clazz.addNote(enrollment.getClazz().getSchedulingSubpart().getInstrOfferingConfig().getSchedulingDisclaimer());
							}
							Placement placement = enrollment.getClazz().getCommittedAssignment() == null ? null : enrollment.getClazz().getCommittedAssignment().getPlacement();
							int minLimit = enrollment.getClazz().getExpectedCapacity();
		                	int maxLimit = enrollment.getClazz().getMaxExpectedCapacity();
		                	int limit = maxLimit;
		                	if (minLimit < maxLimit && placement != null) {
		                		// int roomLimit = Math.round((enrollment.getClazz().getRoomRatio() == null ? 1.0f : enrollment.getClazz().getRoomRatio()) * placement.getRoomSize());
		                		int roomLimit = (int) Math.floor(placement.getRoomSize() / (enrollment.getClazz().getRoomRatio() == null ? 1.0f : enrollment.getClazz().getRoomRatio()));
		                		limit = Math.min(Math.max(minLimit, roomLimit), maxLimit);
		                	}
		                    if (enrollment.getClazz().getSchedulingSubpart().getInstrOfferingConfig().isUnlimitedEnrollment() || limit >= 9999) limit = -1;
		                    clazz.setCancelled(enrollment.getClazz().isCancelled());
							clazz.setLimit(new int[] { enrollment.getClazz().getEnrollment(), limit});
							clazz.setEnrolledDate(enrollment.getTimestamp());
							if (placement != null) {
								if (placement.getTimeLocation() != null) {
									for (DayCode d : DayCode.toDayCodes(placement.getTimeLocation().getDayCode()))
										clazz.addDay(d.getIndex());
									clazz.setStart(placement.getTimeLocation().getStartSlot());
									clazz.setLength(placement.getTimeLocation().getLength());
									clazz.setBreakTime(placement.getTimeLocation().getBreakTime());
									clazz.setDatePattern(XTime.datePatternName(enrollment.getClazz().getCommittedAssignment(), datePatternFormat));
								}
								if (enrollment.getClazz().getCommittedAssignment() != null)
									for (Location loc: enrollment.getClazz().getCommittedAssignment().getRooms())
										clazz.addRoom(loc.getUniqueId(), loc.getLabelWithDisplayName());
								/*
								if (placement.getNrRooms() == 1) {
									clazz.addRoom(placement.getRoomLocation().getId(), placement.getRoomLocation().getName());
								} else if (placement.getNrRooms() > 1) {
									for (RoomLocation rm: placement.getRoomLocations())
										clazz.addRoom(rm.getId(), rm.getName());
								}
								*/
							} else {
								for (Iterator<?> i = enrollment.getClazz().effectivePreferences(RoomPref.class).iterator(); i.hasNext(); ) {
					        		RoomPref rp = (RoomPref)i.next();
					        		if (PreferenceLevel.sRequired.equals(rp.getPrefLevel().getPrefProlog())) {
					        			clazz.addRoom(rp.getRoom().getUniqueId(), rp.getRoom().getLabel());
					        		}
					        	}
								DatePattern pattern = enrollment.getClazz().effectiveDatePattern();
								if (pattern != null)
									clazz.setDatePattern(datePatternName(pattern, datePatternFormat));
							}
							if (enrollment.getClazz().getDisplayInstructor())
								for (ClassInstructor ci : enrollment.getClazz().getClassInstructors()) {
									if (!ci.isLead()) continue;
									clazz.addInstructor(nameFormat.format(ci.getInstructor()));
									clazz.addInstructoEmail(ci.getInstructor().getEmail() == null ? "" : ci.getInstructor().getEmail());
								}
							if (credit != null && gs != null && gs.isGradableSubpart(enrollment.getClazz().getSchedulingSubpart(), enrollment.getCourseOffering(), hibSession)) {
								clazz.setCredit(credit.creditAbbv() + "|" + credit.creditText());
								clazz.setCreditRange(credit.getMinCredit(), credit.getMaxCredit());;
								credit = null;
							} else if (credit != null && gs == null) {
								clazz.setCredit(credit.creditAbbv() + "|" + credit.creditText());
								clazz.setCreditRange(credit.getMinCredit(), credit.getMaxCredit());
								credit = null;
							}
							if (enrollment.getClazz().getSchedulingSubpart().getCredit() != null) {
								clazz.setCredit(enrollment.getClazz().getSchedulingSubpart().getCredit().creditAbbv() + "|" + enrollment.getClazz().getSchedulingSubpart().getCredit().creditText());
								clazz.setCreditRange(enrollment.getClazz().getSchedulingSubpart().getCredit().getMinCredit(), enrollment.getClazz().getSchedulingSubpart().getCredit().getMaxCredit());
								credit = null;
							}
							Float creditOverride = enrollment.getClazz().getCredit(enrollment.getCourseOffering());
							if (creditOverride != null) clazz.setCredit(FixedCreditUnitConfig.formatCredit(creditOverride));
							if (clazz.getParentSection() == null)
								clazz.setParentSection(enrollment.getCourseOffering().getConsentType() == null ? null : enrollment.getCourseOffering().getConsentType().getLabel());
						}
						demands: for (CourseDemand demand: hibSession.createQuery(
								"from CourseDemand d where d.student.uniqueId = :studentId order by d.priority", CourseDemand.class
								).setParameter("studentId", studentId).list()) {
							if (demand.getFreeTime() != null) {
								CourseAssignment course = new CourseAssignment();
								course.setAssigned(true);
								ClassAssignment clazz = course.addClassAssignment();
								clazz.setLength(demand.getFreeTime().getLength());
								for (DayCode d: DayCode.toDayCodes(demand.getFreeTime().getDayCode()))
									clazz.addDay(d.getIndex());
								clazz.setStart(demand.getFreeTime().getStartSlot());
								ca: for (CourseAssignment ca: ret.getCourseAssignments()) {
									for (ClassAssignment c: ca.getClassAssignments()) {
										if (!c.isAssigned()) continue;
										for (int d: c.getDays())
											if (clazz.getDays().contains(d)) {
												if (c.getStart() + c.getLength() > clazz.getStart() && clazz.getStart() + clazz.getLength() > c.getStart()) {
													course.setAssigned(false);
													break ca;
												}
											}
									}
								}
								course.setRequestedDate(demand.getTimestamp());
								ret.add(course);
							} else {
								CourseRequest request = null;
								for (CourseRequest r: demand.getCourseRequests()) {
									if (courses.containsKey(r.getCourseOffering().getUniqueId())) continue demands;
									if (request == null || r.getOrder().compareTo(request.getOrder()) < 0)
										request = r;
								}
								if (request == null) continue;
								CourseAssignment course = new CourseAssignment();
								courses.put(request.getCourseOffering().getUniqueId(), course);
								course.setRequestedDate(demand.getTimestamp());
								if (demand.effectiveWaitList())
									course.setWaitListedDate(demand.getWaitlistedTimeStamp());
								ret.add(course);
								course.setAssigned(false);
								course.setCourseId(request.getCourseOffering().getUniqueId());
								course.setCourseNbr(request.getCourseOffering().getCourseNbr());
								course.setSubject(request.getCourseOffering().getSubjectAreaAbbv());
								course.setTitle(request.getCourseOffering().getTitle());
								course.setHasCrossList(request.getCourseOffering().getInstructionalOffering().hasCrossList());
								course.setCanWaitList(request.getCourseOffering().getInstructionalOffering().effectiveWaitList());
								course.setParentCourseId(request.getCourseOffering().getParentOffering() == null ? null : request.getCourseOffering().getParentOffering().getUniqueId());
							}
						}
						
						ret.setRequest(getRequest(student));
						ret.setCanSetCriticalOverrides(getSessionContext().hasPermission(student, Right.StudentSchedulingChangeCriticalOverride));
						ret.setAdvisorRequest(AdvisorGetCourseRequests.getRequest(student, hibSession));
						ret.setAdvisorWaitListedCourseIds(student.getAdvisorWaitListedCourseIds(null));
						if (Customization.StudentHoldsCheckProvider.hasProvider()) {
							try {
								OnlineSectioningHelper helper = new OnlineSectioningHelper(hibSession, currentUser());
								try {
									StudentHoldsCheckProvider holds = Customization.StudentHoldsCheckProvider.getProvider();
									ret.getRequest().setErrorMessage(holds.getStudentHoldError(
											getServerInstance(student.getSession().getUniqueId(), true), helper, new XStudentId(student, helper)));
								} catch (Exception e) {
									helper.warn("Failed to lookup critical courses: " + e.getMessage(), e);
								}
							} catch (Exception e) {}
						}
						if (Customization.SpecialRegistrationDashboardUrlProvider.hasProvider()) {
							try {
								SpecialRegistrationDashboardUrlProvider dash = Customization.SpecialRegistrationDashboardUrlProvider.getProvider();
								ret.getRequest().setSpecRegDashboardUrl(dash.getDashboardUrl(student));
							} catch (Exception e) {}
						}
						if (ret.getRequest() != null)
							ret.getRequest().setWaitListMode(wlMode);
						if (ret.getAdvisorRequest() != null) {
							String advWlMode = ApplicationProperty.AdvisorRecommendationsWaitListMode.value(student.getSession());
							if ("Student".equalsIgnoreCase(advWlMode))
								ret.getAdvisorRequest().setWaitListMode(wlMode);
							else
								ret.getAdvisorRequest().setWaitListMode(WaitListMode.valueOf(advWlMode));
						}
						
						for (StudentNote n: student.getNotes()) {
							ClassAssignmentInterface.Note note = new ClassAssignmentInterface.Note();
							note.setTimeStamp(n.getTimeStamp());
							note.setId(n.getUniqueId());
							note.setMessage(n.getTextNote());
							note.setOwner(n.getUserId());
							TimetableManager manager = TimetableManager.findByExternalId(n.getUserId());
							if (manager != null) {
								note.setOwner(nameFormat.format(manager));
							} else {
								Advisor advisor = Advisor.findByExternalId(n.getUserId(), student.getSession().getUniqueId());
								if (advisor != null) note.setOwner(nameFormat.format(advisor));
							}
							ret.addNote(note);
						}
						
						if (status != null && status.hasOption(Option.specreg) && Customization.SpecialRegistrationProvider.hasProvider()) {
							try {
								SpecialRegistrationProvider sp = Customization.SpecialRegistrationProvider.getProvider();
								OnlineSectioningHelper helper = new OnlineSectioningHelper(hibSession, currentUser());
								server = getServerInstance(student.getSession().getUniqueId(), true);
								ret.setSpecialRegistrations(sp.retrieveAllRegistrations(server, helper, new XStudent(student, helper, server.getAcademicSession().getFreeTimePattern(), server.getAcademicSession().getDatePatternFirstDate())));
							} catch (Exception e) {}
						}
						
						return ret;
					} else {
						ClassAssignmentInterface ret = server.execute(server.createAction(GetAssignment.class).forStudent(studentId)
								.withRequest(true).withCustomCheck(true).withWaitListCheck(true).withAdvisorRequest(true).checkHolds(true).withWaitListMode(wlMode)
								.withSpecialRegistrations(status != null && status.hasOption(Option.specreg)).withWaitListPosition(true), currentUser());
						ret.setCanSetCriticalOverrides(getSessionContext().hasPermission(student, Right.StudentSchedulingChangeCriticalOverride));
						if (ret.getRequest() != null)
							ret.getRequest().setWaitListMode(wlMode);
						if (ret.getAdvisorRequest() != null) {
							String advWlMode = ApplicationProperty.AdvisorRecommendationsWaitListMode.value(student.getSession());
							if ("Student".equalsIgnoreCase(advWlMode))
								ret.getAdvisorRequest().setWaitListMode(wlMode);
							else
								ret.getAdvisorRequest().setWaitListMode(WaitListMode.valueOf(advWlMode));
						}
						
						NameFormat nameFormat = NameFormat.fromReference(ApplicationProperty.OnlineSchedulingInstructorNameFormat.value());
						for (StudentNote n: student.getNotes()) {
							ClassAssignmentInterface.Note note = new ClassAssignmentInterface.Note();
							note.setTimeStamp(n.getTimeStamp());
							note.setId(n.getUniqueId());
							note.setMessage(n.getTextNote());
							note.setOwner(n.getUserId());
							TimetableManager manager = TimetableManager.findByExternalId(n.getUserId());
							if (manager != null) {
								note.setOwner(nameFormat.format(manager));
							} else {
								Advisor advisor = Advisor.findByExternalId(n.getUserId(), server.getAcademicSession().getUniqueId());
								if (advisor != null) note.setOwner(nameFormat.format(advisor));
							}
							ret.addNote(note);
						}
						
						return ret;
					}
				} finally {
					hibSession.close();
				}				
			} else {
				getSessionContext().checkPermission(Right.StudentSectioningSolverDashboard);
				OnlineSectioningServer server = getStudentSolver();
				if (server == null) 
					throw new SectioningException(MSG.exceptionNoSolver());
				
				WaitListMode wlMode = WaitListMode.NoSubs;
				
				ClassAssignmentInterface ret = server.execute(server.createAction(GetAssignment.class).forStudent(studentId).withRequest(true).withAdvisorRequest(true).withWaitListMode(wlMode), currentUser());
				
				if (ret.getRequest() != null)
					ret.getRequest().setWaitListMode(wlMode);
				if (ret.getAdvisorRequest() != null) {
					String advWlMode = ApplicationProperty.AdvisorRecommendationsWaitListMode.value(server.getAcademicSession());
					if ("Student".equalsIgnoreCase(advWlMode))
						ret.getAdvisorRequest().setWaitListMode(wlMode);
					else
						ret.getAdvisorRequest().setWaitListMode(WaitListMode.valueOf(advWlMode));
				}

				return ret;
			}
		} catch (AccessDeniedException e) {
			throw e;
		} catch (PageAccessException e) {
			throw e;
		} catch (SectioningException e) {
			throw e;
		} catch  (Exception e) {
			sLog.error(e.getMessage(), e);
			throw new SectioningException(MSG.exceptionUnknown(e.getMessage()), e);
		}
	}
}
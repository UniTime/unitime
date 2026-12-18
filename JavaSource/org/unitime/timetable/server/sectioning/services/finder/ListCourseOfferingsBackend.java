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
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.StringTokenizer;

import org.hibernate.query.Query;
import org.joda.time.Days;
import org.joda.time.LocalDate;
import org.springframework.security.access.AccessDeniedException;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.CourseAssignment;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.Filter;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.StudentSectioningContext;
import org.unitime.timetable.gwt.shared.SectioningServices.ListCourseOfferingsRequest;
import org.unitime.timetable.gwt.shared.SectioningServices.ListCourseOfferingsResponse;
import org.unitime.timetable.model.Assignment;
import org.unitime.timetable.model.ClassInstructor;
import org.unitime.timetable.model.Class_;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.DatePattern;
import org.unitime.timetable.model.InstrOfferingConfig;
import org.unitime.timetable.model.OverrideType;
import org.unitime.timetable.model.SchedulingSubpart;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentAreaClassificationMajor;
import org.unitime.timetable.model.StudentSchedulingRule;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.model.dao.StudentDAO;
import org.unitime.timetable.onlinesectioning.AcademicSessionInfo;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.basic.ListCourseOfferings;
import org.unitime.timetable.onlinesectioning.custom.CustomCourseLookupHolder;
import org.unitime.timetable.onlinesectioning.custom.ExternalTermProvider;
import org.unitime.timetable.onlinesectioning.model.XCourseId;
import org.unitime.timetable.onlinesectioning.server.DatabaseServer;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.server.sectioning.services.CourseMatcher;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;
import org.unitime.timetable.util.Constants;
import org.unitime.timetable.util.NameInterface;

@GwtRpcImplements(ListCourseOfferingsRequest.class)
public class ListCourseOfferingsBackend extends SectioningBackend implements GwtRpcImplementation<ListCourseOfferingsRequest, ListCourseOfferingsResponse> {
	@Override
	public ListCourseOfferingsResponse execute(ListCourseOfferingsRequest request, SessionContext context) {
		return new ListCourseOfferingsResponse().forValue(listCourseOfferings(
				request.getCx(),
				request.getFilter(),
				request.getQuery(),
				request.getLimit(),
				context));
	}
	
	protected Collection<ClassAssignmentInterface.CourseAssignment> listCourseOfferings(StudentSectioningContext cx, Filter filter, String query, Integer limit, SessionContext sessionContext) throws SectioningException, PageAccessException {
		checkContext(cx);
		if (cx.getSessionId()==null) throw new SectioningException(MSG.exceptionNoAcademicSession());
		
		OnlineSectioningServer server = getServerInstance(cx.getSessionId(), false);
		
		int dayOfWeekOffset = 0;
		if (filter != null && filter.hasDates()) {
			Date dpFirstDate = null;
			if (server != null) {
				dpFirstDate = server.getAcademicSession().getDatePatternFirstDate();
				dayOfWeekOffset = server.getAcademicSession().getDayOfWeekOffset();
			} else {
				dpFirstDate = AcademicSessionInfo.getDatePatternFirstDay(SessionDAO.getInstance().get(cx.getSessionId()));
				dayOfWeekOffset = Constants.getDayOfWeek(dpFirstDate);
			}
			if (filter.getClassFrom() != null)
				filter.setDaysFrom(Days.daysBetween(new LocalDate(dpFirstDate), new LocalDate(filter.getClassFrom())).getDays());
			else
				filter.setDaysFrom(null);
			if (filter.getClassTo() != null)
				filter.setDaysTo(Days.daysBetween(new LocalDate(dpFirstDate), new LocalDate(filter.getClassTo())).getDays());
			else
				filter.setDaysTo(null);
		}
		CourseMatcher matcher = getCourseMatcher(cx, server);
		
		if (server == null || server instanceof DatabaseServer) {
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			if (query != null && !query.isEmpty() && CustomCourseLookupHolder.hasProvider()) {
				try {
					List<CourseOffering> courses = CustomCourseLookupHolder.getProvider().getCourses(new AcademicSessionInfo(SessionDAO.getInstance().get(cx.getSessionId(), hibSession)), hibSession, query, true);
					if (courses != null && !courses.isEmpty()) {
						ArrayList<ClassAssignmentInterface.CourseAssignment> results = new ArrayList<ClassAssignmentInterface.CourseAssignment>();
						for (CourseOffering c: courses) {
							if (matcher.match(new XCourseId(c)) && matchFilter(filter, c, dayOfWeekOffset)) {
								CourseAssignment course = new CourseAssignment();
								course.setCourseId(c.getUniqueId());
								course.setSubject(c.getSubjectAreaAbbv());
								course.setCourseNbr(c.getCourseNbr());
								course.setTitle(c.getTitle());
								course.setNote(c.getScheduleBookNote());
								if (c.getCredit() != null) {
									course.setCreditText(c.getCredit().creditText());
									course.setCreditAbbv(c.getCredit().creditAbbv());
								}
								course.setTitle(c.getTitle());
								course.setHasUniqueName(true);
								course.setHasCrossList(c.getInstructionalOffering().hasCrossList());
								course.setCanWaitList(c.getInstructionalOffering().effectiveWaitList());
								course.setParentCourseId(c.getParentOffering() == null ? null : c.getParentOffering().getUniqueId());
								boolean unlimited = false;
								int courseLimit = 0;
								int snapshotLimit = 0;
								for (Iterator<InstrOfferingConfig> i = c.getInstructionalOffering().getInstrOfferingConfigs().iterator(); i.hasNext(); ) {
									InstrOfferingConfig cfg = i.next();
									if (cfg.isUnlimitedEnrollment()) unlimited = true;
									if (cfg.getLimit() != null) courseLimit += cfg.getLimit();
									Integer snapshot = cfg.getSnapShotLimit();
									if (snapshot != null)
										snapshotLimit += snapshot.intValue();
									
								}
								if (c.getReservation() != null)
									courseLimit = c.getReservation();
					            if (courseLimit >= 9999) unlimited = true;
								course.setLimit(unlimited ? -1 : courseLimit);
								course.setSnapShotLimit(snapshotLimit);
								course.setProjected(c.getProjectedDemand());
								course.setEnrollment(c.getEnrollment());
								course.setLastLike(c.getDemand());
								results.add(course);
								for (InstrOfferingConfig config: c.getInstructionalOffering().getInstrOfferingConfigs()) {
									if (config.getEffectiveInstructionalMethod() != null)
										course.addInstructionalMethod(config.getEffectiveInstructionalMethod().getUniqueId(), config.getEffectiveInstructionalMethod().getLabel());
									else
										course.setHasNoInstructionalMethod(true);
								}
							}
						}
						if (!results.isEmpty()) {
							ListCourseOfferings.setSelection(results);
							return results;
						}
					}
				} catch (Exception e) {
					sLog.error("Failed to use the custom course lookup: " + e.getMessage(), e);
				}
			}
			
			List<String> types = new ArrayList<String>();;
			for (String ref: matcher.getAllowedCourseTypes())
				types.add(ref);
			if (!matcher.isAllCourseTypes() && !matcher.isNoCourseType() && types.isEmpty()) throw new SectioningException(MSG.exceptionCourseDoesNotExist(query));

			List<OverrideType> overrides = hibSession.createQuery("from OverrideType order by label", OverrideType.class).setCacheable(true).list();
			
			StudentSchedulingRule rule = (cx.getStudentId() == null ? null : StudentSchedulingRule.getRuleFilter(cx.getStudentId(), server, sessionContext));

			boolean excludeNotOffered = ApplicationProperty.CourseRequestsShowNotOffered.isFalse();
			ArrayList<ClassAssignmentInterface.CourseAssignment> results = new ArrayList<ClassAssignmentInterface.CourseAssignment>();
			org.unitime.timetable.onlinesectioning.match.CourseMatcher parent = matcher.getParentCourseMatcher();
			Query<CourseOffering> q = hibSession.createQuery(
					"select c from CourseOffering c left outer join c.courseType ct where " +
					(excludeNotOffered ? "c.instructionalOffering.notOffered = false and " : "") +
					"c.subjectArea.session.uniqueId = :sessionId and c.subjectArea.department.allowStudentScheduling = true and (" +
					"(lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr) like :q || '%' or lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr || ' - ' || c.title) like :q || '%') " +
					(query.length()>2 ? "or lower(c.title) like '%' || :q || '%'" : "") +
					" or lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr) like '% - ' || :q || '%'" +
					" or lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr || ' - ' || c.title) like '% - ' || :q || '%'" +
					" or lower(c.courseNbr) like :q || '%') " +
					(matcher.isAllCourseTypes() ? "" : matcher.isNoCourseType() ? types.isEmpty() ? " and ct is null " : " and (ct is null or ct.reference in :types) " : " and ct.reference in :types ") +
					"order by case " +
					"when lower(c.subjectArea.subjectAreaAbbreviation || ' ' || c.courseNbr) like :q || '%' then 0 else 1 end," + // matches on course name first
					"c.subjectArea.subjectAreaAbbreviation, c.courseNbr", CourseOffering.class);
			if (!matcher.isAllCourseTypes() && !types.isEmpty())
				q.setParameterList("types", types);
			for (CourseOffering c: q
					.setParameter("q", query.toLowerCase())
					.setParameter("sessionId", cx.getSessionId())
					.setCacheable(true).setMaxResults(limit == null || limit <= 0 || parent != null ? Integer.MAX_VALUE : limit).list()) {
				if (parent != null && !parent.match(new XCourseId(c))) continue;
				if (!matchFilter(filter, c, dayOfWeekOffset)) continue;
				CourseAssignment course = new CourseAssignment();
				course.setCourseId(c.getUniqueId());
				course.setSubject(c.getSubjectAreaAbbv());
				course.setCourseNbr(c.getCourseNbr());
				course.setTitle(c.getTitle());
				course.setNote(c.getScheduleBookNote());
				if (c.getCredit() != null) {
					course.setCreditText(c.getCredit().creditText());
					course.setCreditAbbv(c.getCredit().creditAbbv());
				}
				course.setTitle(c.getTitle());
				course.setHasUniqueName(true);
				course.setHasCrossList(c.getInstructionalOffering().hasCrossList());
				course.setCanWaitList(c.getInstructionalOffering().effectiveWaitList());
				course.setParentCourseId(c.getParentOffering() == null ? null : c.getParentOffering().getUniqueId());
				if (overrides != null && !overrides.isEmpty()) {
					for (OverrideType override: overrides)
						if (!c.getDisabledOverrides().contains(override))
							course.addOverride(override.getReference(), override.getLabel());
				}
				boolean unlimited = false;
				int courseLimit = 0;
				for (Iterator<InstrOfferingConfig> i = c.getInstructionalOffering().getInstrOfferingConfigs().iterator(); i.hasNext(); ) {
					InstrOfferingConfig cfg = i.next();
					if (cfg.isUnlimitedEnrollment()) unlimited = true;
					if (cfg.getLimit() != null) courseLimit += cfg.getLimit();
				}
				if (c.getReservation() != null)
					courseLimit = c.getReservation();
	            if (courseLimit >= 9999) unlimited = true;
				course.setLimit(unlimited ? -1 : courseLimit);
				course.setProjected(c.getProjectedDemand());
				course.setEnrollment(c.getEnrollment());
				course.setLastLike(c.getDemand());
				results.add(course);
				for (InstrOfferingConfig config: c.getInstructionalOffering().getInstrOfferingConfigs()) {
					boolean imAvailable = true;
					if (rule != null) {
						if (rule.isDisjunctive()) {
							if (rule.hasCourseName() && rule.matchesCourseName(c.getCourseName())) {
							} else if (rule.hasCourseType() && rule.matchesCourseType(c.getCourseType())) {
							} else if (rule.hasInstructionalMethod() && rule.matchesInstructionalMethod(config.getEffectiveInstructionalMethod())) {
							} else { imAvailable = false; }
						} else {
							if (!rule.matchesInstructionalMethod(config.getEffectiveInstructionalMethod())) { imAvailable = false; }
						}
					}
					if (imAvailable) {
						if (config.getEffectiveInstructionalMethod() != null)
							course.addInstructionalMethod(config.getEffectiveInstructionalMethod().getUniqueId(), config.getEffectiveInstructionalMethod().getLabel());
						else
							course.setHasNoInstructionalMethod(true);
					}
				}
				if (parent != null && limit != null && limit > 0 && results.size() >= limit) break;
			}
			if (results.isEmpty()) {
				if (filter == null || filter.isEmpty())
					throw new SectioningException(MSG.exceptionCourseDoesNotExist(query));
				else 
					throw new SectioningException(MSG.exceptionNoCourseMatchingFilter(query));
			}
			if (ApplicationProperty.ListCourseOfferingsMatchingCampusFirst.isTrue() && cx.getStudentId() != null) {
				Student student = StudentDAO.getInstance().get(cx.getStudentId());
				if (student != null) {
					StudentAreaClassificationMajor primary = student.getPrimaryAreaClasfMajor();
					String campus = (primary == null || primary.getCampus() == null ? null : primary.getCampus().getReference());
					if (campus != null && !campus.equals(student.getSession().getAcademicInitiative())) {
						ExternalTermProvider ext = getExternalTermProvider();
						AcademicSessionInfo info = new AcademicSessionInfo(SessionDAO.getInstance().get(cx.getSessionId(), hibSession));
						List<CourseAssignment> ret = new ArrayList<CourseAssignment>(results.size());
						for (CourseAssignment ca: results) {
							if (ext == null) {
								if (ca.getSubject().startsWith(campus + " - ")) ret.add(ca);
							} else {
								if (campus.equals(ext.getExternalCourseCampus(info, ca.getSubject(), ca.getCourseNbr()))) ret.add(ca);
							}
						}
						if (ret.isEmpty()) return results;
						for (CourseAssignment ca: results) {
							if (ext == null) {
								if (!ca.getSubject().startsWith(campus + " - ")) ret.add(ca);
							} else {
								if (!campus.equals(ext.getExternalCourseCampus(info, ca.getSubject(), ca.getCourseNbr()))) ret.add(ca);
							}
						}
						return ret;
					}
				}
			}
			return results;
		} else {
			Collection<ClassAssignmentInterface.CourseAssignment> results = null;
			try {
				results = server.execute(server.createAction(ListCourseOfferings.class)
						.withFilter(filter).forQuery(query).withLimit(limit)
						.withMatcher(matcher).forStudent(cx.getStudentId()), currentUser(cx));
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
			if (results == null || results.isEmpty()) {
				if (filter == null || filter.isEmpty())
					throw new SectioningException(MSG.exceptionCourseDoesNotExist(query));
				else 
					throw new SectioningException(MSG.exceptionNoCourseMatchingFilter(query));
			}
			return results;
		}
	}
	
	
	protected boolean matchFilter(Filter filter, CourseOffering co, int dayOfWeekOffset) {
		if (filter == null) return true;
		if (filter.getCreditMin() != null && co.getCredit() != null) {
			Float credit = co.getCredit().getMaxCredit();
			if (credit != null && credit < filter.getCreditMin()) return false;
		}
		if (filter.getCreditMax() != null && co.getCredit() != null) {
			Float credit = co.getCredit().getMinCredit();
			if (credit != null && credit > filter.getCreditMax()) return false;
		}
		if (filter.hasInstructor()) {
			boolean match = false;
			cfg: for (InstrOfferingConfig cfg: co.getInstructionalOffering().getInstrOfferingConfigs())
				for (SchedulingSubpart ss: cfg.getSchedulingSubparts())
					for (Class_ c: ss.getClasses()) {
						if (!c.isEnabledForStudentScheduling()) continue;
						if (matchInstructorName(filter, c) && matchDates(dayOfWeekOffset, filter, c)) { match = true; break cfg; }
					}
			if (!match) return false;
		}
		if (filter.hasDates()) {
			boolean match = false;
			cfg: for (InstrOfferingConfig cfg: co.getInstructionalOffering().getInstrOfferingConfigs()) {
				for (SchedulingSubpart ss: cfg.getSchedulingSubparts()) {
					boolean matchClass = false;
					c: for (Class_ c: ss.getClasses()) {
						if (!c.isEnabledForStudentScheduling()) continue;
						if (matchDates(dayOfWeekOffset, filter, c)) {
							Class_ p = c.getParentClass();
							while (p != null) {
								if (!matchDates(dayOfWeekOffset, filter, p)) continue c;
								p = p.getParentClass();
							}
							matchClass = true; break;
						}
					}
					if (!matchClass) continue cfg;
				}
				match = true; break;
			}
			if (!match) return false;
		}
		return true;
	}
	
	private boolean matchInstructorName(Filter filter, Class_ clazz) {
		if (!filter.hasInstructor()) return true;
		if (clazz.isDisplayInstructor())
			for (ClassInstructor ci: clazz.getClassInstructors())
				if (matchName(filter.getInstructor(), ci.getInstructor())) return true;
		return false;
	}
	
	private boolean matchDates(int dayOfWeekOffset, Filter filter, Class_ clazz) {
		if (!filter.hasDates()) return true;
		Assignment ass = clazz.getCommittedAssignment();
		if (ass == null) {
			DatePattern dp = clazz.effectiveDatePattern();
			if (filter.getDaysFrom() != null && dp != null && dp.getFirstMeeting(0, dayOfWeekOffset) < filter.getDaysFrom()) return false;
			if (filter.getDaysTo() != null && dp != null && dp.getLastMeeting(0, dayOfWeekOffset) > filter.getDaysTo()) return false;
		} else {
			DatePattern dp = ass.getDatePattern();
			if (filter.getDaysFrom() != null && dp.getFirstMeeting(ass.getDays(), dayOfWeekOffset) < filter.getDaysFrom()) return false;
			if (filter.getDaysTo() != null && dp.getLastMeeting(ass.getDays(), dayOfWeekOffset) > filter.getDaysTo()) return false;
		}
		return true;
	}
	
	private boolean matchName(String instructor, NameInterface name) {
		for (StringTokenizer s = new StringTokenizer(instructor); s.hasMoreTokens(); ) {
			String token = s.nextToken().toLowerCase();
			if (name.getFirstName() != null && name.getFirstName().toLowerCase().startsWith(token)) continue;
			if (name.getMiddleName() != null && name.getMiddleName().toLowerCase().startsWith(token)) continue;
			if (name.getLastName() != null && name.getLastName().toLowerCase().startsWith(token)) continue;
			if (name.getAcademicTitle() != null && name.getAcademicTitle().toLowerCase().startsWith(token)) continue;
			return false;
		}
		return true;
	}
}
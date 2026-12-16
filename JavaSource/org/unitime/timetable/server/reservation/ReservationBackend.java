package org.unitime.timetable.server.reservation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.TreeSet;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.unitime.localization.impl.Localization;
import org.unitime.timetable.defaults.ApplicationProperty;
import org.unitime.timetable.defaults.UserProperty;
import org.unitime.timetable.gwt.resources.GwtConstants;
import org.unitime.timetable.gwt.resources.GwtMessages;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.ReservationException;
import org.unitime.timetable.gwt.shared.ReservationInterface;
import org.unitime.timetable.model.AcademicArea;
import org.unitime.timetable.model.AcademicClassification;
import org.unitime.timetable.model.Class_;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.CourseReservation;
import org.unitime.timetable.model.CurriculumOverrideReservation;
import org.unitime.timetable.model.CurriculumProjectionRule;
import org.unitime.timetable.model.CurriculumReservation;
import org.unitime.timetable.model.GroupOverrideReservation;
import org.unitime.timetable.model.IndividualOverrideReservation;
import org.unitime.timetable.model.IndividualReservation;
import org.unitime.timetable.model.InstrOfferingConfig;
import org.unitime.timetable.model.InstructionalOffering;
import org.unitime.timetable.model.LearningCommunityReservation;
import org.unitime.timetable.model.Location;
import org.unitime.timetable.model.OverrideReservation;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.PosMajorConcentration;
import org.unitime.timetable.model.PosMinor;
import org.unitime.timetable.model.Reservation;
import org.unitime.timetable.model.SchedulingSubpart;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.StudentGroup;
import org.unitime.timetable.model.StudentGroupReservation;
import org.unitime.timetable.model.UniversalOverrideReservation;
import org.unitime.timetable.model.comparators.ClassComparator;
import org.unitime.timetable.model.comparators.InstrOfferingConfigComparator;
import org.unitime.timetable.model.comparators.SchedulingSubpartComparator;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.permissions.Permission;
import org.unitime.timetable.solver.ClassAssignmentProxy;
import org.unitime.timetable.solver.ClassAssignmentProxy.AssignmentInfo;
import org.unitime.timetable.solver.service.AssignmentService;
import org.unitime.timetable.util.Constants;

public abstract class ReservationBackend {
	protected static GwtConstants CONSTANTS = Localization.create(GwtConstants.class);
	protected static GwtMessages MESSAGES = Localization.create(GwtMessages.class);
	protected static Log sLog = LogFactory.getLog(ReservationBackend.class);
	
	@Autowired Permission<InstructionalOffering> permissionOfferingLockNeeded;
	
	@Autowired Permission<InstructionalOffering> permissionOfferingLockNeededOnlyWhenWaitListing;
	
	@Autowired AssignmentService<ClassAssignmentProxy> classAssignmentService;
	
	protected Long getAcademicSessionId(SessionContext context) {
		return context.getUser().getCurrentAcademicSessionId();
	}
	
	protected ReservationInterface.Offering convert(InstructionalOffering io, Long courseId, SessionContext sessionContext, org.hibernate.Session hibSession) throws ReservationException, PageAccessException {
		return convert(io, courseId, hibSession, permissionOfferingLockNeededOnlyWhenWaitListing, sessionContext, classAssignmentService.getAssignment());
	}
	
	public static ReservationInterface.Offering convert(InstructionalOffering io, Long courseId, org.hibernate.Session hibSession,
			Permission<InstructionalOffering> permissionOfferingLockNeededOnlyWhenWaitListing, SessionContext sessionContext,
			ClassAssignmentProxy assignments
			) {
		CourseOffering cc = io.getControllingCourseOffering();
		if (courseId != null) {
			for (CourseOffering co: io.getCourseOfferings())
				if (courseId.equals(co.getUniqueId()))  { cc = co; break; }
		}
		ReservationInterface.Offering offering = new ReservationInterface.Offering();
		offering.setAbbv(io.getCourseName());
		offering.setName(io.getControllingCourseOffering().getTitle());
		offering.setId(io.getUniqueId());
		offering.setOffered(!io.isNotOffered());
		offering.setUnlockNeeded(permissionOfferingLockNeededOnlyWhenWaitListing != null && permissionOfferingLockNeededOnlyWhenWaitListing.check(sessionContext.getUser(), io));
		for (CourseOffering co: io.getCourseOfferings()) {
			ReservationInterface.Course course = new ReservationInterface.Course();
			course.setId(co.getUniqueId());
			course.setAbbv(co.getCourseName());
			course.setName(co.getTitle());
			course.setControl(co.isIsControl());
			course.setLimit(co.getReservation());
			offering.getCourses().add(course);
		}
		String nameFormat = UserProperty.NameFormat.get(sessionContext.getUser());
		List<InstrOfferingConfig> configs = new ArrayList<InstrOfferingConfig>(io.getInstrOfferingConfigs());
		Collections.sort(configs, new InstrOfferingConfigComparator(null));
		for (InstrOfferingConfig ioc: configs) {
			ReservationInterface.Config config = new ReservationInterface.Config();
			config.setId(ioc.getUniqueId());
			config.setName(ioc.getName());
			config.setAbbv(ioc.getName());
			config.setLimit(ioc.isUnlimitedEnrollment() ? null : ioc.getLimit());
			config.setInstructionalMethod(ioc.getInstructionalMethod() == null ? null : ioc.getInstructionalMethod().getLabel());
			offering.getConfigs().add(config);
			TreeSet<SchedulingSubpart> subparts = new TreeSet<SchedulingSubpart>(new SchedulingSubpartComparator());
			subparts.addAll(ioc.getSchedulingSubparts());
			for (SchedulingSubpart ss: subparts) {
				ReservationInterface.Subpart subpart = new ReservationInterface.Subpart();
				subpart.setId(ss.getUniqueId());
				String suffix = ss.getSchedulingSubpartSuffix(hibSession);
				subpart.setAbbv(ss.getItypeDesc() + (suffix == null || suffix.isEmpty() ? "" : " " + suffix));
				subpart.setName(ss.getSchedulingSubpartLabel());
				subpart.setConfig(config);
				config.getSubparts().add(subpart);
				if (ss.getParentSubpart() != null)
					subpart.setParentId(ss.getParentSubpart().getUniqueId());
				List<Class_> classes = new ArrayList<Class_>(ss.getClasses());
				Collections.sort(classes, new ClassComparator(ClassComparator.COMPARE_BY_HIERARCHY));
				for (Class_ c: classes) {
					ReservationInterface.Clazz clazz = new ReservationInterface.Clazz();
					clazz.setId(c.getUniqueId());
					clazz.setAbbv(ss.getItypeDesc() + " " + c.getSectionNumberString(hibSession));
					clazz.setName(c.getClassLabel(hibSession));
					clazz.setExternalId(c.getClassSuffix(cc));
					if (assignments != null) {
						try {
							AssignmentInfo a = assignments.getAssignment(c);
							if (a != null) {
								clazz.setDate(a.getDatePattern() != null ? a.getDatePattern().getName() : null);
								if (a.getTimeLocation() != null) {
					    			String time = "";
					    			Integer firstDay = ApplicationProperty.TimePatternFirstDayOfWeek.intValue();
					    			for (int i = 0; i < CONSTANTS.shortDays().length; i++) {
					    				int idx = (firstDay == null ? i : (i + firstDay) % 7);
					    				if ((Constants.DAY_CODES[idx] & a.getTimeLocation().getDayCode()) != 0) time += CONSTANTS.shortDays()[idx];
					    			}
					   				time += " " + a.getTimeLocation().getStartTimeHeader(CONSTANTS.useAmPm()) +
					   						" - " + a.getTimeLocation().getEndTimeHeader(CONSTANTS.useAmPm());
					   				clazz.setTime(time);
								}
								if (a.getRooms() != null && !a.getRooms().isEmpty()) {
									String rooms = "";
									for (Location location: a.getRooms()) {
										if (!rooms.isEmpty()) rooms += ", ";
										rooms += location.getLabel();
									}
									clazz.setRoom(rooms);
								}
							}
						} catch (Exception e) {}
					}
					clazz.setInstructor(c.instructorText(nameFormat, "; "));
					if (c.isCancelled() != null)
						clazz.setCancelled(c.isCancelled());
					subpart.getClasses().add(clazz);
					clazz.setSubpart(subpart);
					clazz.setLimit(c.getClassLimit());
					if (c.getParentClass() != null)
						clazz.setParentId(c.getParentClass().getUniqueId());
					clazz.setEnrollment(c.getEnrollment());
				}
			}
		}
		return offering;
	}
	
	protected ReservationInterface convert(Reservation reservation, String nameFormat, SessionContext context, org.hibernate.Session hibSession) {
		ReservationInterface r = null;
		CourseOffering co = reservation.getInstructionalOffering().getControllingCourseOffering();
		if (reservation instanceof CourseReservation) {
			co = ((CourseReservation) reservation).getCourse();
			ReservationInterface.Course course = new ReservationInterface.Course();
			course.setId(co.getUniqueId());
			course.setAbbv(co.getCourseName());
			course.setControl(co.isIsControl());
			course.setName(co.getTitle());
			course.setLimit(co.getReservation());
			r = new ReservationInterface.CourseReservation();
			((ReservationInterface.CourseReservation) r).setCourse(course);
			r.setLastLike(co.getDemand());
			r.setEnrollment(co.getEnrollment());
			r.setProjection(co.getProjectedDemand());
		} else if (reservation instanceof IndividualReservation) {
			r = new ReservationInterface.IndividualReservation();
			if (reservation instanceof OverrideReservation) {
				r = new ReservationInterface.OverrideReservation(((OverrideReservation)reservation).getOverrideType());
			}
			List<Long> sId = new ArrayList<Long>();
			for (Student student: ((IndividualReservation) reservation).getStudents()) {
				ReservationInterface.IdName s = new ReservationInterface.IdName();
				s.setId(student.getUniqueId());
				s.setAbbv(student.getExternalUniqueId());
				s.setName(student.getName(nameFormat));
				((ReservationInterface.IndividualReservation) r).getStudents().add(s);
				sId.add(student.getUniqueId());
			}
			Collections.sort(((ReservationInterface.IndividualReservation) r).getStudents(), new Comparator<ReservationInterface.IdName>() {
				@Override
				public int compare(ReservationInterface.IdName s1, ReservationInterface.IdName s2) {
					int cmp = s1.getName().compareTo(s2.getName());
					if (cmp != 0) return cmp;
					return s1.getAbbv().compareTo(s2.getAbbv());
				}
			});
			if (!sId.isEmpty()) {
				Number enrollment = hibSession.createQuery(
						"select count(distinct e.student) " +
						"from StudentClassEnrollment e where " +
						"e.courseOffering.instructionalOffering.uniqueId = :offeringId " +
						"and e.student.uniqueId in :studentIds", Number.class)
						.setParameterList("studentIds", sId)
						.setParameter("offeringId", reservation.getInstructionalOffering().getUniqueId()).setCacheable(true).uniqueResult();
				if (enrollment.intValue() > 0)
					r.setEnrollment(enrollment.intValue());
			}
		} else if (reservation instanceof CurriculumReservation) {
			CurriculumReservation cr = (CurriculumReservation) reservation;
			r = new ReservationInterface.CurriculumReservation();
			ReservationInterface.Areas curriculum = new ReservationInterface.Areas();
			List<String> aaCodes = new ArrayList<String>();
			List<Long> aaIds = new ArrayList<Long>();
			for (AcademicArea area: cr.getAreas()) {
				ReservationInterface.IdName aa = new ReservationInterface.IdName();
				aa.setId(area.getUniqueId());
				aa.setAbbv(area.getAcademicAreaAbbreviation());
				aa.setName(Constants.curriculaToInitialCase(area.getTitle()));
				curriculum.getAreas().add(aa);
				aaCodes.add(area.getAcademicAreaAbbreviation());
				aaIds.add(area.getUniqueId());
			}
			List<String> cfCodes = new ArrayList<String>();
			List<Long> cfIds = new ArrayList<Long>();
			for (AcademicClassification classification: cr.getClassifications()) {
				ReservationInterface.IdName clasf = new ReservationInterface.IdName();
				clasf.setId(classification.getUniqueId());
				clasf.setName(Constants.curriculaToInitialCase(classification.getName()));
				clasf.setAbbv(classification.getCode());
				curriculum.getClassifications().add(clasf);
				cfCodes.add(classification.getCode());
				cfIds.add(classification.getUniqueId());
			}
			List<String> mjCodes = new ArrayList<String>();
			List<Long> mjIds = new ArrayList<Long>();
			for (PosMajor major: cr.getMajors()) {
				ReservationInterface.IdName mj = new ReservationInterface.IdName();
				mj.setId(major.getUniqueId());
				mj.setAbbv(major.getCode());
				mj.setName(Constants.curriculaToInitialCase(major.getName()));
				for (AcademicArea aa: major.getAcademicAreas())
					if (cr.getAreas().contains(aa)) {
						mj.setParentId(aa.getUniqueId());
						break;
					}
				curriculum.getMajors().add(mj);
				mjCodes.add(major.getCode());
				mjIds.add(major.getUniqueId());
			}
			List<String> mnCodes = new ArrayList<String>();
			List<Long> mnIds = new ArrayList<Long>();
			for (PosMinor minor: cr.getMinors()) {
				ReservationInterface.IdName mn = new ReservationInterface.IdName();
				mn.setId(minor.getUniqueId());
				mn.setAbbv(minor.getCode());
				mn.setName(Constants.curriculaToInitialCase(minor.getName()));
				for (AcademicArea aa: minor.getAcademicAreas())
					if (cr.getAreas().contains(aa)) {
						mn.setParentId(aa.getUniqueId());
						break;
					}
				curriculum.getMinors().add(mn);
				mnCodes.add(minor.getCode());
				mnIds.add(minor.getUniqueId());
			}
			List<String> ccCodes = new ArrayList<String>();
			List<Long> ccIds = new ArrayList<Long>();
			for (PosMajorConcentration conc: cr.getConcentrations()) {
				ReservationInterface.IdName cc = new ReservationInterface.IdName();
				cc.setId(conc.getUniqueId());
				cc.setAbbv(conc.getCode());
				cc.setName(Constants.curriculaToInitialCase(conc.getName()));
				cc.setParentId(conc.getMajor().getUniqueId());
				curriculum.getConcentrations().add(cc);
				ccCodes.add(conc.getCode());
				ccIds.add(conc.getUniqueId());
			}
			if (curriculum.getAreas().size() > 1)
				Collections.sort(curriculum.getAreas(), new Comparator<ReservationInterface.IdName>() {
					@Override
					public int compare(ReservationInterface.IdName s1, ReservationInterface.IdName s2) {
						int cmp = s1.getAbbv().compareTo(s2.getAbbv());
						if (cmp != 0) return cmp;
						cmp = s1.getName().compareTo(s2.getName());
						if (cmp != 0) return cmp;
						return s1.getId().compareTo(s2.getId());
					}
				});
			Collections.sort(curriculum.getMajors(), new Comparator<ReservationInterface.IdName>() {
				@Override
				public int compare(ReservationInterface.IdName s1, ReservationInterface.IdName s2) {
					int cmp = s1.getAbbv().compareTo(s2.getAbbv());
					if (cmp != 0) return cmp;
					cmp = s1.getName().compareTo(s2.getName());
					if (cmp != 0) return cmp;
					return s1.getId().compareTo(s2.getId());
				}
			});
			Collections.sort(curriculum.getClassifications(), new Comparator<ReservationInterface.IdName>() {
				@Override
				public int compare(ReservationInterface.IdName s1, ReservationInterface.IdName s2) {
					int cmp = s1.getAbbv().compareTo(s2.getAbbv());
					if (cmp != 0) return cmp;
					cmp = s1.getName().compareTo(s2.getName());
					if (cmp != 0) return cmp;
					return s1.getId().compareTo(s2.getId());
				}
			});
			Collections.sort(curriculum.getMinors(), new Comparator<ReservationInterface.IdName>() {
				@Override
				public int compare(ReservationInterface.IdName s1, ReservationInterface.IdName s2) {
					int cmp = s1.getAbbv().compareTo(s2.getAbbv());
					if (cmp != 0) return cmp;
					cmp = s1.getName().compareTo(s2.getName());
					if (cmp != 0) return cmp;
					return s1.getId().compareTo(s2.getId());
				}
			});
			Collections.sort(curriculum.getConcentrations(), new Comparator<ReservationInterface.IdName>() {
				@Override
				public int compare(ReservationInterface.IdName s1, ReservationInterface.IdName s2) {
					int cmp = s1.getAbbv().compareTo(s2.getAbbv());
					if (cmp != 0) return cmp;
					cmp = s1.getName().compareTo(s2.getName());
					if (cmp != 0) return cmp;
					return s1.getId().compareTo(s2.getId());
				}
			});
			((ReservationInterface.CurriculumReservation) r).setCurriculum(curriculum);
			if (!mjIds.isEmpty() || mnIds.isEmpty()) {
				org.hibernate.query.Query<Number> q = hibSession.createQuery(
						"select count(distinct e.student) " +
						"from StudentClassEnrollment e inner join e.student.areaClasfMajors a inner join a.major m " +
								(ccIds.isEmpty() ? "" : "left outer join a.concentration c ") + "where " +
						"e.courseOffering.instructionalOffering.uniqueId = :offeringId " +
						(mjIds.isEmpty() ? "" : " and m.uniqueId in :mjIds") +
						(cfIds.isEmpty() ? "" : " and a.academicClassification.uniqueId in :cfIds") +
						(aaIds.isEmpty() ? "" : " and a.academicArea.uniqueId in :aaIds") +
						(ccIds.isEmpty() ? "" : " and (c is null or c.uniqueId in :ccIds)"), Number.class);
				if (!mjIds.isEmpty()) q.setParameterList("mjIds", mjIds);
				if (!cfIds.isEmpty()) q.setParameterList("cfIds", cfIds);
				if (!aaIds.isEmpty()) q.setParameterList("aaIds", aaIds);
				if (!ccIds.isEmpty()) q.setParameterList("ccIds", ccIds);
				Number enrollment = q.setParameter("offeringId", reservation.getInstructionalOffering().getUniqueId())
						.setCacheable(true).uniqueResult();
				if (enrollment.intValue() > 0)
					r.setEnrollment(enrollment.intValue());
			}
			if (!mnIds.isEmpty()) {
				org.hibernate.query.Query<Number> q = hibSession.createQuery(
						"select count(distinct e.student) " +
						"from StudentClassEnrollment e inner join e.student.areaClasfMinors a inner join a.minor m where " +
						"e.courseOffering.instructionalOffering.uniqueId = :offeringId and m.uniqueId in :mnIds" +
						(cfIds.isEmpty() ? "" : " and a.academicClassification.uniqueId in :cfIds") +
						(aaIds.isEmpty() ? "" : " and a.academicArea.uniqueId in :aaIds"), Number.class);
				q.setParameterList("mnIds", mnIds);
				if (!cfIds.isEmpty()) q.setParameterList("cfIds", cfIds);
				if (!aaIds.isEmpty()) q.setParameterList("aaIds", aaIds);
				Number enrollment = q.setParameter("offeringId", reservation.getInstructionalOffering().getUniqueId())
						.setCacheable(true).uniqueResult();
				if (enrollment.intValue() > 0)
					r.setEnrollment(enrollment.intValue() + (r.getEnrollment() == null ? 0 : r.getEnrollment().intValue()));
			}
			/*
			Number lastLike = hibSession.createQuery(
					"select count(distinct s) from " +
					"LastLikeCourseDemand x inner join x.student s inner join s.areaClasfMajors a inner join a.major m " +
					"inner join a.academicClassification f inner join a.academicArea r, CourseOffering co where " +
					"x.subjectArea.session.uniqueId = :sessionId and co.instructionalOffering.uniqueId = :offeringId and "+
					"co.subjectArea.uniqueId = x.subjectArea.uniqueId and " +
					"((x.coursePermId is not null and co.permId=x.coursePermId) or (x.coursePermId is null and co.courseNbr=x.courseNbr)) " +
					"and r.academicAreaAbbreviation = :areaAbbv" +
					(mjCodes.isEmpty() ? "" : " and m.code in (" + mjCodes + ")") +
					(cfCodes.isEmpty() ? "" : " and f.code in (" + cfCodes + ")"), Number.class)
					.setParameter("sessionId", getAcademicSessionId())
					.setParameter("offeringId", reservation.getInstructionalOffering().getUniqueId())
					.setParameter("areaAbbv", cr.getArea().getAcademicAreaAbbreviation()).uniqueResult();
			r.setLastLike(lastLike.intValue());
			*/
			float projection = 0f;
			int lastLike = 0;
			if (!mjCodes.isEmpty() || mjCodes.isEmpty())
				for (AcademicArea area: cr.getAreas()) {
					Hashtable<String,HashMap<String, Float>> rules = getRules(hibSession, area.getUniqueId());
					org.hibernate.query.Query<Object[]> q = hibSession.createQuery(
							"select count(distinct x.student), m.code, f.code from " +
							"LastLikeCourseDemand x inner join x.student s inner join s.areaClasfMajors a inner join a.major m " +
							"inner join a.academicClassification f inner join a.academicArea r"+
							(ccCodes.isEmpty() ? "" : " left outer join a.concentration c") +
							", CourseOffering co left outer join co.demandOffering do where " +
							"x.subjectArea.session.uniqueId = :sessionId and co.instructionalOffering.uniqueId = :offeringId and "+
							"((co.subjectArea.uniqueId = x.subjectArea.uniqueId and ((x.coursePermId is not null and co.permId=x.coursePermId) or (x.coursePermId is null and co.courseNbr=x.courseNbr))) or "+
							"(do is not null and do.subjectArea.uniqueId = x.subjectArea.uniqueId and ((x.coursePermId is not null and do.permId=x.coursePermId) or (x.coursePermId is null and do.courseNbr=x.courseNbr))))"+
							"and r.academicAreaAbbreviation = :areaAbbv" +
							(mjCodes.isEmpty() ? "" : " and m.code in :mjCodes") +
							(cfCodes.isEmpty() ? "" : " and f.code in :cfCodes") +
							(ccCodes.isEmpty() ? "" : " and (c is null or c.code in :ccCodes)") +
							" group by m.code, f.code", Object[].class); 
					if (!mjCodes.isEmpty()) q.setParameterList("mjCodes", mjCodes);
					if (!cfCodes.isEmpty()) q.setParameterList("cfCodes", cfCodes);
					if (!ccCodes.isEmpty()) q.setParameterList("ccCodes", ccCodes);
					for (Object[] o: q
							.setParameter("sessionId", getAcademicSessionId(context))
							.setParameter("offeringId", reservation.getInstructionalOffering().getUniqueId())
							.setParameter("areaAbbv", area.getAcademicAreaAbbreviation()).setCacheable(true).list()) {
						int nrStudents = ((Number)o[0]).intValue();
						lastLike += Math.round(nrStudents);
						projection += getProjection(rules, (String)o[1], (String)o[2]) * nrStudents;
					}
				}
			if (!mnIds.isEmpty())
				for (AcademicArea area: cr.getAreas()) {
					org.hibernate.query.Query<Object[]> q = hibSession.createQuery(
							"select count(distinct x.student), m.code, f.code from " +
							"LastLikeCourseDemand x inner join x.student s inner join s.areaClasfMinors a inner join a.minor m " +
							"inner join a.academicClassification f inner join a.academicArea r, CourseOffering co left outer join co.demandOffering do where " +
							"x.subjectArea.session.uniqueId = :sessionId and co.instructionalOffering.uniqueId = :offeringId and "+
							"((co.subjectArea.uniqueId = x.subjectArea.uniqueId and ((x.coursePermId is not null and co.permId=x.coursePermId) or (x.coursePermId is null and co.courseNbr=x.courseNbr))) or "+
							"(do is not null and do.subjectArea.uniqueId = x.subjectArea.uniqueId and ((x.coursePermId is not null and do.permId=x.coursePermId) or (x.coursePermId is null and do.courseNbr=x.courseNbr))))"+
							"and r.academicAreaAbbreviation = :areaAbbv" +
							(mnCodes.isEmpty() ? "" : " and m.code in :mnCodes") +
							(cfCodes.isEmpty() ? "" : " and f.code in :cfCodes") +
							" group by m.code, f.code", Object[].class);
					if (!mnCodes.isEmpty()) q.setParameterList("mnCodes", mnCodes);
					if (!cfCodes.isEmpty()) q.setParameterList("cfCodes", cfCodes);
					for (Object[] o: q
							.setParameter("sessionId", getAcademicSessionId(context))
							.setParameter("offeringId", reservation.getInstructionalOffering().getUniqueId())
							.setParameter("areaAbbv", area.getAcademicAreaAbbreviation()).setCacheable(true).list()) {
						int nrStudents = ((Number)o[0]).intValue();
						lastLike += nrStudents;
						projection += nrStudents;
					}
				}
			if (lastLike > 0) {
				r.setLastLike(lastLike);
				r.setProjection(Math.round(projection));
			}
			
		} else if (reservation instanceof LearningCommunityReservation) {
			r = new ReservationInterface.LCReservation();
			
			StudentGroup sg = ((LearningCommunityReservation) reservation).getGroup();
			ReservationInterface.IdName group = new ReservationInterface.IdName();
			group.setId(sg.getUniqueId());
			group.setName(sg.getGroupName());
			group.setAbbv(sg.getGroupAbbreviation());
			group.setLimit(sg.getStudents().size());
			((ReservationInterface.LCReservation) r).setGroup(group);
			
			co = ((LearningCommunityReservation) reservation).getCourse();
			ReservationInterface.Course course = new ReservationInterface.Course();
			course.setId(co.getUniqueId());
			course.setAbbv(co.getCourseName());
			course.setControl(co.isIsControl());
			course.setName(co.getTitle());
			course.setLimit(co.getReservation());
			((ReservationInterface.LCReservation) r).setCourse(course);
			
			Number enrollment = hibSession.createQuery(
					"select count(distinct e.student) " +
					"from StudentClassEnrollment e inner join e.student.groups g where " +
					"e.courseOffering.uniqueId = :courseId " +
					"and g.uniqueId = :groupId", Number.class)
					.setParameter("courseId", course.getId())
					.setParameter("groupId", sg.getUniqueId()).setCacheable(true).uniqueResult();
			if (enrollment.intValue() > 0)
				r.setEnrollment(enrollment.intValue());

			Number lastLike = hibSession.createQuery(
					"select count(distinct x.student) from " +
					"LastLikeCourseDemand x inner join x.student s inner join s.groups g, CourseOffering co left outer join co.demandOffering do where " +
					"x.subjectArea.session.uniqueId = :sessionId and co.uniqueId = :courseId and "+
					"((co.subjectArea.uniqueId = x.subjectArea.uniqueId and ((x.coursePermId is not null and co.permId=x.coursePermId) or (x.coursePermId is null and co.courseNbr=x.courseNbr))) or "+
					"(do is not null and do.subjectArea.uniqueId = x.subjectArea.uniqueId and ((x.coursePermId is not null and do.permId=x.coursePermId) or (x.coursePermId is null and do.courseNbr=x.courseNbr))))"+
					"and g.groupAbbreviation = :groupAbbv", Number.class)
					.setParameter("sessionId", getAcademicSessionId(context))
					.setParameter("courseId", course.getId())
					.setParameter("groupAbbv", sg.getGroupAbbreviation())
					.setCacheable(true).uniqueResult();
			if (lastLike.intValue() > 0)
				r.setLastLike(lastLike.intValue());
		} else if (reservation instanceof StudentGroupReservation) {
			r = new ReservationInterface.GroupReservation();
			StudentGroup sg = ((StudentGroupReservation) reservation).getGroup();
			ReservationInterface.IdName group = new ReservationInterface.IdName();
			group.setId(sg.getUniqueId());
			group.setName(sg.getGroupName());
			group.setAbbv(sg.getGroupAbbreviation());
			group.setLimit(sg.getStudents().size());
			((ReservationInterface.GroupReservation) r).setGroup(group);
			Number enrollment = hibSession.createQuery(
					"select count(distinct e.student) " +
					"from StudentClassEnrollment e inner join e.student.groups g where " +
					"e.courseOffering.instructionalOffering.uniqueId = :offeringId " +
					"and g.uniqueId = :groupId", Number.class)
					.setParameter("offeringId", reservation.getInstructionalOffering().getUniqueId())
					.setParameter("groupId", sg.getUniqueId()).setCacheable(true).uniqueResult();
			if (enrollment.intValue() > 0)
				r.setEnrollment(enrollment.intValue());
			Number lastLike = hibSession.createQuery(
					"select count(distinct x.student) from " +
					"LastLikeCourseDemand x inner join x.student s inner join s.groups g, CourseOffering co left outer join co.demandOffering do where " +
					"x.subjectArea.session.uniqueId = :sessionId and co.instructionalOffering.uniqueId = :offeringId and "+
					"((co.subjectArea.uniqueId = x.subjectArea.uniqueId and ((x.coursePermId is not null and co.permId=x.coursePermId) or (x.coursePermId is null and co.courseNbr=x.courseNbr))) or "+
					"(do is not null and do.subjectArea.uniqueId = x.subjectArea.uniqueId and ((x.coursePermId is not null and do.permId=x.coursePermId) or (x.coursePermId is null and do.courseNbr=x.courseNbr))))"+
					"and g.groupAbbreviation = :groupAbbv", Number.class)
					.setParameter("sessionId", getAcademicSessionId(context))
					.setParameter("offeringId", reservation.getInstructionalOffering().getUniqueId())
					.setParameter("groupAbbv", sg.getGroupAbbreviation())
					.setCacheable(true).uniqueResult();
			if (lastLike.intValue() > 0)
				r.setLastLike(lastLike.intValue());
		} else if (reservation instanceof UniversalOverrideReservation) {
			r = new ReservationInterface.UniversalReservation();
			((ReservationInterface.UniversalReservation) r).setFilter(((UniversalOverrideReservation)reservation).getFilter());
			int enrl = 0;
			for (Student s: hibSession.createQuery(
					"select distinct e.student from StudentClassEnrollment e where e.courseOffering.instructionalOffering.uniqueId = :offeringId",
					Student.class).setParameter("offeringId", reservation.getInstructionalOffering().getUniqueId())
					.setCacheable(true).list()) {
				if (reservation.isApplicable(s, null)) enrl ++;
			}
			r.setEnrollment(enrl);
			int last = 0;
			for (Student s: hibSession.createQuery(
					"select distinct x.student from LastLikeCourseDemand x, CourseOffering co left outer join co.demandOffering do where " +
					"x.subjectArea.session.uniqueId = :sessionId and co.instructionalOffering.uniqueId = :offeringId and "+
					"((co.subjectArea.uniqueId = x.subjectArea.uniqueId and ((x.coursePermId is not null and co.permId=x.coursePermId) or (x.coursePermId is null and co.courseNbr=x.courseNbr))) or "+
					"(do is not null and do.subjectArea.uniqueId = x.subjectArea.uniqueId and ((x.coursePermId is not null and do.permId=x.coursePermId) or (x.coursePermId is null and do.courseNbr=x.courseNbr))))",
					Student.class).setParameter("offeringId", reservation.getInstructionalOffering().getUniqueId())
					.setParameter("sessionId", getAcademicSessionId(context))
					.setCacheable(true).list()) {
				if (reservation.isApplicable(s, null)) last ++;
			}
			r.setLastLike(last);
		} else {
			throw new ReservationException(MESSAGES.errorUnknownReservationType(reservation.getClass().getName()));
		}
		ReservationInterface.Offering offering = new ReservationInterface.Offering();
		offering.setAbbv(co.getCourseName());
		offering.setName(co.getTitle());
		offering.setId(reservation.getInstructionalOffering().getUniqueId());
		offering.setOffered(!reservation.getInstructionalOffering().isNotOffered());
		offering.setUnlockNeeded(permissionOfferingLockNeededOnlyWhenWaitListing != null && permissionOfferingLockNeededOnlyWhenWaitListing.check(context.getUser(), reservation.getInstructionalOffering()));
		r.setOffering(offering);
		boolean showClassSuffixes = ApplicationProperty.ReservationsShowClassSufix.isTrue();
		for (CourseOffering cx: reservation.getInstructionalOffering().getCourseOfferings()) {
			ReservationInterface.Course course = new ReservationInterface.Course();
			course.setId(cx.getUniqueId());
			course.setAbbv(cx.getCourseName());
			course.setName(cx.getTitle());
			course.setControl(cx.isIsControl());
			course.setLimit(cx.getReservation());
			offering.getCourses().add(course);
		}
		List<InstrOfferingConfig> configs = new ArrayList<InstrOfferingConfig>(reservation.getConfigurations());
		Collections.sort(configs, new InstrOfferingConfigComparator(null));
		for (InstrOfferingConfig ioc: configs) {
			ReservationInterface.Config config = new ReservationInterface.Config();
			config.setId(ioc.getUniqueId());
			config.setName(ioc.getName());
			config.setAbbv(ioc.getName());
			config.setLimit(ioc.isUnlimitedEnrollment() ? null : ioc.getLimit());
			r.getConfigs().add(config);
		}
		List<Class_> classes = new ArrayList<Class_>(reservation.getClasses());
		Collections.sort(classes, new ClassComparator(ClassComparator.COMPARE_BY_HIERARCHY));
		for (Class_ c: classes) {
			ReservationInterface.Clazz clazz = new ReservationInterface.Clazz();
			clazz.setId(c.getUniqueId());
			clazz.setAbbv(c.getSchedulingSubpart().getItypeDesc() + " " + c.getSectionNumberString(hibSession));
			clazz.setName(c.getClassLabel(co, showClassSuffixes));
			clazz.setLimit(c.getClassLimit());
			r.getClasses().add(clazz);
		}
		r.setStartDate(reservation.getStartDate());
		r.setExpirationDate(reservation.getExpirationDate());
		r.setExpired(reservation.isExpired());
		r.setLimit(reservation.getLimit());
		r.setInclusive(reservation.getInclusive());
		r.setId(reservation.getUniqueId());
		r.setOverride(reservation instanceof IndividualOverrideReservation || reservation instanceof GroupOverrideReservation || reservation instanceof CurriculumOverrideReservation || reservation instanceof UniversalOverrideReservation);
		r.setAllowOverlaps(reservation.isAllowOverlap());
		r.setMustBeUsed(reservation.isMustBeUsed());
		r.setAlwaysExpired(reservation.isAlwaysExpired());
		r.setOverLimit(reservation.isCanAssignOverLimit());
		return r;
	}
	
	protected Hashtable<String,HashMap<String, Float>> getRules(org.hibernate.Session hibSession, Long acadAreaId) {
		Hashtable<String,HashMap<String, Float>> clasf2major2proj = new Hashtable<String, HashMap<String,Float>>();
		for (CurriculumProjectionRule rule: hibSession.createQuery(
				"select r from CurriculumProjectionRule r where r.academicArea.uniqueId=:acadAreaId", CurriculumProjectionRule.class)
				.setParameter("acadAreaId", acadAreaId).setCacheable(true).list()) {
			String majorCode = (rule.getMajor() == null ? "" : rule.getMajor().getCode());
			String clasfCode = rule.getAcademicClassification().getCode();
			Float projection = rule.getProjection();
			HashMap<String, Float> major2proj = clasf2major2proj.get(clasfCode);
			if (major2proj == null) {
				major2proj = new HashMap<String, Float>();
				clasf2major2proj.put(clasfCode, major2proj);
			}
			major2proj.put(majorCode, projection);
		}
		return clasf2major2proj;
	}
	
	protected float getProjection(Hashtable<String,HashMap<String, Float>> clasf2major2proj, String majorCode, String clasfCode) {
		if (clasf2major2proj == null || clasf2major2proj.isEmpty()) return 1.0f;
		HashMap<String, Float> major2proj = clasf2major2proj.get(clasfCode);
		if (major2proj == null) return 1.0f;
		Float projection = major2proj.get(majorCode);
		if (projection == null)
			projection = major2proj.get("");
		return (projection == null ? 1.0f : projection);
	}
}

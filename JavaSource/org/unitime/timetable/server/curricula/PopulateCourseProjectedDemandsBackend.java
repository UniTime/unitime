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
import java.util.Comparator;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import org.hibernate.Transaction;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.parameters.P;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.CurriculumInterface;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumServices.PopulateCourseProjectedDemandsRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.PopulateCourseProjectedDemandsResponse;
import org.unitime.timetable.model.AcademicClassification;
import org.unitime.timetable.model.ChangeLog;
import org.unitime.timetable.model.CourseOffering;
import org.unitime.timetable.model.Curriculum;
import org.unitime.timetable.model.CurriculumClassification;
import org.unitime.timetable.model.CurriculumCourse;
import org.unitime.timetable.model.CurriculumProjectionRule;
import org.unitime.timetable.model.InstructionalOffering;
import org.unitime.timetable.model.PosMajor;
import org.unitime.timetable.model.ChangeLog.Operation;
import org.unitime.timetable.model.ChangeLog.Source;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.model.dao.InstructionalOfferingDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;

@GwtRpcImplements(PopulateCourseProjectedDemandsRequest.class)
public class PopulateCourseProjectedDemandsBackend extends CurriculumBackend implements GwtRpcImplementation<PopulateCourseProjectedDemandsRequest, PopulateCourseProjectedDemandsResponse> {
	@Override
	@PreAuthorize("checkPermission('CurriculumAdmin') || (#request.offeringId != null && checkPermission(#request.offeringId, 'InstructionalOffering', 'InstructionalOfferingDetail'))")
	public PopulateCourseProjectedDemandsResponse execute(@P("request") PopulateCourseProjectedDemandsRequest request, SessionContext context) {
		Long offeringId = request.getOfferingId();
		boolean includeOtherStudents = request.getIncludeOtherStudents();
		if (offeringId == null) {
			sLog.debug("populateCourseProjectedDemands(includeOtherStudents=" + includeOtherStudents + ")");
			long s0 = System.currentTimeMillis();
			try {
				if (!context.hasPermission(Right.CurriculumAdmin))
					throw new CurriculaException(MESSAGES.authenticationInsufficient());
				
				org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
				Transaction tx = null;
				try {
					tx = hibSession.beginTransaction();
					Long sessionId = getAcademicSessionId(context);
					
					Map<Long, Map<String, Map<String, Map<String, Map<Long, Double>>>>> course2area2major2clasf2ll = null;
					if (includeOtherStudents) {
						course2area2major2clasf2ll = loadCourseAreaMajorClasf2ll(hibSession, getAcademicSessionId(context));
					}
					
					Hashtable<String, Hashtable<String, HashMap<String, Float>>> rules = (includeOtherStudents ? getAllRules(hibSession, getAcademicSessionId(context)) : null);
					
					List<AcademicClassification> classifications = hibSession.createQuery(
							"select c from AcademicClassification c where c.session.uniqueId = :sessionId", AcademicClassification.class)
							.setParameter("sessionId", sessionId).setCacheable(true).list();
					
					List<Curriculum> curricula = hibSession.createQuery("from Curriculum c where c.academicArea.session.uniqueId = :sessionId", Curriculum.class)
							.setParameter("sessionId", sessionId).list();
					
					Map<Long, List<Curriculum>> curriculum2children = new HashMap<Long, List<Curriculum>>();
					for (Curriculum c1: curricula) {
						for (Curriculum c2: curricula) {
							if (c1.isTemplateFor(c2)) {
								List<Curriculum> children = curriculum2children.get(c1.getUniqueId());
								if (children == null) {
									children = new ArrayList<Curriculum>();
									curriculum2children.put(c1.getUniqueId(), children);
								}
								children.add(c2);
							}
						}
					}
					
					Map<Long, List<CurriculumCourse>> course2curriculum = new Hashtable<Long, List<CurriculumCourse>>();
					for (CurriculumCourse cc: hibSession.createQuery(
							"select cc from CurriculumCourse cc where cc.classification.curriculum.academicArea.session.uniqueId = :sessionId", CurriculumCourse.class)
							.setParameter("sessionId", sessionId)
							.setCacheable(true).list()) {
						List<CurriculumCourse> courses = course2curriculum.get(cc.getCourse().getUniqueId());
						if (courses == null) {
							courses = new ArrayList<CurriculumCourse>();
							course2curriculum.put(cc.getCourse().getUniqueId(), courses);
						}
						courses.add(cc);
					}
					
					for (CourseOffering courseOffering: hibSession.createQuery(
							"select co from CourseOffering co where co.subjectArea.session.uniqueId = :sessionId", CourseOffering.class)
							.setParameter("sessionId", sessionId)
							.setCacheable(true).list()) {
						
						Integer oldDemand = courseOffering.getDemand();
	
						Map<String, Map<String, Map<String, Map<Long, Double>>>> area2major2clasf2ll = (course2area2major2clasf2ll == null ? null : course2area2major2clasf2ll.get(courseOffering.getUniqueId()));
						
						List<CurriculumCourse> courses = course2curriculum.get(courseOffering.getUniqueId());
						int demand = 0;
						
						Map<Long, Integer> demands = new HashMap<Long, Integer>();
						Map<Long, Integer> defaultDemands = new HashMap<Long, Integer>();
						
						TreeSet<Curriculum> related = new TreeSet<Curriculum>(new Comparator<Curriculum>() {
							public int compare(Curriculum c1, Curriculum c2) {
								// multiple majors first
								if (c1.isMultipleMajors() != c2.isMultipleMajors())
									return c1.isMultipleMajors() ? -1 : 1;
								// more majors first
								if (c1.getMajors().size() != c2.getMajors().size())
									return c1.getMajors().size() > c2.getMajors().size() ? -1 : 1;
								return c1.compareTo(c2);
							}
						});
	
						if (courses != null)
							for (CurriculumCourse course: courses) {
								CurriculumClassification clasf = course.getClassification();
								Curriculum curriculum = clasf.getCurriculum();
								
								demands.put(clasf.getUniqueId(), (int) Math.round(clasf.getNrStudents() * ((double) course.getPercShare())));
								
								List<Curriculum> children = curriculum2children.get(curriculum.getUniqueId());
								if (children != null && !children.isEmpty()) {
									for (Curriculum child: children) {
										CurriculumClassification childClasf = null;
										for (CurriculumClassification x: child.getClassifications()) {
											if (x.getAcademicClassification().equals(clasf.getAcademicClassification()) && x.getNrStudents() > 0) {
												childClasf = x;
											}
										}
										if (childClasf == null) continue;
										
										Integer previous = defaultDemands.get(childClasf.getUniqueId());
										int current = (int) Math.round(childClasf.getNrStudents() * ((double) course.getPercShare()));
										if (previous == null || current > previous)
											defaultDemands.put(childClasf.getUniqueId(), current);
									}
								}
								related.add(curriculum);
							}
						
						for (Integer d: demands.values())
							demand += d;
						
						for (Map.Entry<Long, Integer> entry: defaultDemands.entrySet())
							if (!demands.containsKey(entry.getKey()))
								demand += entry.getValue();
						
						if (area2major2clasf2ll != null) {
							for (Curriculum curriculum: related) {
								Map<String, Map<String, Map<Long, Double>>> major2clasf2ll = area2major2clasf2ll.get(curriculum.getAcademicArea().getAcademicAreaAbbreviation());
								if (major2clasf2ll != null) {
									if (curriculum.getMajors().isEmpty()) {
										if (curriculum.isMultipleMajors()) {
											Map<String, Map<Long, Double>> clasf2ll = major2clasf2ll.get("");
											if (clasf2ll != null)
												for (AcademicClassification cc: classifications)
													clasf2ll.remove(cc.getCode());
										} else {
											major2clasf2ll.clear();
										}
									} else {
										if (curriculum.isMultipleMajors()) {
											for (AcademicClassification cc: classifications) {
												Map<Long, Double> s = null;
												for (PosMajor m: curriculum.getMajors()) {
													Map<String, Map<Long, Double>> clasf2ll = major2clasf2ll.get(m.getCode());
													Map<Long, Double> e = (clasf2ll == null ? null : clasf2ll.get(cc.getCode()));
													if (e == null) {
														if (s == null)
															s = new HashMap<Long, Double>();
														else
															s.clear();
													} else {
														if (s == null)
															s = new HashMap<Long, Double>(e);
														else
															CurriculumInterface.retainAll(s, e);
													}
												}
												if (s != null && !s.isEmpty()) {
													for (PosMajor m: curriculum.getMajors()) {
														Map<String, Map<Long, Double>> clasf2ll = major2clasf2ll.get(m.getCode());
														Map<Long, Double> e = (clasf2ll == null ? null : clasf2ll.get(cc.getCode()));
														if (e != null) {
															CurriculumInterface.removeAll(e, s);
															if (e.isEmpty())
																clasf2ll.remove(cc.getCode());
														}
													}
												}
											}
										} else {
											for (PosMajor m: curriculum.getMajors())
												major2clasf2ll.remove(m.getCode());
										}
									}
								}
							}
	
							for (Map.Entry<String, Map<String, Map<String, Map<Long, Double>>>> areaEmajor2clasf2ll: area2major2clasf2ll.entrySet()) {
								for (Map.Entry<String, Map<String, Map<Long, Double>>> majorEclasf2ll: areaEmajor2clasf2ll.getValue().entrySet()) {
									for (Map.Entry<String, Map<Long, Double>> clasfEll: majorEclasf2ll.getValue().entrySet()) {
										demand += Math.round(getProjection(rules == null ? null : rules.get(areaEmajor2clasf2ll.getKey()), majorEclasf2ll.getKey(), clasfEll.getKey()) * CurriculumInterface.count(clasfEll.getValue()));
									}
								}
							}
						}
						
						courseOffering.setProjectedDemand(demand);
						
						if (oldDemand == null || demand != oldDemand) {
							ChangeLog.addChange(hibSession,
									context,
									courseOffering,
									courseOffering.getCourseName() + " projection: " + oldDemand + " &rarr; " + demand,
									Source.CURRICULA, 
									Operation.UPDATE,
									courseOffering.getSubjectArea(),
									courseOffering.getSubjectArea().getDepartment());
						}
						
						hibSession.merge(courseOffering);
					}
					
					hibSession.flush();
					tx.commit(); tx = null;
				} finally {
					try {
						if (tx != null && tx.isActive()) {
							tx.rollback();
						}
					} catch (Exception e) {}
					hibSession.close();
				}
				sLog.debug("Course projected demands updated (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
				return null;
			} catch (PageAccessException e) {
				throw e;
			} catch (CurriculaException e) {
				throw e;
			} catch  (Exception e) {
				sLog.error(e.getMessage(), e);
				throw new CurriculaException(e.getMessage());
			}
		} else {
			sLog.debug("populateCourseProjectedDemands(includeOtherStudents=" + includeOtherStudents + ", offering=" + offeringId +")");
			long s0 = System.currentTimeMillis();
			try {
				org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
				Transaction tx = null;
				try {
					tx = hibSession.beginTransaction();
					
					InstructionalOffering offering = InstructionalOfferingDAO.getInstance().get(offeringId, hibSession);
					if (offering == null) throw new CurriculaException(MESSAGES.errorOfferingDoesNotExist(offeringId == null ? "null" : offeringId.toString()));
					
					for (Iterator<CourseOffering> i = offering.getCourseOfferings().iterator(); i.hasNext(); ) {
						CourseOffering courseOffering = i.next();
						
						Integer oldDemand = courseOffering.getDemand();
						
						Map<String, Map<String, Map<String, Map<Long, Double>>>> area2major2clasf2ll =  null;
						if (includeOtherStudents) {
							area2major2clasf2ll = loadAreaMajorClasf2ll(hibSession, courseOffering.getUniqueId(), getAcademicSessionId(context));
						}
						
						Hashtable<String, Hashtable<String, HashMap<String, Float>>> rules = (includeOtherStudents ? getAllRules(hibSession, getAcademicSessionId(context)) : null);
						
						Map<Long, Integer> demands = new HashMap<Long, Integer>();
						Map<Long, Integer> defaultDemands = new HashMap<Long, Integer>();
						
						TreeSet<Curriculum> curricula = new TreeSet<Curriculum>(new Comparator<Curriculum>() {
							public int compare(Curriculum c1, Curriculum c2) {
								// multiple majors first
								if (c1.isMultipleMajors() != c2.isMultipleMajors())
									return c1.isMultipleMajors() ? -1 : 1;
								// more majors first
								if (c1.getMajors().size() != c2.getMajors().size())
									return c1.getMajors().size() > c2.getMajors().size() ? -1 : 1;
								return c1.compareTo(c2);
							}
						});
						
						for (CurriculumCourse course: hibSession.createQuery(
								"select cc from CurriculumCourse cc where cc.course.uniqueId = :courseId", CurriculumCourse.class)
								.setParameter("courseId", courseOffering.getUniqueId())
								.setCacheable(true).list()) {
							CurriculumClassification clasf = course.getClassification();
							Curriculum curriculum = clasf.getCurriculum();
							
							demands.put(clasf.getUniqueId(), (int) Math.round(clasf.getNrStudents() * ((double) course.getPercShare())));
							
							List<Curriculum> children = null;
							if (curriculum.getMajors().isEmpty()) {
								children = hibSession.createQuery("select c from Curriculum c where c.academicArea.uniqueId = :areaId and c.multipleMajors = true and " +
										"(select count(x) from CurriculumCourse x where x.course.uniqueId = :courseId and x.classification.curriculum.uniqueId = c.uniqueId) = 0", Curriculum.class
										).setParameter("areaId", curriculum.getAcademicArea().getUniqueId()).setParameter("courseId", course.getCourse().getUniqueId()).setCacheable(true).list();
							} else if (curriculum.getMajors().size() == 1) {
								children = hibSession.createQuery("select c from Curriculum c inner join c.majors m where c.academicArea.uniqueId = :areaId and m.uniqueId = :majorId and c.multipleMajors = true and " +
										"(select count(x) from CurriculumCourse x where x.course.uniqueId = :courseId and x.classification.curriculum.uniqueId = c.uniqueId) = 0", Curriculum.class
										).setParameter("areaId", curriculum.getAcademicArea().getUniqueId()).setParameter("majorId", curriculum.getMajors().iterator().next().getUniqueId())
										.setParameter("courseId", course.getCourse().getUniqueId()).setCacheable(true).list();
							}
							if (children != null && !children.isEmpty()) {
								for (Curriculum child: children) {
									CurriculumClassification childClasf = null;
									for (CurriculumClassification x: child.getClassifications()) {
										if (x.getAcademicClassification().equals(clasf.getAcademicClassification()) && x.getNrStudents() > 0) {
											childClasf = x;
										}
									}
									if (childClasf == null) continue;
									
									Integer previous = defaultDemands.get(childClasf.getUniqueId());
									int current = (int) Math.round(childClasf.getNrStudents() * ((double) course.getPercShare()));
									if (previous == null || current > previous)
										defaultDemands.put(childClasf.getUniqueId(), current);
								}
							}
							curricula.add(curriculum);
						}
						
						int demand = 0;
						for (Integer d: demands.values())
							demand += d;
						
						for (Map.Entry<Long, Integer> entry: defaultDemands.entrySet())
							if (!demands.containsKey(entry.getKey()))
								demand += entry.getValue();
						
						if (area2major2clasf2ll != null) {
							List<AcademicClassification> classifications = hibSession.createQuery(
									"select c from AcademicClassification c where c.session.uniqueId = :sessionId", AcademicClassification.class)
									.setParameter("sessionId", offering.getSessionId()).setCacheable(true).list();
							for (Curriculum curriculum: curricula) {
								Map<String, Map<String, Map<Long, Double>>> major2clasf2ll = area2major2clasf2ll.get(curriculum.getAcademicArea().getAcademicAreaAbbreviation());
								if (major2clasf2ll != null) {
									if (curriculum.getMajors().isEmpty()) {
										if (curriculum.isMultipleMajors()) {
											Map<String, Map<Long, Double>> clasf2ll = major2clasf2ll.get("");
											if (clasf2ll != null)
												for (AcademicClassification cc: classifications)
													clasf2ll.remove(cc.getCode());
										} else {
											major2clasf2ll.clear();
										}
									} else {
										if (curriculum.isMultipleMajors()) {
											for (AcademicClassification cc: classifications) {
												Map<Long, Double> s = null;
												for (PosMajor m: curriculum.getMajors()) {
													Map<String, Map<Long, Double>> clasf2ll = major2clasf2ll.get(m.getCode());
													Map<Long, Double> e = (clasf2ll == null ? null : clasf2ll.get(cc.getCode()));
													if (e == null) {
														if (s == null)
															s = new HashMap<Long, Double>();
														else
															s.clear();
													} else {
														if (s == null)
															s = new HashMap<Long, Double>(e);
														else
															CurriculumInterface.retainAll(s, e);
													}
												}
												if (s != null && !s.isEmpty()) {
													for (PosMajor m: curriculum.getMajors()) {
														Map<String, Map<Long, Double>> clasf2ll = major2clasf2ll.get(m.getCode());
														Map<Long, Double> e = (clasf2ll == null ? null : clasf2ll.get(cc.getCode()));
														if (e != null) {
															CurriculumInterface.removeAll(e, s);
															if (e.isEmpty())
																clasf2ll.remove(cc.getCode());
														}
													}
												}
											}
										} else {
											for (PosMajor m: curriculum.getMajors())
												major2clasf2ll.remove(m.getCode());
										}
									}
								}
							}

							for (Map.Entry<String, Map<String, Map<String, Map<Long, Double>>>> areaEmajor2clasf2ll: area2major2clasf2ll.entrySet()) {
								for (Map.Entry<String, Map<String, Map<Long, Double>>> majorEclasf2ll: areaEmajor2clasf2ll.getValue().entrySet()) {
									for (Map.Entry<String, Map<Long, Double>> clasfEll: majorEclasf2ll.getValue().entrySet()) {
										demand += Math.round(getProjection(rules == null ? null : rules.get(areaEmajor2clasf2ll.getKey()), majorEclasf2ll.getKey(), clasfEll.getKey()) * CurriculumInterface.count(clasfEll.getValue()));
									}
								}
							}
						}
						
						courseOffering.setProjectedDemand(demand);
						
						if (oldDemand == null || demand != oldDemand) {
							ChangeLog.addChange(hibSession,
									context,
									courseOffering,
									courseOffering.getCourseName() + " projection: " + oldDemand + " &rarr; " + demand,
									Source.CURRICULA, 
									Operation.UPDATE,
									courseOffering.getSubjectArea(),
									courseOffering.getSubjectArea().getDepartment());
						}
						
						hibSession.merge(courseOffering);
					}
					
					hibSession.flush();

					tx.commit(); tx = null;
				} finally {
					try {
						if (tx != null && tx.isActive()) {
							tx.rollback();
						}
					} catch (Exception e) {}
					hibSession.close();
				}
				sLog.debug("Course projected demands updated (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
				return null;
			} catch (PageAccessException e) {
				throw e;
			} catch (CurriculaException e) {
				throw e;
			} catch  (Exception e) {
				sLog.error(e.getMessage(), e);
				throw new CurriculaException(e.getMessage());
			}
		}
	}
	
	private Map<Long, Map<String, Map<String, Map<String, Map<Long, Double>>>>> loadCourseAreaMajorClasf2ll(org.hibernate.Session hibSession, Long sessionId) {
		Map<Long, Map<String, Map<String, Map<String, Map<Long, Double>>>>> course2area2major2clasf2ll = new HashMap<Long, Map<String, Map<String, Map<String, Map<Long, Double>>>>>();
		String[] checks = new String[] {
				"x.subjectArea.session.uniqueId = :sessionId and co.subjectArea.session.uniqueId = :sessionId and co.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is not null and co.permId=x.coursePermId",
				"x.subjectArea.session.uniqueId = :sessionId and co.subjectArea.session.uniqueId = :sessionId and co.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is null and co.courseNbr=x.courseNbr",
				"x.subjectArea.session.uniqueId = :sessionId and co.subjectArea.session.uniqueId = :sessionId and co.demandOffering.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is not null and co.demandOffering.permId=x.coursePermId",
				"x.subjectArea.session.uniqueId = :sessionId and co.subjectArea.session.uniqueId = :sessionId and co.demandOffering.subjectArea.uniqueId = x.subjectArea.uniqueId and x.coursePermId is null and co.demandOffering.courseNbr=x.courseNbr",
		};
		for (String where: checks) {
			for (Object[] o : hibSession.createQuery(
					"select distinct co.uniqueId, r.academicAreaAbbreviation, m.code, f.code, s.uniqueId, a.weight from " +
					"LastLikeCourseDemand x inner join x.student s inner join s.areaClasfMajors a inner join a.major m " +
					"inner join a.academicClassification f inner join a.academicArea r, CourseOffering co where " + where, Object[].class)
					.setParameter("sessionId", sessionId)
					.setCacheable(true).list()) {
				Long courseId = (Long)o[0];
				String areaAbbv = (String)o[1];
				String majorCode = (String)o[2];
				if (majorCode == null) majorCode = "";
				String clasfCode = (String)o[3];
				Long studentId = (Long)o[4];
				Double weight = (Double)o[5];
				Map<String, Map<String, Map<String, Map<Long, Double>>>> area2major2clasf2ll = course2area2major2clasf2ll.get(courseId);
				if (area2major2clasf2ll == null) {
					area2major2clasf2ll = new HashMap<String, Map<String, Map<String, Map<Long, Double>>>>();
					course2area2major2clasf2ll.put(courseId, area2major2clasf2ll);
				}
				Map<String, Map<String, Map<Long, Double>>> major2clasf2ll = area2major2clasf2ll.get(areaAbbv);
				if (major2clasf2ll == null) {
					major2clasf2ll = new HashMap<String, Map<String, Map<Long, Double>>>();
					area2major2clasf2ll.put(areaAbbv, major2clasf2ll);
				}
				Map<String, Map<Long, Double>> clasf2ll = major2clasf2ll.get(majorCode);
				if (clasf2ll == null) {
					clasf2ll = new HashMap<String, Map<Long, Double>>();
					major2clasf2ll.put(majorCode, clasf2ll);
				}
				Map<Long, Double> ll = clasf2ll.get(clasfCode);
				if (ll == null) {
					ll = new HashMap<Long, Double>();
					clasf2ll.put(clasfCode, ll);
				}
				ll.put(studentId, weight);
			}
		}
		return course2area2major2clasf2ll;
	}
	
	private Hashtable<String, Hashtable<String, HashMap<String, Float>>> getAllRules(org.hibernate.Session hibSession, Long sessionId) {
		Hashtable<String, Hashtable<String, HashMap<String, Float>>> area2clasf2major2proj = new Hashtable<String, Hashtable<String,HashMap<String,Float>>>();
		for (CurriculumProjectionRule rule: hibSession.createQuery(
				"select r from CurriculumProjectionRule r where r.academicArea.session.uniqueId = :sessionId", CurriculumProjectionRule.class)
				.setParameter("sessionId", sessionId).setCacheable(true).list()) {
			String areaAbbv = rule.getAcademicArea().getAcademicAreaAbbreviation();
			String majorCode = (rule.getMajor() == null ? "" : rule.getMajor().getCode());
			String clasfCode = rule.getAcademicClassification().getCode();
			Float projection = rule.getProjection();
			Hashtable<String, HashMap<String, Float>> clasf2major2proj = area2clasf2major2proj.get(areaAbbv);
			if (clasf2major2proj == null) {
				clasf2major2proj = new Hashtable<String, HashMap<String,Float>>();
				area2clasf2major2proj.put(areaAbbv, clasf2major2proj);
			}
			HashMap<String, Float> major2proj = clasf2major2proj.get(clasfCode);
			if (major2proj == null) {
				major2proj = new HashMap<String, Float>();
				clasf2major2proj.put(clasfCode, major2proj);
			}
			major2proj.put(majorCode, projection);
		}
		return area2clasf2major2proj;
	}
}
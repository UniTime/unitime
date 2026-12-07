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
package org.unitime.timetable.gwt.client.curricula;

import java.util.Collection;
import java.util.TreeSet;

import org.unitime.timetable.gwt.client.widgets.CourseFinder;
import org.unitime.timetable.gwt.client.widgets.CourseFinderClasses;
import org.unitime.timetable.gwt.client.widgets.CourseFinderCourses;
import org.unitime.timetable.gwt.client.widgets.CourseFinderDetails;
import org.unitime.timetable.gwt.client.widgets.CourseFinderDialog;
import org.unitime.timetable.gwt.client.widgets.CourseFinderFactory;
import org.unitime.timetable.gwt.client.widgets.CourseSelectionSuggestBox;
import org.unitime.timetable.gwt.client.widgets.DataProvider;
import org.unitime.timetable.gwt.command.client.GwtRpcService;
import org.unitime.timetable.gwt.command.client.GwtRpcServiceAsync;
import org.unitime.timetable.gwt.shared.CurriculumInterface;
import org.unitime.timetable.gwt.shared.CurriculumInterface.CourseInterface;
import org.unitime.timetable.gwt.shared.CurriculumServices.FindCurriculaForACourseRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.FindCurriculaForACourseResponse;
import org.unitime.timetable.gwt.shared.CurriculumServices.ListClassesRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.ListClassesResponse;
import org.unitime.timetable.gwt.shared.CurriculumServices.ListCourseOfferingsRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.ListCourseOfferingsResponse;
import org.unitime.timetable.gwt.shared.CurriculumServices.RetrieveCourseDetailsRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.RetrieveCourseDetailsResponse;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.ClassAssignment;
import org.unitime.timetable.gwt.shared.ClassAssignmentInterface.CourseAssignment;
import org.unitime.timetable.gwt.shared.CourseRequestInterface.RequestedCourse;

import com.google.gwt.core.client.GWT;
import com.google.gwt.user.client.rpc.AsyncCallback;

/**
 * @author Tomas Muller
 */
public class CurriculaCourseSelectionBox extends CourseSelectionSuggestBox {
	private static final GwtRpcServiceAsync RPC = new org.unitime.timetable.gwt.command.client.XsrfWrapper(GWT.create(GwtRpcService.class));
	
	public CurriculaCourseSelectionBox() {
		this(true, false);
	}
		
	protected CurriculaCourseSelectionBox(final boolean includeNotOffered, final boolean checkDepartment) {
		setCourseFinderFactory(new CourseFinderFactory() {
			@Override
			public CourseFinder createCourseFinder() {
				CourseFinder finder = new CourseFinderDialog();
				CourseFinderCourses courses = new CourseFinderCourses();
				courses.setDataProvider(new DataProvider<String, Collection<CourseAssignment>>() {
					@Override
					public void getData(final String source, final AsyncCallback<Collection<CourseAssignment>> callback) {
						RPC.execute(new ListCourseOfferingsRequest(source, null, includeNotOffered, checkDepartment), new AsyncCallback<ListCourseOfferingsResponse>() {
							@Override
							public void onFailure(Throwable error) {
								callback.onFailure(error);
							}
							@Override
							public void onSuccess(ListCourseOfferingsResponse response) {
								callback.onSuccess(response.getValue());
							}
						});
					}
				});
				CourseFinderDetails details = new CourseFinderDetails();
				details.setDataProvider(new DataProvider<CourseAssignment, String>() {
					@Override
					public void getData(final CourseAssignment source, final AsyncCallback<String> callback) {
						RPC.execute(new RetrieveCourseDetailsRequest(source.hasUniqueName() ? source.getCourseName() : source.getCourseNameWithTitle()), new AsyncCallback<RetrieveCourseDetailsResponse>() {
							@Override
							public void onFailure(Throwable error) {
								callback.onFailure(error);
							}
							@Override
							public void onSuccess(RetrieveCourseDetailsResponse response) {
								callback.onSuccess(response.getValue());
							}
						});
					}
				});
				CourseFinderClasses classes = new CourseFinderClasses(false);
				classes.setDataProvider(new DataProvider<CourseAssignment, Collection<ClassAssignment>>() {
					@Override
					public void getData(final CourseAssignment source, final AsyncCallback<Collection<ClassAssignment>> callback) {
						RPC.execute(new ListClassesRequest(source.hasUniqueName() ? source.getCourseName() : source.getCourseNameWithTitle()), new AsyncCallback<ListClassesResponse>() {
							@Override
							public void onFailure(Throwable error) {
								callback.onFailure(error);
							}
							@Override
							public void onSuccess(ListClassesResponse response) {
								callback.onSuccess(response.getValue());
							}
						});
					}
				});
				CourseFinderCurricula curricula = new CourseFinderCurricula();
				curricula.setDataProvider(new DataProvider<CourseAssignment, TreeSet<CurriculumInterface>>() {
					@Override
					public void getData(final CourseAssignment source, final AsyncCallback<TreeSet<CurriculumInterface>> callback) {
						RPC.execute(new FindCurriculaForACourseRequest(source.hasUniqueName() ? source.getCourseName() : source.getCourseNameWithTitle()), new AsyncCallback<FindCurriculaForACourseResponse>() {
							@Override
							public void onFailure(Throwable error) {
								callback.onFailure(error);
							}
							@Override
							public void onSuccess(FindCurriculaForACourseResponse response) {
								callback.onSuccess(response.getValue());
							}
						});
					}
				});
				courses.setCourseDetails(details, classes, curricula);				
				finder.setTabs(courses);
				return finder;
			}
		});
				

		setSuggestions(new DataProvider<String, Collection<CourseAssignment>>() {
			@Override
			public void getData(final String source, final AsyncCallback<Collection<CourseAssignment>> callback) {
				RPC.execute(new ListCourseOfferingsRequest(source, 20, includeNotOffered, checkDepartment), new AsyncCallback<ListCourseOfferingsResponse>() {
					@Override
					public void onFailure(Throwable error) {
						callback.onFailure(error);
					}
					@Override
					public void onSuccess(ListCourseOfferingsResponse response) {
						callback.onSuccess(response.getValue());
					}
				});
			}
		});
	}
	
	@Override
	public void setEnabled(boolean enabled) {
		super.setEnabled(enabled);
		if (enabled) {
			iFinderButton.setTabIndex(0);
			iFinderButton.setVisible(true);
			iSuggest.getElement().getStyle().clearBackgroundColor();
			iSuggest.getElement().getStyle().clearBorderColor();
		} else {
			iFinderButton.setTabIndex(-1);
			iFinderButton.setVisible(false);
			iSuggest.getElement().getStyle().setBorderColor("transparent");
            iSuggest.getElement().getStyle().setBackgroundColor("transparent");
		}
	}
	
	public void setValue(CourseInterface course, boolean fireEvents) {
		RequestedCourse rc = new RequestedCourse();
		rc.setCourseId(course.getId());
		rc.setCourseName(course.getCourseName());
		setValue(rc, fireEvents);
	}
	
	public void setValue(CourseInterface course) {
		setValue(course, false);
	}
	
	public void setValue(String course, boolean fireEvents) {
		RequestedCourse rc = new RequestedCourse(); rc.setCourseName(course);
		setValue(rc, fireEvents);
	}
	
	public void setValue(String course) {
		setValue(course, false);
	}
}

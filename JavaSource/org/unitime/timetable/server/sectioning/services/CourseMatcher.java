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
package org.unitime.timetable.server.sectioning.services;

import java.util.Set;

import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.match.AbstractCourseMatcher;
import org.unitime.timetable.onlinesectioning.model.XCourseId;

public class CourseMatcher extends AbstractCourseMatcher {
	private org.unitime.timetable.onlinesectioning.match.CourseMatcher iParent;
	private static final long serialVersionUID = 1L;
	private boolean iAllCourseTypes, iNoCourseType;
	private Set<String> iAllowedCourseTypes;
	private Set<Long> iAllowedCourseIds;
	
	public CourseMatcher(boolean allCourseTypes, boolean noCourseType, Set<String> allowedCourseTypes, Set<Long> allowedCourseIds) {
		iAllCourseTypes = allCourseTypes; iNoCourseType = noCourseType; iAllowedCourseTypes = allowedCourseTypes; iAllowedCourseIds = allowedCourseIds;
	}
	
	public boolean isAllCourseTypes() { return iAllCourseTypes; }
	
	public boolean isNoCourseType() { return iNoCourseType; }
	
	public boolean hasAllowedCourseTypes() { return iAllowedCourseTypes != null && !iAllowedCourseTypes.isEmpty(); }
	
	public Set<String> getAllowedCourseTypes() { return iAllowedCourseTypes; }
	
	public Set<Long> getAllowedCourseIds() { return iAllowedCourseIds; }
	
	public boolean isAllowedCourseId(XCourseId course) {
		return iAllowedCourseIds != null && course != null && iAllowedCourseIds.contains(course.getCourseId());
	}
	
	public org.unitime.timetable.onlinesectioning.match.CourseMatcher getParentCourseMatcher() { return iParent; }
	
	public void setParentCourseMatcher(org.unitime.timetable.onlinesectioning.match.CourseMatcher parent) { iParent = parent; }
	
	@Override
	public void setServer(OnlineSectioningServer server) {
		super.setServer(server);
		if (iParent != null) iParent.setServer(server);
	}

	@Override
	public boolean match(XCourseId course) {
		if (isAllowedCourseId(course)) return true;
		return course != null && course.matchType(iAllCourseTypes, iNoCourseType, iAllowedCourseTypes) && (iParent == null || iParent.match(course));
	}
}
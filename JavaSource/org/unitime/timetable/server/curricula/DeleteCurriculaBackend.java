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

import org.hibernate.Transaction;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.parameters.P;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumServices.DeleteCurriculumRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.DeleteCurriculumResponse;
import org.unitime.timetable.model.ChangeLog;
import org.unitime.timetable.model.Curriculum;
import org.unitime.timetable.model.ChangeLog.Operation;
import org.unitime.timetable.model.ChangeLog.Source;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.security.SessionContext;

@GwtRpcImplements(DeleteCurriculumRequest.class)
public class DeleteCurriculaBackend extends CurriculumBackend implements GwtRpcImplementation<DeleteCurriculumRequest, DeleteCurriculumResponse> {
	@Override
	@PreAuthorize("checkPermission(#request.curriculumId, 'Curriculum', 'CurriculumDelete')")
	public DeleteCurriculumResponse execute(@P("request") DeleteCurriculumRequest request, SessionContext context) {
		try {
			Long curriculumId = request.getCurriculumId();
			sLog.debug("deleteCurriculum(curriculumId=" + curriculumId + ")");
			Long s0 = System.currentTimeMillis();
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			Transaction tx = null;
			try {
				tx = hibSession.beginTransaction();
				
				if (curriculumId == null) 
					throw new CurriculaException(MESSAGES.errorCannotDeleteUnsavedCurriculum());
				
				Curriculum c = CurriculumDAO.getInstance().get(curriculumId, hibSession);
				if (c == null) throw new CurriculaException(MESSAGES.errorCurriculumDoesNotExist(curriculumId.toString()));
				
				ChangeLog.addChange(hibSession,
						context,
						c,
						c.getAbbv(),
						Source.CURRICULUM_EDIT, 
						Operation.DELETE,
						null,
						c.getDepartment());
				
				hibSession.remove(c);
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
			sLog.debug("Deleted 1 curriculum (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return new DeleteCurriculumResponse();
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
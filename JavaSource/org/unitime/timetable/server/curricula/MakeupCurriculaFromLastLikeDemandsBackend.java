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
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.CurriculaException;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.CurriculumServices.MakeupCurriculaFromLastLikeDemandsRequest;
import org.unitime.timetable.gwt.shared.CurriculumServices.MakeupCurriculaFromLastLikeDemandsResponse;
import org.unitime.timetable.model.ChangeLog;
import org.unitime.timetable.model.Curriculum;
import org.unitime.timetable.model.ChangeLog.Operation;
import org.unitime.timetable.model.ChangeLog.Source;
import org.unitime.timetable.model.dao.CurriculumDAO;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.test.MakeCurriculaFromLastlikeDemands;

@GwtRpcImplements(MakeupCurriculaFromLastLikeDemandsRequest.class)
public class MakeupCurriculaFromLastLikeDemandsBackend extends CurriculumBackend implements GwtRpcImplementation<MakeupCurriculaFromLastLikeDemandsRequest, MakeupCurriculaFromLastLikeDemandsResponse> {
	@Override
	@PreAuthorize("checkPermission('CurriculumAdmin')")
	public MakeupCurriculaFromLastLikeDemandsResponse execute(MakeupCurriculaFromLastLikeDemandsRequest request, SessionContext context) {
		boolean lastLike = request.getLastLike();
		sLog.debug("makeupCurriculaFromLastLikeDemands(lastLike=" + lastLike + ")");
		long s0 = System.currentTimeMillis();
		try {
			if (!context.hasPermission(Right.CurriculumAdmin))
				throw new CurriculaException(MESSAGES.authenticationInsufficient());
			
			org.hibernate.Session hibSession = CurriculumDAO.getInstance().getSession();
			Transaction tx = null;
			try {
				tx = hibSession.beginTransaction();
				Long sessionId = getAcademicSessionId(context);
				
				for (Curriculum c: hibSession.createQuery("from Curriculum where department.session.uniqueId = :sessionId", Curriculum.class).setParameter("sessionId", sessionId).list()) {
					ChangeLog.addChange(hibSession,
							context,
							c,
							c.getAbbv(),
							Source.CURRICULA, 
							Operation.DELETE,
							null,
							c.getDepartment());

				}

				MakeCurriculaFromLastlikeDemands m = new MakeCurriculaFromLastlikeDemands(sessionId);
				m.update(hibSession, lastLike);
				
				for (Curriculum c: hibSession.createQuery("from Curriculum where department.session.uniqueId = :sessionId", Curriculum.class).setParameter("sessionId", sessionId).list()) {
					ChangeLog.addChange(hibSession,
							context,
							c,
							c.getAbbv(),
							Source.CURRICULA, 
							Operation.CREATE,
							null,
							c.getDepartment());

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
			sLog.debug("Curricula recreated (took " + sDF.format(0.001 * (System.currentTimeMillis() - s0)) +" s).");
			return new MakeupCurriculaFromLastLikeDemandsResponse();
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
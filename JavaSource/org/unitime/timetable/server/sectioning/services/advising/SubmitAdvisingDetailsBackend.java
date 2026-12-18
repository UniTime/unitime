package org.unitime.timetable.server.sectioning.services.advising;

import org.hibernate.SessionFactory;
import org.unitime.timetable.gwt.command.server.GwtRpcImplementation;
import org.unitime.timetable.gwt.command.server.GwtRpcImplements;
import org.unitime.timetable.gwt.shared.PageAccessException;
import org.unitime.timetable.gwt.shared.SectioningException;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.AdvisingStudentDetails;
import org.unitime.timetable.gwt.shared.OnlineSectioningInterface.AdvisorCourseRequestSubmission;
import org.unitime.timetable.gwt.shared.SectioningServices.SubmitAdvisingDetailsRequest;
import org.unitime.timetable.model.Student;
import org.unitime.timetable.model.dao.SessionDAO;
import org.unitime.timetable.onlinesectioning.OnlineSectioningServer;
import org.unitime.timetable.onlinesectioning.advisors.AdvisorCourseRequestsSubmit;
import org.unitime.timetable.onlinesectioning.updates.StudentEmail;
import org.unitime.timetable.security.SessionContext;
import org.unitime.timetable.security.UserContext;
import org.unitime.timetable.security.UserContext.Chameleon;
import org.unitime.timetable.security.rights.Right;
import org.unitime.timetable.server.sectioning.services.SectioningBackend;

@GwtRpcImplements(SubmitAdvisingDetailsRequest.class)
public class SubmitAdvisingDetailsBackend extends SectioningBackend implements GwtRpcImplementation<SubmitAdvisingDetailsRequest, AdvisorCourseRequestSubmission>{

	@Override
	public AdvisorCourseRequestSubmission execute(SubmitAdvisingDetailsRequest request, SessionContext context) {
		return submitAdvisingDetails(request.getDetails(), request.getEmailStudent());
	}
	
	protected AdvisorCourseRequestSubmission submitAdvisingDetails(AdvisingStudentDetails details, boolean emailStudent) throws SectioningException, PageAccessException {
		getSessionContext().checkPermissionAnySession(details.getSessionId(), Right.AdvisorCourseRequests);
		
		OnlineSectioningServer server = getServerInstance(details.getSessionId(), true);
		if (server == null) throw new SectioningException(MSG.exceptionNoServerForSession());
		
		AdvisorCourseRequestSubmission ret = server.execute(server.createAction(AdvisorCourseRequestsSubmit.class).withDetails(details), currentUser());
		
		if (emailStudent && details.isCanEmail()) {
			StudentEmail email = server.createAction(StudentEmail.class)
					.forStudent(details.getStudentId())
					.fromAction("advisor-submit")
					.overridePermissions(false, false, true)
					.includeAdvisorRequestsPDF();
			email.setEmailSubject(MSG.defaulSubjectAdvisorRequests());
			UserContext user = getSessionContext().getUser();
			if (user != null && user instanceof Chameleon)
				email.setCC(((Chameleon)user).getOriginalUserContext().getEmail());
			else if (user != null)
				email.setCC(user.getEmail());
			server.execute(email, currentUser());
		}
		
		try {
	        SessionFactory hibSessionFactory = SessionDAO.getInstance().getSession().getSessionFactory();
	        hibSessionFactory.getCache().evictEntityData(Student.class, details.getStudentId());
        } catch (Exception e) {
        	sLog.warn("Failed to evict cache: " + e.getMessage());
        }

		return ret;
	}

}

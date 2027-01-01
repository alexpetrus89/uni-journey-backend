package com.alex.unijourneybackend.common.web.hateoas;

/**
 * Link relations used by the REST API (HAL, {@code _links}).
 * <p>
 * A link is present only when the action is allowed for the caller right now: the client shows
 * a button if and only if the link exists, and never re-implements the business rules.
 * The HTTP method is fixed per relation:
 * <pre>
 *   self, outcomes, booklet, replace, careers,     GET
 *   draft
 *   first/prev/next/last, document-*
 *   book, accept, resolve, create-appeal, unlock,  POST
 *   unblock, enroll, graduate, entrust,
 *   request-change, submit, attach,
 *   withdraw-request, create-draft, revise, publish,
 *   approve, reject, add-notice
 *   record, swap, update-contact, set-password,
 *   update-permissions, assign-professor,          PUT
 *   add-prerequisite, edit, save, retire,
 *   change-logo
 *   cancel-booking, delete, unassign-professor,    DELETE
 *   remove-prerequisite, withdraw, offer,
 *   remove-logo
 * </pre>
 */
public final class Rels {

    /** Student books an appeal. POST, no body. */
    public static final String BOOK = "book";
    /** Student cancels his booking. DELETE. */
    public static final String CANCEL_BOOKING = "cancel-booking";
    /** Delete the resource (an appeal without bookings, a managed user account). DELETE. */
    public static final String DELETE = "delete";
    /** Professor opens the appeal report. GET. */
    public static final String OUTCOMES = "outcomes";
    /** Professor records or corrects a result. PUT, body RecordOutcomeRequest. */
    public static final String RECORD = "record";
    /** Student registers a passing grade in the booklet. POST, no body. */
    public static final String ACCEPT = "accept";
    /** Student closes an outcome without registering it. POST, body {"message": "..."}. */
    public static final String RESOLVE = "resolve";
    /** Student: candidates to replace a plan course (GET); change the degreeCourse parameter to browse another degree course. */
    public static final String REPLACE = "replace";
    /** Student: swap the replaced course with this candidate. PUT /study-plan/swap, body SwapCoursesRequest. */
    public static final String SWAP = "swap";
    /**
     * Student: on a slot of the plan, the courses that can fill it (GET; change the degreeCourse parameter to browse another
     * degree course); on one of those courses, the choice itself: PUT /study-plan/slots/{id}, body ChooseElectiveRequest.
     */
    public static final String CHOOSE = "choose";
    /** Professor schedules an appeal for this course. POST /teaching/appeals, body CreateAppealRequest. */
    public static final String CREATE_APPEAL = "create-appeal";
    /** Student booklet. GET. */
    public static final String BOOKLET = "booklet";
    /** Admin: the account a student/professor/admin profile belongs to. GET /accounts/{id}. */
    public static final String ACCOUNT = "account";
    /** Admin: add a profile to an account. POST /accounts/{id}/profiles/{ROLE} (body only for STUDENT). */
    public static final String ADD_PROFILE_PREFIX = "add-profile-";
    /** Admin: remove a profile from an account. DELETE /accounts/{id}/profiles/{ROLE}. */
    public static final String REMOVE_PROFILE_PREFIX = "remove-profile-";
    /** Self-service: change address and phone of one's own account. PUT /me/account/contact. */
    public static final String UPDATE_CONTACT = "update-contact";
    /** Admin: lift the lock of an account (wrong passwords). POST /accounts/{id}/unlock, no body. */
    public static final String UNLOCK = "unlock";
    /** Admin: void the password of an account and e-mail its holder a link. POST /accounts/{id}/password-reset, no body. */
    public static final String RESET_PASSWORD = "reset-password";
    /** Super admin changes the panels of another admin. PUT, body AdminPermissionsRequest. */
    public static final String UPDATE_PERMISSIONS = "update-permissions";
    /** Super admin: an admin who lost phone and recovery codes enrolls again. DELETE /admins/{id}/second-factor. */
    public static final String RESET_SECOND_FACTOR = "reset-second-factor";
    /** Admin: the professor of a course or of a module. PUT /courses/{id}[/modules/{moduleId}]/professor, body {"professorCode": "..."}. */
    public static final String ASSIGN_PROFESSOR = "assign-professor";
    /** Admin: leave a course or a module without a professor (only when it has one). DELETE, same address. */
    public static final String UNASSIGN_PROFESSOR = "unassign-professor";
    /** Admin: the exam of a course waits for that of this candidate. PUT /prerequisites/{courseId}/{prerequisiteId}, no body. */
    public static final String ADD_PREREQUISITE = "add-prerequisite";
    /** Admin: it no longer does. DELETE, same address. */
    public static final String REMOVE_PREREQUISITE = "remove-prerequisite";
    /** Admin: give a duty of a degree course to a professor. POST, body {"professorCode": "..."}. */
    public static final String ENTRUST = "entrust";
    /** Admin: take it back from this professor. DELETE. */
    public static final String WITHDRAW = "withdraw";
    /** Professor: start a curriculum. POST /teaching/curricula/drafts, body {"degreeCourse", "name", "description", "copyOf"}. */
    public static final String CREATE_DRAFT = "create-draft";
    /** Professor: the draft of this curriculum, made from what is published if there is none. POST, no body. */
    public static final String REVISE = "revise";
    /** Professor: the draft. GET. */
    public static final String DRAFT = "draft";
    /** Professor: save the draft, complete or not. PUT, body SaveDraftRequest. */
    public static final String SAVE = "save";
    /** Professor: offer what the draft says (only when every rule is respected). POST, body {"version"}. */
    public static final String PUBLISH = "publish";
    /** Professor: no longer offer this curriculum (never the last one). PUT, no body. */
    public static final String RETIRE = "retire";
    /** Professor: offer it again. DELETE, same address. */
    public static final String OFFER = "offer";
    /** Admin: the logo of the university. PUT /institution-settings/logo, the body is the PNG or JPG image. */
    public static final String CHANGE_LOGO = "change-logo";
    /** Admin: without a logo again (only when there is one). DELETE, same address. */
    public static final String REMOVE_LOGO = "remove-logo";
    /** Admin: a new notice on the pages. POST /institution-settings/notices. */
    public static final String ADD_NOTICE = "add-notice";
    /** Admin: lift the block on an IP (failed sign-ins). POST /auth/blocked-ips/{ip}/unblock, no body. */
    public static final String UNBLOCK = "unblock";


    /** Student careers (bachelor, then master). GET /student/careers, admin: GET /students/{id}/careers. */
    public static final String CAREERS = "careers";

    /** Student starts a new career (after a degree, or after leaving one). POST /student/careers, body EnrollRequest. */
    public static final String ENROLL = "enroll";

    /** Student writes a request to change degree course. POST /student/degree-changes, body DegreeChangeForm. */
    public static final String REQUEST_CHANGE = "request-change";
    /** Student changes a draft, an administrator the profile of the university or a notice; a student the degree of another university. PUT, body as the one read. */
    public static final String EDIT = "edit";
    /** Student submits a draft. POST, no body. */
    public static final String SUBMIT = "submit";
    /** Student adds a file to a draft. POST, multipart, part {@code file}. */
    public static final String ATTACH = "attach";
    /** Student withdraws a request already submitted, or gives up one that was accepted. POST, no body. */
    public static final String WITHDRAW_REQUEST = "withdraw-request";
    /** POST: the student moves to the new degree course */
    public static final String CONFIRM = "confirm";
    /**
     * Professor accepts it, with the exams that are recognised. POST /teaching/degree-changes/{id}/acceptance, body AcceptanceRequest;
     * for the credits already earned, /teaching/credit-recognitions/{id}/recognition, body RecognizeCreditsRequest.
     * An administrator verifies a degree of another university: POST /students/{id}/external-degree/verification, body {"version": n}.
     */
    public static final String APPROVE = "approve";
    /** Professor rejects it. POST /teaching/degree-changes/{id}/rejection or /teaching/credit-recognitions/{id}/rejection, body {"reasons": "..."}; administrator: /students/{id}/external-degree/rejection, with the version too. */
    public static final String REJECT = "reject";

    /** Admin: a regulation for an academic year still to begin. POST /regulations, body RegulationRequest. */
    public static final String ADD_REGULATION = "add-regulation";

    /** Admin: award the degree of the student's current career. POST /students/{id}/graduation, body GraduationRequest. */
    public static final String GRADUATE = "graduate";

    /**
     * A PDF document of a career, one relation per type: {@code document-booklet},
     * {@code document-transcript}, {@code document-enrollment-certificate},
     * {@code document-degree-certificate}. GET, {@code application/pdf}, optional {@code ?lang=it|en}.
     */
    public static final String DOCUMENT_PREFIX = "document-";

    private Rels() {}


}

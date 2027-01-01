package com.alex.unijourneybackend.modules.admin.domain.model;

/**
 * An admin panel another administrator may be granted. The super admin has them all, plus what is
 * his alone (the other admins and their permissions, the Vault UI). Names are stored
 * (people.admin_permissions) and travel to the frontend: never rename one.
 */
public enum AdminPermission {
    /** Students: list, careers, graduation, removal. */
    STUDENTS,
    /** Professors: list, removal, and the courses each one teaches. */
    PROFESSORS,
    /** Which exams come before which others, in each degree course. */
    PREREQUISITES,
    /** Name, logo, contacts, colour and language of the university, and the notices on its pages. */
    INSTITUTION,
    /** The thresholds of the teaching regulations, year by year. */
    REGULATIONS,
    /** New students and professors, professor invitations. */
    ACCOUNT_CREATION,
    /** Accounts: detail, locked accounts, unlock, password, profiles (not the ADMIN one). */
    ACCOUNTS,
    BLOCKED_IPS,
    AUDIT_LOG,
    /** Grafana, Prometheus, Alloy, the RabbitMQ console (behind nginx). */
    MONITORING,
    MESSAGE_BROKER,
    /** Restart and shutdown of the server (with the system PIN). */
    SERVER
}

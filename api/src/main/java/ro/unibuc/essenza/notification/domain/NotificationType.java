package ro.unibuc.essenza.notification.domain;

public enum NotificationType {
    /** To admins: a review or an article was reported. */
    CONTENT_REPORTED,
    /** To admins: a member asked for a perfume to be added. */
    PERFUME_REQUESTED,
    /** To admins: the monthly ranking chose the influencers. */
    INFLUENCERS_CHOSEN,
    /** To the member: their report was logged. */
    REPORT_RECEIVED,
    /** To the member: an admin answered their report. */
    REPORT_RESOLVED,
    /** To the member: their perfume request was approved. */
    PERFUME_REQUEST_APPROVED,
    /** To the member: their perfume request was rejected. */
    PERFUME_REQUEST_REJECTED,
    /** To the member: someone started following them. */
    NEW_FOLLOWER
}

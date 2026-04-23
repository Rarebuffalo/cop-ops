package in.copmap.ops.alert.domain;

/**
 * Categories of alerts that can be raised during an operation or patrol.
 *
 * SOS               – Officer needs immediate assistance
 * SUSPICIOUS_ACTIVITY – Officer spotted something suspicious
 * CROWD_SURGE       – Crowd becoming uncontrollable (bandobast)
 * VEHICLE_FLAGGED   – Vehicle flagged at nakabandi checkpoint
 * OFFICER_OVERDUE   – Officer has not checked in at waypoint on time
 * OTHER             – Catch-all for miscellaneous alerts
 */
public enum AlertType {
    SOS,
    SUSPICIOUS_ACTIVITY,
    CROWD_SURGE,
    VEHICLE_FLAGGED,
    OFFICER_OVERDUE,
    OTHER
}

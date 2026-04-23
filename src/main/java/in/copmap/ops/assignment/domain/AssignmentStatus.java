package in.copmap.ops.assignment.domain;

public enum AssignmentStatus {
    ASSIGNED,   // Officer has been assigned but not yet checked in
    ON_DUTY,    // Officer has checked in at their post
    COMPLETED,  // Officer has completed duty and checked out
    ABSENT      // Officer never checked in before the operation ended
}

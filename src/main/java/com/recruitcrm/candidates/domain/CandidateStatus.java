package com.recruitcrm.candidates.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Hiring pipeline statuses for a candidate with explicit allowed transitions.
 */
public enum CandidateStatus {
    NEW,
    SCREENING,
    INTERVIEW,
    OFFER,
    HIRED,
    REJECTED,
    WITHDRAWN;

    private static final Map<CandidateStatus, Set<CandidateStatus>> ALLOWED_TRANSITIONS = Map.of(
            NEW, EnumSet.of(SCREENING, INTERVIEW, REJECTED, WITHDRAWN),
            SCREENING, EnumSet.of(INTERVIEW, OFFER, REJECTED, WITHDRAWN),
            INTERVIEW, EnumSet.of(OFFER, HIRED, REJECTED, WITHDRAWN),
            OFFER, EnumSet.of(HIRED, REJECTED, WITHDRAWN),
            HIRED, EnumSet.noneOf(CandidateStatus.class),
            REJECTED, EnumSet.of(SCREENING),
            WITHDRAWN, EnumSet.of(SCREENING)
    );

    public boolean canTransitionTo(CandidateStatus target) {
        if (target == null) {
            return false;
        }
        if (this == target) {
            return true;
        }
        return ALLOWED_TRANSITIONS.getOrDefault(this, Set.of()).contains(target);
    }

    public Set<CandidateStatus> allowedNextStatuses() {
        return EnumSet.copyOf(ALLOWED_TRANSITIONS.getOrDefault(this, EnumSet.noneOf(CandidateStatus.class)));
    }
}

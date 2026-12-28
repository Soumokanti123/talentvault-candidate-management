package com.recruitcrm.candidates.exception;

import com.recruitcrm.candidates.domain.CandidateStatus;

public class InvalidStatusTransitionException extends RuntimeException {
    public InvalidStatusTransitionException(CandidateStatus from, CandidateStatus to) {
        super("Cannot transition candidate status from " + from + " to " + to);
    }
}

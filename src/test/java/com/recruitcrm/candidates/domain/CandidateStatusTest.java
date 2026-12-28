package com.recruitcrm.candidates.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CandidateStatusTest {

    @Test
    void allowsExpectedHiringProgression() {
        assertThat(CandidateStatus.NEW.canTransitionTo(CandidateStatus.SCREENING)).isTrue();
        assertThat(CandidateStatus.SCREENING.canTransitionTo(CandidateStatus.INTERVIEW)).isTrue();
        assertThat(CandidateStatus.INTERVIEW.canTransitionTo(CandidateStatus.OFFER)).isTrue();
        assertThat(CandidateStatus.OFFER.canTransitionTo(CandidateStatus.HIRED)).isTrue();
    }

    @Test
    void allowsIdempotentSameStatusTransition() {
        for (CandidateStatus status : CandidateStatus.values()) {
            assertThat(status.canTransitionTo(status)).isTrue();
        }
    }

    @Test
    void rejectsInvalidTransitionsAndTerminalStateChanges() {
        assertThat(CandidateStatus.NEW.canTransitionTo(CandidateStatus.HIRED)).isFalse();
        assertThat(CandidateStatus.HIRED.canTransitionTo(CandidateStatus.INTERVIEW)).isFalse();
        assertThat(CandidateStatus.HIRED.canTransitionTo(CandidateStatus.REJECTED)).isFalse();
        assertThat(CandidateStatus.REJECTED.canTransitionTo(CandidateStatus.OFFER)).isFalse();
        assertThat(CandidateStatus.NEW.canTransitionTo(null)).isFalse();
    }

    @Test
    void allowsReopeningRejectedOrWithdrawnCandidatesToScreening() {
        assertThat(CandidateStatus.REJECTED.canTransitionTo(CandidateStatus.SCREENING)).isTrue();
        assertThat(CandidateStatus.WITHDRAWN.canTransitionTo(CandidateStatus.SCREENING)).isTrue();
    }
}

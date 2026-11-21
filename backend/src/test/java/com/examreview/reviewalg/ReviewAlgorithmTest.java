package com.examreview.reviewalg;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReviewAlgorithmTest {
    private static ReviewAlgorithm.State initial() {
        return new ReviewAlgorithm.State(ReviewAlgorithm.INITIAL_E, 0, 0, 0);
    }

    @Test
    void fiveGoodReviewsMatchThePublishedExampleAndArchive() {
        ReviewAlgorithm.State state = initial();
        List<Integer> intervals = new ArrayList<>();
        ReviewAlgorithm.Outcome last = null;
        for (int i = 0; i < 5; i++) {
            last = ReviewAlgorithm.step(state, 4);
            intervals.add(last.state().intervalDays());
            state = last.state();
            assertEquals(2500, state.easeMilli());
        }
        assertEquals(List.of(1, 3, 8, 20, 30), intervals);
        assertEquals(5, last.state().successes());
        assertTrue(last.archive());
    }

    @Test
    void wrongAnswerThenThreeEasyReviewsMatchTheExample() {
        ReviewAlgorithm.Outcome wrong = ReviewAlgorithm.step(new ReviewAlgorithm.State(2500, 2, 3, 0), 1);
        assertEquals(1, wrong.state().intervalDays());
        assertEquals(2300, wrong.state().easeMilli());
        assertEquals(0, wrong.state().successes());
        assertEquals(1, wrong.state().lapses());
        assertFalse(wrong.archive());

        ReviewAlgorithm.Outcome first = ReviewAlgorithm.step(wrong.state(), 5);
        assertEquals(1, first.state().intervalDays());
        assertEquals(2400, first.state().easeMilli());
        assertEquals(1, first.state().successes());
        ReviewAlgorithm.Outcome second = ReviewAlgorithm.step(first.state(), 5);
        assertEquals(3, second.state().intervalDays());
        assertEquals(2500, second.state().easeMilli());
        assertEquals(2, second.state().successes());
        ReviewAlgorithm.Outcome third = ReviewAlgorithm.step(second.state(), 5);
        assertEquals(8, third.state().intervalDays());
        assertEquals(2600, third.state().easeMilli());
        assertEquals(3, third.state().successes());
        assertEquals(1, third.state().lapses());
    }

    @Test
    void hintCapsQualityAndHardUsesHalfInterval() {
        int hinted = ReviewAlgorithm.resolveQuality("OBJECTIVE", true, "GOOD", true);
        assertEquals(2, hinted);
        ReviewAlgorithm.Outcome hintedOutcome = ReviewAlgorithm.step(new ReviewAlgorithm.State(2500, 3, 8, 0), hinted);
        assertEquals(1, hintedOutcome.state().intervalDays());
        assertEquals(2300, hintedOutcome.state().easeMilli());
        assertEquals(0, hintedOutcome.state().successes());
        assertEquals(1, hintedOutcome.state().lapses());

        int hard = ReviewAlgorithm.resolveQuality("SELF", null, "HARD", false);
        assertEquals(3, hard);
        ReviewAlgorithm.Outcome hardOutcome = ReviewAlgorithm.step(new ReviewAlgorithm.State(2500, 3, 8, 0), hard);
        assertEquals(4, hardOutcome.state().intervalDays());
        assertEquals(2350, hardOutcome.state().easeMilli());
        assertEquals(0, hardOutcome.state().successes());
        assertEquals(0, hardOutcome.state().lapses());
        assertNull(ReviewAlgorithm.resolveQuality("SELF", null, "EASY", false) == 5 ? null : "x");
    }

    @Test
    void dueInstantUsesLocalMidnightAndIncludesOverdueAcrossDst() {
        ZoneId shanghai = ZoneId.of("Asia/Shanghai");
        Instant submitted = Instant.parse("2026-11-21T02:00:00Z");
        Instant due = ReviewAlgorithm.dueInstant(submitted, shanghai, 1);
        assertEquals(Instant.parse("2026-11-21T16:00:00Z"), due);
        assertFalse(ReviewAlgorithm.isDue(due, submitted, shanghai));
        assertTrue(ReviewAlgorithm.isDue(due, Instant.parse("2026-11-21T16:30:00Z"), shanghai));
        assertTrue(ReviewAlgorithm.isDue(Instant.parse("2026-11-20T16:00:00Z"), submitted, shanghai));

        ZoneId newYork = ZoneId.of("America/New_York");
        Instant beforeSpring = ZonedDateTime.of(2026, 3, 7, 10, 0, 0, 0, newYork).toInstant();
        Instant nextDay = ReviewAlgorithm.dueInstant(beforeSpring, newYork, 1);
        assertEquals(ZonedDateTime.of(2026, 3, 8, 0, 0, 0, 0, newYork).toInstant(), nextDay);
    }
}

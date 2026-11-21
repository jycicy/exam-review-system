package com.examreview.reviewalg;

import com.examreview.common.BizException;
import com.examreview.common.LearningClock;
import com.examreview.support.Support;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnswerAndClockTest {
    @Test
    void gradesObjectiveAnswers() {
        assertTrue(AnswerGrader.same("SINGLE", "b", "B"));
        assertTrue(AnswerGrader.same("MULTIPLE", "C,A", "a,c"));
        assertTrue(AnswerGrader.same("JUDGE", "对", "T"));
        assertEquals("F", AnswerGrader.normalize("JUDGE", "错误"));
    }

    @Test
    void objectiveNeedsAStandardAnswer() {
        assertThrows(BizException.class, () -> AnswerGrader.same("SINGLE", " ", "A"));
    }

    @Test
    void learningDayUsesUserZone() {
        Instant utcEvening = Instant.parse("2026-11-20T16:30:00Z");
        assertEquals(LocalDate.of(2026, 11, 21), LearningClock.today("Asia/Shanghai", utcEvening));
        assertEquals(LocalDate.of(2026, 11, 20), LearningClock.today("UTC", utcEvening));
    }

    @Test
    void rejectsFilesThatAreNotImages() {
        assertNull(Support.imageMime("hello".getBytes()));
        assertEquals("image/png", Support.imageMime(new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0, 0, 0, 0}));
    }

    @Test
    void citationsMustBelongToStoredChunks() {
        var known = Map.of("doc1_c0", new CitationBinder.KnownChunk(9, 3, "doc1_c0", "yesterday 用过去时。", "时态笔记"));
        var kept = CitationBinder.keep(List.of(
                new com.examreview.ai.AiModels.Citation("fake-1", 3, 0, "伪造", 0.9),
                new com.examreview.ai.AiModels.Citation("doc1_c0", 3, 0, "不在原文里的句子", 0.8)
        ), known);
        assertEquals(1, kept.size());
        assertEquals("doc1_c0", kept.get(0).chromaId());
        assertTrue(known.get("doc1_c0").content().contains(kept.get(0).quote()) || kept.get(0).quote().startsWith("yesterday"));
    }
}

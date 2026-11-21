package com.examreview.reviewalg;

import com.examreview.ai.AiModels;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CitationBinder {
    private CitationBinder() {}

    public record KnownChunk(long chunkId, long documentId, String chromaId, String content, String documentTitle) {}

    public record BoundCitation(long chunkId, long documentId, String chromaId, String quote, double score, String documentTitle) {}

    public static List<BoundCitation> keep(List<AiModels.Citation> incoming, Map<String, KnownChunk> known) {
        Map<String, BoundCitation> kept = new LinkedHashMap<>();
        if (incoming == null) {
            return List.of();
        }
        for (AiModels.Citation citation : incoming) {
            if (citation == null || citation.chromaId() == null) {
                continue;
            }
            KnownChunk chunk = known.get(citation.chromaId());
            if (chunk == null || chunk.documentId() != citation.documentId()) {
                continue;
            }
            String quote = citation.quote() == null ? "" : citation.quote();
            if (quote.isBlank() || !chunk.content().contains(quote)) {
                quote = chunk.content().length() <= 400 ? chunk.content() : chunk.content().substring(0, 400);
            }
            if (quote.length() > 500) {
                quote = quote.substring(0, 500);
            }
            kept.putIfAbsent(citation.chromaId(), new BoundCitation(
                    chunk.chunkId(), chunk.documentId(), chunk.chromaId(), quote, citation.score(), chunk.documentTitle()
            ));
        }
        return new ArrayList<>(kept.values());
    }
}

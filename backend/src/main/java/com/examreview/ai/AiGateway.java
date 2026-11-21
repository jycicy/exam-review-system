package com.examreview.ai;

public interface AiGateway {
    AiModels.Status status();

    AiModels.ParseResult parse(AiModels.ParseRequest request);

    AiModels.ExplainResult explain(AiModels.ExplainRequest request);

    AiModels.IndexResult index(AiModels.IndexRequest request);

    void deleteIndex(AiModels.DeleteRequest request);

    AiModels.SimilarResult similar(AiModels.SimilarRequest request);
}

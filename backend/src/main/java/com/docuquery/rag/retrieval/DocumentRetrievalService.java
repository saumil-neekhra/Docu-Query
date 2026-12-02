package com.docuquery.rag.retrieval;

import lombok.RequiredArgsConstructor;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DocumentRetrievalService {

    private final VectorStore vectorStore;

    @Value("${app.rag.retrieval.top-k:5}")
    private int topK;

    @Value("${app.rag.retrieval.similarity-threshold:0.60}")
    private double similarityThreshold;

    public List<Document> retrieve(
            String question,
            Long documentId) {

        SearchRequest request = SearchRequest.builder()

                .query(question)
                .topK(topK)   // COSINE DISTANCE
                .similarityThreshold(similarityThreshold)        // For Improving Response Quality
                .filterExpression(
                        "documentId == " + documentId
                )
                .build();

        return vectorStore.similaritySearch(request);
    }
}
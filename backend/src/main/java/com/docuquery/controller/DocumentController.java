package com.docuquery.controller;

import com.docuquery.dto.DocumentResponse;
import com.docuquery.dto.QAResponse;
import com.docuquery.dto.QuestionRequest;
import com.docuquery.entity.DocumentEntity;
import com.docuquery.entity.DocumentStatus;
import com.docuquery.entity.UserEntity;
import com.docuquery.rag.generation.DocumentQAService;
import com.docuquery.rag.ingestion.DocumentIngestionService;
import com.docuquery.rag.retrieval.DocumentRetrievalService;
import com.docuquery.repository.DocumentRepository;
import com.docuquery.repository.UserRepository;
import com.docuquery.service.DocumentEntityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static reactor.netty.http.HttpConnectionLiveness.log;

@Slf4j
@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentIngestionService ingestionService;
    private final DocumentRetrievalService retrievalService;
    private final DocumentQAService qaService;
    private final DocumentRepository documentRepository;
    private final DocumentEntityService documentEntityService;
    private final UserRepository userRepository;


//    For Checking Connection
    @GetMapping("")
    public ResponseEntity<List<DocumentResponse>> getAllDocuments(
            @AuthenticationPrincipal Jwt jwt) {

        Long userId = Long.valueOf(jwt.getSubject());

        List<DocumentResponse> documents = documentRepository
                .findAllByOwner_IdOrderByUploadedAtDesc(userId)                 // Apply Pagination and filtering both failed and completed are showing
                .stream()
                .map(document -> new DocumentResponse(
                        document.getId(),
                        document.getOriginalFilename(),
                        document.getUploadedAt(),
                        document.getStatus()
                ))
                .toList();

        return ResponseEntity.ok(documents);
    }




//    For Getting Retrieved Context From the Modal
    @GetMapping("/{documentId}")
    public List<Document> retrieve(
            @PathVariable Long documentId,
            @RequestParam String question,
            @AuthenticationPrincipal Jwt jwt) {

        Long userId = Long.valueOf(jwt.getSubject());

        getCompletedDocument(documentId, userId);
        if (question == null || question.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Question cannot be empty"
            );
        }

        return retrievalService.retrieve(question, documentId);
    }



//    For asking question from the model and genrating the answer
    @PostMapping("/qa/{documentId}")
    public ResponseEntity<QAResponse> askQuestion(
            @PathVariable Long documentId,
            @Valid @RequestBody QuestionRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        Long userId = Long.valueOf(jwt.getSubject());
        getCompletedDocument(documentId, userId);
        QAResponse response = qaService.genrateAnswer(
                request.question(), documentId);

        return ResponseEntity.ok(response);
    }




    @DeleteMapping("/{documentId}")
    public ResponseEntity<String> deleteDocument(
            @PathVariable Long documentId,
            @AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());
        documentEntityService.deleteDocument(documentId, userId);
        return ResponseEntity.ok(
                "Document and its embeddings deleted successfully"
        );
    }




    //    For uploading document and creating vector embeddings in vectorStore DB.
    @PostMapping("/upload")
    public ResponseEntity<?> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt) throws IOException {

        // 1. Validate file
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please upload a non-empty PDF file"
            );
        }

        // 2. Validate file extension
        String filename = file.getOriginalFilename();

        if (filename == null ||
                !filename.toLowerCase().endsWith(".pdf")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only PDF files are allowed"
            );
        }

        // 3. Validate file size (20 MB)
        if (file.getSize() > 20L * 1024 * 1024) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "PDF file size cannot exceed 20 MB"
            );
        }

        // 4. Identify authenticated user
        Long userId = Long.valueOf(jwt.getSubject());

        UserEntity owner = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "User not found"
                ));

        // 5. Save document metadata first
        DocumentEntity document =
                new DocumentEntity(filename);

        document.setOwner(owner);

        document = documentRepository.save(document);

        Long documentId = document.getId();

        try {

            // 6. Extract, chunk, embed and store vectors
            ingestionService.ingestDocument(file, documentId);

            // 7. Mark completed
            document.setStatus(DocumentStatus.COMPLETED);

            documentRepository.save(document);

            return ResponseEntity.ok(Map.of(
                    "documentId", documentId,
                    "filename", document.getOriginalFilename(),
                    "status", document.getStatus(),
                    "message", "Document uploaded and indexed successfully"
            ));

        } catch (Exception e) {

            // 8. Attempt to remove partially stored embeddings
            try {
                documentEntityService.deleteDocumentVectors(documentId);

            } catch (Exception cleanupException) {
                e.addSuppressed(cleanupException);

                log.error(
                        "Failed to clean up vectors for document {}",
                        documentId,
                        cleanupException
                );
            }

            // 9. Mark document as failed
            document.setStatus(DocumentStatus.FAILED);
            documentRepository.save(document);

            log.error(
                    "Document ingestion failed for document {}",
                    documentId,
                    e
            );

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Document ingestion failed"
            );
        }
    }




    private DocumentEntity getOwnedDocument(
            Long documentId, Long userId) {

        return documentRepository
                .findByIdAndOwner_Id(documentId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Document not found"
                ));
    }


    private DocumentEntity getCompletedDocument(
            Long documentId, Long userId) {

        DocumentEntity document = getOwnedDocument(documentId, userId);

        if (document.getStatus() == DocumentStatus.PROCESSING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Document is still being processed"
            );
        }

        if (document.getStatus() == DocumentStatus.FAILED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Document processing failed"
            );
        }

        return document;
    }






}

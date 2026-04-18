package com.company.acquisition.api;

import com.company.acquisition.api.dto.RecommendationResponse;
import com.company.acquisition.domain.recommendations.Recommendation;
import com.company.acquisition.domain.recommendations.RecommendationFeedback;
import com.company.acquisition.repository.RecommendationFeedbackRepository;
import com.company.acquisition.repository.RecommendationRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class RecommendationController {

    private final RecommendationRepository recommendationRepository;
    private final RecommendationFeedbackRepository recommendationFeedbackRepository;
    private final ObjectMapper objectMapper;

    public RecommendationController(
            RecommendationRepository recommendationRepository,
            RecommendationFeedbackRepository recommendationFeedbackRepository,
            ObjectMapper objectMapper
    ) {
        this.recommendationRepository = recommendationRepository;
        this.recommendationFeedbackRepository = recommendationFeedbackRepository;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/recommendations")
    public RecommendationResponse listRecommendations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "recommendationDate") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDirection,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String actionType,
            @RequestParam(required = false) String keyword
    ) {
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String resolvedSortBy = resolveSortBy(sortBy);
        Sort sort = Sort.by(direction, resolvedSortBy).and(Sort.by(direction, "id"));
        Pageable pageable = PageRequest.of(page, size, sort);

        boolean hasLocalFilters = hasText(channel) || hasText(actionType) || hasText(keyword);
        if (hasLocalFilters) {
            List<RecommendationResponse.Item> allFilteredItems = recommendationRepository.findAll(sort)
                    .stream()
                    .map(this::toResponseItem)
                    .filter(item -> !hasText(status) || status.equalsIgnoreCase(item.status()))
                    .filter(item -> !hasText(channel) || channel.equalsIgnoreCase(item.channel()))
                    .filter(item -> !hasText(actionType) || actionType.equalsIgnoreCase(item.actionType()))
                    .filter(item -> !hasText(keyword)
                            || item.keyword().toLowerCase().contains(keyword.toLowerCase()))
                    .toList();

            int fromIndex = Math.min(page * size, allFilteredItems.size());
            int toIndex = Math.min(fromIndex + size, allFilteredItems.size());
            List<RecommendationResponse.Item> pageItems = allFilteredItems.subList(fromIndex, toIndex);
            int totalPages = size == 0 ? 0 : (int) Math.ceil((double) allFilteredItems.size() / size);

            return new RecommendationResponse(
                    pageItems,
                    new RecommendationResponse.Meta(
                            page,
                            size,
                            allFilteredItems.size(),
                            totalPages,
                            resolvedSortBy,
                            direction.name().toLowerCase(),
                            status,
                            channel,
                            actionType,
                            keyword
                    )
            );
        }

        Page<Recommendation> resultPage = status == null || status.isBlank()
                ? recommendationRepository.findAll(pageable)
                : recommendationRepository.findAllByStatus(status, pageable);

        List<RecommendationResponse.Item> filteredItems = resultPage.getContent()
                .stream()
                .map(this::toResponseItem)
                .toList();

        return new RecommendationResponse(
                filteredItems,
                new RecommendationResponse.Meta(
                        page,
                        size,
                        resultPage.getTotalElements(),
                        resultPage.getTotalPages(),
                        resolvedSortBy,
                        direction.name().toLowerCase(),
                        status,
                        channel,
                        actionType,
                        keyword
                )
        );
    }

    @PostMapping("/recommendations/{recommendationId}/feedback")
    public Map<String, Object> submitFeedback(
            @PathVariable String recommendationId,
            @RequestBody FeedbackRequest request
    ) {
        if (request == null || request.decision() == null || request.decision().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "decision is required");
        }
        Recommendation recommendation = recommendationRepository.findByExternalRecommendationId(recommendationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recommendation not found"));

        RecommendationFeedback feedback = new RecommendationFeedback();
        feedback.setRecommendationId(recommendation.getId());
        feedback.setDecision(request.decision());
        feedback.setReviewer(request.reviewer());
        feedback.setFeedbackJson(writeJson(request.feedback()));
        feedback.setReviewedAt(OffsetDateTime.now());
        recommendationFeedbackRepository.save(feedback);

        return Map.of(
                "recommendationId", recommendationId,
                "status", "recorded"
        );
    }

    @GetMapping("/recommendations/{recommendationId}/feedback")
    public Map<String, Object> listFeedback(@PathVariable String recommendationId) {
        Recommendation recommendation = recommendationRepository.findByExternalRecommendationId(recommendationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recommendation not found"));

        List<Map<String, Object>> items = recommendationFeedbackRepository
                .findAllByRecommendationIdOrderByReviewedAtDesc(recommendation.getId())
                .stream()
                .map(feedback -> Map.of(
                        "decision", feedback.getDecision(),
                        "reviewer", feedback.getReviewer() == null ? "" : feedback.getReviewer(),
                        "reviewedAt", feedback.getReviewedAt() == null ? "" : feedback.getReviewedAt().toString(),
                        "feedback", readJsonMap(feedback.getFeedbackJson() == null ? "{}" : feedback.getFeedbackJson())
                ))
                .toList();

        return Map.of(
                "recommendationId", recommendationId,
                "items", items
        );
    }

    private RecommendationResponse.Item toResponseItem(Recommendation recommendation) {
        Map<String, Object> payload = readJsonMap(recommendation.getRecommendationPayloadJson());
        List<String> reasonCodes = readJsonList(recommendation.getReasonCodesJson());

        return new RecommendationResponse.Item(
                recommendation.getExternalRecommendationId(),
                recommendation.getRecommendationDate(),
                recommendation.getStatus(),
                recommendation.getConfidenceScore() == null ? 0.0 : recommendation.getConfidenceScore().doubleValue(),
                recommendation.getChannel(),
                (String) payload.getOrDefault("keyword", ""),
                recommendation.getActionType(),
                reasonCodes,
                (String) payload.getOrDefault("risk_note", "")
        );
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize feedback payload", exception);
        }
    }

    private Map<String, Object> readJsonMap(String value) {
        try {
            return objectMapper.readValue(value, new TypeReference<>() {});
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to deserialize recommendation payload", exception);
        }
    }

    private List<String> readJsonList(String value) {
        try {
            return objectMapper.readValue(value, new TypeReference<>() {});
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to deserialize reason codes", exception);
        }
    }

    private String resolveSortBy(String sortBy) {
        return switch (sortBy) {
            case "confidenceScore" -> "confidenceScore";
            case "status" -> "status";
            case "channel" -> "channel";
            default -> "recommendationDate";
        };
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private record FeedbackRequest(String decision, String reviewer, Map<String, Object> feedback) {
    }
}

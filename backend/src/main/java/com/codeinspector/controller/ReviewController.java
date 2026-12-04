package com.codeinspector.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.dto.ReviewDetailDto;
import com.codeinspector.dto.ReviewListItemDto;
import com.codeinspector.service.ReviewQueryService;

@RestController
@RequestMapping("/api")
public class ReviewController {
	private final ReviewQueryService reviewQueryService;

	public ReviewController(ReviewQueryService reviewQueryService) {
		this.reviewQueryService = reviewQueryService;
	}

	@GetMapping("/reviews")
	public ResponseEntity<List<ReviewListItemDto>> getReviews() {
		return ResponseEntity.ok(reviewQueryService.getReviews());
	}

	@GetMapping("/reviews/{id}")
	public ResponseEntity<ReviewDetailDto> getReview(@PathVariable Long id) {
		return ResponseEntity.ok(reviewQueryService.getReview(id));
	}
}
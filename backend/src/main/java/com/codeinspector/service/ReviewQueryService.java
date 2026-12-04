package com.codeinspector.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.dto.ReviewDetailDto;
import com.codeinspector.dto.ReviewIssueDto;
import com.codeinspector.dto.ReviewListItemDto;
import com.codeinspector.dto.RepositoryResponseDto;
import com.codeinspector.entity.Issue;
import com.codeinspector.entity.Review;
import com.codeinspector.entity.ReviewSummary;
import com.codeinspector.exception.ResourceNotFoundException;
import com.codeinspector.repository.ReviewRepository;
import com.codeinspector.repository.ReviewSummaryRepository;

@Service
public class ReviewQueryService {
	private final ReviewRepository reviewRepository;
	private final ReviewSummaryRepository reviewSummaryRepository;

	public ReviewQueryService(ReviewRepository reviewRepository, ReviewSummaryRepository reviewSummaryRepository) {
		this.reviewRepository = reviewRepository;
		this.reviewSummaryRepository = reviewSummaryRepository;
	}

	@Transactional(readOnly = true)
	public List<ReviewListItemDto> getReviews() {
		return reviewRepository.findAllByOrderByTriggeredAtDesc().stream()
				.map(this::toListItemDto)
				.toList();
	}

	@Transactional(readOnly = true)
	public ReviewDetailDto getReview(Long id) {
		Review review = reviewRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Review not found with id: " + id));
		ReviewSummary summary = review.getSummary();

		return new ReviewDetailDto(
				review.getId(),
				toRepositoryDto(review),
				review.getBranchName(),
				review.getCommitSha(),
				review.getPusherLogin(),
				review.getStatus().name(),
				review.getTriggeredAt(),
				review.getCompletedAt(),
				summary == null ? null : summary.getQualityScore(),
				summary == null ? null : summary.getTotalFilesScanned(),
				summary == null ? null : summary.getTotalLinesScanned(),
				summary == null ? null : summary.getTotalIssues(),
				summary == null ? null : summary.getCriticalIssues(),
				summary == null ? null : summary.getHighIssues(),
				summary == null ? null : summary.getMediumIssues(),
				summary == null ? null : summary.getLowIssues(),
				review.getIssues().stream().map(this::toIssueDto).toList()
		);
	}

	@Transactional(readOnly = true)
	public List<ReviewListItemDto> getRecentReviewsForDashboard() {
		return reviewRepository.findTop10ByOrderByTriggeredAtDesc().stream()
				.map(this::toListItemDto)
				.toList();
	}

	@Transactional(readOnly = true)
	public long getPendingReviewCount() {
		return reviewRepository.countByStatus(com.codeinspector.entity.ReviewStatus.PENDING);
	}

	@Transactional(readOnly = true)
	public long getReviewCount() {
		return reviewRepository.count();
	}

	@Transactional(readOnly = true)
	public java.math.BigDecimal getAverageQualityScore() {
		return reviewSummaryRepository.averageQualityScore();
	}

	private ReviewListItemDto toListItemDto(Review review) {
		ReviewSummary summary = review.getSummary();
		return new ReviewListItemDto(
				review.getId(),
				review.getRepository().getGithubRepositoryName(),
				review.getRepository().getGithubFullName(),
				review.getBranchName(),
				review.getCommitSha(),
				review.getPusherLogin(),
				review.getStatus().name(),
				review.getTriggeredAt(),
				review.getCompletedAt(),
				summary == null ? null : summary.getQualityScore(),
				summary == null ? 0 : summary.getTotalIssues()
		);
	}

	private RepositoryResponseDto toRepositoryDto(Review review) {
		return new RepositoryResponseDto(
				review.getRepository().getId(),
				review.getRepository().getGithubOwner(),
				review.getRepository().getGithubRepositoryName(),
				review.getRepository().getGithubFullName(),
				review.getRepository().getGithubHtmlUrl(),
				review.getRepository().getGithubCloneUrl(),
				review.getRepository().getDefaultBranch(),
				review.getRepository().isPrivateRepository(),
				review.getRepository().isActive(),
				0,
				null
		);
	}

	private ReviewIssueDto toIssueDto(Issue issue) {
		return new ReviewIssueDto(
				issue.getId(),
				issue.getFilePath(),
				issue.getLineNumber(),
				issue.getSeverity().name(),
				issue.getTitle(),
				issue.getDescription(),
				issue.getRecommendation()
		);
	}
}
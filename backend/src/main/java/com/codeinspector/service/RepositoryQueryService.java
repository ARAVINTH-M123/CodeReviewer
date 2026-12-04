package com.codeinspector.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.dto.RepositoryResponseDto;
import com.codeinspector.entity.GitRepository;
import com.codeinspector.repository.GitRepositoryRepository;
import com.codeinspector.repository.ReviewRepository;

@Service
public class RepositoryQueryService {
	private final GitRepositoryRepository gitRepositoryRepository;
	private final ReviewRepository reviewRepository;

	public RepositoryQueryService(GitRepositoryRepository gitRepositoryRepository, ReviewRepository reviewRepository) {
		this.gitRepositoryRepository = gitRepositoryRepository;
		this.reviewRepository = reviewRepository;
	}

	@Transactional(readOnly = true)
	public List<RepositoryResponseDto> getRepositories() {
		Map<Long, List<com.codeinspector.entity.Review>> reviewsByRepositoryId = reviewRepository.findAll().stream()
				.collect(Collectors.groupingBy(review -> review.getRepository().getId()));

		return gitRepositoryRepository.findAllByOrderByGithubOwnerAscGithubRepositoryNameAsc().stream()
				.map(repository -> toDto(repository, reviewsByRepositoryId.getOrDefault(repository.getId(), List.of())))
				.sorted(Comparator.comparing(RepositoryResponseDto::githubOwner).thenComparing(RepositoryResponseDto::githubRepositoryName))
				.toList();
	}

	private RepositoryResponseDto toDto(GitRepository repository, List<com.codeinspector.entity.Review> reviews) {
		return new RepositoryResponseDto(
				repository.getId(),
				repository.getGithubOwner(),
				repository.getGithubRepositoryName(),
				repository.getGithubFullName(),
				repository.getGithubHtmlUrl(),
				repository.getGithubCloneUrl(),
				repository.getDefaultBranch(),
				repository.isPrivateRepository(),
				repository.isActive(),
				reviews.size(),
				reviews.stream()
						.map(com.codeinspector.entity.Review::getTriggeredAt)
						.max(java.time.Instant::compareTo)
						.orElse(null)
		);
	}

	@Transactional(readOnly = true)
	public long getConnectedRepositoryCount() {
		return gitRepositoryRepository.countByActiveTrue();
	}
}
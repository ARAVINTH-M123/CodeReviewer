package com.codeinspector.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.dto.RepositoryResponseDto;
import com.codeinspector.service.RepositoryQueryService;

@RestController
@RequestMapping("/api")
public class RepositoryController {
	private final RepositoryQueryService repositoryQueryService;

	public RepositoryController(RepositoryQueryService repositoryQueryService) {
		this.repositoryQueryService = repositoryQueryService;
	}

	@GetMapping("/repositories")
	public ResponseEntity<List<RepositoryResponseDto>> getRepositories() {
		return ResponseEntity.ok(repositoryQueryService.getRepositories());
	}
}
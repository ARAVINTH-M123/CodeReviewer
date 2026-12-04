package com.codeinspector.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.dto.CategoryCountDto;
import com.codeinspector.dto.DebtTrendPointDto;
import com.codeinspector.dto.EmployeeContributionDto;
import com.codeinspector.dto.ProblemFileDto;
import com.codeinspector.dto.ProjectComparisonDto;
import com.codeinspector.dto.ResolvedUnresolvedDto;
import com.codeinspector.dto.SecurityTrendPointDto;
import com.codeinspector.dto.SeverityCountDto;
import com.codeinspector.dto.TeamPerformanceDto;
import com.codeinspector.dto.TrendPointDto;
import com.codeinspector.service.AnalyticsService;

@RestController
@RequestMapping("/api/analytics")
@PreAuthorize("hasRole('MANAGER')")
public class AnalyticsController {

	private final AnalyticsService analyticsService;

	public AnalyticsController(AnalyticsService analyticsService) {
		this.analyticsService = analyticsService;
	}

	@GetMapping("/quality-trend")
	public ResponseEntity<List<TrendPointDto>> qualityTrend(
			@RequestParam(required = false) Long projectId,
			@RequestParam(defaultValue = "30") int days) {
		return ResponseEntity.ok(analyticsService.qualityTrend(projectId, days));
	}

	@GetMapping("/debt-trend")
	public ResponseEntity<List<DebtTrendPointDto>> debtTrend(
			@RequestParam(required = false) Long projectId,
			@RequestParam(defaultValue = "30") int days) {
		return ResponseEntity.ok(analyticsService.debtTrend(projectId, days));
	}

	@GetMapping("/security-trend")
	public ResponseEntity<List<SecurityTrendPointDto>> securityTrend(
			@RequestParam(required = false) Long projectId,
			@RequestParam(defaultValue = "30") int days) {
		return ResponseEntity.ok(analyticsService.securityTrend(projectId, days));
	}

	@GetMapping("/issues-by-severity")
	public ResponseEntity<List<SeverityCountDto>> issuesBySeverity(
			@RequestParam(required = false) Long projectId) {
		return ResponseEntity.ok(analyticsService.issuesBySeverity(projectId));
	}

	@GetMapping("/issues-by-category")
	public ResponseEntity<List<CategoryCountDto>> issuesByCategory(
			@RequestParam(required = false) Long projectId) {
		return ResponseEntity.ok(analyticsService.issuesByCategory(projectId));
	}

	@GetMapping("/project-comparison")
	public ResponseEntity<List<ProjectComparisonDto>> projectComparison() {
		return ResponseEntity.ok(analyticsService.projectComparison());
	}

	@GetMapping("/team-performance")
	public ResponseEntity<List<TeamPerformanceDto>> teamPerformance() {
		return ResponseEntity.ok(analyticsService.teamPerformance());
	}

	@GetMapping("/employee-contributions")
	public ResponseEntity<List<EmployeeContributionDto>> employeeContributions() {
		return ResponseEntity.ok(analyticsService.employeeContributions());
	}

	@GetMapping("/problem-files")
	public ResponseEntity<List<ProblemFileDto>> problemFiles(
			@RequestParam(required = false) Long projectId,
			@RequestParam(defaultValue = "10") int limit) {
		return ResponseEntity.ok(analyticsService.mostProblematicFiles(projectId, limit));
	}

	@GetMapping("/resolved-vs-unresolved")
	public ResponseEntity<ResolvedUnresolvedDto> resolvedVsUnresolved(
			@RequestParam(required = false) Long projectId) {
		return ResponseEntity.ok(analyticsService.resolvedVsUnresolved(projectId));
	}
}

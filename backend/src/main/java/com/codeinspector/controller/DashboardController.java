package com.codeinspector.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.dto.DashboardResponseDto;
import com.codeinspector.dto.EmployeeDashboardDto;
import com.codeinspector.security.AppUserPrincipal;
import com.codeinspector.service.DashboardQueryService;
import com.codeinspector.service.EmployeeDashboardService;

@RestController
@RequestMapping("/api")
public class DashboardController {

	private final DashboardQueryService dashboardQueryService;
	private final EmployeeDashboardService employeeDashboardService;

	public DashboardController(DashboardQueryService dashboardQueryService,
			EmployeeDashboardService employeeDashboardService) {
		this.dashboardQueryService = dashboardQueryService;
		this.employeeDashboardService = employeeDashboardService;
	}

	/**
	 * Manager overview: organization-wide statistics from real data.
	 */
	@GetMapping("/dashboard")
	@PreAuthorize("hasRole('MANAGER')")
	public ResponseEntity<DashboardResponseDto> getDashboard() {
		return ResponseEntity.ok(dashboardQueryService.getDashboard());
	}

	/**
	 * Employee overview: the employee's own commits and findings only.
	 */
	@GetMapping("/dashboard/my")
	public ResponseEntity<EmployeeDashboardDto> getMyDashboard(
			@AuthenticationPrincipal AppUserPrincipal principal) {
		return ResponseEntity.ok(employeeDashboardService.getOverview(principal.user()));
	}
}

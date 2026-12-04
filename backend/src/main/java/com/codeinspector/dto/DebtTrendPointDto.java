package com.codeinspector.dto;

import java.time.LocalDate;

public record DebtTrendPointDto(
		LocalDate date,
		long debtMinutes
) {
}

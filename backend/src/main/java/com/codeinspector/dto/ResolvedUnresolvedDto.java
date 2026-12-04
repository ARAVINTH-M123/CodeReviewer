package com.codeinspector.dto;

public record ResolvedUnresolvedDto(
		long open,
		long markedFixed,
		long resolved,
		long dismissed,
		long total
) {
}

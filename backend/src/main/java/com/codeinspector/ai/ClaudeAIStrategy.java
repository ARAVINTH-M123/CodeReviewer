package com.codeinspector.ai;

import org.springframework.stereotype.Component;

@Component
public class ClaudeAIStrategy extends AbstractDummyAIStrategy {
	@Override
	public AIProvider provider() {
		return AIProvider.CLAUDE;
	}
}
package com.codeinspector.ai;

import org.springframework.stereotype.Component;

@Component
public class GeminiAIStrategy extends AbstractDummyAIStrategy {
	@Override
	public AIProvider provider() {
		return AIProvider.GEMINI;
	}
}
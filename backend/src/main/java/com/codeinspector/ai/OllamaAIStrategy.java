package com.codeinspector.ai;

import org.springframework.stereotype.Component;

@Component
public class OllamaAIStrategy extends AbstractDummyAIStrategy {
	@Override
	public AIProvider provider() {
		return AIProvider.OLLAMA;
	}
}
package com.codeinspector.ai;

import org.springframework.stereotype.Component;

@Component
public class OpenAIAIStrategy extends AbstractDummyAIStrategy {
	@Override
	public AIProvider provider() {
		return AIProvider.OPENAI;
	}
}
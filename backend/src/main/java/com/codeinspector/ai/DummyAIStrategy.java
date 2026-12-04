package com.codeinspector.ai;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Component
@Primary
public class DummyAIStrategy extends AbstractDummyAIStrategy {
	@Override
	public AIProvider provider() {
		return AIProvider.DUMMY;
	}
}
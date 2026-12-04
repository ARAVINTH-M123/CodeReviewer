package com.codeinspector.ai;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.codeinspector.dto.AIIssue;
import com.codeinspector.dto.ReviewRequest;
import com.codeinspector.dto.SourceFile;

@Service
public class StrategyBasedAIService implements AIService {
	private final AIServiceProperties properties;
	private final Map<AIProvider, AIStrategy> strategies;

	public StrategyBasedAIService(AIServiceProperties properties, List<AIStrategy> strategies) {
		this.properties = properties;
		this.strategies = new EnumMap<>(AIProvider.class);
		for (AIStrategy strategy : strategies) {
			this.strategies.put(strategy.provider(), strategy);
		}
	}

	@Override
	public List<AIIssue> analyze(ReviewRequest reviewRequest, List<SourceFile> sourceFiles) {
		AIProvider selectedProvider = properties.provider() == null ? AIProvider.DUMMY : properties.provider();
		AIStrategy strategy = strategies.getOrDefault(selectedProvider, strategies.get(AIProvider.DUMMY));
		if (strategy == null) {
			throw new IllegalStateException("No AI strategy is available");
		}
		return strategy.analyze(reviewRequest, sourceFiles);
	}
}
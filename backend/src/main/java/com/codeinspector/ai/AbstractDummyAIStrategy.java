package com.codeinspector.ai;

import java.util.ArrayList;
import java.util.List;

import com.codeinspector.dto.AIIssue;
import com.codeinspector.dto.ReviewRequest;
import com.codeinspector.dto.SourceFile;

abstract class AbstractDummyAIStrategy implements AIStrategy {

	@Override
	public List<AIIssue> analyze(ReviewRequest reviewRequest, List<SourceFile> sourceFiles) {
		List<AIIssue> issues = new ArrayList<>();
		if (sourceFiles.isEmpty()) {
			issues.add(new AIIssue(
					provider().name(),
					null,
					"N/A",
					1,
					"LOW",
					"Dummy AI response",
					"AI provider not implemented yet for " + provider().name().toLowerCase(),
					"Replace dummy AI with a real provider integration later"
			));
			return issues;
		}

		for (SourceFile sourceFile : sourceFiles) {
			issues.add(new AIIssue(
					provider().name(),
					sourceFile.relativePath(),
					sourceFile.fileName(),
					1,
					"LOW",
					"Dummy AI response",
					"AI provider not implemented yet for " + provider().name().toLowerCase() + " on commit " + reviewRequest.commitSha(),
					"Replace dummy AI with a real provider integration later"
			));
		}
		return issues;
	}
}
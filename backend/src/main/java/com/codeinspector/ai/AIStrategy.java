package com.codeinspector.ai;

import java.util.List;

import com.codeinspector.dto.AIIssue;
import com.codeinspector.dto.ReviewRequest;
import com.codeinspector.dto.SourceFile;

public interface AIStrategy {

	AIProvider provider();

	List<AIIssue> analyze(ReviewRequest reviewRequest, List<SourceFile> sourceFiles);
}
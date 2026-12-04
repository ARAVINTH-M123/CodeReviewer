package com.codeinspector.analysis;

import java.util.List;

import com.codeinspector.dto.SourceFile;

/**
 * Strategy contract implemented by every static analyzer. Analyzers receive
 * the full batch of changed files, select the files they support, and return
 * normalized findings. New languages can be added by implementing this
 * interface and registering the bean.
 */
public interface SourceAnalyzer {

	/** Stable analyzer identifier, e.g. "pmd", "checkstyle", "eslint-tsc". */
	String analyzerName();

	/**
	 * Whether this analyzer can analyze the given file (language selection).
	 */
	boolean supports(SourceFile file);

	/**
	 * Analyzes the supported files of the batch. Implementations must be
	 * deterministic: the same files and configuration always produce the
	 * same findings.
	 */
	List<NormalizedFinding> analyze(List<SourceFile> files);
}

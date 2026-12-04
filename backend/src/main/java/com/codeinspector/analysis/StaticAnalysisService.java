package com.codeinspector.analysis;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.codeinspector.dto.SourceFile;
import com.codeinspector.entity.AnalyzerExecStatus;

/**
 * Runs every enabled analyzer over the changed files of a commit, records
 * per-analyzer status, removes duplicate findings and attaches code
 * snippets. This is the single entry point of the analysis engine.
 */
@Service
public class StaticAnalysisService {

	private static final Logger logger = LoggerFactory.getLogger(StaticAnalysisService.class);

	private final List<SourceAnalyzer> analyzers;
	private final AnalysisProperties properties;

	public StaticAnalysisService(List<SourceAnalyzer> analyzers, AnalysisProperties properties) {
		this.analyzers = analyzers;
		this.properties = properties;
	}

	public record AnalyzerStatus(String analyzer, AnalyzerExecStatus status, Long durationMs, String message) {
	}

	public record AnalysisOutput(List<NormalizedFinding> findings, List<AnalyzerStatus> analyzerStatuses) {
	}

	public AnalysisOutput analyze(List<SourceFile> sourceFiles) {
		Map<String, SourceFile> filesByPath = new LinkedHashMap<>();
		for (SourceFile file : sourceFiles) {
			filesByPath.putIfAbsent(file.relativePath(), file);
		}
		List<SourceFile> files = filesByPath.values().stream()
				.filter(file -> file.content() != null
						&& file.content().length() <= properties.maxFileSizeBytes())
				.toList();

		List<NormalizedFinding> allFindings = new ArrayList<>();
		List<AnalyzerStatus> statuses = new ArrayList<>();

		for (SourceAnalyzer analyzer : analyzers) {
			if (!properties.analyzerEnabled(analyzer.analyzerName())) {
				statuses.add(new AnalyzerStatus(analyzer.analyzerName(), AnalyzerExecStatus.SKIPPED_DISABLED, 0L,
						"Disabled by configuration"));
				continue;
			}
			List<SourceFile> supportedFiles = files.stream().filter(analyzer::supports).toList();
			if (supportedFiles.isEmpty()) {
				statuses.add(new AnalyzerStatus(analyzer.analyzerName(), AnalyzerExecStatus.SKIPPED_NO_FILES, 0L,
						"No supported files in this change"));
				continue;
			}
			long start = System.currentTimeMillis();
			try {
				List<NormalizedFinding> findings = analyzer.analyze(supportedFiles);
				statuses.add(new AnalyzerStatus(analyzer.analyzerName(), AnalyzerExecStatus.COMPLETED,
						System.currentTimeMillis() - start, null));
				allFindings.addAll(findings);
			} catch (AnalyzerUnavailableException exception) {
				statuses.add(new AnalyzerStatus(analyzer.analyzerName(), AnalyzerExecStatus.SKIPPED_UNAVAILABLE,
						System.currentTimeMillis() - start, exception.getMessage()));
				logger.warn("Analyzer {} unavailable: {}", analyzer.analyzerName(), exception.getMessage());
			} catch (Exception exception) {
				logger.error("Analyzer {} failed", analyzer.analyzerName(), exception);
				statuses.add(new AnalyzerStatus(analyzer.analyzerName(), AnalyzerExecStatus.FAILED,
						System.currentTimeMillis() - start,
						exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage()));
			}
		}

		List<NormalizedFinding> deduplicated = deduplicate(allFindings);
		List<NormalizedFinding> withSnippets = attachSnippets(deduplicated, files);
		return new AnalysisOutput(withSnippets, statuses);
	}

	/**
	 * Removes duplicates: identical analyzer/rule/file/line tuples and, across
	 * analyzers, findings that point at the same file, line and title.
	 */
	private List<NormalizedFinding> deduplicate(List<NormalizedFinding> findings) {
		Map<String, NormalizedFinding> byKey = new LinkedHashMap<>();
		Map<String, NormalizedFinding> byCrossKey = new LinkedHashMap<>();
		for (NormalizedFinding finding : findings) {
			byKey.putIfAbsent(finding.dedupeKey(), finding);
		}
		for (NormalizedFinding finding : byKey.values()) {
			byCrossKey.putIfAbsent(finding.crossAnalyzerKey(), finding);
		}
		return new ArrayList<>(byCrossKey.values());
	}

	private List<NormalizedFinding> attachSnippets(List<NormalizedFinding> findings, List<SourceFile> files) {
		Map<String, SourceFile> byPath = new LinkedHashMap<>();
		for (SourceFile file : files) {
			byPath.putIfAbsent(file.relativePath(), file);
		}
		List<NormalizedFinding> result = new ArrayList<>(findings.size());
		for (NormalizedFinding finding : findings) {
			SourceFile file = byPath.get(finding.filePath());
			if (file == null) {
				result.add(finding);
				continue;
			}
			String snippet = extractSnippet(file.content(), finding.startLine(), finding.endLine());
			result.add(new NormalizedFinding(
					finding.analyzer(), finding.ruleId(), finding.severity(), finding.category(),
					finding.confidence(), finding.remediationMinutes(), finding.filePath(), finding.fileName(),
					finding.startLine(), finding.endLine(), finding.title(), finding.description(),
					finding.recommendation(), snippet));
		}
		return result;
	}

	private String extractSnippet(String content, Integer startLine, Integer endLine) {
		if (content == null || startLine == null || startLine < 1) {
			return null;
		}
		String[] lines = content.split("\n", -1);
		int from = Math.max(0, startLine - 2);
		int to = Math.min(lines.length - 1, Math.max(endLine == null ? startLine : endLine, startLine) + 1);
		StringBuilder snippet = new StringBuilder();
		for (int i = from; i <= to; i++) {
			snippet.append(String.format("%4d | %s", i + 1, lines[i].trim()));
			if (i < to) {
				snippet.append('\n');
			}
		}
		return snippet.toString();
	}
}

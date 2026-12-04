package com.codeinspector.analysis;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.codeinspector.dto.SourceFile;
import com.codeinspector.entity.IssueCategory;
import com.codeinspector.entity.IssueSeverity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * JavaScript and TypeScript analyzer. Runs ESLint (recommended rules plus
 * typescript-eslint) and the TypeScript compiler in an isolated container
 * from the platform's own analyzer image. The container has no network
 * access, restricted CPU/memory and a hard timeout.
 *
 * Severity mapping: eslint error -> MEDIUM, warning -> LOW, tsc compile
 * errors -> HIGH. Security-relevant rules are raised through the rule
 * catalog.
 */
@Service
public class DockerJsTsAnalyzer implements SourceAnalyzer {

	private static final Logger logger = LoggerFactory.getLogger(DockerJsTsAnalyzer.class);

	/**
	 * ESLint rules that indicate security problems. Raised to HIGH/SECURITY
	 * through the rule catalog defaults.
	 */
	private static final Set<String> SECURITY_RULES = Set.of(
			"no-eval",
			"no-implied-eval",
			"no-new-func",
			"no-script-url",
			"no-prototype-builtins");

	private final DockerExecutor dockerExecutor;
	private final AnalysisProperties properties;
	private final RuleCatalog ruleCatalog;
	private final ObjectMapper objectMapper = new tools.jackson.databind.json.JsonMapper();

	public DockerJsTsAnalyzer(DockerExecutor dockerExecutor, AnalysisProperties properties, RuleCatalog ruleCatalog) {
		this.dockerExecutor = dockerExecutor;
		this.properties = properties;
		this.ruleCatalog = ruleCatalog;
	}

	@Override
	public String analyzerName() {
		return "eslint-tsc";
	}

	@Override
	public boolean supports(SourceFile file) {
		if (file.relativePath() == null) {
			return false;
		}
		String lower = file.relativePath().toLowerCase(Locale.ROOT);
		return lower.endsWith(".js") || lower.endsWith(".mjs") || lower.endsWith(".cjs")
				|| lower.endsWith(".jsx") || lower.endsWith(".ts") || lower.endsWith(".tsx");
	}

	@Override
	public List<NormalizedFinding> analyze(List<SourceFile> files) {
		if (!dockerExecutor.isDockerAvailable()) {
			throw new AnalyzerUnavailableException(
					"Docker is not available; the JavaScript/TypeScript analyzers (ESLint, tsc) cannot run");
		}

		List<SourceFile> supported = files.stream().filter(this::supports).filter(f -> f.content() != null).toList();
		if (supported.isEmpty()) {
			return List.of();
		}

		Path workDir = null;
		try {
			workDir = dockerExecutor.createWorkDir();
			List<String> relativePaths = new ArrayList<>();
			for (SourceFile file : supported) {
				Path target = workDir.resolve(sanitize(file.relativePath()));
				Files.createDirectories(target.getParent());
				Files.write(target, file.content().getBytes(StandardCharsets.UTF_8));
				relativePaths.add(sanitize(file.relativePath()));
			}

			DockerExecutor.DockerResult result = dockerExecutor.run(
					properties.docker().nodeImage(),
					buildCommand(relativePaths),
					workDir,
					false,
					properties.docker().timeoutSeconds());

			if (result.timedOut()) {
				throw new IllegalStateException("The ESLint/tsc analyzer container timed out");
			}
			if (!result.success()) {
				logger.warn("ESLint/tsc analyzer exited with {}: {}", result.exitCode(),
						result.stderr().lines().limit(20).reduce("", (a, b) -> a + "\n" + b));
				throw new IllegalStateException("The ESLint/tsc analyzer failed (exit code " + result.exitCode()
						+ "): " + result.stderr().lines().limit(5).toList());
			}
			return parseResult(result.stdout(), supported);
		} catch (IOException exception) {
			throw new IllegalStateException("The ESLint/tsc analyzer failed", exception);
		} finally {
			dockerExecutor.cleanup(workDir);
		}
	}

	List<NormalizedFinding> parseResult(String stdout, List<SourceFile> files) throws IOException {
		// tsc may print diagnostics to stdout before the JSON envelope; keep
		// only everything from the first line starting with '{'.
		String json = extractJson(stdout);
		JsonNode envelope = objectMapper.readTree(json);
		List<NormalizedFinding> findings = new ArrayList<>();

		JsonNode eslintResults = envelope.get("eslint");
		if (eslintResults != null && eslintResults.isArray()) {
			for (JsonNode fileResult : eslintResults) {
				String reportedPath = fileResult.path("filePath").asText("");
				String relativePath = reportedPath.startsWith("/work/")
						? reportedPath.substring("/work/".length())
						: reportedPath;
				for (JsonNode message : fileResult.path("messages")) {
					String ruleId = message.path("ruleId").asText(null);
					if (ruleId == null) {
						ruleId = "eslint-parse";
					}
					int eslintSeverity = message.path("severity").asInt(1);
					IssueSeverity defaultSeverity = eslintSeverity == 2 ? IssueSeverity.MEDIUM : IssueSeverity.LOW;
					if (SECURITY_RULES.contains(ruleId)) {
						defaultSeverity = IssueSeverity.HIGH;
					}
					IssueSeverity severity = ruleCatalog.resolveSeverity(analyzerName(), ruleId, defaultSeverity);
					IssueCategory defaultCategory = SECURITY_RULES.contains(ruleId)
							? IssueCategory.SECURITY
							: isBugRule(ruleId) ? IssueCategory.BUG
							: ruleId.startsWith("no-unused") || ruleId.startsWith("import/")
									? IssueCategory.CODE_SMELL
									: IssueCategory.STYLE;
					IssueCategory category = ruleCatalog.resolveCategory(analyzerName(), ruleId, defaultCategory);
					int line = Math.max(1, message.path("line").asInt(1));
					int endLine = Math.max(line, message.path("endLine").asInt(line));
					String description = message.path("message").asText("ESLint reported an issue");
					findings.add(NormalizedFinding.of(
							analyzerName(),
							ruleId,
							severity,
							category,
							ruleCatalog.resolveConfidence(analyzerName(), ruleId, "PATTERN_BASED"),
							ruleCatalog.resolveRemediationMinutes(analyzerName(), ruleId, severity),
							relativePath,
							line,
							endLine,
							ruleId,
							description,
							description));
				}
			}
		}

		JsonNode tscRaw = envelope.get("tsc");
		if (tscRaw != null && !tscRaw.isNull() && !tscRaw.asText("").isBlank()) {
			for (String line : tscRaw.asText("").split("\n")) {
				parseTscLine(line, findings);
			}
		}
		return findings;
	}

	private void parseTscLine(String line, List<NormalizedFinding> findings) {
		// format: path(line,col): error TS1234: message
		int paren = line.indexOf('(');
		int closeParen = line.indexOf(')');
		if (paren <= 0 || closeParen <= paren) {
			return;
		}
		String path = line.substring(0, paren).trim();
		String code = null;
		int errorIdx = line.indexOf("): error ");
		if (errorIdx >= 0) {
			int colonIdx = line.indexOf(": ", errorIdx + 9);
			code = line.substring(errorIdx + 9, colonIdx > 0 ? colonIdx : line.length()).trim();
		}
		int colon = line.indexOf(':', closeParen);
		String message = colon >= 0 ? line.substring(colon + 1).trim() : line.trim();
		if (code == null || code.isBlank()) {
			return;
		}
		String relativePath = path.startsWith("/work/") ? path.substring("/work/".length()) : path;
		int lineNo = 1;
		String[] position = line.substring(paren + 1, closeParen).split(",");
		try {
			lineNo = Math.max(1, Integer.parseInt(position[0].trim()));
		} catch (NumberFormatException ignored) {
			// default line 1
		}
		IssueSeverity severity = ruleCatalog.resolveSeverity("tsc", code, IssueSeverity.HIGH);
		findings.add(NormalizedFinding.of(
				analyzerName(),
				"tsc:" + code,
				severity,
				ruleCatalog.resolveCategory("tsc", code, IssueCategory.BUG),
				ruleCatalog.resolveConfidence("tsc", code, "PATTERN_BASED"),
				ruleCatalog.resolveRemediationMinutes("tsc", code, severity),
				relativePath,
				lineNo,
				lineNo,
				"TypeScript error " + code,
				message,
				message));
	}

	private List<String> buildCommand(List<String> paths) {
		List<String> command = new ArrayList<>();
		command.add("node");
		command.add("/analyzer/run.mjs");
		command.addAll(paths);
		return command;
	}

	private boolean isBugRule(String ruleId) {
		return ruleId.startsWith("no-") && !ruleId.startsWith("no-unused")
				|| ruleId.equals("eqeqeq")
				|| ruleId.equals("require-await")
				|| ruleId.equals("no-async-promise-executor")
				|| ruleId.equals("no-misleading-character-class")
				|| ruleId.equals("no-unsafe-negation")
				|| ruleId.equals("no-template-curly-in-string");
	}

	private String extractJson(String stdout) {
		int brace = stdout.indexOf('{');
		if (brace > 0) {
			return stdout.substring(brace);
		}
		return stdout;
	}

	private String sanitize(String relativePath) {
		return relativePath.replace("..", "_");
	}
}

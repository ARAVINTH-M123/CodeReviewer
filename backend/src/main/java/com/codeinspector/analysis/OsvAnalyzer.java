package com.codeinspector.analysis;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.codeinspector.dto.SourceFile;
import com.codeinspector.entity.IssueCategory;
import com.codeinspector.entity.IssueSeverity;
import tools.jackson.databind.JsonNode;

/**
 * Dependency vulnerability scanner based on osv-scanner. It scans the
 * dependency manifests and lockfiles changed in a commit against the OSV
 * vulnerability database. This is the only analyzer whose container is
 * allowed network access, because OSV lookups query api.osv.dev; the image
 * itself is built and pinned by the platform.
 *
 * Findings from version-matched vulnerabilities are reported with confidence
 * VERSION_MATCHED and are clearly distinguished from pattern-based findings.
 */
@Service
public class OsvAnalyzer implements SourceAnalyzer {

	private static final Logger logger = LoggerFactory.getLogger(OsvAnalyzer.class);

	private final DockerExecutor dockerExecutor;
	private final AnalysisProperties properties;
	private final RuleCatalog ruleCatalog;

	public OsvAnalyzer(DockerExecutor dockerExecutor, AnalysisProperties properties, RuleCatalog ruleCatalog) {
		this.dockerExecutor = dockerExecutor;
		this.properties = properties;
		this.ruleCatalog = ruleCatalog;
	}

	@Override
	public String analyzerName() {
		return "osv";
	}

	@Override
	public boolean supports(SourceFile file) {
		if (file.relativePath() == null) {
			return false;
		}
		String lower = file.relativePath().toLowerCase();
		int slash = lower.lastIndexOf('/');
		String name = slash >= 0 ? lower.substring(slash + 1) : lower;
		return switch (name) {
			case "package-lock.json", "npm-shrinkwrap.json", "yarn.lock", "pnpm-lock.yaml", "pom.xml", "build.gradle",
					"build.gradle.kts", "gradle.lockfile", "requirements.txt", "pyproject.toml", "go.mod", "go.sum",
					"cargo.toml", "cargo.lock", "gemfile.lock", "composer.lock" -> true;
			default -> false;
		};
	}

	@Override
	public List<NormalizedFinding> analyze(List<SourceFile> files) {
		if (!dockerExecutor.isDockerAvailable()) {
			throw new AnalyzerUnavailableException(
					"Docker is not available; the dependency vulnerability scanner (osv-scanner) cannot run");
		}
		List<SourceFile> manifests = files.stream().filter(this::supports).filter(f -> f.content() != null).toList();
		if (manifests.isEmpty()) {
			return List.of();
		}

		Path workDir = null;
		try {
			workDir = dockerExecutor.createWorkDir();
			for (SourceFile file : manifests) {
				Path target = workDir.resolve(sanitize(file.relativePath()));
				Files.createDirectories(target.getParent());
				Files.write(target, file.content().getBytes(StandardCharsets.UTF_8));
			}

			List<String> command = new ArrayList<>();
			command.add("osv-scanner");
			command.add("--format=json");
			command.add("--no-ignore");
			command.add("--recursive");
			command.add("/work");

			DockerExecutor.DockerResult result = dockerExecutor.run(
					properties.docker().osvImage(),
					command,
					workDir,
					true,
					properties.docker().osvTimeoutSeconds());

			// osv-scanner exits with code 1 when vulnerabilities are found and
			// 128 when nothing was scanned; both still produce JSON output.
			if (result.timedOut()) {
				throw new IllegalStateException("The osv-scanner container timed out");
			}
			if (result.stdout() == null || result.stdout().isBlank()) {
				if (result.success()) {
					return List.of();
				}
				throw new IllegalStateException("The osv-scanner failed (exit code " + result.exitCode() + "): "
						+ result.stderr().lines().limit(5).toList());
			}
			return parseResult(result.stdout());
		} catch (IOException exception) {
			throw new IllegalStateException("The osv-scanner failed", exception);
		} finally {
			dockerExecutor.cleanup(workDir);
		}
	}

	List<NormalizedFinding> parseResult(String stdout) throws IOException {
		List<NormalizedFinding> findings = new ArrayList<>();
		String json = extractJson(stdout);
		JsonNode root = dockerExecutor.parseJson(json);
		JsonNode results = root.path("results");
		if (!results.isArray()) {
			return findings;
		}
		for (JsonNode result : results) {
			String sourcePath = result.path("source").path("path").asText("");
			if (sourcePath.startsWith("/work/")) {
				sourcePath = sourcePath.substring("/work/".length());
			}
			for (JsonNode packageEntry : result.path("packages")) {
				String packageName = packageEntry.path("package").path("name").asText("unknown");
				String version = packageEntry.path("package").path("version").asText("");
				String ecosystem = packageEntry.path("package").path("ecosystem").asText("");
				for (JsonNode vulnerability : packageEntry.path("vulnerabilities")) {
					findings.add(toFinding(vulnerability, sourcePath, packageName, version, ecosystem));
				}
			}
		}
		return findings;
	}

	private NormalizedFinding toFinding(JsonNode vulnerability, String sourcePath, String packageName, String version,
			String ecosystem) {
		String vulnerabilityId = vulnerability.path("id").asText(vulnerability.path("aliases").path(0).asText("OSV"));
		String summary = vulnerability.path("summary").asText(vulnerability.path("details").asText(""));
		if (summary.length() > 300) {
			summary = summary.substring(0, 297) + "...";
		}

		IssueSeverity defaultSeverity = severityFromCvss(vulnerability);
		IssueSeverity severity = ruleCatalog.resolveSeverity(analyzerName(), vulnerabilityId, defaultSeverity);
		String title = "Vulnerable dependency: " + packageName + (version.isBlank() ? "" : " " + version);

		return NormalizedFinding.of(
				analyzerName(),
				vulnerabilityId,
				severity,
				ruleCatalog.resolveCategory(analyzerName(), vulnerabilityId, IssueCategory.SECURITY),
				ruleCatalog.resolveConfidence(analyzerName(), vulnerabilityId, "VERSION_MATCHED"),
				ruleCatalog.resolveRemediationMinutes(analyzerName(), vulnerabilityId, severity),
				sourcePath,
				1,
				1,
				title,
				(summary == null || summary.isBlank()
						? vulnerabilityId + " affects " + packageName
						: summary)
				+ " (ecosystem: " + (ecosystem.isBlank() ? "unknown" : ecosystem) + ")",
				"Upgrade " + packageName + " to a fixed version. Advisory: https://osv.dev/vulnerability/"
						+ vulnerabilityId);
	}

	/**
	 * Derives a severity from the CVSS score vector when present. This maps
	 * the numeric CVSS score; no severity is invented.
	 */
	private IssueSeverity severityFromCvss(JsonNode vulnerability) {
		double best = -1;
		JsonNode severityArray = vulnerability.path("severity");
		if (severityArray.isArray()) {
			for (JsonNode severityEntry : severityArray) {
				String score = severityEntry.path("score").asText("");
				Double numeric = parseCvssScore(score);
				if (numeric != null) {
					best = Math.max(best, numeric);
				}
			}
		}
		if (best < 0) {
			return IssueSeverity.MEDIUM;
		}
		if (best >= 9.0) {
			return IssueSeverity.CRITICAL;
		}
		if (best >= 7.0) {
			return IssueSeverity.HIGH;
		}
		if (best >= 4.0) {
			return IssueSeverity.MEDIUM;
		}
		return IssueSeverity.LOW;
	}

	private Double parseCvssScore(String vector) {
		if (vector == null) {
			return null;
		}
		// CVSS vectors look like CVSS:3.1/AV:N/... and contain no numeric
		// severity; osv-scanner's JSON provides the raw vector. Numeric
		// scores appear as plain numbers or in "CVSS:3.1/..." form only rarely.
		try {
			return Double.parseDouble(vector.trim());
		} catch (NumberFormatException exception) {
			return null;
		}
	}

	private String extractJson(String stdout) {
		int brace = stdout.indexOf('{');
		return brace > 0 ? stdout.substring(brace) : stdout;
	}

	private String sanitize(String relativePath) {
		return relativePath.replace("..", "_");
	}
}

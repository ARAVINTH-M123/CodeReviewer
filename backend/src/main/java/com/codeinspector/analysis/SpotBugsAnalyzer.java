package com.codeinspector.analysis;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.codeinspector.dto.SourceFile;
import com.codeinspector.entity.IssueCategory;
import com.codeinspector.entity.IssueSeverity;

/**
 * Optional Java bytecode analyzer based on SpotBugs. SpotBugs needs compiled
 * bytecode, so this analyzer compiles the changed Java files inside its
 * isolated container first (annotation processors and any code execution
 * happen inside the sandbox, never on the host) and then runs SpotBugs on
 * the classes that compiled. Files that do not compile standalone are
 * skipped; this analyzer is therefore disabled by default and can be
 * enabled through the configuration.
 */
@Service
public class SpotBugsAnalyzer implements SourceAnalyzer {

	private static final Logger logger = LoggerFactory.getLogger(SpotBugsAnalyzer.class);

	private final DockerExecutor dockerExecutor;
	private final AnalysisProperties properties;
	private final RuleCatalog ruleCatalog;

	public SpotBugsAnalyzer(DockerExecutor dockerExecutor, AnalysisProperties properties, RuleCatalog ruleCatalog) {
		this.dockerExecutor = dockerExecutor;
		this.properties = properties;
		this.ruleCatalog = ruleCatalog;
	}

	@Override
	public String analyzerName() {
		return "spotbugs";
	}

	@Override
	public boolean supports(SourceFile file) {
		return file.relativePath() != null && file.relativePath().toLowerCase().endsWith(".java");
	}

	@Override
	public List<NormalizedFinding> analyze(List<SourceFile> files) {
		if (!dockerExecutor.isDockerAvailable()) {
			throw new AnalyzerUnavailableException(
					"Docker is not available; the SpotBugs analyzer cannot run");
		}
		List<SourceFile> javaFiles = files.stream().filter(this::supports).filter(f -> f.content() != null).toList();
		if (javaFiles.isEmpty()) {
			return List.of();
		}

		Path workDir = null;
		try {
			workDir = dockerExecutor.createWorkDir();
			Map<String, String> fileNameToPath = new HashMap<>();
			for (SourceFile file : javaFiles) {
				Path target = workDir.resolve(sanitize(file.relativePath()));
				Files.createDirectories(target.getParent());
				Files.write(target, file.content().getBytes(StandardCharsets.UTF_8));
				fileNameToPath.putIfAbsent(extractFileName(file.relativePath()), file.relativePath());
			}

			DockerExecutor.DockerResult result = dockerExecutor.run(
					properties.docker().jdkImage(),
					List.of("bash", "/analyzer/run.sh"),
					workDir,
					false,
					properties.docker().timeoutSeconds());

			if (result.timedOut()) {
				throw new IllegalStateException("The SpotBugs analyzer container timed out");
			}
			if (result.stdout() == null || result.stdout().isBlank()) {
				logger.info("SpotBugs produced no output (exit {})", result.exitCode());
				return List.of();
			}
			return parseSpotBugsXml(result.stdout(), fileNameToPath);
		} catch (IOException exception) {
			throw new IllegalStateException("The SpotBugs analyzer failed", exception);
		} finally {
			dockerExecutor.cleanup(workDir);
		}
	}

	List<NormalizedFinding> parseSpotBugsXml(String xml, Map<String, String> fileNameToPath) throws IOException {
		List<NormalizedFinding> findings = new ArrayList<>();
		int start = xml.indexOf("<?xml");
		if (start < 0) {
			return findings;
		}
		String xmlPayload = xml.substring(start);
		try {
			Document document = javax.xml.parsers.DocumentBuilderFactory.newInstance()
					.newDocumentBuilder()
					.parse(new org.xml.sax.InputSource(new java.io.StringReader(xmlPayload)));
			NodeList bugInstances = document.getElementsByTagName("BugInstance");
			for (int i = 0; i < bugInstances.getLength(); i++) {
				Element bugInstance = (Element) bugInstances.item(i);
				String type = bugInstance.getAttribute("type");
				int rank = Integer.parseInt(bugInstance.getAttribute("rank"));
				String category = bugInstance.getAttribute("category");
				String shortMessage = textOf(bugInstance, "ShortMessage");
				String longMessage = textOf(bugInstance, "LongMessage");
				Element sourceLine = firstSourceLine(bugInstance);
				if (sourceLine == null) {
					continue;
				}
				String sourceFile = sourceLine.getAttribute("sourcefile");
				String filePath = fileNameToPath.get(sourceFile);
				if (filePath == null) {
					continue;
				}
				int startLine = parseIntOrDefault(sourceLine.getAttribute("start"), 1);
				int endLine = Math.max(startLine, parseIntOrDefault(sourceLine.getAttribute("end"), startLine));

				IssueSeverity defaultSeverity = mapRank(rank);
				IssueSeverity severity = ruleCatalog.resolveSeverity(analyzerName(), type, defaultSeverity);
				findings.add(NormalizedFinding.of(
						analyzerName(),
						type,
						severity,
						ruleCatalog.resolveCategory(analyzerName(), type, mapCategory(category)),
						ruleCatalog.resolveConfidence(analyzerName(), type, "PATTERN_BASED"),
						ruleCatalog.resolveRemediationMinutes(analyzerName(), type, severity),
						filePath,
						startLine,
						endLine,
						type,
						longMessage == null || longMessage.isBlank() ? shortMessage : longMessage,
						longMessage == null || longMessage.isBlank() ? shortMessage : longMessage));
			}
			return findings;
		} catch (Exception exception) {
			logger.warn("Could not parse SpotBugs XML output", exception);
			return findings;
		}
	}

	private IssueSeverity mapRank(int rank) {
		if (rank <= 4) {
			return IssueSeverity.CRITICAL;
		}
		if (rank <= 9) {
			return IssueSeverity.HIGH;
		}
		if (rank <= 14) {
			return IssueSeverity.MEDIUM;
		}
		return IssueSeverity.LOW;
	}

	private IssueCategory mapCategory(String spotbugsCategory) {
		return switch (spotbugsCategory) {
			case "SECURITY", "MALICIOUS_CODE" -> IssueCategory.SECURITY;
			case "CORRECTNESS", "I18N" -> IssueCategory.BUG;
			case "PERFORMANCE" -> IssueCategory.PERFORMANCE;
			case "STYLE", "NOISE" -> IssueCategory.STYLE;
			default -> IssueCategory.CODE_SMELL;
		};
	}

	private String textOf(Element parent, String tagName) {
		NodeList nodes = parent.getElementsByTagName(tagName);
		if (nodes.getLength() == 0) {
			return null;
		}
		return nodes.item(0).getTextContent();
	}

	private Element firstSourceLine(Element parent) {
		NodeList nodes = parent.getElementsByTagName("SourceLine");
		for (int i = 0; i < nodes.getLength(); i++) {
			Element element = (Element) nodes.item(i);
			if (!element.getAttribute("start").isBlank()) {
				return element;
			}
		}
		return null;
	}

	private int parseIntOrDefault(String value, int fallback) {
		try {
			return Integer.parseInt(value.trim());
		} catch (Exception exception) {
			return fallback;
		}
	}

	private String extractFileName(String path) {
		int slash = path.lastIndexOf('/');
		return slash >= 0 ? path.substring(slash + 1) : path;
	}

	private String sanitize(String relativePath) {
		return relativePath.replace("..", "_");
	}
}

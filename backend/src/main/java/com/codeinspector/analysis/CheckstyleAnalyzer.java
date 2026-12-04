package com.codeinspector.analysis;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.codeinspector.dto.SourceFile;
import com.codeinspector.entity.IssueCategory;
import com.codeinspector.entity.IssueSeverity;
import com.puppycrawl.tools.checkstyle.api.AuditEvent;
import com.puppycrawl.tools.checkstyle.api.AuditListener;
import com.puppycrawl.tools.checkstyle.api.Configuration;
import com.puppycrawl.tools.checkstyle.api.SeverityLevel;

/**
 * Java analyzer based on Checkstyle. Checkstyle parses source text only; it
 * never executes or compiles the analyzed code, so it can safely run
 * in-process.
 *
 * Severity mapping: error -> MEDIUM, warning -> LOW, info -> LOW.
 */
@Service
public class CheckstyleAnalyzer implements SourceAnalyzer {

        private static final Logger logger = LoggerFactory.getLogger(CheckstyleAnalyzer.class);
        private static final String CONFIG_RESOURCE = "analysis/checkstyle.xml";

        private final RuleCatalog ruleCatalog;
        private Configuration configuration;

        public CheckstyleAnalyzer(RuleCatalog ruleCatalog) {
                this.ruleCatalog = ruleCatalog;
                initialize();
        }

        private void initialize() {
                try {
                        try (var input = new ClassPathResource(CONFIG_RESOURCE).getInputStream()) {
                                configuration = com.puppycrawl.tools.checkstyle.ConfigurationLoader.loadConfiguration(
                                                new org.xml.sax.InputSource(input),
                                                new com.puppycrawl.tools.checkstyle.PropertiesExpander(System.getProperties()),
                                                com.puppycrawl.tools.checkstyle.ConfigurationLoader.IgnoredModulesOptions.OMIT);
                        }
                        logger.info("Checkstyle analyzer initialized");
                } catch (IOException | RuntimeException | com.puppycrawl.tools.checkstyle.api.CheckstyleException exception) {
                        logger.error("Failed to initialize the Checkstyle configuration; the analyzer will report an error",
                                        exception);
                }
        }

        @Override
        public String analyzerName() {
                return "checkstyle";
        }

        @Override
        public boolean supports(SourceFile file) {
                return file.relativePath() != null && file.relativePath().toLowerCase().endsWith(".java");
        }

        @Override
        public List<NormalizedFinding> analyze(List<SourceFile> files) {
                if (configuration == null) {
                        throw new IllegalStateException("Checkstyle configuration could not be initialized");
                }
                List<NormalizedFinding> findings = new ArrayList<>();
                Path tempDir = null;
                try {
                        tempDir = Files.createTempDirectory("ci-checkstyle-");
                        Map<File, SourceFile> fileMap = new HashMap<>();
                        for (SourceFile file : files) {
                                if (!supports(file) || file.content() == null) {
                                        continue;
                                }
                                Path target = tempDir.resolve(sanitizePath(file.relativePath()));
                                Files.createDirectories(target.getParent());
                                Files.write(target, file.content().getBytes(StandardCharsets.UTF_8));
                                fileMap.put(target.toFile(), file);
                        }
                        if (fileMap.isEmpty()) {
                                return findings;
                        }

                        com.puppycrawl.tools.checkstyle.Checker checker = new com.puppycrawl.tools.checkstyle.Checker();
                        checker.setModuleClassLoader(CheckstyleAnalyzer.class.getClassLoader());
                        checker.configure(configuration);
                        FindingCollector collector = new FindingCollector(fileMap, findings, ruleCatalog);
                        checker.addListener(collector);
                        checker.process(new ArrayList<>(fileMap.keySet()));
                        return findings;
                } catch (IOException | RuntimeException | com.puppycrawl.tools.checkstyle.api.CheckstyleException exception) {
                        throw new IllegalStateException("Checkstyle analysis failed", exception);
                } finally {
                        cleanup(tempDir);
                }
        }

        private void cleanup(Path tempDir) {
                if (tempDir == null) {
                        return;
                }
                try (var walk = Files.walk(tempDir)) {
                        walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
                } catch (IOException exception) {
                        logger.warn("Could not clean up Checkstyle temp directory {}", tempDir, exception);
                }
        }

        private static String sanitizePath(String relativePath) {
                return relativePath.replace("..", "_");
        }

        /**
         * Collects Checkstyle audit events and normalizes them into findings.
         */
        private static final class FindingCollector implements AuditListener {

                private final Map<File, SourceFile> fileMap;
                private final List<NormalizedFinding> findings;
                private final RuleCatalog ruleCatalog;

                private FindingCollector(Map<File, SourceFile> fileMap, List<NormalizedFinding> findings,
                                RuleCatalog ruleCatalog) {
                        this.fileMap = fileMap;
                        this.findings = findings;
                        this.ruleCatalog = ruleCatalog;
                }

                @Override
                public void auditStarted(AuditEvent event) {
                        // no-op
                }

                @Override
                public void auditFinished(AuditEvent event) {
                        // no-op
                }

                @Override
                public void fileStarted(AuditEvent event) {
                        // no-op
                }

                @Override
                public void fileFinished(AuditEvent event) {
                        // no-op
                }

                @Override
                public void addError(AuditEvent event) {
                        SourceFile sourceFile = fileMap.get(new File(event.getFileName()));
                        if (sourceFile == null) {
                                return;
                        }
                        String ruleId = extractRuleId(event);
                        IssueSeverity defaultSeverity = mapSeverity(event.getSeverityLevel());
                        IssueSeverity severity = ruleCatalog.resolveSeverity("checkstyle", ruleId, defaultSeverity);
                        IssueCategory defaultCategory = mapCategory(ruleId);
                        IssueCategory category = ruleCatalog.resolveCategory("checkstyle", ruleId, defaultCategory);
                        findings.add(NormalizedFinding.of(
                                        "checkstyle",
                                        ruleId,
                                        severity,
                                        category,
                                        ruleCatalog.resolveConfidence("checkstyle", ruleId, "PATTERN_BASED"),
                                        ruleCatalog.resolveRemediationMinutes("checkstyle", ruleId, severity),
                                        sourceFile.relativePath(),
                                        event.getLine(),
                                        event.getLine(),
                                        ruleId,
                                        event.getMessage(),
                                        event.getMessage()));
                }

                @Override
                public void addException(AuditEvent event, Throwable throwable) {
                        logger.warn("Checkstyle reported an exception for {}", event.getFileName(), throwable);
                }

                private String extractRuleId(AuditEvent event) {
                        String source = event.getSourceName();
                        if (source != null) {
                                int lastDot = source.lastIndexOf('.');
                                String simpleName = lastDot >= 0 ? source.substring(lastDot + 1) : source;
                                return simpleName.endsWith("Check") ? simpleName.substring(0, simpleName.length() - 5) : simpleName;
                        }
                        return "checkstyle";
                }

                private IssueSeverity mapSeverity(SeverityLevel severity) {
                        if (severity == SeverityLevel.ERROR) {
                                return IssueSeverity.MEDIUM;
                        }
                        return IssueSeverity.LOW;
                }

                private IssueCategory mapCategory(String ruleId) {
                        if (ruleId.contains("Name")) {
                                return IssueCategory.STYLE;
                        }
                        return switch (ruleId) {
                                case "MethodLength", "ParameterNumber", "CyclomaticComplexityRule", "NestedIfDepth", "NestedTryDepth",
                                                "FileLength", "LineLength" -> IssueCategory.MAINTAINABILITY;
                                case "UnusedImports", "RedundantImport" -> IssueCategory.CODE_SMELL;
                                case "EmptyCatchBlock", "EmptyStatement", "EqualsHashCode", "StringLiteralEquality",
                                                "MissingSwitchDefault", "DefaultComesLast", "SimplifyBooleanExpression",
                                                "SimplifyBooleanReturn", "MultipleVariableDeclarations", "EmptyBlock" -> IssueCategory.BUG;
                                default -> IssueCategory.STYLE;
                        };
                }
        }
}

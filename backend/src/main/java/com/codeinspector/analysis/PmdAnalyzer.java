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

import com.codeinspector.dto.SourceFile;
import com.codeinspector.entity.IssueCategory;
import com.codeinspector.entity.IssueSeverity;

import net.sourceforge.pmd.PMDConfiguration;
import net.sourceforge.pmd.PmdAnalysis;
import net.sourceforge.pmd.lang.rule.Rule;
import net.sourceforge.pmd.lang.rule.RuleSet;
import net.sourceforge.pmd.lang.rule.RuleSetLoader;
import net.sourceforge.pmd.reporting.Report;
import net.sourceforge.pmd.reporting.RuleViolation;

/**
 * Java analyzer based on PMD. PMD parses source text only; it never
 * executes or compiles the analyzed code, so it can safely run in-process.
 *
 * Severity mapping from PMD rule priorities:
 * priority 1 -> CRITICAL, 2 -> HIGH, 3 -> MEDIUM, 4/5 -> LOW.
 */
@Service
public class PmdAnalyzer implements SourceAnalyzer {

        private static final Logger logger = LoggerFactory.getLogger(PmdAnalyzer.class);
        private static final String RULESET_RESOURCE = "analysis/pmd-java.xml";

        /** Maps a PMD rule name to its PMD category (security, errorprone, ...). */
        private static final Map<String, String> CATEGORY_RULESETS = Map.of(
                        "security", "category/java/security.xml",
                        "errorprone", "category/java/errorprone.xml",
                        "bestpractices", "category/java/bestpractices.xml",
                        "design", "category/java/design.xml",
                        "codestyle", "category/java/codestyle.xml",
                        "performance", "category/java/performance.xml");

        private final RuleCatalog ruleCatalog;
        private RuleSet combinedRuleset;
        private Map<String, IssueCategory> ruleCategoryByName;

        public PmdAnalyzer(RuleCatalog ruleCatalog) {
                this.ruleCatalog = ruleCatalog;
                initialize();
        }

        private void initialize() {
                try {
                        RuleSetLoader loader = new RuleSetLoader();
                        combinedRuleset = loader.loadFromResource(RULESET_RESOURCE);

                        Map<String, IssueCategory> categories = new HashMap<>();
                        for (Map.Entry<String, String> entry : CATEGORY_RULESETS.entrySet()) {
                                try {
                                        RuleSet categoryRuleset = loader.loadFromResource(entry.getValue());
                                        for (Rule rule : categoryRuleset.getRules()) {
                                                categories.put(rule.getName(), mapCategory(entry.getKey()));
                                        }
                                } catch (RuntimeException exception) {
                                        logger.warn("Could not load PMD category {} for classification: {}", entry.getValue(),
                                                        exception.getMessage());
                                }
                        }
                        ruleCategoryByName = categories;
                        logger.info("PMD analyzer initialized with {} classified rules", combinedRuleset.getRules().size());
                } catch (RuntimeException exception) {
                        logger.error("Failed to initialize the PMD ruleset; the pmd analyzer will report an error", exception);
                }
        }

        private IssueCategory mapCategory(String pmdCategory) {
                return switch (pmdCategory) {
                        case "security" -> IssueCategory.SECURITY;
                        case "errorprone" -> IssueCategory.BUG;
                        case "bestpractices" -> IssueCategory.BUG;
                        case "design" -> IssueCategory.MAINTAINABILITY;
                        case "performance" -> IssueCategory.PERFORMANCE;
                        default -> IssueCategory.CODE_SMELL;
                };
        }

        @Override
        public String analyzerName() {
                return "pmd";
        }

        @Override
        public boolean supports(SourceFile file) {
                return file.relativePath() != null && file.relativePath().toLowerCase().endsWith(".java");
        }

        @Override
        public List<NormalizedFinding> analyze(List<SourceFile> files) {
                List<NormalizedFinding> findings = new ArrayList<>();
                if (combinedRuleset == null) {
                        throw new IllegalStateException("PMD ruleset could not be initialized");
                }
                Path tempDir = null;
                try {
                        tempDir = Files.createTempDirectory("ci-pmd-");
                        Map<Path, SourceFile> fileMap = new HashMap<>();
                        for (SourceFile file : files) {
                                if (!supports(file) || file.content() == null) {
                                        continue;
                                }
                                Path target = tempDir.resolve(sanitizePath(file.relativePath()));
                                Files.createDirectories(target.getParent());
                                Files.write(target, file.content().getBytes(StandardCharsets.UTF_8));
                                fileMap.put(target, file);
                        }
                        if (fileMap.isEmpty()) {
                                return findings;
                        }

                        PMDConfiguration configuration = new PMDConfiguration();
                        try (PmdAnalysis pmd = PmdAnalysis.create(configuration)) {
                                pmd.addRuleSet(combinedRuleset);
                                fileMap.keySet().forEach(path -> pmd.files().addFile(path));
                                Report report = pmd.performAnalysisAndCollectReport();
                                for (RuleViolation violation : report.getViolations()) {
                                        String originalPath = violation.getFileId() == null
                                                        ? violation.getLocation().getFileId().getOriginalPath()
                                                        : violation.getFileId().getOriginalPath();
                                        SourceFile sourceFile = fileMap.get(Path.of(originalPath));
                                        if (sourceFile == null) {
                                                continue;
                                        }
                                        findings.add(toFinding(violation, sourceFile));
                                }
                        }
                        return findings;
                } catch (IOException exception) {
                        throw new IllegalStateException("PMD analysis failed", exception);
                } finally {
                        cleanup(tempDir);
                }
        }

        private NormalizedFinding toFinding(RuleViolation violation, SourceFile file) {
                String ruleName = violation.getRule().getName();
                IssueSeverity defaultSeverity = mapPriority(violation.getRule().getPriority().getPriority());
                IssueSeverity severity = ruleCatalog.resolveSeverity(analyzerName(), ruleName, defaultSeverity);
                IssueCategory defaultCategory = ruleCategoryByName.getOrDefault(ruleName, IssueCategory.CODE_SMELL);
                IssueCategory category = ruleCatalog.resolveCategory(analyzerName(), ruleName, defaultCategory);
                return NormalizedFinding.of(
                                analyzerName(),
                                ruleName,
                                severity,
                                category,
                                ruleCatalog.resolveConfidence(analyzerName(), ruleName, "PATTERN_BASED"),
                                ruleCatalog.resolveRemediationMinutes(analyzerName(), ruleName, severity),
                                file.relativePath(),
                                violation.getBeginLine(),
                                violation.getEndLine(),
                                ruleName,
                                violation.getDescription(),
                                violation.getDescription());
        }

        private IssueSeverity mapPriority(int priority) {
                return switch (priority) {
                        case 1 -> IssueSeverity.CRITICAL;
                        case 2 -> IssueSeverity.HIGH;
                        case 3 -> IssueSeverity.MEDIUM;
                        default -> IssueSeverity.LOW;
                };
        }

        private String sanitizePath(String relativePath) {
                return relativePath.replace("..", "_");
        }

        private void cleanup(Path tempDir) {
                if (tempDir == null) {
                        return;
                }
                try (var walk = Files.walk(tempDir)) {
                        walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
                } catch (IOException exception) {
                        logger.warn("Could not clean up PMD temp directory {}", tempDir, exception);
                }
        }
}

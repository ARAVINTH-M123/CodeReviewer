package com.codeinspector.analysis;

import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import com.codeinspector.entity.IssueCategory;
import com.codeinspector.entity.IssueSeverity;

/**
 * Maps analyzer rules to severity, category, remediation effort and
 * confidence. Built-in defaults cover the security-relevant rules; every
 * mapping can be overridden through configuration:
 *
 * <pre>
 * app.analysis.rule-overrides."pmd:HardCodedCryptoKey".severity: CRITICAL
 * app.analysis.rule-overrides."eslint:no-eval".category: SECURITY
 * </pre>
 */
@Component
@ConfigurationProperties(prefix = "app.analysis")
public class RuleCatalog {

	private final ScoringProperties scoringProperties;
	private Map<String, RuleOverride> ruleOverrides = Map.of();

	public RuleCatalog(ScoringProperties scoringProperties) {
		this.scoringProperties = scoringProperties;
	}

	public record RuleOverride(
			String severity,
			String category,
			Integer remediationMinutes,
			String confidence
	) {
	}

	public void setRuleOverrides(Map<String, RuleOverride> ruleOverrides) {
		this.ruleOverrides = ruleOverrides == null ? Map.of() : ruleOverrides;
	}

	public RuleOverride lookup(String analyzer, String ruleId) {
		if (ruleId == null) {
			return null;
		}
		return ruleOverrides.get(analyzer.toLowerCase() + ":" + ruleId);
	}

	public IssueSeverity resolveSeverity(String analyzer, String ruleId, IssueSeverity defaultSeverity) {
		RuleOverride override = lookup(analyzer, ruleId);
		if (override == null || override.severity() == null) {
			return defaultSeverity;
		}
		try {
			return IssueSeverity.valueOf(override.severity().toUpperCase());
		} catch (IllegalArgumentException exception) {
			return defaultSeverity;
		}
	}

	public IssueCategory resolveCategory(String analyzer, String ruleId, IssueCategory defaultCategory) {
		RuleOverride override = lookup(analyzer, ruleId);
		if (override == null || override.category() == null) {
			return defaultCategory;
		}
		try {
			return IssueCategory.valueOf(override.category().toUpperCase());
		} catch (IllegalArgumentException exception) {
			return defaultCategory;
		}
	}

	public int resolveRemediationMinutes(String analyzer, String ruleId, IssueSeverity severity) {
		RuleOverride override = lookup(analyzer, ruleId);
		if (override != null && override.remediationMinutes() != null && override.remediationMinutes() > 0) {
			return override.remediationMinutes();
		}
		return scoringProperties.defaultRemediationMinutes(severity);
	}

	public String resolveConfidence(String analyzer, String ruleId, String defaultConfidence) {
		RuleOverride override = lookup(analyzer, ruleId);
		return override != null && override.confidence() != null ? override.confidence() : defaultConfidence;
	}
}

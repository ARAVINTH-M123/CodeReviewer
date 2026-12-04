# Static Analysis Module Design

This module uses the Strategy Pattern so each analyzer can be replaced independently.

## Structure

- `SourceAnalyzer` is the strategy contract.
- `CheckstyleAnalyzer`, `PmdAnalyzer`, and `SpotBugsAnalyzer` are placeholder strategies.
- `StaticAnalysisService` orchestrates all strategies and merges their findings.
- `SourceCodeFile` is the input model for source files.
- `AnalysisFinding` is the shared output model.

## Output fields

Each finding returns:

- File Name
- Line Number
- Severity
- Issue
- Description
- Suggestion

## Behavior

- The orchestration service accepts a list of source files.
- It runs every configured analyzer against every file.
- It merges all returned findings into a single list.
- The current analyzers are placeholders and return no findings yet.

## Replacement Strategy

- Each analyzer is isolated behind `SourceAnalyzer`.
- A future implementation can swap in a real Checkstyle, PMD, or SpotBugs adapter without changing the service contract.
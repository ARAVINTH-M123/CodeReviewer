package com.codeinspector.analysis;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Executes static analysis tools inside restricted, ephemeral Docker
 * containers. Untrusted repository code is never executed in the Spring Boot
 * process; every external tool runs with:
 *
 * <ul>
 *   <li>CPU and memory limits</li>
 *   <li>A hard execution timeout and forced container removal</li>
 *   <li>Network disabled (except the dependency scanner, which queries
 *       api.osv.dev from our own controlled image)</li>
 *   <li>Read-only mounts and all Linux capabilities dropped</li>
 *   <li>Automatic cleanup of containers and temporary directories</li>
 * </ul>
 */
@Service
public class DockerExecutor {

	private static final Logger logger = LoggerFactory.getLogger(DockerExecutor.class);

	private final AnalysisProperties properties;
	private final ObjectMapper objectMapper;
	private volatile Boolean dockerAvailable;
	private volatile Instant dockerCheckedAt;

	public DockerExecutor(AnalysisProperties properties, ObjectMapper objectMapper) {
		this.properties = properties;
		this.objectMapper = objectMapper;
	}

	public record DockerResult(int exitCode, String stdout, String stderr, boolean timedOut, long durationMs) {
		public boolean success() {
			return !timedOut && exitCode == 0;
		}
	}

	/**
	 * Whether a usable Docker daemon is reachable. The check is cached for
	 * one minute. When Docker is unavailable the container-based analyzers
	 * report themselves as unavailable instead of executing anything.
	 */
	public boolean isDockerAvailable() {
		Instant checked = dockerCheckedAt;
		Boolean available = dockerAvailable;
		if (available == null || checked == null || Duration.between(checked, Instant.now()).toMinutes() >= 1) {
			synchronized (this) {
				if (dockerAvailable == null || Duration.between(dockerCheckedAt, Instant.now()).toMinutes() >= 1) {
					dockerAvailable = probeDocker();
					dockerCheckedAt = Instant.now();
				}
				available = dockerAvailable;
			}
		}
		return Boolean.TRUE.equals(available);
	}

	private boolean probeDocker() {
		try {
			Process process = new ProcessBuilder("docker", "info", "--format", "{{.ServerVersion}}")
					.start();
			boolean finished = process.waitFor(20, TimeUnit.SECONDS);
			return finished && process.exitValue() == 0;
		} catch (Exception exception) {
			logger.debug("Docker probe failed", exception);
			return false;
		}
	}

	/**
	 * Runs a command inside a restricted container. The working directory is
	 * mounted read-only; the analyzer writes its result to stdout only.
	 */
	public DockerResult run(String image, List<String> command, Path mountDir, boolean allowNetwork) {
		return run(image, command, mountDir, allowNetwork, properties.docker().timeoutSeconds());
	}

	public DockerResult run(String image, List<String> command, Path mountDir, boolean allowNetwork, int timeoutSeconds) {
		String containerName = "ci-analyzer-" + UUID.randomUUID();
		List<String> dockerCommand = new ArrayList<>();
		dockerCommand.add("docker");
		dockerCommand.add("run");
		dockerCommand.add("--rm");
		dockerCommand.add("--name");
		dockerCommand.add(containerName);
		dockerCommand.add("--cpus");
		dockerCommand.add(properties.docker().cpuLimit());
		dockerCommand.add("--memory");
		dockerCommand.add(properties.docker().memoryLimit());
		dockerCommand.add("--cap-drop");
		dockerCommand.add("ALL");
		dockerCommand.add("--security-opt");
		dockerCommand.add("no-new-privileges");
		dockerCommand.add("--user");
		dockerCommand.add("10000:10000");
		dockerCommand.add("--network");
		dockerCommand.add(allowNetwork ? "default" : "none");
		if (mountDir != null) {
			dockerCommand.add("--volume");
			dockerCommand.add(mountDir.toAbsolutePath() + ":/work:ro");
			dockerCommand.add("--workdir");
			dockerCommand.add("/work");
		}
		dockerCommand.add(image);
		dockerCommand.addAll(command);

		long start = System.currentTimeMillis();
		Process process = null;
		boolean timedOut = false;
		try {
			process = new ProcessBuilder(dockerCommand).start();
			OutputCollector stdoutCollector = new OutputCollector(process.getInputStream());
			OutputCollector stderrCollector = new OutputCollector(process.getErrorStream());
			stdoutCollector.start();
			stderrCollector.start();
			if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
				timedOut = true;
				forceRemoveContainer(containerName);
				process.destroyForcibly();
				logger.warn("Analyzer container {} timed out after {}s and was removed", containerName, timeoutSeconds);
			}
			stdoutCollector.join(5000);
			stderrCollector.join(5000);
			return new DockerResult(
					process.exitValue(),
					stdoutCollector.text(),
					stderrCollector.text(),
					timedOut,
					System.currentTimeMillis() - start);
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			forceRemoveContainer(containerName);
			return new DockerResult(-1, "", "Interrupted", true, System.currentTimeMillis() - start);
		} catch (IOException exception) {
			logger.warn("Failed to start analyzer container {}", containerName, exception);
			return new DockerResult(-1, "", exception.getMessage(), false, System.currentTimeMillis() - start);
		}
	}

	private void forceRemoveContainer(String containerName) {
		try {
			Process remove = new ProcessBuilder("docker", "rm", "-f", containerName).start();
			remove.waitFor(30, TimeUnit.SECONDS);
		} catch (Exception exception) {
			logger.warn("Could not force-remove container {}", containerName, exception);
		}
	}

	/**
	 * Creates a working directory for one analysis execution.
	 */
	public Path createWorkDir() throws IOException {
		Path workDir = Files.createTempDirectory("ci-analysis-");
		if (!workDir.toFile().setReadable(true, false) || !workDir.toFile().setExecutable(true, false)) {
			logger.debug("Could not relax permissions on {}", workDir);
		}
		return workDir;
	}

	public void cleanup(Path workDir) {
		if (workDir == null) {
			return;
		}
		try {
			try (var walk = Files.walk(workDir)) {
				walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
			}
		} catch (IOException exception) {
			logger.warn("Could not fully clean up analysis directory {}", workDir, exception);
		}
	}

	public JsonNode parseJson(String text) throws IOException {
		return objectMapper.readTree(text);
	}

	private static class OutputCollector extends Thread {

		private final java.io.InputStream stream;
		private final StringBuilder text = new StringBuilder();

		OutputCollector(java.io.InputStream stream) {
			this.stream = stream;
			setDaemon(true);
		}

		@Override
		public void run() {
			try (var reader = new java.io.BufferedReader(
					new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8))) {
				String line;
				while ((line = reader.readLine()) != null) {
					if (text.length() < 1_000_000) {
						text.append(line).append('\n');
					}
				}
			} catch (IOException ignored) {
				Thread.currentThread().interrupt();
			}
		}

		String text() {
			return text.toString();
		}
	}
}

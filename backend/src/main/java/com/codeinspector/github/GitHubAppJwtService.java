package com.codeinspector.github;

import java.io.IOException;
import java.io.InputStream;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.io.ByteArrayOutputStream;

import org.springframework.stereotype.Service;
import org.springframework.core.io.Resource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.ResourceLoader;
import jakarta.annotation.PostConstruct;

import com.codeinspector.exception.GitHubConfigurationException;

import io.jsonwebtoken.Jwts;

/**
 * Creates the short-lived RS256 JSON Web Tokens used to authenticate as the
 * GitHub App itself (for listing installations and creating installation
 * access tokens). Application JWTs live at most 10 minutes.
 */
@Service
public class GitHubAppJwtService {

	private static final long TOKEN_LIFETIME_SECONDS = 600; // GitHub maximum is 10 minutes

	private final GitHubAppProperties properties;
	private final ResourceLoader resourceLoader;
	private PrivateKey privateKey;

	public GitHubAppJwtService(GitHubAppProperties properties, ResourceLoader resourceLoader) {
		this.properties = properties;
		this.resourceLoader = resourceLoader;
	}

	public boolean isConfigured() {
		return properties.isConfigured();
	}

	@PostConstruct
	public void validateConfiguredKey() {
		if (properties.isConfigured()) {
			getPrivateKey();
		}
	}

	public String createAppJwt() {
		if (!properties.isConfigured()) {
			throw new GitHubConfigurationException(
					"GitHub App is not configured. Set GITHUB_APP_ID and GITHUB_APP_PRIVATE_KEY.");
		}
		Instant now = Instant.now();
		return Jwts.builder()
				.issuer(String.valueOf(properties.appId()))
				.issuedAt(java.util.Date.from(now))
		.expiration(java.util.Date.from(now.plusSeconds(TOKEN_LIFETIME_SECONDS)))
				.signWith(getPrivateKey(), io.jsonwebtoken.SignatureAlgorithm.RS256)
				.compact();
	}

	private synchronized PrivateKey getPrivateKey() {
		if (privateKey != null) {
			return privateKey;
		}
		String pem = readPrivateKeyPem();
		try {
			boolean pkcs1 = pem.contains("-----BEGIN RSA PRIVATE KEY-----");
			String base64 = pem
					.replace("-----BEGIN PRIVATE KEY-----", "")
					.replace("-----END PRIVATE KEY-----", "")
					.replace("-----BEGIN RSA PRIVATE KEY-----", "")
					.replace("-----END RSA PRIVATE KEY-----", "")
					.replaceAll("\\s", "")
					.replace("\\n", "");
			byte[] decoded = Base64.getDecoder().decode(base64);
			privateKey = KeyFactory.getInstance("RSA")
					.generatePrivate(new PKCS8EncodedKeySpec(pkcs1 ? wrapPkcs1(decoded) : decoded));
			return privateKey;
		} catch (Exception exception) {
			throw new GitHubConfigurationException("The configured GitHub App private key could not be parsed",
					exception);
		}
	}

	private String readPrivateKeyPem() {
		if (properties.privateKey() != null) {
			return properties.privateKey();
		}
		String configuredLocation = properties.privateKeyFile();
		Resource resource = configuredLocation.startsWith("classpath:")
				? resourceLoader.getResource(configuredLocation)
				: configuredLocation.startsWith("file:")
						? resourceLoader.getResource(configuredLocation)
						: new FileSystemResource(java.nio.file.Path.of(configuredLocation).toAbsolutePath());
		try (InputStream input = resource.getInputStream()) {
			return new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
		} catch (IOException exception) {
			throw new GitHubConfigurationException("Could not read the GitHub App private key file", exception);
		}
	}

	private byte[] wrapPkcs1(byte[] pkcs1) throws IOException {
		byte[] algorithmIdentifier = {
				0x30, 0x0d, 0x06, 0x09, 0x2a, (byte) 0x86, 0x48, (byte) 0x86,
				(byte) 0xf7, 0x0d, 0x01, 0x01, 0x01, 0x05, 0x00
		};
		ByteArrayOutputStream octetString = new ByteArrayOutputStream();
		octetString.write(0x04);
		writeDerLength(octetString, pkcs1.length);
		octetString.write(pkcs1);

		ByteArrayOutputStream sequenceContent = new ByteArrayOutputStream();
		sequenceContent.write(new byte[] { 0x02, 0x01, 0x00 });
		sequenceContent.write(algorithmIdentifier);
		sequenceContent.write(octetString.toByteArray());

		ByteArrayOutputStream sequence = new ByteArrayOutputStream();
		sequence.write(0x30);
		writeDerLength(sequence, sequenceContent.size());
		sequence.write(sequenceContent.toByteArray());
		return sequence.toByteArray();
	}

	private void writeDerLength(ByteArrayOutputStream output, int length) {
		if (length < 128) {
			output.write(length);
			return;
		}
		int bytes = 0;
		for (int remaining = length; remaining > 0; remaining >>>= 8) {
			bytes++;
		}
		output.write(0x80 | bytes);
		for (int shift = (bytes - 1) * 8; shift >= 0; shift -= 8) {
			output.write(length >>> shift);
		}
	}
}

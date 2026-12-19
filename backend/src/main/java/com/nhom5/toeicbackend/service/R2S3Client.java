package com.nhom5.toeicbackend.service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Lightweight S3-compatible client using Java 21 HttpClient and AWS SigV4 for Cloudflare R2.
 * Keeps dependencies minimal for Render Free 512MB RAM and supports unit testing against an HTTP stub.
 */
public class R2S3Client {

    private static final DateTimeFormatter AMZ_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
    private static final DateTimeFormatter DATE_STAMP_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final HexFormat HEX = HexFormat.of();
    private static final String EMPTY_SHA256 = sha256Hex(new byte[0]);

    private final URI endpoint;
    private final String bucket;
    private final String accessKey;
    private final String secretKey;
    private final String region;
    private final HttpClient httpClient;
    private final Clock clock;

    public R2S3Client(String endpoint, String bucket, String accessKey, String secretKey, String region) {
        this(endpoint, bucket, accessKey, secretKey, region,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(),
                Clock.systemUTC());
    }

    R2S3Client(String endpoint, String bucket, String accessKey, String secretKey, String region,
               HttpClient httpClient, Clock clock) {
        this.endpoint = URI.create(endpoint.trim().replaceAll("/+$", ""));
        this.bucket = bucket.trim();
        this.accessKey = accessKey.trim();
        this.secretKey = secretKey.trim();
        this.region = (region == null || region.isBlank()) ? "auto" : region.trim();
        this.httpClient = httpClient;
        this.clock = clock;
    }

    public void putObject(String objectKey, byte[] content, String contentType) throws IOException {
        byte[] payload = content != null ? content : new byte[0];
        String resolvedType = (contentType == null || contentType.isBlank())
                ? "application/octet-stream"
                : contentType.trim();

        TreeMap<String, String> extraHeaders = new TreeMap<>();
        extraHeaders.put("content-type", resolvedType);

        HttpRequest request = buildSignedRequest("PUT", objectKey, payload, extraHeaders);
        HttpResponse<byte[]> response = send(request);
        int code = response.statusCode();
        if (code < 200 || code >= 300) {
            throw new IOException("R2 PutObject failed with HTTP status " + code);
        }
    }

    public Optional<byte[]> getObject(String objectKey) throws IOException {
        HttpRequest request = buildSignedRequest("GET", objectKey, new byte[0], new TreeMap<>());
        HttpResponse<byte[]> response = send(request);
        int code = response.statusCode();
        if (code == 404) {
            return Optional.empty();
        }
        if (code < 200 || code >= 300) {
            throw new IOException("R2 GetObject failed with HTTP status " + code);
        }
        return Optional.of(response.body() != null ? response.body() : new byte[0]);
    }

    public void deleteObject(String objectKey) throws IOException {
        HttpRequest request = buildSignedRequest("DELETE", objectKey, new byte[0], new TreeMap<>());
        HttpResponse<byte[]> response = send(request);
        int code = response.statusCode();
        if (code == 404) {
            return;
        }
        if (code < 200 || code >= 300) {
            throw new IOException("R2 DeleteObject failed with HTTP status " + code);
        }
    }

    private HttpResponse<byte[]> send(HttpRequest request) throws IOException {
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("R2 HTTP request interrupted", ex);
        }
    }

    HttpRequest buildSignedRequest(String method, String objectKey, byte[] payload, TreeMap<String, String> extraHeaders) {
        String encodedPath = buildCanonicalUri(objectKey);
        URI targetUri = URI.create(endpoint.toString() + encodedPath);
        String hostHeader = formatHostHeader(targetUri);

        ZonedDateTime now = ZonedDateTime.now(clock.withZone(ZoneOffset.UTC));
        String amzDate = AMZ_DATE_FMT.format(now);
        String dateStamp = DATE_STAMP_FMT.format(now);
        String payloadHash = payload.length == 0 ? EMPTY_SHA256 : sha256Hex(payload);

        TreeMap<String, String> signedMap = new TreeMap<>(extraHeaders);
        signedMap.put("host", hostHeader);
        signedMap.put("x-amz-content-sha256", payloadHash);
        signedMap.put("x-amz-date", amzDate);

        StringBuilder canonicalHeaders = new StringBuilder();
        StringBuilder signedHeadersBuilder = new StringBuilder();
        for (var entry : signedMap.entrySet()) {
            String k = entry.getKey().toLowerCase(Locale.ROOT).trim();
            String v = entry.getValue().trim().replaceAll("\\s+", " ");
            canonicalHeaders.append(k).append(':').append(v).append('\n');
            if (!signedHeadersBuilder.isEmpty()) {
                signedHeadersBuilder.append(';');
            }
            signedHeadersBuilder.append(k);
        }
        String signedHeaders = signedHeadersBuilder.toString();

        String canonicalRequest = method + "\n"
                + encodedPath + "\n"
                + "\n"
                + canonicalHeaders + "\n"
                + signedHeaders + "\n"
                + payloadHash;

        String scope = dateStamp + "/" + region + "/s3/aws4_request";
        String stringToSign = "AWS4-HMAC-SHA256\n"
                + amzDate + "\n"
                + scope + "\n"
                + sha256Hex(canonicalRequest.getBytes(StandardCharsets.UTF_8));

        byte[] signingKey = deriveSigningKey(secretKey, dateStamp, region, "s3");
        String signature = HEX.formatHex(hmacSha256(signingKey, stringToSign));
        String authHeader = "AWS4-HMAC-SHA256 Credential=" + accessKey + "/" + scope
                + ", SignedHeaders=" + signedHeaders
                + ", Signature=" + signature;

        HttpRequest.Builder builder = HttpRequest.newBuilder(targetUri)
                .timeout(Duration.ofSeconds(25))
                .header("x-amz-date", amzDate)
                .header("x-amz-content-sha256", payloadHash)
                .header("Authorization", authHeader);

        if (extraHeaders.containsKey("content-type")) {
            builder.header("Content-Type", extraHeaders.get("content-type"));
        }

        HttpRequest.BodyPublisher bodyPublisher = "PUT".equals(method)
                ? HttpRequest.BodyPublishers.ofByteArray(payload)
                : HttpRequest.BodyPublishers.noBody();

        return builder.method(method, bodyPublisher).build();
    }

    private String buildCanonicalUri(String objectKey) {
        String basePath = endpoint.getRawPath();
        String prefix = (basePath == null || basePath.isBlank() || "/".equals(basePath))
                ? ""
                : basePath.replaceAll("/+$", "");
        return prefix + "/" + uriEncodeSegment(bucket) + "/" + uriEncodePathPreserveSlash(objectKey);
    }

    private static String formatHostHeader(URI uri) {
        String host = uri.getHost();
        int port = uri.getPort();
        if (port <= 0) {
            return host;
        }
        boolean defaultPort = ("http".equalsIgnoreCase(uri.getScheme()) && port == 80)
                || ("https".equalsIgnoreCase(uri.getScheme()) && port == 443);
        return defaultPort ? host : (host + ":" + port);
    }

    private static byte[] deriveSigningKey(String secret, String dateStamp, String region, String service) {
        byte[] kSecret = ("AWS4" + secret).getBytes(StandardCharsets.UTF_8);
        byte[] kDate = hmacSha256(kSecret, dateStamp);
        byte[] kRegion = hmacSha256(kDate, region);
        byte[] kService = hmacSha256(kRegion, service);
        return hmacSha256(kService, "aws4_request");
    }

    private static byte[] hmacSha256(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to compute HMAC-SHA256", ex);
        }
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HEX.formatHex(md.digest(bytes));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to compute SHA-256", ex);
        }
    }

    private static String uriEncodePathPreserveSlash(String key) {
        String[] parts = key.split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append('/');
            sb.append(uriEncodeSegment(parts[i]));
        }
        return sb.toString();
    }

    private static String uriEncodeSegment(String input) {
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            int ch = b & 0xFF;
            if ((ch >= 'A' && ch <= 'Z') || (ch >= 'a' && ch <= 'z')
                    || (ch >= '0' && ch <= '9') || ch == '_' || ch == '-' || ch == '~' || ch == '.') {
                sb.append((char) ch);
            } else {
                sb.append('%');
                sb.append(Character.toUpperCase(Character.forDigit((ch >> 4) & 0xF, 16)));
                sb.append(Character.toUpperCase(Character.forDigit(ch & 0xF, 16)));
            }
        }
        return sb.toString();
    }
}

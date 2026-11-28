package com.example.chat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponseBuilder;
import org.eclipse.microprofile.health.Readiness;

/**
 * Verifica se o daemon local do Ollama esta respondendo.
 *
 * <p>Nao valida a autenticacao na nuvem nem se o modelo especifico esta
 * disponivel; apenas confirma que a API local responde em {@code /api/tags}.
 * A chamada real ao modelo continua sendo feita pelo LangChain4j.</p>
 */
@Readiness
@ApplicationScoped
public class OllamaHealthCheck implements HealthCheck {

    private static final Duration TIMEOUT = Duration.ofSeconds(2);

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .build();

    @ConfigProperty(name = "quarkus.langchain4j.ollama.base-url", defaultValue = "http://localhost:11434")
    String baseUrl;

    @Override
    public HealthCheckResponse call() {
        String normalizedBaseUrl = baseUrl.replaceAll("/+$", "");
        HealthCheckResponseBuilder builder = HealthCheckResponse.named("ollama")
                .withData("base-url", normalizedBaseUrl);

        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(normalizedBaseUrl + "/api/tags"))
                    .timeout(TIMEOUT)
                    .GET()
                    .build();

            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());

            if (response.statusCode() == 200) {
                return builder.up().build();
            }
            return builder.down()
                    .withData("http-status", response.statusCode())
                    .build();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return builder.down()
                    .withData("error", "interrupted")
                    .build();
        } catch (Exception e) {
            return builder.down()
                    .withData("error", e.getClass().getSimpleName())
                    .build();
        }
    }
}

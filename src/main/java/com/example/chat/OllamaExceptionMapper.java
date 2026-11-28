package com.example.chat;

import dev.langchain4j.exception.AuthenticationException;
import dev.langchain4j.exception.HttpException;
import dev.langchain4j.exception.InternalServerException;
import dev.langchain4j.exception.InvalidRequestException;
import dev.langchain4j.exception.ModelNotFoundException;
import dev.langchain4j.exception.RateLimitException;
import dev.langchain4j.exception.TimeoutException;
import dev.langchain4j.exception.UnresolvedModelServerException;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;
import java.nio.channels.UnresolvedAddressException;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

/**
 * Converte falhas do LangChain4j/Ollama em respostas HTTP claras.
 *
 * <p>Sem este mapeamento, qualquer falha do provedor viraria um 500 genérico,
 * dificultando diagnosticar se o problema é da aplicação ou do Ollama.</p>
 */
public class OllamaExceptionMapper {

    private static final Logger LOG = Logger.getLogger(OllamaExceptionMapper.class);

    @ConfigProperty(name = "quarkus.langchain4j.ollama.base-url", defaultValue = "http://localhost:11434")
    String baseUrl;

    @ConfigProperty(name = "quarkus.langchain4j.ollama.chat-model.model-id")
    String model;

    @ServerExceptionMapper
    public Response mapProcessingException(ProcessingException exception) {
        if (hasCause(exception, ConnectException.class)
                || hasCause(exception, HttpConnectTimeoutException.class)
                || hasCause(exception, SocketTimeoutException.class)
                || hasCause(exception, UnknownHostException.class)
                || hasCause(exception, UnresolvedAddressException.class)
                || hasCause(exception, java.util.concurrent.TimeoutException.class)) {
            LOG.warnf("Não foi possível conectar ao Ollama em %s: %s", baseUrl, exception.getMessage());
            return error(Response.Status.SERVICE_UNAVAILABLE, "ollama_unavailable",
                    "Não foi possível conectar ao Ollama em " + baseUrl
                            + ". Verifique o endereço (OLLAMA_BASE_URL) e se ele está instalado e em execução (ollama serve).");
        }

        LOG.warnf("Falha de comunicação com o Ollama: %s", exception.getMessage());
        return error(Response.Status.BAD_GATEWAY, "ollama_error",
                "Falha ao comunicar com o Ollama. Verifique os logs da aplicação e do daemon.");
    }

    @ServerExceptionMapper
    public Response mapUnresolvedModelServerException(UnresolvedModelServerException exception) {
        LOG.warnf("Não foi possível resolver o host do Ollama em %s: %s", baseUrl, exception.getMessage());
        return error(Response.Status.SERVICE_UNAVAILABLE, "ollama_unavailable",
                "Não foi possível resolver o host do Ollama em " + baseUrl + ". Verifique a variável OLLAMA_BASE_URL.");
    }

    @ServerExceptionMapper
    public Response mapAuthenticationException(AuthenticationException exception) {
        if (httpStatus(exception) == 403) {
            LOG.warnf("O Ollama recusou o acesso (HTTP 403): %s", exception.getMessage());
            return error(Response.Status.BAD_GATEWAY, "ollama_forbidden",
                    "O Ollama recusou o acesso (HTTP 403). Verifique se sua conta/plano tem acesso ao modelo '"
                            + model + "'.");
        }

        LOG.warnf("O Ollama recusou a autenticação: %s", exception.getMessage());
        return error(Response.Status.BAD_GATEWAY, "ollama_unauthorized",
                "O Ollama não está autenticado para usar modelos cloud. Execute 'ollama signin' e tente novamente.");
    }

    @ServerExceptionMapper
    public Response mapModelNotFoundException(ModelNotFoundException exception) {
        LOG.warnf("Modelo Ollama não encontrado: %s", exception.getMessage());
        return error(Response.Status.BAD_GATEWAY, "ollama_model_not_found",
                "O modelo '" + model + "' não foi encontrado no Ollama. Execute 'ollama pull " + model + "'.");
    }

    @ServerExceptionMapper
    public Response mapInvalidRequestException(InvalidRequestException exception) {
        LOG.warnf("O Ollama rejeitou a requisição: %s", exception.getMessage());
        return error(Response.Status.BAD_REQUEST, "ollama_invalid_request",
                "O Ollama rejeitou a requisição. Verifique o tamanho do prompt e as opções do modelo.");
    }

    @ServerExceptionMapper
    public Response mapRateLimitException(RateLimitException exception) {
        LOG.warnf("Limite de requisições do Ollama atingido: %s", exception.getMessage());
        return error(Response.Status.TOO_MANY_REQUESTS, "ollama_rate_limited",
                "O limite de requisições do Ollama Cloud foi atingido. Aguarde e tente novamente.");
    }

    @ServerExceptionMapper
    public Response mapTimeoutException(TimeoutException exception) {
        LOG.warnf("Tempo limite esgotado ao chamar o Ollama: %s", exception.getMessage());
        return error(Response.Status.GATEWAY_TIMEOUT, "ollama_timeout",
                "O Ollama não respondeu dentro do tempo limite. Aumente OLLAMA_TIMEOUT ou tente novamente.");
    }

    @ServerExceptionMapper
    public Response mapInternalServerException(InternalServerException exception) {
        LOG.warnf("O Ollama retornou um erro interno: %s", exception.getMessage());
        return error(Response.Status.BAD_GATEWAY, "ollama_error",
                "O Ollama Cloud retornou um erro interno. Tente novamente em alguns instantes.");
    }

    private static Response error(Response.Status status, String code, String message) {
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ApiError(code, message))
                .build();
    }

    private static int httpStatus(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof HttpException httpException) {
                return httpException.statusCode();
            }
            current = current.getCause();
        }
        return -1;
    }

    private static boolean hasCause(Throwable throwable, Class<? extends Throwable> type) {
        Throwable current = throwable;
        while (current != null) {
            if (type.isInstance(current)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}

package br.andrew.uzzipix.controllers

import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import tools.jackson.core.JacksonException
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.time.OffsetDateTime

@RestControllerAdvice
class ApiExceptionHandler(private val objectMapper: ObjectMapper) {
    private val logger = LoggerFactory.getLogger(ApiExceptionHandler::class.java)
    private val messageFields = setOf(
        "message", "mensagem", "reason", "motivo", "detail", "details", "description",
        "error_description", "error", "erro", "errors", "erros", "title",
    )

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleMethodArgumentNotValid(
        ex: MethodArgumentNotValidException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> {
        val firstMessage = ex.bindingResult.fieldErrors.firstOrNull()?.defaultMessage
            ?: ex.bindingResult.globalErrors.firstOrNull()?.defaultMessage
        return build(HttpStatus.BAD_REQUEST, firstMessage ?: "Requisicao invalida.", request.requestURI)
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun handleTypeMismatch(
        ex: MethodArgumentTypeMismatchException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> {
        val message = "Parametro '${ex.name}' invalido."
        return build(HttpStatus.BAD_REQUEST, message, request.requestURI)
    }

    @ExceptionHandler(IllegalArgumentException::class)
    fun handleIllegalArgument(
        ex: IllegalArgumentException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> {
        return build(HttpStatus.BAD_REQUEST, ex.message ?: "Argumento invalido.", request.requestURI)
    }

    /**
     * Repassa o status do banco em vez de mascarar tudo como 500.
     * Sem isso o consumidor nao consegue distinguir um 429 (excesso de consultas)
     * de uma falha interna, e o Retry-After se perde.
     */
    @ExceptionHandler(RestClientResponseException::class)
    fun handleUpstream(
        ex: RestClientResponseException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> {
        val upstream = HttpStatus.resolve(ex.statusCode.value())
        val status = when {
            upstream == null -> HttpStatus.BAD_GATEWAY
            upstream.is5xxServerError -> HttpStatus.BAD_GATEWAY
            else -> upstream
        }
        val headers = HttpHeaders()
        ex.responseHeaders?.getFirst(HttpHeaders.RETRY_AFTER)?.let {
            headers.set(HttpHeaders.RETRY_AFTER, it)
        }
        val message = upstreamMessage(ex)
        logger.error(
            "Erro da Uzzipay: method={}, path={}, upstreamStatus={}, responseStatus={}, message={}",
            request.method, request.requestURI, ex.statusCode.value(), status.value(), message, ex,
        )
        return build(
            status,
            message,
            request.requestURI,
            headers,
        )
    }

    @ExceptionHandler(RestClientException::class)
    fun handleCommunication(
        ex: RestClientException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> {
        val message = "Falha de comunicação com a Uzzipay: ${ex.message ?: "sem detalhes."}"
        logger.error("Erro de comunicação com a Uzzipay: method={}, path={}", request.method, request.requestURI, ex)
        return build(HttpStatus.BAD_GATEWAY, message, request.requestURI)
    }

    @ExceptionHandler(Exception::class)
    fun handleGeneric(
        ex: Exception,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> {
        logger.error("Erro interno: method={}, path={}", request.method, request.requestURI, ex)
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ex.message ?: "Erro interno.", request.requestURI)
    }

    private fun upstreamMessage(ex: RestClientResponseException): String {
        val body = ex.responseBodyAsString.trim()
        if (body.isNotBlank()) {
            // O banco pode enviar JSON, texto puro ou um formato de erro desconhecido.
            // Preserve o corpo quando nao houver campos de mensagem reconhecidos.
            val messages = try {
                extractMessages(objectMapper.readTree(body))
            } catch (_: JacksonException) {
                emptyList()
            }
            return messages.distinct().joinToString("; ").ifBlank { body }
        }
        return ex.statusText.takeIf { it.isNotBlank() }
            ?: "Falha na comunicacao com o banco (HTTP ${ex.statusCode.value()})."
    }

    private fun extractMessages(node: JsonNode): List<String> = when {
        node.isString -> listOfNotNull(node.asString().takeIf { it.isNotBlank() })
        node.isArray -> node.flatMap { extractMessages(it) }
        node.isObject -> node.properties().flatMap { (name, value) ->
            if (name in messageFields) {
                extractMessages(value).ifEmpty {
                    if (value.isContainer && !value.isEmpty) listOf(value.toString()) else emptyList()
                }
            } else if (value.isContainer) {
                extractMessages(value)
            } else {
                emptyList()
            }
        }
        else -> emptyList()
    }

    private fun build(
        status: HttpStatus,
        message: String,
        path: String,
        headers: HttpHeaders = HttpHeaders(),
    ): ResponseEntity<ApiErrorResponse> {
        return ResponseEntity.status(status).headers(headers).body(
            ApiErrorResponse(
                status = status.value(),
                error = status.reasonPhrase,
                message = message,
                path = path,
                timestamp = OffsetDateTime.now().toString(),
            ),
        )
    }
}

data class ApiErrorResponse(
    val status: Int,
    val error: String,
    val message: String,
    val path: String,
    val timestamp: String,
)

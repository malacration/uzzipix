package br.andrew.uzzipix.controllers

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import java.time.OffsetDateTime

@RestControllerAdvice
class ApiExceptionHandler {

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
        return build(
            status,
            ex.statusText.takeIf { it.isNotBlank() } ?: ex.message ?: "Falha na comunicacao com o banco.",
            request.requestURI,
            headers,
        )
    }

    @ExceptionHandler(Exception::class)
    fun handleGeneric(
        ex: Exception,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> {
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ex.message ?: "Erro interno.", request.requestURI)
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

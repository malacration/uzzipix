package br.andrew.uzzipix.controllers

import br.andrew.uzzipix.configurations.RestTemplateConfig
import br.andrew.uzzipix.configurations.UzziPayEnvrioment
import br.andrew.uzzipix.model.ContaUzziPayPix
import br.andrew.uzzipix.service.DynamicPixQrCodeService
import br.andrew.uzzipix.service.TransactionsPixService
import br.andrew.uzzipix.service.UzziPayAuthService
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withException
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import tools.jackson.databind.json.JsonMapper
import java.io.IOException
import kotlin.test.assertContains

@ExtendWith(OutputCaptureExtension::class)
class ApiExceptionHandlerTests {
    private lateinit var server: MockRestServiceServer
    private lateinit var mvc: MockMvc
    private val consultationPath = "/cnpj/12345678000100/transaction/reference-123"

    @BeforeEach
    fun setUp() {
        val restTemplate = RestTemplateConfig().restTemplate()
        server = MockRestServiceServer.bindTo(restTemplate).build()
        val environment = UzziPayEnvrioment().apply {
            host = "https://uzzipay.test"
            authGrantType = "client_credentials"
            contas = listOf(ContaUzziPayPix().apply {
                cnpj = "12345678000100"
                chavePix = "test-pix-key"
                clientId = "test-client"
                clientSecret = "test-secret"
            })
        }
        val authService = UzziPayAuthService(restTemplate, environment)
        val controller = PixController(
            TransactionsPixService(restTemplate, environment, authService),
            DynamicPixQrCodeService(restTemplate, environment, authService),
            environment,
        )
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(ApiExceptionHandler(JsonMapper.builder().findAndAddModules().build()))
            .build()
    }

    private fun expectToken() {
        server.expect(requestTo("https://uzzipay.test/auth/token"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess("""{"access_token":"test-token","expires_in":3600}""", MediaType.APPLICATION_JSON))
    }

    private fun expectConsultationError(code: HttpStatus, body: String, contentType: MediaType = MediaType.APPLICATION_JSON) {
        expectToken()
        server.expect(requestTo("https://uzzipay.test/gateway/v1/transactions?reference=reference-123"))
            .andRespond(withStatus(code).contentType(contentType).body(body))
    }

    @Test
    fun `consulta repassa mensagem e motivo e registra no stdout`(output: CapturedOutput) {
        expectConsultationError(HttpStatus.UNPROCESSABLE_ENTITY,
            """{"error":"Transacao recusada","message":"Nao foi possivel consultar","reason":"Referencia invalida"}""")

        mvc.perform(get(consultationPath))
            .andExpect(status().isUnprocessableEntity)
            .andExpect(jsonPath("$.message").value("Transacao recusada; Nao foi possivel consultar; Referencia invalida"))

        server.verify()
        assertContains(output.out, "Erro da Uzzipay")
        assertContains(output.out, "upstreamStatus=422")
        assertContains(output.out, "Referencia invalida")
    }

    @Test
    fun `geracao de QR code preserva status e motivo da Uzzipay`(output: CapturedOutput) {
        expectToken()
        server.expect(requestTo("https://uzzipay.test/gateway/v1/qr-codes/dynamic/immediate"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                .body("""{"message":"Cobranca rejeitada","errors":[{"field":"amount","message":"Valor invalido"}]}"""))

        mvc.perform(post("/cnpj/12345678000100").contentType(MediaType.APPLICATION_JSON).content(
            """{"cnpj":"12345678000100","externalIdentifier":"reference-123","amount":10,"expiration":60}"""))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value("Cobranca rejeitada; Valor invalido"))

        server.verify()
        assertContains(output.out, "Valor invalido")
    }

    @Test
    fun `erro de autenticacao repassa descricao OAuth`(output: CapturedOutput) {
        server.expect(requestTo("https://uzzipay.test/auth/token"))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON)
                .body("""{"error":"invalid_client","error_description":"Credenciais invalidas"}"""))

        mvc.perform(get(consultationPath))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.message").value("invalid_client; Credenciais invalidas"))

        server.verify()
        assertContains(output.out, "Credenciais invalidas")
    }

    @Test
    fun `limite de consultas preserva Retry-After e motivo`() {
        expectToken()
        server.expect(requestTo("https://uzzipay.test/gateway/v1/transactions?reference=reference-123"))
            .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).header(HttpHeaders.RETRY_AFTER, "30")
                .contentType(MediaType.APPLICATION_JSON).body("""{"message":"Limite de consultas excedido"}"""))

        mvc.perform(get(consultationPath))
            .andExpect(status().isTooManyRequests)
            .andExpect(header().string(HttpHeaders.RETRY_AFTER, "30"))
            .andExpect(jsonPath("$.message").value("Limite de consultas excedido"))
        server.verify()
    }

    @Test
    fun `falha 5xx repassa texto do banco como 502`() {
        expectConsultationError(HttpStatus.SERVICE_UNAVAILABLE, "Banco temporariamente indisponivel", MediaType.TEXT_PLAIN)

        mvc.perform(get(consultationPath))
            .andExpect(status().isBadGateway)
            .andExpect(jsonPath("$.message").value("Banco temporariamente indisponivel"))
        server.verify()
    }

    @Test
    fun `JSON desconhecido preserva corpo original`() {
        val body = """{"codigo":"E123","causa":"Conta bloqueada"}"""
        expectConsultationError(HttpStatus.BAD_REQUEST, body)

        mvc.perform(get(consultationPath))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value(body))
        server.verify()
    }

    @Test
    fun `erros por campo preservam motivos mesmo com mensagem geral`() {
        expectConsultationError(HttpStatus.BAD_REQUEST,
            """{"mensagem":"Requisicao rejeitada","erros":{"reference":"Referencia invalida"}}""")

        mvc.perform(get(consultationPath))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value("Requisicao rejeitada; {\"reference\":\"Referencia invalida\"}"))
        server.verify()
    }

    @Test
    fun `JSON invalido preserva corpo original`() {
        expectConsultationError(HttpStatus.BAD_REQUEST, "{resposta incompleta")

        mvc.perform(get(consultationPath))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value("{resposta incompleta"))
        server.verify()
    }

    @Test
    fun `erro sem corpo usa texto do status HTTP`() {
        expectConsultationError(HttpStatus.FORBIDDEN, "")

        mvc.perform(get(consultationPath))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.message").value("Forbidden"))
        server.verify()
    }

    @Test
    fun `falha de conexao repassa motivo e registra stack trace`(output: CapturedOutput) {
        server.expect(requestTo("https://uzzipay.test/auth/token"))
            .andRespond(withException(IOException("Conexao recusada")))

        mvc.perform(get(consultationPath))
            .andExpect(status().isBadGateway)
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Conexao recusada")))

        server.verify()
        assertContains(output.out, "Erro de comunicação com a Uzzipay")
        assertContains(output.out, "java.io.IOException: Conexao recusada")
    }

    @Test
    fun `falha interna registra excecao e devolve mensagem`(output: CapturedOutput) {
        mvc.perform(get("/cnpj/conta-inexistente/transaction/reference-123"))
            .andExpect(status().isInternalServerError)
            .andExpect(jsonPath("$.message").value("Conta da uzzipay não encontrada"))

        assertContains(output.out, "Erro interno")
        assertContains(output.out, "java.lang.Exception: Conta da uzzipay não encontrada")
    }
}

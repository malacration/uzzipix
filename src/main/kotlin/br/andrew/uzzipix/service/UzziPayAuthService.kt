package br.andrew.uzzipix.service

import br.andrew.uzzipix.configurations.UzziPayEnvrioment
import br.andrew.uzzipix.model.ContaUzziPayPix
import com.fasterxml.jackson.annotation.JsonProperty
import org.springframework.http.MediaType
import org.springframework.http.RequestEntity
import org.springframework.stereotype.Service
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestTemplate
import java.time.Instant
import java.util.Date

@Service
class UzziPayAuthService(
    private val restTemplate: RestTemplate,
    private val envrioment: UzziPayEnvrioment
) {
    private val tokensByCnpj = mutableMapOf<String, CachedToken>()

    @Synchronized
    fun getToken(conta: ContaUzziPayPix): String {
        val cachedToken = tokensByCnpj[conta.cnpj]
        if (cachedToken == null || isExpired(cachedToken)) {
            refreshToken(conta)
        }
        return tokensByCnpj[conta.cnpj]?.token
            ?: throw Exception("Nao foi possivel obter token da UzziPay para o CNPJ ${conta.cnpj}")
    }

    private fun isExpired(cachedToken: CachedToken): Boolean {
        val expiration = cachedToken.expiresAt ?: return false
        return Instant.now().isAfter(expiration.minusSeconds(30))
    }

    private fun refreshToken(conta: ContaUzziPayPix) {
        val form = LinkedMultiValueMap<String, String>()
        val grantType = envrioment.authGrantType?.takeIf { it.isNotBlank() }
            ?: throw Exception("uzzipay.authGrantType nao configurado")
        form.add("grant_type", grantType)

        form.add("client_id", conta.requireClientId())
        form.add("client_secret", conta.requireClientSecret())
        envrioment.authScope?.takeIf { it.isNotBlank() }?.let { form.add("scope", it) }

        val request = RequestEntity
            .post(envrioment.buildAuthUrl())
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)

        val response = restTemplate.exchange(request, UzziPayTokenResponse::class.java).body
            ?: throw Exception("Nao foi possivel obter token da UzziPay")
        tokensByCnpj[conta.cnpj] = CachedToken(
            token = response.tokenValue(),
            expiresAt = response.expiresIn?.let { Instant.ofEpochMilli(Date().time + (it * 1000)) }
        )
    }
}

data class CachedToken(
    val token: String,
    val expiresAt: Instant? = null
)

data class UzziPayTokenResponse(
    @JsonProperty("access_token") val accessToken: String? = null,
    @JsonProperty("token") val token: String? = null,
    @JsonProperty("jwt") val jwt: String? = null,
    @JsonProperty("expires_in") val expiresIn: Long? = null
) {
    fun tokenValue(): String {
        return accessToken ?: token ?: jwt ?: throw Exception("Resposta de token sem access_token/token/jwt")
    }
}

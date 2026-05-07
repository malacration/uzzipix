package br.andrew.uzzipix.configurations

import br.andrew.uzzipix.model.ContaUzziPayPix
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Configuration


@Configuration
@ConfigurationProperties(prefix = "uzzipay", ignoreInvalidFields = true, ignoreUnknownFields = true)
class UzziPayEnvrioment {

    fun getContaByCnpj(cnpj: String): ContaUzziPayPix {
        return contas.firstOrNull() { it.cnpj == cnpj } ?: throw Exception("Conta da uzzipay não encontrada")
    }

    lateinit var host : String
    lateinit var consultaHost : String
    var authUrl: String? = null
    var authHost: String? = null
    var authPath: String? = null
    var authGrantType: String? = null
    var authScope: String? = null
    var contas : List<ContaUzziPayPix> = listOf()

    fun buildAuthUrl(): String {
        authUrl?.takeIf { it.isNotBlank() }?.let { return it }
        val base = (authHost ?: host).trimEnd('/')
        val path = authPath?.takeIf { it.isNotBlank() } ?: "/auth/token"
        return "$base$path"
    }
}

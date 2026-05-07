package br.andrew.uzzipix.model

class ContaUzziPayPix {
    lateinit var cnpj : String
    lateinit var privateKey : String
    lateinit var chavePix : String
    lateinit var consulta : String
    var clientId: String? = null
    var clientSecret: String? = null

    fun requirePrivateKey(): String {
        return if (::privateKey.isInitialized && privateKey.isNotBlank()) {
            privateKey
        } else {
            throw Exception("privateKey nao configurada para o CNPJ $cnpj")
        }
    }

    fun requireConsulta(): String {
        return if (::consulta.isInitialized && consulta.isNotBlank()) {
            consulta
        } else {
            throw Exception("consulta nao configurada para o CNPJ $cnpj")
        }
    }

    fun requireClientId(): String {
        return clientId?.takeIf { it.isNotBlank() }
            ?: throw Exception("clientId nao configurado para o CNPJ $cnpj")
    }

    fun requireClientSecret(): String {
        return clientSecret?.takeIf { it.isNotBlank() }
            ?: throw Exception("clientSecret nao configurado para o CNPJ $cnpj")
    }
}

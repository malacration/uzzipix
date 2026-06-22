package br.andrew.uzzipix.service

import br.andrew.uzzipix.configurations.UzziPayEnvrioment
import br.andrew.uzzipix.model.ContaUzziPayPix
import br.andrew.uzzipix.model.Transaction
import org.springframework.http.MediaType
import org.springframework.http.RequestEntity
import org.springframework.stereotype.Service
import org.springframework.web.util.UriComponentsBuilder
import org.springframework.web.client.RestTemplate

@Service
class TransactionsPixService(val restTemplate: RestTemplate,
                             val envrioment: UzziPayEnvrioment,
                             val authService: UzziPayAuthService) {

    fun url() : String {
        return envrioment.host.trimEnd('/') + "/gateway" + path()
    }
    fun path(): String {
        return "/v1/transactions"
    }

    fun getBy(id : String, conta: ContaUzziPayPix): Transaction {
        val uri = UriComponentsBuilder
            .fromUriString(url())
            .queryParam("reference", id)
            .build()
            .toUri()
        val request = RequestEntity
            .get(uri)
            .header("Accept", MediaType.APPLICATION_JSON_VALUE)
            .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
            .header("Authorization", "Bearer ${authService.getToken(conta)}")
            .build()
        return restTemplate.exchange(request, Transaction::class.java).body ?:
            throw Exception("Nao foi possivel encontrar a transaction")
    }

    fun getBy(id : String, cnpj : String): Transaction {
        return getBy(id,envrioment.getContaByCnpj(cnpj))
    }
}

package br.andrew.uzzipix.service

import br.andrew.uzzipix.configurations.UzziPayEnvrioment
import br.andrew.uzzipix.model.ContaUzziPayPix
import br.andrew.uzzipix.model.Transaction
import org.springframework.http.RequestEntity
import org.springframework.stereotype.Service
import org.springframework.web.client.RestTemplate

@Service
class TransactionsPixService(val restTemplate: RestTemplate,
                             val envrioment: UzziPayEnvrioment) {

    fun url() : String {
        return envrioment.consultaHost+path()
    }
    fun path(): String {
        return "/api/transactions"
    }

    fun getBy(id : String, conta: ContaUzziPayPix): Transaction {
        val request = RequestEntity
            .get(url()+"?reference=$id")
            .header("X-API-Key",conta.requireConsulta())
            .build()
        return restTemplate.exchange(request, Transaction::class.java).body ?:
            throw Exception("Nao foi possivel encontrar a transaction")
    }

    fun getBy(id : String, cnpj : String): Transaction {
        return getBy(id,envrioment.getContaByCnpj(cnpj))
    }
}

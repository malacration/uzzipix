package br.andrew.uzzipix.controllers

import br.andrew.uzzipix.configurations.UzziPayEnvrioment
import br.andrew.uzzipix.model.ContaUzziPayPix
import br.andrew.uzzipix.model.DataRetonroPixQrCode
import br.andrew.uzzipix.model.RequestPix
import br.andrew.uzzipix.model.RequestPixDto
import br.andrew.uzzipix.model.Transaction
import br.andrew.uzzipix.service.DynamicPixQrCodeService
import br.andrew.uzzipix.service.TransactionsPixService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("")
class PixController(
    val transactionsPixService: TransactionsPixService,
    val pixService : DynamicPixQrCodeService,
    val uzziPayEnvrioment: UzziPayEnvrioment){

    @GetMapping()
    fun test() : Any?{
        return "ok"
    }

    @PostMapping("cnpj/{cnpj}")
    fun gerarPix(
        @RequestBody payload: RequestPixDto
    ): DataRetonroPixQrCode {
        val conta : ContaUzziPayPix = uzziPayEnvrioment.getContaByCnpj(payload.cnpj)
        val requestPix: RequestPix = payload.toRequestPix(conta)
        return pixService.genereateFor(requestPix)
    }

    @GetMapping("cnpj/{cnpj}/transaction/{id}")
    fun verifica(@PathVariable id : String, @PathVariable cnpj : String): Transaction {
        val conta : ContaUzziPayPix = uzziPayEnvrioment.getContaByCnpj(cnpj)
        return transactionsPixService.getBy(id,conta)
    }
}

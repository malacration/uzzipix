package br.andrew.uzzipix.model

import java.math.BigDecimal
import java.time.LocalDate

data class RequestPixDto(
    val cnpj: String,
    val externalIdentifier: String,
    val amount: BigDecimal,
    val dueDate: LocalDate? = null,
    val payer: Payer? = null,
    val expiration: Int? = null,
    val keyType: Type = Type.EVP,
    val generateImage: Boolean? = false,
    val allowChangeAmount: Boolean = false
) {
    fun toRequestPix(conta: ContaUzziPayPix): RequestPix {
        return RequestPix(
            externalIdentifier = externalIdentifier,
            conta = conta,
            amount = amount,
            dueDate = dueDate,
            payer = payer,
            expiration = expiration,
            keyType = keyType,
            generateImage = generateImage,
            allowChangeAmount = allowChangeAmount
        )
    }
}

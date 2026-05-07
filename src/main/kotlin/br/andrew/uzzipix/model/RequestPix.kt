package br.andrew.uzzipix.model

import com.fasterxml.jackson.annotation.JsonIgnore
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Locale

class RequestPix(
    val externalIdentifier: String,
    @get:JsonIgnore
    private val conta: ContaUzziPayPix,
    private val amount: BigDecimal,
    dueDate: LocalDate? = null,
    val payer: Payer? = null,
    val expiration: Int? = null,
    val keyType: Type = Type.EVP,
    val generateImage: Boolean? = false,
    val allowChangeAmount: Boolean = false
) {

    @JsonIgnore
    private val usageHint = "Use expiration para immediate OU dueDate + payer para due-date."

    private val dueDate: LocalDate? = dueDate?.let {
        if (LocalDate.now().isAfter(it)) LocalDate.now().plusDays(1) else it
    }

    @JsonIgnore
    val chargeType: PixChargeType

    val qrCodePurposeType: QrCodePurposeType

    val key = conta.chavePix

    init {
        val hasImmediateFields = expiration != null
        val hasDueDateFields = this.dueDate != null || payer != null

        require(!(hasImmediateFields && hasDueDateFields)) {
            "Nao misture campos de immediate e due-date. $usageHint"
        }
        require(hasImmediateFields || hasDueDateFields) {
            "Nao foi possivel determinar o tipo de cobranca. $usageHint"
        }

        chargeType = when {
            hasImmediateFields -> PixChargeType.IMMEDIATE
            else -> PixChargeType.DUE_DATE
        }

        qrCodePurposeType = when (chargeType) {
            PixChargeType.IMMEDIATE -> QrCodePurposeType.PDV
            PixChargeType.DUE_DATE -> QrCodePurposeType.BILLET
        }

        when (chargeType) {
            PixChargeType.IMMEDIATE -> {
                require((expiration ?: 0) >= 1) {
                    "expiration deve ser informado e maior que zero para cobranca imediata"
                }
            }

            PixChargeType.DUE_DATE -> {
                require(this.dueDate != null) {
                    "dueDate deve ser informado para cobranca com data de vencimento. $usageHint"
                }
                require(payer != null) {
                    "payer deve ser informado para cobranca com data de vencimento. $usageHint"
                }
            }
        }
    }

    fun getAmount(): String {
        return "%.2f".format(Locale.ENGLISH, amount)
    }

    fun getDueDate(): String? {
        return dueDate?.toString()
    }

    @JsonIgnore
    fun getContaSelecioanda(contas: List<ContaUzziPayPix>): ContaUzziPayPix {
        return contas.first { it.cnpj == conta.cnpj }
    }
}

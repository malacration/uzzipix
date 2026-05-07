package br.andrew.uzzipix.model


import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import tools.jackson.databind.PropertyNamingStrategies
import tools.jackson.databind.annotation.JsonNaming
import java.time.LocalDate

@JsonNaming(PropertyNamingStrategies.UpperCamelCaseStrategy::class)
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_EMPTY)
data class PixGeradoResponse(
    val dueDate: String?,
    val total: Double,
    val installmentId: Int?,
    val paymentOrdered: String?,
    val percentage: String?,
    val totalFC: Double?,
    @JsonProperty("U_QrCodePix") val U_QrCodePix: String?,
    @JsonProperty("U_pix_textContent") val U_pix_textContent: String?,
    @JsonProperty("U_pix_link") val U_pix_link: String?,
    @JsonProperty("U_pix_reference") val U_pix_reference: String?,
    @JsonProperty("U_pix_due_date") val U_pix_due_date: String?,
    val docEntry: Int?,
    val valorTotal: Double
) {

}
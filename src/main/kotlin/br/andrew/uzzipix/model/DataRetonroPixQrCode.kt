package br.andrew.uzzipix.model


import com.fasterxml.jackson.annotation.JsonIgnoreProperties

@JsonIgnoreProperties(ignoreUnknown = true)
data class DataRetonroPixQrCode(val data: RetonroPixQrCode)


@JsonIgnoreProperties(ignoreUnknown = true)
class RetonroPixQrCode(val textContent: String, val link: String, val reference: String){

}
package br.andrew.uzzipix.service

import br.andrew.uzzipix.configurations.UzziPayEnvrioment
import br.andrew.uzzipix.model.DataRetonroPixQrCode
import br.andrew.uzzipix.model.RequestPix
import org.springframework.http.RequestEntity
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestTemplate

@Service
class DynamicPixQrCodeService(val restTemplate: RestTemplate,
                              val envrioment: UzziPayEnvrioment,
                              val authService: UzziPayAuthService) {

    fun url(path: String) : String {
        return envrioment.host + "/gateway" + path
    }

    fun genereateFor(requestQrCode: RequestPix): DataRetonroPixQrCode {
        val conta = requestQrCode.getContaSelecioanda(envrioment.contas)
        val path = requestQrCode.chargeType.path
        val request = RequestEntity
            .post(url(path))
            .header("Authorization","Bearer ${authService.getToken(conta)}")
            .body(requestQrCode)
        try {
            return restTemplate.exchange(request, DataRetonroPixQrCode::class.java).body
                ?: throw Exception("Nao retornou qr code")
        } catch (ex: RestClientException) {
            throw Exception("Falha de comunicação com a uzzipay", ex)
        }
    }
}

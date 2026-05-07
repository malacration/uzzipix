package br.andrew.uzzipix.model

enum class PixChargeType(val path: String) {
    IMMEDIATE("/v1/qr-codes/dynamic/immediate"),
    DUE_DATE("/v1/qr-codes/dynamic/due-date")
}

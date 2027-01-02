package io.github.abolfazlrwm.hesab.data

class ReportedFee(
    val id: Long,
    val bankName: String?,
    val timestamp: Long,
    val jalaliDay: Int,
    val fee: Long,
)

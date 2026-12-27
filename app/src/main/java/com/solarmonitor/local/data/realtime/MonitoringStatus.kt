package com.solarmonitor.local.data.realtime

sealed interface MonitoringStatus {
    data object Idle : MonitoringStatus
    data object WaitingForWifi : MonitoringStatus
    data object Scanning : MonitoringStatus
    data object NoModule : MonitoringStatus
    data class Retrying(val seconds: Long) : MonitoringStatus
    data object MissingAddress : MonitoringStatus
    data class Connected(val ip: String) : MonitoringStatus
    data object RecordingFull : MonitoringStatus
    data object WriteFailed : MonitoringStatus
    data object RecordingFailed : MonitoringStatus
    data object RecordingSaved : MonitoringStatus
    data object Disconnected : MonitoringStatus
    data class Reconnecting(val seconds: Long) : MonitoringStatus
    data object MissingId : MonitoringStatus
    data class Polling(val deviceId: String, val seconds: Long) : MonitoringStatus
    data object Stopped : MonitoringStatus
    data object PermissionDenied : MonitoringStatus
}

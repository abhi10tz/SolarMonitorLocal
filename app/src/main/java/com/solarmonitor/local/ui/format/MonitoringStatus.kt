package com.solarmonitor.local.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.solarmonitor.local.R
import com.solarmonitor.local.data.realtime.MonitoringStatus

@Composable
fun MonitoringStatus.message(): String = when (this) {
    MonitoringStatus.Idle -> ""
    MonitoringStatus.WaitingForWifi -> stringResource(R.string.monitor_waiting_for_wifi)
    MonitoringStatus.Scanning -> stringResource(R.string.monitor_scanning)
    MonitoringStatus.NoModule -> stringResource(R.string.monitor_no_module)
    is MonitoringStatus.Retrying -> stringResource(R.string.monitor_retrying, seconds)
    MonitoringStatus.MissingAddress -> stringResource(R.string.monitor_missing_address)
    is MonitoringStatus.Connected -> stringResource(R.string.monitor_connected, ip)
    MonitoringStatus.RecordingFull -> stringResource(R.string.monitor_recording_full)
    MonitoringStatus.WriteFailed -> stringResource(R.string.monitor_write_failed)
    MonitoringStatus.RecordingFailed -> stringResource(R.string.monitor_recording_failed)
    MonitoringStatus.RecordingSaved -> stringResource(R.string.monitor_recording_saved)
    MonitoringStatus.Disconnected -> stringResource(R.string.monitor_disconnected)
    is MonitoringStatus.Reconnecting -> stringResource(R.string.monitor_reconnecting, seconds)
    MonitoringStatus.MissingId -> stringResource(R.string.monitor_missing_id)
    is MonitoringStatus.Polling -> stringResource(R.string.monitor_polling, deviceId, seconds)
    MonitoringStatus.Stopped -> stringResource(R.string.monitor_stopped)
    MonitoringStatus.PermissionDenied -> stringResource(R.string.monitor_permission_denied)
}

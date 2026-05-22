package com.vainve.androidmacnotify.ui.transfer

internal fun batchProgressLabel(transfer: SharedFileTransferUi): String {
    val total = transfer.batchTotalCount.coerceAtLeast(1)
    val completed = transfer.batchCompletedCount.coerceIn(0, total)
    val currentIndex = (transfer.batchCurrentIndex + 1).coerceIn(1, total)
    return when (transfer.stage) {
        SharedFileDeliveryStage.Success -> "全部完成 · $total 个"
        SharedFileDeliveryStage.Failed -> "中断 · 已完成 $completed / $total 个"
        SharedFileDeliveryStage.Cancelled -> "已取消 · 完成 $completed / $total 个"
        else -> "第 $currentIndex / $total 个 · 已完成 $completed 个"
    }
}

internal fun batchProgressFraction(transfer: SharedFileTransferUi): Float {
    val total = transfer.batchTotalCount
    if (total <= 0) return 0f
    return if (transfer.stage.isActive) {
        ((transfer.progressPercent ?: 0).coerceIn(0, 100).toFloat() / 100f)
            .coerceIn(0f, 1f)
    } else {
        val completed = transfer.batchCompletedCount.coerceIn(0, total)
        (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
}

private val SharedFileDeliveryStage.isActive: Boolean
    get() = this == SharedFileDeliveryStage.ReadingConfig ||
        this == SharedFileDeliveryStage.Preparing ||
        this == SharedFileDeliveryStage.Sending ||
        this == SharedFileDeliveryStage.Cancelling

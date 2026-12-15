package io.github.vahuaer.bosshelper.ipc

import android.net.Uri

/**
 * 控制端与 Hook 端共享的 IPC 契约。
 * 独立 Zygisk 载荷也会复制这一份常量，修改时请同步 standalone 模块。
 */
object IpcContract {
    const val AUTHORITY = "io.github.vahuaer.bosshelper.provider"
    val BASE_URI: Uri = Uri.parse("content://$AUTHORITY")

    const val METHOD_GET_CONFIG = "get_config"
    const val METHOD_SET_RUNNING = "set_running"
    const val METHOD_LOG_AND_STAT = "log_and_stat"
    const val METHOD_HEARTBEAT = "heartbeat"
    const val METHOD_MARK_DELIVERED = "mark_delivered"
    const val METHOD_CHECK_DELIVERED = "check_delivered"
    const val METHOD_RESET_STATS = "reset_stats"
    const val METHOD_RECORD_CHAT = "record_chat"
    const val METHOD_AI_CHAT_JUDGE = "ai_chat_judge"
    const val METHOD_UPDATE_DELIVERY_STATUS = "update_delivery_status"
    const val METHOD_GET_RESUMES = "get_resumes"
}

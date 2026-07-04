package com.tserp.pda.scanner

/**
 * 扫描头厂商预设（04 文档 B3）。
 * 广播模式各厂商 action/extra 不同，键盘模拟(KEYBOARD)为兜底，任何预设下都同时生效。
 */
enum class ScannerPreset(
    val label: String,
    val broadcastAction: String?,
    val dataExtraKey: String?,
) {
    /** 当前设备默认：商米 L2s，「扫码大师」输出模式设为广播 */
    SUNMI("商米 L2s", "com.sunmi.scanner.ACTION_DATA_CODE_RECEIVED", "data"),
    UROVO("优博讯", "android.intent.ACTION_DECODE_DATA", "barcode_string"),
    IDATA("iData", "android.intent.action.SCANRESULT", "value"),

    /** 仅键盘模拟（USB 扫码枪 / 模拟器调试） */
    KEYBOARD("键盘模拟(扫码枪/调试)", null, null);

    companion object {
        val DEFAULT = SUNMI
        fun of(name: String?): ScannerPreset = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

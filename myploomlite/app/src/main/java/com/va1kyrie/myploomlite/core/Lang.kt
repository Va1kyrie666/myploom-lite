package com.va1kyrie.myploomlite.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 全局界面语言。false = 中文，true = English。
 * 只影响界面文案，不影响协议、日志与设备上报内容。
 */
object Lang {
    var en by mutableStateOf(false)

    fun set(english: Boolean) {
        en = english
    }
}

/** 双语取词：s("中文", "English") */
fun s(zh: String, en: String): String = if (Lang.en) en else zh

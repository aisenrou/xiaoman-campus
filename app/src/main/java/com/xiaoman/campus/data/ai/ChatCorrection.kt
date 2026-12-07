package com.xiaoman.campus.data.ai

object ChatCorrection {
    /**
     * 只匹配明确的“刚才说错了/改一下”，不匹配“你修改了吗”这类追问。
     */
    fun isCorrection(text: String): Boolean {
        val compact = text.replace(Regex("\\s+"), "")
        if (compact.length < 3) return false
        val markers = listOf(
            "不对", "不是面", "不是这个", "嘴瓢", "说错", "记错", "错了",
            "改一下", "改下", "改回来", "不是饭", "不是那个"
        )
        if (markers.any { compact.contains(it) }) return true
        return Regex("不是.{1,12}是.{1,12}").containsMatchIn(compact)
    }
}

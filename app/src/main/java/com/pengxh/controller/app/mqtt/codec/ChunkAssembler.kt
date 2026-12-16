package com.pengxh.controller.app.mqtt.codec

/**
 * 截图分片重组：按 msgId 累积分片，收齐 total 后返回完整字节。
 * 分片与带 image 元信息的消息可能交错到达；元信息只用于 UI 关联，不参与重组。
 */
class ChunkAssembler {

    private class Assembly(val total: Int) {
        val parts = arrayOfNulls<ByteArray>(total)
        var received = 0
    }

    private val assemblies = HashMap<String, Assembly>()

    // 收齐返回完整字节；未收齐、重复或非法分片返回 null
    @Synchronized
    fun feed(chunk: MqttFrame.Chunk): ByteArray? {
        val total = chunk.total
        // total 上限防非法帧申请超大数组；正常截图远小于此
        if (total !in 1..1024 || chunk.seq !in 0 until total || chunk.payload.isEmpty()) {
            return null
        }
        val key = chunk.msgId.joinToString("") { "%02x".format(it) }
        val assembly = assemblies[key]?.takeIf { it.total == total }
            ?: Assembly(total).also { assemblies[key] = it }
        if (assembly.parts[chunk.seq] != null) return null // 重复分片
        assembly.parts[chunk.seq] = chunk.payload
        assembly.received++
        if (assembly.received < total) return null

        assemblies.remove(key)
        val size = assembly.parts.sumOf { it!!.size }
        val full = ByteArray(size)
        var offset = 0
        assembly.parts.forEach { part ->
            val bytes = part!!
            System.arraycopy(bytes, 0, full, offset, bytes.size)
            offset += bytes.size
        }
        return full
    }

    @Synchronized
    fun clear() = assemblies.clear()
}